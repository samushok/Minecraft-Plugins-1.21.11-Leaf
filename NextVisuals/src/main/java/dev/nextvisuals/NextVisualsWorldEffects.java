package dev.nextvisuals;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;
import dev.nextvisuals.overlay.BlockOverlayState;
import dev.nextvisuals.overlay.GlassOverlay;
import dev.nextvisuals.perf.*;
import java.util.List;
import java.util.function.Predicate;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Random;

/**
 * World-space effects: a fading motion ribbon, grounded jump rings,
 * filled block selection, and universal entity wireframes.
 * Entity wireframes are geometry, not billboard particles; only the selected
 * target receives the animated sprite aura from NextVisualsClient.
 */
public final class NextVisualsWorldEffects {
    private static final int MAX_TRAIL_POINTS = 160;
    private static final double TRAIL_POINT_SPACING_SQUARED = 0.0025;
    private static final double[] X = new double[MAX_TRAIL_POINTS];
    private static final double[] Y = new double[MAX_TRAIL_POINTS];
    private static final double[] Z = new double[MAX_TRAIL_POINTS];
    private static final long[] TIME = new long[MAX_TRAIL_POINTS];
    private static final Deque<LandingRing> LANDING_RINGS = new ArrayDeque<>();
    private static final Deque<KillBurst> KILL_BURSTS = new ArrayDeque<>();
    // Reused Glass Fill mesh/state. Core overlay classes are copied unchanged from kit v6.
    private static final GlassOverlay.Mesh GLASS_OVERLAY_MESH = new GlassOverlay.Mesh();
    private static final BlockOverlayState GLASS_OVERLAY_STATE = new BlockOverlayState();
    private static final ScanCache<Entity> ESP_SCAN = new ScanCache<>();
    private static final LosCache ESP_LOS = new LosCache();
    private static final Predicate<Entity> ESP_FILTER = entity -> !entity.isRemoved();
    private static long lastEspScanTick = Long.MIN_VALUE / 2;
    private static long lastEspLosTick = Long.MIN_VALUE / 2;
    private static final double[] BOX_X = new double[8], BOX_Y = new double[8], BOX_Z = new double[8];
    private static final int[] EDGE_A = {0,0,1,2,4,4,5,6,0,1,2,3};
    private static final int[] EDGE_B = {1,2,3,3,5,6,7,7,4,5,6,7};

    private static int start;
    private static int count;
    private static ClientLevel trackedWorld;
    private static AABB blockHighlight;
    private static Direction blockHighlightFace;

    private NextVisualsWorldEffects() { }

    public static boolean tick(Minecraft client) {
        if (client.player == null || client.level == null) {
            reset();
            return false;
        }

        tickEspCache(client);
        boolean worldChanged = trackedWorld != client.level;
        if (worldChanged) {
            clearTrail();
            LANDING_RINGS.clear();
            KILL_BURSTS.clear();
            blockHighlight = null;
            blockHighlightFace = null;
            ESP_SCAN.invalidate();
            ESP_LOS.clear();
            lastEspScanTick = lastEspLosTick = Long.MIN_VALUE / 2;
            trackedWorld = client.level;
        }

        long now = System.nanoTime();
        pruneTrail(now);
        pruneLandingRings(now);
        pruneKillBursts(now);

        if (!VisualFeatureSettings.trails) {
            clearTrail();
        } else {
            // Anchor the ribbon around the upper back, not at the feet. Keep it just behind
            // the player's facing direction so it follows the back while turning.
            float yaw = (float) Math.toRadians(client.player.getYRot());
            double backX = Math.sin(yaw) * 0.34;
            double backZ = -Math.cos(yaw) * 0.34;
            double trailY = client.player.getY() + client.player.getBbHeight() * 0.66;
            addTrailPosition(new Vec3(client.player.getX() + backX, trailY,
                    client.player.getZ() + backZ), now);
        }

        if (!VisualFeatureSettings.jumpCircles) LANDING_RINGS.clear();
        if (!VisualFeatureSettings.enabled("Block Highlight")) blockHighlight = null;
        return worldChanged;
    }

    private static long trailLifetimeNanos() {
        return Math.max(600L, VisualFeatureSettings.trailLifetimeMillis) * 1_000_000L;
    }

    private static long ringLifetimeNanos() {
        return Math.max(300L, VisualFeatureSettings.jumpCircleDurationMillis) * 1_000_000L;
    }

    private static void addTrailPosition(Vec3 position, long now) {
        if (count > 0) {
            int last = index(count - 1);
            double dx = position.x - X[last];
            double dy = position.y - Y[last];
            double dz = position.z - Z[last];
            double distanceSquared = dx * dx + dy * dy + dz * dz;

            // Prevent giant ribbons after a teleport, respawn, or world switch.
            if (distanceSquared > 16.0) clearTrail();
            else if (distanceSquared < TRAIL_POINT_SPACING_SQUARED) return;
        }

        while (count >= MAX_TRAIL_POINTS) {
            start = (start + 1) % MAX_TRAIL_POINTS;
            count--;
        }

        int at = index(count++);
        X[at] = position.x;
        Y[at] = position.y;
        Z[at] = position.z;
        TIME[at] = now;
    }

    private static void pruneTrail(long now) {
        long lifetime = trailLifetimeNanos();
        while (count > 0 && now - TIME[start] > lifetime) {
            start = (start + 1) % MAX_TRAIL_POINTS;
            count--;
        }
    }

    private static void pruneLandingRings(long now) {
        long lifetime = ringLifetimeNanos();
        while (!LANDING_RINGS.isEmpty()
                && now - LANDING_RINGS.peekFirst().createdAt > lifetime) {
            LANDING_RINGS.removeFirst();
        }
    }

    public static void addLandingRing(double x, double y, double z, int style) {
        while (LANDING_RINGS.size() >= 3) LANDING_RINGS.removeFirst();
        int color = switch (Math.floorMod(style, 5)) {
            case 0 -> 0xFFFF4F91; // Pulse red-pink
            case 1 -> 0xFF739FFF;
            case 2 -> 0xFFFF78D8;
            case 3 -> 0xFFFFFFFF;
            default -> 0xFFFF294F;
        };
        long createdAt = System.nanoTime();
        long seed = Double.doubleToLongBits(x * 31.0 + z * 17.0) ^ createdAt;
        LANDING_RINGS.addLast(new LandingRing(x, y, z, color, createdAt, seed));
    }

    public static void clearLandingRings() {
        LANDING_RINGS.clear();
    }

    /** Six or twelve soft stars per hit; retain at most four recent hit bursts. */
    public static void addKillBurst(double x, double y, double z, double groundY) {
        while (KILL_BURSTS.size() >= 4) KILL_BURSTS.removeFirst();
        long now = System.nanoTime();
        long seed = Double.doubleToLongBits(x * 17.0 + y * 31.0 + z * 13.0) ^ now ^ 0x4B494C4C42555253L;
        KILL_BURSTS.addLast(new KillBurst(x, y, z, groundY, now, seed));
    }

    private static void pruneKillBursts(long now) {
        while (!KILL_BURSTS.isEmpty()
                && now - KILL_BURSTS.peekFirst().createdAt > 1_000_000_000L) {
            KILL_BURSTS.removeFirst();
        }
    }


    public static void setBlockHighlight(AABB bounds) {
        setBlockHighlight(bounds, Direction.UP);
    }

    public static void setBlockHighlight(AABB bounds, Direction face) {
        blockHighlight = bounds;
        blockHighlightFace = face;
    }

    public static void reset() {
        clearTrail();
        LANDING_RINGS.clear();
        KILL_BURSTS.clear();
        blockHighlight = null;
        blockHighlightFace = null;
        trackedWorld = null;
    }

    private static void clearTrail() {
        start = 0;
        count = 0;
    }

    private static int index(int logicalIndex) {
        return (start + logicalIndex) % MAX_TRAIL_POINTS;
    }

    public static void render(WorldRenderContext context) {
        if (context == null) return;
        Minecraft client = Minecraft.getInstance();
        var consumers = context.consumers();
        var worldState = context.worldState();
        PoseStack matrices = context.matrices();
        if (client.player == null || client.level == null || consumers == null
                || worldState == null || worldState.cameraRenderState == null
                || worldState.cameraRenderState.pos == null || matrices == null) return;

        long now = System.nanoTime();
        pruneTrail(now);
        pruneLandingRings(now);
        pruneKillBursts(now);

        boolean entityEsp = VisualFeatureSettings.enabled("Entity ESP");
        boolean blockGlow = updateGlassOverlayTarget(client, now);
        boolean hasTrail = VisualFeatureSettings.trails && count >= 2;
        boolean hasRings = VisualFeatureSettings.jumpCircles && !LANDING_RINGS.isEmpty();
        boolean hasMagicCircle = VisualFeatureSettings.enabled("Magic Circle");
        boolean hasOrbs = VisualFeatureSettings.enabled("Orbs");
        boolean hasHelix = VisualFeatureSettings.enabled("Helix");
        boolean hasKillBursts = !KILL_BURSTS.isEmpty();
        Entity selected = NextVisualsClient.currentTarget();
        Entity combatTarget = NextVisualsClient.currentCombatTarget();
        boolean hasActiveCombat = combatTarget != null && combatTarget != client.player
                && !combatTarget.isRemoved() && combatTarget.level() == client.level
                && client.player.hasLineOfSight(combatTarget);
        boolean hasCombatEffects = hasActiveCombat && (hasMagicCircle || hasOrbs || hasHelix);
        boolean hasSelected = selected != null && selected != client.player
                && !selected.isRemoved() && selected.level() == client.level
                && (VisualFeatureSettings.targetAuraEnabled
                || (VisualFeatureSettings.targeting && VisualFeatureSettings.targetEspShowBox));
        if (!entityEsp && !blockGlow && !hasTrail && !hasRings && !hasCombatEffects && !hasSelected && !hasKillBursts) return;

        Vec3 camera = worldState.cameraRenderState.pos;
        matrices.pushPose();
        try {
            matrices.translate(-camera.x, -camera.y, -camera.z);
        Matrix4fc matrix = matrices.last().pose();
        // Request the filled-box layer first so it is flushed before the outline quads.
        VertexConsumer blockFillQuads = blockGlow
                ? consumers.getBuffer(RenderTypes.debugFilledBox()) : null;
        VertexConsumer quads = consumers.getBuffer(RenderTypes.debugQuads());
        if (blockFillQuads == null) blockFillQuads = quads;

        renderTrail(quads, matrix, now);
        renderLandingRings(quads, matrix, now);
        if (hasCombatEffects && hasMagicCircle) {
            renderMagicCircle(quads, matrix, client.player.getX(), client.player.getY(), client.player.getZ(), now);
            renderMagicCircle(quads, matrix, combatTarget.getX(), combatTarget.getY(), combatTarget.getZ(), now);
        }
        if (hasCombatEffects && hasOrbs) renderOrbs(quads, matrix, combatTarget, camera, now);
        int meshStarBudget = Math.max(0, 60 - NextVisualsParticleEffects.activeParticleCount());
        int killStarCount = hasKillBursts
                ? renderKillBursts(quads, matrix, camera, now, meshStarBudget) : 0;
        if (hasCombatEffects && hasHelix) renderHelix(quads, matrix, combatTarget, camera, now,
                Math.max(0, meshStarBudget - killStarCount));
        if (entityEsp) renderUniversalEsp(client, quads, matrix, now);
        if (hasSelected) renderSelectedTarget(quads, matrix, client, selected, entityEsp, now);
        if (blockGlow) renderGlassFill(quads, matrix, client, camera, now);

        } finally {
            matrices.popPose();
        }
    }



    /**
     * Updates the Glass Fill target every frame so looking away or disabling the feature
     * resets the fade. Uses the actual outline/collision voxel shape for slabs and stairs.
     */
    private static boolean updateGlassOverlayTarget(Minecraft client, long now) {
        if (!VisualFeatureSettings.enabled("Block Highlight")
                || client.level == null
                || !(client.hitResult instanceof BlockHitResult hit)) {
            GLASS_OVERLAY_STATE.update(false, 0, 0, 0, now);
            return false;
        }

        BlockPos pos = hit.getBlockPos();
        var state = client.level.getBlockState(pos);
        VoxelShape shape = state.getShape(client.level, pos);
        if (shape.isEmpty()) shape = state.getCollisionShape(client.level, pos);
        if (shape.isEmpty()) {
            GLASS_OVERLAY_STATE.update(false, 0, 0, 0, now);
            return false;
        }

        GLASS_OVERLAY_STATE.update(true, pos.getX(), pos.getY(), pos.getZ(), now);
        return true;
    }

    /**
     * Draws the animated, per-vertex translucent glass mesh. RenderTypes.debugQuads()
     * uses POSITION_COLOR, translucent blending, depth testing, depth-write OFF and culling OFF.
     * The outer world matrix has already been translated by -camera, so world-space vertices
     * become camera-relative exactly once.
     */
    private static void renderGlassFill(VertexConsumer out, Matrix4fc matrix, Minecraft client,
                                        Vec3 camera, long now) {
        if (!(client.hitResult instanceof BlockHitResult hit) || client.level == null) return;

        BlockPos pos = hit.getBlockPos();
        var state = client.level.getBlockState(pos);
        VoxelShape shape = state.getShape(client.level, pos);
        if (shape.isEmpty()) shape = state.getCollisionShape(client.level, pos);
        if (shape.isEmpty()) return;

        float alpha = GLASS_OVERLAY_STATE.alpha(now);
        if (alpha <= 0.001f) return;

        // Camera position must be relative to the BLOCK CENTRE for back-face selection.
        GlassOverlay.build(GLASS_OVERLAY_MESH, now / 1_000_000_000.0f, alpha,
                (float) (camera.x - (pos.getX() + 0.5)),
                (float) (camera.y - (pos.getY() + 0.5)),
                (float) (camera.z - (pos.getZ() + 0.5)));

        // Fit the glass volume to the real voxel-shape bounds (slabs, stairs, etc.).
        AABB bounds = shape.bounds();
        GlassOverlay.fitToBounds(GLASS_OVERLAY_MESH,
                (float) bounds.minX, (float) bounds.minY, (float) bounds.minZ,
                (float) bounds.maxX, (float) bounds.maxY, (float) bounds.maxZ);

        for (int i = 0; i < GLASS_OVERLAY_MESH.vertices; i++) {
            int argb = GLASS_OVERLAY_MESH.argb[i];
            out.addVertex(matrix,
                            (float) (pos.getX() + GLASS_OVERLAY_MESH.pos[i * 3]),
                            (float) (pos.getY() + GLASS_OVERLAY_MESH.pos[i * 3 + 1]),
                            (float) (pos.getZ() + GLASS_OVERLAY_MESH.pos[i * 3 + 2]))
                    .setColor((argb >>> 16) & 255, (argb >>> 8) & 255,
                            argb & 255, (argb >>> 24) & 255);
        }
    }

    private static void renderHelix(VertexConsumer out, Matrix4fc matrix, Entity target,
                                    Vec3 camera, long now, int starBudget) {
        if (starBudget <= 0) return;
        double t = now / 1_000_000_000.0;
        double feetY = target.getY();
        double centerX = target.getX();
        double centerZ = target.getZ();
        double targetHeight = Math.max(0.8, target.getBbHeight());
        for (int strand = 0; strand < 2 && starBudget > 0; strand++) {
            for (int i = 0; i < 14 && starBudget > 0; i++) {
                double raw = t * 0.32 + i / 14.0;
                double u = raw - Math.floor(raw);
                double angle = u * 5.5 + strand * Math.PI + t * 1.1;
                double x = centerX + Math.cos(angle) * 0.78;
                double y = feetY + u * targetHeight;
                double z = centerZ + Math.sin(angle) * 0.78;
                double size = 0.1 + 0.26 * Math.sin(Math.PI * u);
                float alpha = (float) Math.sin(Math.PI * u);
                if (alpha <= 0.01f) continue;

                int color = themeColor(now
                        + (long) ((u * 0.9 + 0.3 * strand) * 1_000_000_000.0));
                double yaw = Math.atan2(camera.x - x, camera.z - z);
                double horizontal = Math.max(0.0001, Math.hypot(camera.x - x, camera.z - z));
                double pitch = -Math.atan2(camera.y - y, horizontal);
                ReferenceModelPack.renderBillboard("snowflake_particle", out, matrix,
                        x, y, z, size * 0.5, yaw, pitch, 2.0 * t + i, color, alpha);
                starBudget--;
            }
        }
    }

    private static void renderOrbs(VertexConsumer out, Matrix4fc matrix,
                                    Entity target, Vec3 camera, long now) {
        double t = now / 1_000_000_000.0;
        double centerY = target.getY() + target.getBbHeight() * 0.54;
        double playerX = target.getX();
        double playerZ = target.getZ();

        for (int orb = 0; orb < 4; orb++) {
            double phase = orb * (Math.PI * 2.0 / 4.0);

            // Draw the oldest trail dots first so the brighter head remains in front.
            for (int k = 8; k >= 0; k--) {
                double sampleTime = t - 0.05 * (k + 1);
                double angle = 1.7 * sampleTime + phase;
                double x = playerX + Math.cos(angle) * 0.95;
                double y = centerY + 0.35 * Math.sin(1.3 * sampleTime + 1.7 * orb);
                double z = playerZ + Math.sin(angle) * 0.95;
                double size = 0.34 * (1.0 - k / 10.0);
                float alpha = (float) (0.75 * (1.0 - k / 9.0));
                int color = themeColor(now - 50_000_000L * (k + 1) + 15_000_000L * orb);
                renderOrbGlow(out, matrix, camera, x, y, z, size, color, alpha);
            }

            double angle = 1.7 * t + phase;
            double x = playerX + Math.cos(angle) * 0.95;
            double y = centerY + 0.35 * Math.sin(1.3 * t + 1.7 * orb);
            double z = playerZ + Math.sin(angle) * 0.95;
            int color = themeColor(now + 15_000_000L * orb);
            renderOrbGlow(out, matrix, camera, x, y, z, 0.5, color, 0.95f);
            drawBillboardDisc(out, matrix, camera, x, y, z, 0.10, 0xFFFFFFFF, 1.0f);
        }
    }

    private static void renderOrbGlow(VertexConsumer out, Matrix4fc matrix, Vec3 camera,
                                      double x, double y, double z, double size,
                                      int color, float alpha) {
        double yaw = Math.atan2(camera.x - x, camera.z - z);
        double horizontal = Math.max(0.0001, Math.hypot(camera.x - x, camera.z - z));
        double pitch = -Math.atan2(camera.y - y, horizontal);
        ReferenceModelPack.renderBillboard("soft_glow_dot", out, matrix,
                x, y, z, size * 0.5, yaw, pitch, color, alpha);
    }

    private static void drawBillboardDisc(VertexConsumer out, Matrix4fc matrix, Vec3 camera,
                                          double x, double y, double z, double radius,
                                          int color, float alpha) {
        Vec3 normal = camera.subtract(x, y, z).normalize();
        Vec3 right = new Vec3(0.0, 1.0, 0.0).cross(normal);
        if (right.lengthSqr() < 1.0e-8) right = new Vec3(0.0, 0.0, 1.0).cross(normal);
        right = right.normalize();
        Vec3 up = normal.cross(right).normalize();
        for (int i = 0; i < 20; i++) {
            double a0 = Math.PI * 2.0 * i / 20.0;
            double a1 = Math.PI * 2.0 * (i + 1) / 20.0;
            double x0 = x + right.x * Math.cos(a0) * radius + up.x * Math.sin(a0) * radius;
            double y0 = y + right.y * Math.cos(a0) * radius + up.y * Math.sin(a0) * radius;
            double z0 = z + right.z * Math.cos(a0) * radius + up.z * Math.sin(a0) * radius;
            double x1 = x + right.x * Math.cos(a1) * radius + up.x * Math.sin(a1) * radius;
            double y1 = y + right.y * Math.cos(a1) * radius + up.y * Math.sin(a1) * radius;
            double z1 = z + right.z * Math.cos(a1) * radius + up.z * Math.sin(a1) * radius;
            emitQuad(out, matrix, x, y, z, x0, y0, z0, x1, y1, z1, x, y, z, color, alpha);
        }
    }

    private static void renderMagicCircle(VertexConsumer out, Matrix4fc matrix,
                                           double x, double feetY, double z, long now) {
        double t = now / 1_000_000_000.0;
        double y = feetY + 0.02;

        int discColor = themeColor(now);
        float discAlpha = (float) (0.12 + 0.10 * Math.sin(2.0 * t));
        drawDisc(out, matrix, x, y, z, 1.50, discColor, discAlpha);

        int outerColor = themeColor(now + 15_000_000L);
        float outerAlpha = (float) (0.8 + 0.2 * Math.sin(3.0 * t));
        drawRingArc(out, matrix, x, y + 0.0010, z, 1.475, 0.05,
                t * 0.2, Math.PI * 2.0, outerColor, outerAlpha);

        int innerColor = themeColor(now + 30_000_000L);
        drawFlatRing(out, matrix, x, y + 0.0015, z, 1.185, 0.03, innerColor, 0.82f);

        double triangleSpin = t * 0.6;
        int firstTriangleColor = themeColor(now + 45_000_000L);
        int secondTriangleColor = themeColor(now + 60_000_000L);
        drawTriangleOutline(out, matrix, x, y + 0.0020, z,
                1.13, triangleSpin, 0.028, firstTriangleColor, 0.92f);
        drawTriangleOutline(out, matrix, x, y + 0.0024, z,
                1.08, triangleSpin + Math.PI / 3.0, 0.028, secondTriangleColor, 0.92f);

        double runeSpin = -t * 0.35;
        for (int i = 0; i < 24; i++) {
            double angle = i * (Math.PI * 2.0 / 24.0) + runeSpin;
            double radialX = Math.cos(angle);
            double radialZ = Math.sin(angle);
            double tangentX = -radialZ;
            double tangentZ = radialX;
            double cx = x + radialX * 1.33;
            double cz = z + radialZ * 1.33;
            double halfLength = 0.08;
            double halfWidth = 0.0225;
            int runeColor = themeColor(now + 75_000_000L + 15_000_000L * i);
            emitQuad(out, matrix,
                    cx + radialX * halfLength + tangentX * halfWidth, y + 0.0028,
                    cz + radialZ * halfLength + tangentZ * halfWidth,
                    cx - radialX * halfLength + tangentX * halfWidth, y + 0.0028,
                    cz - radialZ * halfLength + tangentZ * halfWidth,
                    cx - radialX * halfLength - tangentX * halfWidth, y + 0.0028,
                    cz - radialZ * halfLength - tangentZ * halfWidth,
                    cx + radialX * halfLength - tangentX * halfWidth, y + 0.0028,
                    cz + radialZ * halfLength - tangentZ * halfWidth,
                    runeColor, 0.88f);
        }
    }

    private static void renderTrail(VertexConsumer out, Matrix4fc matrix, long now) {
        if (!VisualFeatureSettings.trails || count < 2) return;

        // The reference is a vertical ribbon: every path sample has a top and
        // bottom vertex. The newest sample is the bright, tall head; the old
        // end tapers to a thin, transparent tail.
        int subdivisions = 5;
        int segments = (count - 1) * subdivisions;
        double previousX = 0.0, previousY = 0.0, previousZ = 0.0;
        double previousHeight = 0.0;
        float previousAlpha = 0.0f;
        boolean hasPrevious = false;
        long lifetime = Math.min(trailLifetimeNanos(), 1_300_000_000L);

        for (int step = 0; step <= segments; step++) {
            int pair = Math.min(count - 2, step / subdivisions);
            double t = step == segments ? 1.0 : (step % subdivisions) / (double) subdivisions;

            int a = index(Math.max(0, pair - 1));
            int b = index(pair);
            int c = index(pair + 1);
            int d = index(Math.min(count - 1, pair + 2));

            double x = catmull(X[a], X[b], X[c], X[d], t);
            double y = catmull(Y[a], Y[b], Y[c], Y[d], t);
            double z = catmull(Z[a], Z[b], Z[c], Z[d], t);
            long sampleTime = TIME[b] + (long) ((TIME[c] - TIME[b]) * t);
            float age = Math.max(0.0f, Math.min(1.0f,
                    (now - sampleTime) / (float) lifetime));
            float progress = 1.0f - age;
            float height = 0.04f + 1.06f * progress;
            float alpha = (VisualFeatureSettings.trailOpacity / 100.0f)
                    * progress * progress * (VisualFeatureSettings.trailGlow > 0 ? 1.0f : 0.78f);
            int color = mix(0xFF745BFF, 0xFFE8D9FF, 0.16f + 0.34f * progress);

            if (hasPrevious) {
                // Connect top-to-bottom pairs into one continuous upright strip.
                emitQuad(out, matrix,
                        previousX, previousY + previousHeight * 0.5, previousZ,
                        previousX, previousY - previousHeight * 0.5, previousZ,
                        x, y - height * 0.5, z,
                        x, y + height * 0.5, z,
                        color, Math.min(alpha, previousAlpha));
            }

            previousX = x;
            previousY = y;
            previousZ = z;
            previousHeight = height;
            previousAlpha = alpha;
            hasPrevious = true;
        }
    }

    private static void renderLandingRings(VertexConsumer out, Matrix4fc matrix, long now) {
        if (!VisualFeatureSettings.jumpCircles) return;

        long lifetime = ringLifetimeNanos();
        double scale = VisualFeatureSettings.jumpCircleScale;
        double thickness = 0.026 * scale * VisualFeatureSettings.jumpCircleThickness;
        float glow = VisualFeatureSettings.jumpCircleGlow / 100.0f;

        for (LandingRing ring : LANDING_RINGS) {
            float progress = Math.max(0.0f, Math.min(1.0f,
                    (now - ring.createdAt) / (float) lifetime));
            float remaining = 1.0f - progress;
            float fade = remaining * remaining;
            double ease = 1.0 - Math.pow(1.0 - progress, 2.0);
            double radius = scale * (0.30 + 1.20 * ease);
            float alpha = 0.94f * fade;
            int animatedColor = mix(ring.color, themeColor(now), 0.72f);
            double y = ring.y + 0.002; // Ground-locked: never rises with the star accents.

            // A restrained soft contact shadow stays directly below the player on landing.
            for (int shadow = 0; shadow < 4; shadow++) {
                double shadowRadius = scale * (0.30 - shadow * 0.035);
                drawFlatRing(out, matrix, ring.x, y - 0.0008, ring.z,
                        shadowRadius, scale * 0.085, 0xFF111522,
                        alpha * (0.10f - shadow * 0.015f));
            }

            // Use the exact annulus meshes from jump_circle_glow and jump_circle_core.
            if (glow > 0.0f) {
                ReferenceModelPack.render("jump_circle_glow", out, matrix,
                        ring.x, y, ring.z, radius, radius, radius,
                        0.0, 0.0, animatedColor, alpha * glow * 0.46f);
            }
            ReferenceModelPack.render("jump_circle_core", out, matrix,
                    ring.x, y + 0.0012, ring.z, radius, radius, radius,
                    0.0, 0.0, animatedColor, alpha * 0.96f);

            if (VisualFeatureSettings.jumpCircleInnerRing) {
                drawFlatRing(out, matrix, ring.x, y + 0.0024, ring.z,
                        radius * 0.79, thickness * 0.52, 0xFFE8FFFF, alpha * 0.48f);
            }

            double rotation = progress * Math.PI * 0.72
                    + ((ring.seed >>> 9) & 1023) / 1023.0 * Math.PI * 2.0;
            int pattern = Math.floorMod(VisualFeatureSettings.jumpCirclePattern, 5);
            switch (pattern) {
                case 0 -> { // Classic: four fine arc accents outside the main halo.
                    for (int i = 0; i < 4; i++) {
                        double startAngle = rotation + i * Math.PI * 0.5;
                        drawRingArc(out, matrix, ring.x, y + 0.0036, ring.z,
                                radius * 1.13, thickness * 0.56,
                                startAngle, Math.PI * 0.19, animatedColor, alpha * glow * 0.72f);
                    }
                }
                case 1 -> { // Double halo: one quiet outer ring and a bright inner core.
                    drawFlatRing(out, matrix, ring.x, y + 0.0032, ring.z,
                            radius * 1.22, thickness * 0.55, animatedColor, alpha * glow * 0.55f);
                }
                case 2 -> { // Orbit: six separated arcs move slowly around the landing point.
                    for (int i = 0; i < 6; i++) {
                        drawRingArc(out, matrix, ring.x, y + 0.0034, ring.z,
                                radius * 1.16, thickness * 0.62,
                                rotation + i * Math.PI / 3.0, Math.PI * 0.17,
                                animatedColor, alpha * glow * 0.76f);
                    }
                }
                case 3 -> { // Pulse: a second ring expands and fades as the main ring settles.
                    double pulseRadius = radius * (1.08 + progress * 0.16);
                    drawFlatRing(out, matrix, ring.x, y + 0.0030, ring.z,
                            pulseRadius, thickness * 0.7, 0xFFE8FFFF, alpha * glow * 0.42f);
                }
                default -> { /* Minimal keeps a single clean halo. */ }
            }

            // A small number of crisp, four-point stars are drawn as geometry, not spawned particles.
            if (VisualFeatureSettings.jumpCircleStars) {
                int starCount = Math.max(4, Math.min(24, VisualFeatureSettings.jumpCircleStarCount));
                double seedPhase = ((ring.seed >>> 13) & 65535) / 65535.0 * Math.PI * 2.0;
                double spread = VisualFeatureSettings.jumpCircleStarSpread;
                double starSize = VisualFeatureSettings.jumpCircleStarSize;
                for (int i = 0; i < starCount; i++) {
                    double angle = i * 2.399963229728653 + seedPhase;
                    double radialJitter = 0.72 + ((i * 7) % 5) * 0.105;
                    double starRadius = radius * spread * radialJitter;
                    double sx = ring.x + Math.cos(angle) * starRadius;
                    double sz = ring.z + Math.sin(angle) * starRadius;
                    double bob = Math.sin(progress * 5.0 + i * 1.71) * 0.006;
                    double sizeJitter = 0.78 + ((i * 3) % 4) * 0.11;
                    double size = 0.085 * starSize * sizeJitter;
                    float twinkle = 0.76f + 0.24f * (float) Math.sin(now / 105_000_000.0 + i * 1.9);
                    float starAlpha = alpha * twinkle * (i % 4 == 0 ? 1.0f : 0.86f);
                    drawGroundStar(out, matrix, sx, y + 0.004 + bob, sz,
                            size, angle * 0.12 + rotation * 0.18, i % 4 == 0 ? 0xFFFFFFFF : animatedColor,
                            starAlpha);
                }
            }
        }
    }

    private static int renderKillBursts(VertexConsumer out, Matrix4fc matrix,
                                         Vec3 camera, long now, int starBudget) {
        int renderedStars = 0;
        for (KillBurst burst : KILL_BURSTS) {
            double elapsed = Math.max(0.0, (now - burst.createdAt) / 1_000_000_000.0);
            if (elapsed > 1.0) continue;
            int color = mix(themeColor(now), 0xFF000000, 0.30f);

            // Fourteen small shards follow ballistic arcs; their long axis follows velocity.
            double shardProgress = Math.min(1.0, elapsed);
            float shardAlpha = (float) (1.0 - shardProgress * shardProgress);
            for (Shard shard : burst.shards) {
                double vx = shard.dx * shard.speed;
                double vy = shard.dy * shard.speed - 4.8 * elapsed;
                double vz = shard.dz * shard.speed;
                double x = burst.x + vx * elapsed;
                double y = burst.y + shard.dy * shard.speed * elapsed - 2.4 * elapsed * elapsed;
                double z = burst.z + vz * elapsed;
                double horizontal = Math.hypot(vx, vz);
                double yaw = Math.atan2(vx, vz);
                double pitch = Math.atan2(horizontal, vy);
                ReferenceModelPack.renderOriented("crystal_shard", out, matrix,
                        x, y, z, 0.5, 0.5, 0.5, yaw, 9.0 * elapsed, pitch, color, shardAlpha);
            }

            // Reserve the single flash first, then spend the remaining global soft-star budget.
            if (elapsed < 0.3 && starBudget > 0) {
                double progress = elapsed / 0.3;
                double size = 2.8 + (0.1 - 2.8) * progress;
                double yaw = Math.atan2(camera.x - burst.x, camera.z - burst.z);
                double horizontal = Math.max(0.0001, Math.hypot(camera.x - burst.x, camera.z - burst.z));
                double pitch = -Math.atan2(camera.y - burst.y, horizontal);
                ReferenceModelPack.renderBillboard("snowflake_particle", out, matrix,
                        burst.x, burst.y, burst.z, size * 0.5, yaw, pitch,
                        5.0 * elapsed, color, (float) (1.0 - progress));
                starBudget--;
                renderedStars++;
            }

            // Ten soft stars use the same eased travel and fade profile as normal hits.
            if (elapsed <= 0.9 && starBudget > 0) {
                double k = elapsed / 0.9;
                for (HitStar star : burst.stars) {
                    if (starBudget <= 0) break;
                    double travel = star.speed * (1.0 - Math.exp(-3.0 * elapsed)) / 3.0;
                    double x = burst.x + star.dx * travel;
                    double y = burst.y + star.dy * travel - 0.5 * elapsed * elapsed;
                    double z = burst.z + star.dz * travel;
                    double size = star.size * (1.0 - 0.7 * k)
                            * (0.85 + 0.15 * Math.sin(30.0 * elapsed + star.spin));
                    float alpha = (float) ((1.0 - k * k) * 0.88);
                    if (alpha <= 0.01f || size <= 0.0) continue;
                    double yaw = Math.atan2(camera.x - x, camera.z - z);
                    double horizontal = Math.max(0.0001, Math.hypot(camera.x - x, camera.z - z));
                    double pitch = -Math.atan2(camera.y - y, horizontal);
                    ReferenceModelPack.renderBillboard("snowflake_particle", out, matrix,
                            x, y, z, size * 0.5, yaw, pitch, star.spin * elapsed, color, alpha);
                    starBudget--;
                    renderedStars++;
                }
            }

            if (elapsed < 0.8) {
                double progress = elapsed / 0.8;
                double eased = 1.0 - Math.pow(1.0 - progress, 3.0);
                double radius = 0.2 + (2.5 - 0.2) * eased;
                drawFlatRing(out, matrix, burst.x, burst.groundY + 0.015, burst.z,
                        radius, 0.045, color, (float) (1.0 - progress));
            }
        }
        return renderedStars;
    }

    private static void renderSelectedTarget(VertexConsumer out, Matrix4fc matrix,
                                             Minecraft client, Entity target,
                                             boolean universalEsp, long now) {
        // Target effects are also line-of-sight limited, so the feature remains visual-only.
        if (!client.player.hasLineOfSight(target)) return;
        int palette = Math.floorMod(VisualFeatureSettings.targetEspColor, 4);
        int color = mix(espColor(palette, target.getId(), now), themeColor(now), 0.68f);
        if (VisualFeatureSettings.targeting && VisualFeatureSettings.targetEspShowBox && !universalEsp) {
            drawEntityBox(out, matrix, target.getBoundingBox(), color);
        }
        if (!VisualFeatureSettings.targetAuraEnabled) return;

        AABB bounds = target.getBoundingBox();
        double centerX = (bounds.minX + bounds.maxX) * 0.5;
        double centerZ = (bounds.minZ + bounds.maxZ) * 0.5;
        double radius = Math.max(0.30, target.getBbWidth() * 0.72) * VisualFeatureSettings.targetAuraScale;
        double baseY = bounds.minY + 0.025;
        drawFlatRing(out, matrix, centerX, baseY, centerZ,
                radius, 0.024 * VisualFeatureSettings.targetAuraScale, color, 0.54f);
        drawFlatRing(out, matrix, centerX, baseY + 0.0018, centerZ,
                radius * 0.78, 0.010 * VisualFeatureSettings.targetAuraScale,
                0xFFE8FFFF, 0.30f);

        int count = Math.max(6, Math.min(12, VisualFeatureSettings.targetAuraDensity));
        double phase = now / 3_400_000_000.0;
        double height = Math.max(0.6, bounds.maxY - bounds.minY);
        for (int i = 0; i < count; i++) {
            double angle = phase + i * (Math.PI * 2.0 / count);
            double vertical = 0.16 + (0.5 + 0.5 * Math.sin(angle * 1.7 + phase)) * height * 0.68;
            double x = centerX + Math.cos(angle) * radius;
            double z = centerZ + Math.sin(angle) * radius;
            double size = 0.135 * VisualFeatureSettings.targetAuraScale
                    * (0.82 + 0.18 * Math.sin(now / 180_000_000.0 + i));
            float alpha = 0.76f + 0.20f * (float) Math.sin(now / 130_000_000.0 + i * 1.4);
            double lean = Math.toRadians(18.0 + Math.floorMod(i * 13, 33));
            ReferenceModelPack.render("crystal_shard", out, matrix,
                    x, bounds.minY + vertical, z, size, size, size,
                    angle + phase, lean, i % 4 == 0 ? 0xFFEAF6FF : color, alpha);
        }
    }

    private static void tickEspCache(Minecraft client) {
        if (!VisualFeatureSettings.enabled("Entity ESP") || client.player == null || client.level == null) {
            ESP_SCAN.invalidate(); ESP_LOS.clear();
            lastEspScanTick = lastEspLosTick = Long.MIN_VALUE / 2;
            return;
        }
        long tick = client.level.getGameTime();
        int interval = Math.max(1, NextVisualsClient.Q.espIntervalTicks);
        // Spread the two periodic ESP jobs across the same interval instead of making
        // the entity rescan and line-of-sight rebuild spike on the same frame.
        int scanPhase = FrameBudget.phaseFor(0, 2, interval);
        int losPhase = FrameBudget.phaseFor(1, 2, interval);
        if (FrameBudget.due(tick, interval, scanPhase)) {
            double range = Math.min(VisualFeatureSettings.entityEspRange, NextVisualsClient.Q.effectDistance);
            ESP_SCAN.get(tick, interval, () -> client.level.getEntities(
                    client.player, client.player.getBoundingBox().inflate(range), ESP_FILTER));
            lastEspScanTick = tick;
        }
        if (FrameBudget.due(tick, interval, losPhase)) {
            List<Entity> entities = ESP_SCAN.peek();
            for (int i = 0; i < entities.size(); i++) {
                Entity entity = entities.get(i);
                if (entity != client.player && !entity.isRemoved()) {
                    ESP_LOS.put(entity.getId(), tick, client.player.hasLineOfSight(entity));
                }
            }
            lastEspLosTick = tick;
        }
        if (tick % 200L == 0L) {
            ESP_LOS.clear();
            lastEspLosTick = Long.MIN_VALUE / 2;
        }
    }

    private static void renderUniversalEsp(Minecraft client, VertexConsumer out, Matrix4fc matrix, long now) {
        if (client.player == null || client.level == null) return;
        Entity selected = NextVisualsClient.currentTarget();
        int palette = Math.floorMod(VisualFeatureSettings.entityEspColor, 4);
        long tick = client.level.getGameTime();
        double maxDistanceSquared = (double) Math.min(VisualFeatureSettings.entityEspRange,
                NextVisualsClient.Q.effectDistance);
        maxDistanceSquared *= maxDistanceSquared;
        List<Entity> nearby = ESP_SCAN.peek();
        for (int i = 0; i < nearby.size(); i++) {
            Entity entity = nearby.get(i);
            if (entity == client.player || entity.isRemoved()) continue;
            if (entity.distanceToSqr(client.player) > maxDistanceSquared) continue;
            if (ESP_LOS.state(entity.getId(), tick, NextVisualsClient.Q.espIntervalTicks) != 1) continue;
            if (entity instanceof Player player && player.isInvisible() && entity != selected) continue;
            int color = espColor(palette, entity.getId(), now);
            drawEntityBox(out, matrix, entity.getBoundingBox(), color);
        }
    }

    private static int espColor(int palette, int entityId, long now) {
        return switch (palette) {
            case 1 -> 0xFFFF72C9;
            case 2 -> 0xFF739FFF;
            case 3 -> hsv((entityId * 0.071f + now / 8_000_000_000.0f) % 1.0f);
            default -> 0xFF5BE7EA;
        };
    }

    private static void drawEntityBox(VertexConsumer out, Matrix4fc matrix, AABB b, int color) {
        double x0=b.minX-0.018, y0=b.minY+0.015, z0=b.minZ-0.018;
        double x1=b.maxX+0.018, y1=b.maxY-0.015, z1=b.maxZ+0.018;
        if (x1<=x0 || y1<=y0 || z1<=z0) return;

        if (VisualFeatureSettings.entityEspOpacity > 0) {
            float fillAlpha = 0.10f * (VisualFeatureSettings.entityEspOpacity / 20.0f);
            drawBoxFill(out, matrix, x0,y0,z0,x1,y1,z1,color,fillAlpha);
        }

        BOX_X[0]=x0;BOX_Y[0]=y0;BOX_Z[0]=z0; BOX_X[1]=x1;BOX_Y[1]=y0;BOX_Z[1]=z0;
        BOX_X[2]=x0;BOX_Y[2]=y0;BOX_Z[2]=z1; BOX_X[3]=x1;BOX_Y[3]=y0;BOX_Z[3]=z1;
        BOX_X[4]=x0;BOX_Y[4]=y1;BOX_Z[4]=z0; BOX_X[5]=x1;BOX_Y[5]=y1;BOX_Z[5]=z0;
        BOX_X[6]=x0;BOX_Y[6]=y1;BOX_Z[6]=z1; BOX_X[7]=x1;BOX_Y[7]=y1;BOX_Z[7]=z1;
        double width = 0.0035 + VisualFeatureSettings.entityEspOutlineWidth * 0.0025;
        for (int i=0;i<EDGE_A.length;i++) {
            int a=EDGE_A[i], c=EDGE_B[i];
            drawBeam(out,matrix,BOX_X[a],BOX_Y[a],BOX_Z[a],BOX_X[c],BOX_Y[c],BOX_Z[c],width*2.7,color,0.14f);
            drawBeam(out,matrix,BOX_X[a],BOX_Y[a],BOX_Z[a],BOX_X[c],BOX_Y[c],BOX_Z[c],width,color,0.92f);
        }
    }

    private static void renderBlockHighlight(VertexConsumer out, VertexConsumer fillOut,
                                             Matrix4fc matrix, long now) {
        AABB source = blockHighlight;
        if (source == null) return;

        // The mesh sits 0.003 blocks beyond every face of the selected voxel shape.
        AABB b = source.inflate(0.003);
        int palette = Math.floorMod(VisualFeatureSettings.blockHighlightColor, 4);
        int baseColor = switch (palette) {
            case 1 -> 0xFFFF4F9A;
            case 2 -> 0xFF779FFF;
            case 3 -> 0xFFB66BFF;
            default -> 0xFF55E8E8;
        };
        float phase = (float) (now / 3_000_000_000.0);
        int color = mix(baseColor, themeColor(now), 0.58f);

        double centerX = (b.minX + b.maxX) * 0.5;
        double centerY = (b.minY + b.maxY) * 0.5;
        double centerZ = (b.minZ + b.maxZ) * 0.5;
        double scaleX = (b.maxX - b.minX) / 1.004;
        double scaleY = (b.maxY - b.minY) / 1.004;
        double scaleZ = (b.maxZ - b.minZ) / 1.004;

        if (VisualFeatureSettings.blockHighlightFill) {
            float pulse = 0.88f + 0.12f * (float) Math.sin(now / 280_000_000.0);
            float alpha = 0.30f * (VisualFeatureSettings.blockHighlightOpacity / 40.0f) * pulse;
            ReferenceModelPack.render("block_highlight_fill", fillOut, matrix,
                    centerX, centerY, centerZ, scaleX, scaleY, scaleZ,
                    0.0, 0.0, color, alpha);
        }

        float[] edges = ReferenceModelPack.lineSegments("block_highlight_edges");
        // Approximate a 2-3 px outline at ordinary block-selection distances.
        double width = 0.024 + VisualFeatureSettings.blockHighlightOutlineWidth * 0.0015;
        for (int i = 0, edge = 0; i + 5 < edges.length; i += 6, edge++) {
            double ax = centerX + edges[i] * scaleX;
            double ay = centerY + edges[i + 1] * scaleY;
            double az = centerZ + edges[i + 2] * scaleZ;
            double bx = centerX + edges[i + 3] * scaleX;
            double by = centerY + edges[i + 4] * scaleY;
            double bz = centerZ + edges[i + 5] * scaleZ;
            int edgeColor = mix(color, 0xFFB9F7FF,
                    0.12f + 0.12f * (float) Math.sin(now / 360_000_000.0 + edge * 0.52));
            if (VisualFeatureSettings.blockHighlightInnerGlow) {
                drawBeam(out,matrix,ax,ay,az,bx,by,bz,width * 4.8,edgeColor,0.24f);
            }
            drawBeam(out,matrix,ax,ay,az,bx,by,bz,width,edgeColor,0.96f);
            drawBeam(out,matrix,ax,ay,az,bx,by,bz,width * 0.20,0xFFEFFFFF,0.62f);
        }
    }

    private static void drawBoxFill(VertexConsumer out, Matrix4fc matrix,
                                    double x0,double y0,double z0,double x1,double y1,double z1,
                                    int color,float alpha) {
        emitQuad(out,matrix,x0,y0,z0,x0,y0,z1,x1,y0,z1,x1,y0,z0,color,alpha);
        emitQuad(out,matrix,x0,y1,z0,x1,y1,z0,x1,y1,z1,x0,y1,z1,color,alpha);
        emitQuad(out,matrix,x0,y0,z0,x1,y0,z0,x1,y1,z0,x0,y1,z0,color,alpha);
        emitQuad(out,matrix,x1,y0,z1,x0,y0,z1,x0,y1,z1,x1,y1,z1,color,alpha);
        emitQuad(out,matrix,x0,y0,z1,x0,y0,z0,x0,y1,z0,x0,y1,z1,color,alpha);
        emitQuad(out,matrix,x1,y0,z0,x1,y0,z1,x1,y1,z1,x1,y1,z0,color,alpha);
    }

    private static void drawDisc(VertexConsumer out, Matrix4fc matrix,
                                  double centerX, double y, double centerZ,
                                  double radius, int color, float alpha) {
        int sections = 72;
        for (int i = 0; i < sections; i++) {
            double a0 = Math.PI * 2.0 * i / sections;
            double a1 = Math.PI * 2.0 * (i + 1) / sections;
            emitQuad(out, matrix,
                    centerX, y, centerZ,
                    centerX + Math.cos(a0) * radius, y, centerZ + Math.sin(a0) * radius,
                    centerX + Math.cos(a1) * radius, y, centerZ + Math.sin(a1) * radius,
                    centerX, y, centerZ, color, alpha);
        }
    }

    private static void drawTriangleOutline(VertexConsumer out, Matrix4fc matrix,
                                            double centerX, double y, double centerZ,
                                            double radius, double rotation, double width,
                                            int color, float alpha) {
        double[] px = new double[3];
        double[] pz = new double[3];
        for (int i = 0; i < 3; i++) {
            double angle = rotation - Math.PI / 2.0 + i * (Math.PI * 2.0 / 3.0);
            px[i] = centerX + Math.cos(angle) * radius;
            pz[i] = centerZ + Math.sin(angle) * radius;
        }
        for (int i = 0; i < 3; i++) {
            int next = (i + 1) % 3;
            drawBeam(out, matrix, px[i], y, pz[i], px[next], y, pz[next], width, color, alpha);
        }
    }

    private static void drawFlatRing(VertexConsumer out, Matrix4fc matrix,
                                     double centerX,double y,double centerZ,
                                     double radius,double thickness,int color,float alpha) {
        drawRingArc(out, matrix, centerX, y, centerZ, radius, thickness,
                0.0, Math.PI * 2.0, color, alpha);
    }

    private static void drawRingArc(VertexConsumer out, Matrix4fc matrix,
                                    double centerX,double y,double centerZ,
                                    double radius,double thickness,
                                    double startAngle,double sweep,int color,float alpha) {
        int sections = Math.max(2, (int) Math.ceil(72.0 * Math.abs(sweep) / (Math.PI * 2.0)));
        double inner = Math.max(0.01, radius - thickness * 0.5);
        double outer = radius + thickness * 0.5;
        for (int i = 0; i < sections; i++) {
            double a0 = startAngle + sweep * i / sections;
            double a1 = startAngle + sweep * (i + 1) / sections;
            double c0 = Math.cos(a0), s0 = Math.sin(a0);
            double c1 = Math.cos(a1), s1 = Math.sin(a1);
            emitQuad(out,matrix,
                    centerX+c0*outer,y,centerZ+s0*outer,
                    centerX+c0*inner,y,centerZ+s0*inner,
                    centerX+c1*inner,y,centerZ+s1*inner,
                    centerX+c1*outer,y,centerZ+s1*outer,color,alpha);
        }
    }

    private static void drawGroundStar(VertexConsumer out, Matrix4fc matrix,
                                       double x,double y,double z,double size,
                                       double rotation,int color,float alpha) {
        drawDiamondXZ(out, matrix, x, y, z, size, size * 0.18, rotation, color, alpha);
        drawDiamondXZ(out, matrix, x, y + 0.0008, z, size, size * 0.18,
                rotation + Math.PI * 0.5, color, alpha * 0.92f);
        drawDiamondXZ(out, matrix, x, y + 0.0016, z,
                size * 0.19, size * 0.18, rotation, 0xFFFFFFFF, alpha * 0.70f);
    }

    private static void drawDiamondXZ(VertexConsumer out, Matrix4fc matrix,
                                      double x,double y,double z,double length,double width,
                                      double angle,int color,float alpha) {
        double ux = Math.cos(angle), uz = Math.sin(angle);
        double px = -uz, pz = ux;
        emitQuad(out, matrix,
                x + ux * length, y, z + uz * length,
                x + px * width, y, z + pz * width,
                x - ux * length, y, z - uz * length,
                x - px * width, y, z - pz * width, color, alpha);
    }

    private static void drawWorldStar(VertexConsumer out, Matrix4fc matrix,
                                      double x,double y,double z,double size,
                                      double rotation,int color,float alpha) {
        drawDiamondXY(out, matrix, x, y, z, size, size * 0.18, rotation, color, alpha);
        drawDiamondXZ(out, matrix, x, y, z, size * 0.80, size * 0.15,
                rotation + Math.PI * 0.5, color, alpha * 0.84f);
        drawDiamondYZ(out, matrix, x, y, z, size * 0.72, size * 0.15,
                rotation, color, alpha * 0.76f);
        drawDiamondXY(out, matrix, x, y, z,
                size * 0.16, size * 0.16, rotation, 0xFFFFFFFF, alpha * 0.72f);
    }

    private static void drawDiamondXY(VertexConsumer out, Matrix4fc matrix,
                                      double x,double y,double z,double length,double width,
                                      double angle,int color,float alpha) {
        double ux=Math.cos(angle), uy=Math.sin(angle);
        double px=-uy, py=ux;
        emitQuad(out,matrix,
                x+ux*length,y+uy*length,z,
                x+px*width,y+py*width,z,
                x-ux*length,y-uy*length,z,
                x-px*width,y-py*width,z,color,alpha);
    }

    private static void drawDiamondYZ(VertexConsumer out, Matrix4fc matrix,
                                      double x,double y,double z,double length,double width,
                                      double angle,int color,float alpha) {
        double uy=Math.cos(angle), uz=Math.sin(angle);
        double py=-uz, pz=uy;
        emitQuad(out,matrix,
                x,y+uy*length,z+uz*length,
                x,y+py*width,z+pz*width,
                x,y-uy*length,z-uz*length,
                x,y-py*width,z-pz*width,color,alpha);
    }

    /** A camera-facing ribbon segment; unlike the old X/Z-only version it also handles vertical motion. */
    private static void drawBeam(VertexConsumer out, Matrix4fc matrix,
                                 double ax,double ay,double az,double bx,double by,double bz,
                                 double width,int color,float alpha) {
        double dx=bx-ax,dy=by-ay,dz=bz-az;
        double len=Math.sqrt(dx*dx+dy*dy+dz*dz);
        if(len<0.00001) return;
        double sx=-dz, sy=0.0, sz=dx;
        double sideLen=Math.sqrt(sx*sx+sy*sy+sz*sz);
        if(sideLen<0.00001) {
            sx=0.0; sy=dz; sz=-dy;
            sideLen=Math.sqrt(sx*sx+sy*sy+sz*sz);
        }
        if(sideLen<0.00001) return;
        sx=sx/sideLen*width*0.5;
        sy=sy/sideLen*width*0.5;
        sz=sz/sideLen*width*0.5;
        emitQuad(out,matrix,
                ax+sx,ay+sy,az+sz,
                ax-sx,ay-sy,az-sz,
                bx-sx,by-sy,bz-sz,
                bx+sx,by+sy,bz+sz,color,alpha);
    }

    private static void emitQuad(VertexConsumer out, Matrix4fc matrix,
                                 double ax,double ay,double az,double bx,double by,double bz,
                                 double cx,double cy,double cz,double dx,double dy,double dz,
                                 int color,float alpha) {
        emitVertex(out,matrix,ax,ay,az,color,alpha);
        emitVertex(out,matrix,bx,by,bz,color,alpha);
        emitVertex(out,matrix,cx,cy,cz,color,alpha);
        emitVertex(out,matrix,dx,dy,dz,color,alpha);
    }

    private static void emitVertex(VertexConsumer out, Matrix4fc matrix,
                                   double x,double y,double z,int color,float alpha) {
        int a=Math.max(0,Math.min(255,Math.round(alpha*255.0f)));
        out.addVertex(matrix,(float)x,(float)y,(float)z)
                .setColor((color>>16)&255,(color>>8)&255,color&255,a);
    }

    private static double catmull(double a,double b,double c,double d,double t) {
        double t2=t*t,t3=t2*t;
        return 0.5*((2.0*b)+(-a+c)*t+(2.0*a-5.0*b+4.0*c-d)*t2
                +(-a+3.0*b-3.0*c+d)*t3);
    }

    private static int trailColor(float progress,long now) {
        return switch(Math.floorMod(VisualFeatureSettings.trailsStyle,6)) {
            case 0 -> mix(0xFF54DDE5,0xFFFFFFFF,0.12f+0.2f*progress);
            case 1 -> mix(0xFFFFA34F,0xFFFFE6A3,0.14f+0.2f*progress);
            case 2 -> mix(0xFF638FFF,0xFFD8E7FF,0.12f+0.22f*progress);
            case 3 -> hsv((progress*0.82f+0.52f)%1.0f);
            case 4 -> mix(0xFFFF3D79,0xFFFFD2E1,0.14f+0.42f*progress+0.08f*(0.5f+0.5f*(float)Math.sin(now/145_000_000.0)));
            default -> mix(0xFF6B96FF,0xFFFB78D6,progress);
        };
    }

    /** Shared blue -> violet -> pink -> blue reference palette, one full cycle per 12 seconds. */
    public static int themeColor(long now) {
        double phase = (now % 12_000_000_000L) / 12_000_000_000.0;
        float hue;
        if (phase < 1.0 / 3.0) {
            hue = (float) (0.60 + phase * 3.0 * (0.75 - 0.60));
        } else if (phase < 2.0 / 3.0) {
            hue = (float) (0.75 + (phase - 1.0 / 3.0) * 3.0 * (0.91 - 0.75));
        } else {
            hue = (float) (0.91 + (phase - 2.0 / 3.0) * 3.0 * (1.60 - 0.91));
        }
        return hsv(hue);
    }

    private static int hsv(float hue) {
        float h=(hue-(float)Math.floor(hue))*6.0f;
        int sector=(int)h;
        float f=h-sector, q=1.0f-f;
        float r,g,b;
        switch(sector%6) {
            case 0 -> {r=1.0f;g=f;b=0.0f;}
            case 1 -> {r=q;g=1.0f;b=0.0f;}
            case 2 -> {r=0.0f;g=1.0f;b=f;}
            case 3 -> {r=0.0f;g=q;b=1.0f;}
            case 4 -> {r=f;g=0.0f;b=1.0f;}
            default -> {r=1.0f;g=0.0f;b=q;}
        }
        return (Math.round(r*255.0f)<<16)|(Math.round(g*255.0f)<<8)|Math.round(b*255.0f);
    }

    private static int mix(int first,int second,float amount) {
        float t=Math.max(0.0f,Math.min(1.0f,amount));
        int r=Math.round(((first>>16)&255)*(1.0f-t)+((second>>16)&255)*t);
        int g=Math.round(((first>>8)&255)*(1.0f-t)+((second>>8)&255)*t);
        int b=Math.round((first&255)*(1.0f-t)+(second&255)*t);
        return (r<<16)|(g<<8)|b;
    }

    private static final class LandingRing {
        private final double x,y,z;
        private final int color;
        private final long createdAt;
        private final long seed;
        private LandingRing(double x,double y,double z,int color,long createdAt,long seed) {
            this.x=x; this.y=y; this.z=z; this.color=color; this.createdAt=createdAt; this.seed=seed;
        }
    }

    private record HitStar(double dx, double dy, double dz, double speed, double size, double spin) {}

    private static final class KillBurst {
        private final double x, y, z, groundY;
        private final long createdAt;
        private final Shard[] shards;
        private final HitStar[] stars;

        private KillBurst(double x, double y, double z, double groundY, long createdAt, long seed) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.groundY = groundY;
            this.createdAt = createdAt;
            Random random = new Random(seed);
            this.shards = new Shard[14];
            for (int i = 0; i < shards.length; i++) {
                double vertical = random.nextDouble() * 2.0 - 1.0;
                double azimuth = random.nextDouble() * Math.PI * 2.0;
                double horizontal = Math.sqrt(Math.max(0.0, 1.0 - vertical * vertical));
                shards[i] = new Shard(Math.cos(azimuth) * horizontal, vertical,
                        Math.sin(azimuth) * horizontal, 2.0 + random.nextDouble() * 1.8);
            }
            this.stars = new HitStar[10];
            for (int i = 0; i < stars.length; i++) {
                double vertical = random.nextDouble() * 2.0 - 1.0;
                double azimuth = random.nextDouble() * Math.PI * 2.0;
                double horizontal = Math.sqrt(Math.max(0.0, 1.0 - vertical * vertical));
                stars[i] = new HitStar(Math.cos(azimuth) * horizontal, vertical,
                        Math.sin(azimuth) * horizontal, 1.5 + random.nextDouble(),
                        0.18 + random.nextDouble() * 0.22, (random.nextDouble() - 0.5) * 6.0);
            }
        }
    }

    private record Shard(double dx, double dy, double dz, double speed) {}
}