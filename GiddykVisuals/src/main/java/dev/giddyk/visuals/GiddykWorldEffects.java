package dev.giddyk.visuals;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Purpose-built world geometry for ground landing rings and the player's motion ribbon.
 * Billboard particles remain reserved for short-lived hit sparks and fragments.
 */
public final class GiddykWorldEffects {
    private static final int MAX_TRAIL_POINTS = 112;
    private static final long TRAIL_LIFETIME_NANOS = 2_250_000_000L;
    private static final long LANDING_RING_LIFETIME_NANOS = 640_000_000L;
    private static final double TRAIL_POINT_SPACING_SQUARED = 0.0036;
    private static final double TRAIL_WIDTH = 0.74;

    private static final double[] X = new double[MAX_TRAIL_POINTS];
    private static final double[] Y = new double[MAX_TRAIL_POINTS];
    private static final double[] Z = new double[MAX_TRAIL_POINTS];
    private static final long[] TIME = new long[MAX_TRAIL_POINTS];
    private static final Deque<LandingRing> LANDING_RINGS = new ArrayDeque<>();

    private static int start;
    private static int count;
    private static ClientLevel trackedWorld;

    private GiddykWorldEffects() { }

    /** Returns true when the client changed worlds, so the caller can reset its ground-state edge. */
    public static boolean tick(Minecraft client) {
        if (client.player == null || client.level == null) {
            reset();
            return false;
        }

        boolean worldChanged = trackedWorld != client.level;
        if (worldChanged) {
            clearTrail();
            LANDING_RINGS.clear();
            trackedWorld = client.level;
        }

        long now = System.nanoTime();
        pruneTrail(now);
        pruneLandingRings(now);

        if (!VisualFeatureSettings.trails) {
            clearTrail();
        } else {
            addTrailPosition(client.player.position().add(0.0, 0.10, 0.0), now);
        }

        if (!VisualFeatureSettings.jumpCircles) LANDING_RINGS.clear();
        return worldChanged;
    }

    private static void addTrailPosition(Vec3 position, long now) {
        if (count > 0) {
            int last = index(count - 1);
            double dx = position.x - X[last];
            double dy = position.y - Y[last];
            double dz = position.z - Z[last];
            double distanceSquared = dx * dx + dy * dy + dz * dz;

            // Never draw a long line across a teleport or dimension transition.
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
        while (count > 0 && now - TIME[start] > TRAIL_LIFETIME_NANOS) {
            start = (start + 1) % MAX_TRAIL_POINTS;
            count--;
        }
    }

    private static void pruneLandingRings(long now) {
        while (!LANDING_RINGS.isEmpty()
                && now - LANDING_RINGS.peekFirst().createdAt > LANDING_RING_LIFETIME_NANOS) {
            LANDING_RINGS.removeFirst();
        }
    }

    public static void addLandingRing(double x, double y, double z, int style) {
        while (LANDING_RINGS.size() >= 6) LANDING_RINGS.removeFirst();
        int color = switch (Math.floorMod(style, 3)) {
            case 0 -> 0xFF739FFF;
            case 1 -> 0xFF5BE7EA;
            default -> 0xFFFF78D8;
        };
        LANDING_RINGS.addLast(new LandingRing(x, y, z, color, System.nanoTime()));
    }

    public static void clearLandingRings() {
        LANDING_RINGS.clear();
    }

    public static void reset() {
        clearTrail();
        LANDING_RINGS.clear();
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
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.level == null || context.consumers() == null) return;

        long now = System.nanoTime();
        pruneTrail(now);
        pruneLandingRings(now);
        if (count < 2 && LANDING_RINGS.isEmpty()) return;

        Vec3 camera = context.worldState().cameraRenderState.pos;
        PoseStack matrices = context.matrices();
        matrices.pushPose();
        matrices.translate(-camera.x, -camera.y, -camera.z);
        Matrix4fc matrix = matrices.last().pose();
        VertexConsumer quads = context.consumers().getBuffer(RenderTypes.debugQuads());

        renderTrail(quads, matrix, now);
        renderLandingRings(quads, matrix, now);

        matrices.popPose();
    }

    private static void renderTrail(VertexConsumer out, Matrix4fc matrix, long now) {
        if (!VisualFeatureSettings.trails || count < 2) return;

        int subdivisions = 1 + Math.round(VisualFeatureSettings.trailsStyle == 0 ? 3 : 4);
        int segments = (count - 1) * subdivisions;
        double previousX = 0.0, previousY = 0.0, previousZ = 0.0;
        boolean hasPrevious = false;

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

            if (hasPrevious) {
                long sampleTime = TIME[b] + (long) ((TIME[c] - TIME[b]) * t);
                float ageFade = 1.0f - Math.min(1.0f,
                        (now - sampleTime) / (float) TRAIL_LIFETIME_NANOS);
                ageFade *= ageFade;
                float progress = step / (float) Math.max(1, segments);
                float taper = 0.22f + 0.78f * progress;
                float alpha = 0.82f * ageFade * taper;
                int color = trailColor(progress);

                drawRibbon(out, matrix, previousX, previousY, previousZ,
                        x, y, z, TRAIL_WIDTH * taper * 1.8, color, alpha * 0.14f);
                drawRibbon(out, matrix, previousX, previousY + 0.0015, previousZ,
                        x, y + 0.0015, z, TRAIL_WIDTH * taper, color, alpha * 0.42f);
                drawRibbon(out, matrix, previousX, previousY + 0.003, previousZ,
                        x, y + 0.003, z, TRAIL_WIDTH * taper * 0.26, 0xFFFFFFFF, alpha * 0.72f);
            }

            previousX = x;
            previousY = y;
            previousZ = z;
            hasPrevious = true;
        }
    }

    private static void renderLandingRings(VertexConsumer out, Matrix4fc matrix, long now) {
        if (!VisualFeatureSettings.jumpCircles) return;

        for (LandingRing ring : LANDING_RINGS) {
            float progress = Math.max(0.0f, Math.min(1.0f,
                    (now - ring.createdAt) / (float) LANDING_RING_LIFETIME_NANOS));
            float remaining = 1.0f - progress;
            double eased = 1.0 - remaining * remaining;
            double radius = 0.40 + 0.86 * eased;
            float alpha = 0.88f * remaining * remaining;
            double y = ring.y; // fixed height: the ring stays on the landing plane.

            drawFlatRing(out, matrix, ring.x, y, ring.z,
                    radius, 0.052 * (1.0 - progress * 0.35), ring.color, alpha);
            drawFlatRing(out, matrix, ring.x, y + 0.0018, ring.z,
                    radius * 0.76, 0.020, 0xFFFFFFFF, alpha * 0.42f);
        }
    }

    private static void drawFlatRing(VertexConsumer out, Matrix4fc matrix,
                                     double centerX, double y, double centerZ,
                                     double radius, double thickness, int color, float alpha) {
        int sections = 48;
        double inner = Math.max(0.01, radius - thickness * 0.5);
        double outer = radius + thickness * 0.5;
        for (int i = 0; i < sections; i++) {
            double angle0 = Math.PI * 2.0 * i / sections;
            double angle1 = Math.PI * 2.0 * (i + 1) / sections;
            double cos0 = Math.cos(angle0), sin0 = Math.sin(angle0);
            double cos1 = Math.cos(angle1), sin1 = Math.sin(angle1);
            emitQuad(out, matrix,
                    centerX + cos0 * outer, y, centerZ + sin0 * outer,
                    centerX + cos0 * inner, y, centerZ + sin0 * inner,
                    centerX + cos1 * inner, y, centerZ + sin1 * inner,
                    centerX + cos1 * outer, y, centerZ + sin1 * outer,
                    color, alpha);
        }
    }

    private static void drawRibbon(VertexConsumer out, Matrix4fc matrix,
                                   double ax, double ay, double az,
                                   double bx, double by, double bz,
                                   double width, int color, float alpha) {
        double dx = bx - ax;
        double dz = bz - az;
        double length = Math.sqrt(dx * dx + dz * dz);
        if (length < 0.00001) return;

        double nx = -dz / length;
        double nz = dx / length;
        double half = width * 0.5;
        emitQuad(out, matrix,
                ax + nx * half, ay, az + nz * half,
                ax - nx * half, ay, az - nz * half,
                bx - nx * half, by, bz - nz * half,
                bx + nx * half, by, bz + nz * half,
                color, alpha);
    }

    private static void emitQuad(VertexConsumer out, Matrix4fc matrix,
                                 double ax, double ay, double az,
                                 double bx, double by, double bz,
                                 double cx, double cy, double cz,
                                 double dx, double dy, double dz,
                                 int color, float alpha) {
        emitVertex(out, matrix, ax, ay, az, color, alpha);
        emitVertex(out, matrix, bx, by, bz, color, alpha);
        emitVertex(out, matrix, cx, cy, cz, color, alpha);
        emitVertex(out, matrix, dx, dy, dz, color, alpha);
    }

    private static void emitVertex(VertexConsumer out, Matrix4fc matrix,
                                   double x, double y, double z, int color, float alpha) {
        int a = Math.max(0, Math.min(255, Math.round(alpha * 255.0f)));
        out.addVertex(matrix, (float) x, (float) y, (float) z)
                .setColor((color >> 16) & 255, (color >> 8) & 255, color & 255, a);
    }

    private static double catmull(double a, double b, double c, double d, double t) {
        double t2 = t * t;
        double t3 = t2 * t;
        return 0.5 * ((2.0 * b) + (-a + c) * t
                + (2.0 * a - 5.0 * b + 4.0 * c - d) * t2
                + (-a + 3.0 * b - 3.0 * c + d) * t3);
    }

    private static int trailColor(float progress) {
        int base = switch (Math.floorMod(VisualFeatureSettings.trailsStyle, 3)) {
            case 0 -> 0xFFFFA34F;
            case 1 -> 0xFF56E7EA;
            default -> 0xFF749BFF;
        };
        return mix(base, 0xFFFFFFFF, 0.10f + 0.22f * progress);
    }

    private static int mix(int first, int second, float amount) {
        float t = Math.max(0.0f, Math.min(1.0f, amount));
        int r = Math.round(((first >> 16) & 255) * (1.0f - t) + ((second >> 16) & 255) * t);
        int g = Math.round(((first >> 8) & 255) * (1.0f - t) + ((second >> 8) & 255) * t);
        int b = Math.round((first & 255) * (1.0f - t) + (second & 255) * t);
        return (r << 16) | (g << 8) | b;
    }

    private static final class LandingRing {
        private final double x, y, z;
        private final int color;
        private final long createdAt;

        private LandingRing(double x, double y, double z, int color, long createdAt) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.color = color;
            this.createdAt = createdAt;
        }
    }
}
