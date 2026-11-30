package dev.giddyk.visuals;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.ArrayDeque;
import java.util.Deque;

public final class GiddykVisualsClient implements ClientModInitializer {
    public static final String MOD_ID = "giddyk_visuals";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    public static final ModelLayerLocation CHIN_HAT_LAYER =
            new ModelLayerLocation(Identifier.fromNamespaceAndPath(MOD_ID, "chin_hat"), "main");

    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath(MOD_ID, "main"));
    private static final KeyMapping OPEN_MENU = KeyBindingHelper.registerKeyBinding(
            new KeyMapping("key.giddyk_visuals.open_menu", InputConstants.Type.KEYSYM,
                    GLFW.GLFW_KEY_RIGHT_CONTROL, CATEGORY));
    private static final Deque<Vec3> MOVEMENT_PATH = new ArrayDeque<>();
    private static final Deque<JumpRing> JUMP_RINGS = new ArrayDeque<>();
    private static Entity recentTarget;
    private static Entity targetEspTarget;
    private static int recentTargetTicks;
    private static boolean wasOnGround = true;
    private static int tick;
    private static int lastTrailMovementTick;

    @Override
    public void onInitializeClient() {
        VisualFeatureSettings.load();
        EntityModelLayerRegistry.registerModelLayer(CHIN_HAT_LAYER, ChinHatModel::createLayer);
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof net.minecraft.client.renderer.entity.player.AvatarRenderer<?> avatarRenderer) {
                helper.register(new ChinHatLayer(avatarRenderer, context.bakeLayer(CHIN_HAT_LAYER)));
                helper.register(new GiddykCapeLayer(avatarRenderer, context.bakeLayer(ModelLayers.PLAYER_CAPE)));
            }
        });
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            Minecraft client = Minecraft.getInstance();
            if (player == client.player && world.isClientSide() && world instanceof ClientLevel level) {
                if (VisualFeatureSettings.targeting || VisualFeatureSettings.enabled("Dog")) {
                    // Directly attacked entities become the temporary ESP target.
                    // Invisible players are only retained after this explicit attack; no scanning is performed.
                    recentTarget = entity;
                    recentTargetTicks = VisualFeatureSettings.targetEspDurationSeconds * 20;
                    targetEspTarget = entity;
                }
                if (VisualFeatureSettings.particles) spawnHitBurst(level, entity);
                if (VisualFeatureSettings.enabled("Hit Color")) spawnHitColor(level, entity);
                if (VisualFeatureSettings.enabled("HitSound")) playHitSound(client);
            }
            return InteractionResult.PASS;
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (OPEN_MENU.consumeClick()) client.setScreen(new GiddykVisualsScreen());
            tickVisuals(client);
        });
        HudElementRegistry.addFirst(Identifier.fromNamespaceAndPath(MOD_ID, "visual_overlays"),
                (graphics, deltaTracker) -> {
                    renderAmbience(graphics);
                    renderTargetHud(graphics);
                });
        LOGGER.info("Giddyk Visuals initialized. Local cosmetics, reconstructed visuals and custom render layers registered.");
    }

    private static void tickVisuals(Minecraft client) {
        if (client.player == null || client.level == null) {
            clearTargetEsp();
            MOVEMENT_PATH.clear();
            JUMP_RINGS.clear();
            wasOnGround = true;
            lastTrailMovementTick = 0;
            return;
        }
        if (client.screen != null) {
            targetEspTarget = null;
            return;
        }
        tick++;
        var player = client.player;
        ClientLevel level = client.level;
        updateTargetEsp(client);
        if (tick % 4 == 0) tickBlockHighlight(client);

        if (VisualFeatureSettings.trails) {
            Vec3 current = player.position().add(0.0, 0.08, 0.0);
            Vec3 previous = MOVEMENT_PATH.peekLast();
            if (previous != null && current.distanceToSqr(previous) > 0.018) {
                MOVEMENT_PATH.addLast(current);
                lastTrailMovementTick = tick;
            } else if (previous == null) {
                MOVEMENT_PATH.addLast(current);
                lastTrailMovementTick = tick;
            }
            if (tick - lastTrailMovementTick > 5) MOVEMENT_PATH.clear();
            while (MOVEMENT_PATH.size() > 15) MOVEMENT_PATH.removeFirst();
            if (tick % 2 == 0 && tick - lastTrailMovementTick <= 5) {
                int index = 0;
                for (Vec3 point : MOVEMENT_PATH) {
                    float scale = 0.38f + (index / 15.0f) * 0.62f;
                    level.addParticle(trailDust(scale), point.x, point.y + 0.04, point.z, 0.0, 0.008, 0.0);
                    index++;
                }
            }
        } else {
            MOVEMENT_PATH.clear();
        }

        boolean onGround = player.onGround();
        if (VisualFeatureSettings.jumpCircles && wasOnGround && !onGround
                && player.getDeltaMovement().y > 0.05) {
            JUMP_RINGS.addLast(new JumpRing(player.getX(), player.getY() + 0.035, player.getZ()));
        }
        wasOnGround = onGround;

        if (VisualFeatureSettings.jumpCircles && tick % 2 == 0) {
            var iterator = JUMP_RINGS.iterator();
            while (iterator.hasNext()) {
                JumpRing ring = iterator.next();
                ring.age++;
                double progress = ring.age / 13.0;
                double radius = 0.28 + ring.age * 0.105;
                double innerRadius = radius * 0.62;
                double y = ring.y + ring.age * 0.0015;
                DustParticleOptions outerDust = jumpDust(0.78f);
                DustParticleOptions innerDust = jumpDust(0.48f);

                // Two concentric luminous rings create a layered shockwave instead of a single dotted circle.
                for (int i = 0; i < 40; i++) {
                    double angle = Math.PI * 2.0 * i / 40.0;
                    double wobble = 1.0 + Math.sin(angle * 6.0 + ring.age * 0.42) * 0.035;
                    level.addParticle(outerDust,
                            ring.x + Math.cos(angle) * radius * wobble, y,
                            ring.z + Math.sin(angle) * radius * wobble, 0.0, 0.004, 0.0);
                }
                for (int i = 0; i < 24; i++) {
                    double angle = Math.PI * 2.0 * i / 24.0 - ring.age * 0.045;
                    level.addParticle(innerDust,
                            ring.x + Math.cos(angle) * innerRadius, y + 0.006,
                            ring.z + Math.sin(angle) * innerRadius, 0.0, 0.002, 0.0);
                }
                // Eight brighter accents give the ring a crisp, star-like rhythm.
                if (ring.age <= 8) {
                    for (int i = 0; i < 8; i++) {
                        double angle = Math.PI * 2.0 * i / 8.0 + ring.age * 0.08;
                        double r = radius * (0.82 + progress * 0.12);
                        level.addParticle(ParticleTypes.END_ROD,
                                ring.x + Math.cos(angle) * r, y + 0.018,
                                ring.z + Math.sin(angle) * r,
                                Math.cos(angle) * 0.006, 0.012, Math.sin(angle) * 0.006);
                    }
                }
                if (ring.age >= 13) iterator.remove();
            }
        } else if (!VisualFeatureSettings.jumpCircles) {
            JUMP_RINGS.clear();
        }
    }

    private static void tickBlockHighlight(Minecraft client) {
        if (!VisualFeatureSettings.enabled("BlockHighLight")
                || !(client.hitResult instanceof BlockHitResult hit)
                || client.level == null) return;

        var pos = hit.getBlockPos();
        var state = client.level.getBlockState(pos);
        if (state.isAir()) return;

        // Use the selected block's real shape, so slabs and stairs are not outlined as full cubes.
        var shape = state.getShape(client.level, pos);
        if (shape.isEmpty()) shape = state.getCollisionShape(client.level, pos);
        if (shape.isEmpty()) return;
        var bounds = shape.bounds().move(pos.getX(), pos.getY(), pos.getZ());
        double minX = bounds.minX + 0.012, minY = bounds.minY + 0.012, minZ = bounds.minZ + 0.012;
        double maxX = bounds.maxX - 0.012, maxY = bounds.maxY - 0.012, maxZ = bounds.maxZ - 0.012;
        if (maxX <= minX || maxY <= minY || maxZ <= minZ) return;

        double[][] corners = {
                {minX, minY, minZ}, {maxX, minY, minZ},
                {minX, minY, maxZ}, {maxX, minY, maxZ},
                {minX, maxY, minZ}, {maxX, maxY, minZ},
                {minX, maxY, maxZ}, {maxX, maxY, maxZ}
        };
        int[][] edges = {
                {0, 1}, {0, 2}, {1, 3}, {2, 3},
                {4, 5}, {4, 6}, {5, 7}, {6, 7},
                {0, 4}, {1, 5}, {2, 6}, {3, 7}
        };
        int highlightColor = switch (Math.floorMod(VisualFeatureSettings.blockHighlightColor, 4)) {
            case 0 -> 0xFF42F5E9;
            case 1 -> 0xFFFF4BC8;
            case 2 -> 0xFF568BFF;
            default -> rainbowColor(0.22f);
        };
        DustParticleOptions outline = new DustParticleOptions(highlightColor,
                0.48f + VisualFeatureSettings.blockHighlightOutlineWidth * 0.12f);
        for (int[] edge : edges) {
            double[] a = corners[edge[0]], b = corners[edge[1]];
            for (int step = 0; step <= 2; step++) {
                double t = step / 2.0;
                client.level.addParticle(outline,
                        a[0] + (b[0] - a[0]) * t,
                        a[1] + (b[1] - a[1]) * t,
                        a[2] + (b[2] - a[2]) * t,
                        0.0, 0.001, 0.0);
            }
        }

        // Sparse face particles are the conservative fallback until the buffered renderer is runtime-tested.
        if (VisualFeatureSettings.blockHighlightFill) {
            DustParticleOptions fill = new DustParticleOptions(highlightColor,
                    0.20f + VisualFeatureSettings.blockHighlightOpacity * 0.018f);
            double cx = (minX + maxX) * 0.5, cy = (minY + maxY) * 0.5, cz = (minZ + maxZ) * 0.5;
            client.level.addParticle(fill, minX, cy, cz, 0.0, 0.0005, 0.0);
            client.level.addParticle(fill, maxX, cy, cz, 0.0, 0.0005, 0.0);
            client.level.addParticle(fill, cx, minY, cz, 0.0, 0.0005, 0.0);
            client.level.addParticle(fill, cx, maxY, cz, 0.0, 0.0005, 0.0);
            client.level.addParticle(fill, cx, cy, minZ, 0.0, 0.0005, 0.0);
            client.level.addParticle(fill, cx, cy, maxZ, 0.0, 0.0005, 0.0);
        }
        if (VisualFeatureSettings.blockHighlightInnerGlow) {
            client.level.addParticle(new DustParticleOptions(highlightColor, 0.32f),
                    (minX + maxX) * 0.5, (minY + maxY) * 0.5, (minZ + maxZ) * 0.5,
                    0.0, 0.001, 0.0);
        }
    }

    private static void spawnHitBurst(ClientLevel level, Entity entity) {
        Vec3 center = entity.position().add(0.0, entity.getBbHeight() * 0.52, 0.0);
        double radius = Math.max(0.25, entity.getBbWidth() * 0.68);
        int style = Math.floorMod(VisualFeatureSettings.particlesStyle, 9);
        int count = Math.max(8, Math.min(64, VisualFeatureSettings.hitParticleCount));
        double speed = VisualFeatureSettings.hitParticleSpeed;
        for (int i = 0; i < count; i++) {
            double angle = Math.PI * 2.0 * i / count;
            double vertical = ((i % 7) - 3) * 0.105;
            double vx = Math.cos(angle) * 0.025 * speed;
            double vy = (0.025 + (i % 3) * 0.009) * speed;
            double vz = Math.sin(angle) * 0.025 * speed;
            DustParticleOptions dust = particleDust(style == 1 || style == 4 ? 0.82f : 1.12f, i, count);
            double x = center.x + Math.cos(angle) * radius;
            double y = center.y + vertical;
            double z = center.z + Math.sin(angle) * radius;
            switch (style) {
                case 0 -> { // Neon diamond burst
                    level.addParticle(dust, x, y, z, vx, vy, vz);
                    if (i % 2 == 0) level.addParticle(ParticleTypes.END_ROD, x, y + 0.04, z, vx * 0.7, vy, vz * 0.7);
                }
                case 1 -> { // Sharp critical-hit shards
                    level.addParticle(ParticleTypes.CRIT, x, y, z, vx * 1.7, vy * 1.4, vz * 1.7);
                    if (i % 3 == 0) level.addParticle(dust, x, y, z, vx, vy, vz);
                }
                case 2 -> { // Enchanted star swirl
                    level.addParticle(ParticleTypes.ENCHANT, x, y, z, -vx * 0.6, vy * 0.5, -vz * 0.6);
                    if (i % 3 == 0) level.addParticle(ParticleTypes.HAPPY_VILLAGER, x, y + 0.12, z, vx, vy, vz);
                }
                case 3 -> { // Electric cyan sparks
                    level.addParticle(ParticleTypes.ELECTRIC_SPARK, x, y, z, vx * 2.0, vy * 1.5, vz * 2.0);
                    level.addParticle(dust, x, y, z, vx, vy, vz);
                }
                case 4 -> { // Firework pop
                    level.addParticle(ParticleTypes.FIREWORK, x, y, z, vx * 1.3, vy * 1.3, vz * 1.3);
                    if (i % 2 == 0) level.addParticle(ParticleTypes.END_ROD, x, y, z, vx, vy, vz);
                }
                case 5 -> { // Soul flame impact
                    level.addParticle(ParticleTypes.SOUL_FIRE_FLAME, x, y, z, vx * 0.45, vy * 1.2, vz * 0.45);
                    if (i % 2 == 0) level.addParticle(dust, x, y, z, vx, vy, vz);
                }
                case 6 -> { // Floating sparkle ring
                    level.addParticle(ParticleTypes.WAX_ON, x, y, z, vx * 0.5, vy * 0.7, vz * 0.5);
                    level.addParticle(dust, x, y, z, vx, vy, vz);
                }
                case 7 -> { // Musical neon notes
                    level.addParticle(ParticleTypes.NOTE, x, y, z, vx * 0.35, vy, vz * 0.35);
                    if (i % 2 == 0) level.addParticle(ParticleTypes.END_ROD, x, y, z, vx, vy, vz);
                }
                default -> { // Heavy impact burst
                    level.addParticle(ParticleTypes.DAMAGE_INDICATOR, x, y, z, vx * 0.2, vy * 0.6, vz * 0.2);
                    level.addParticle(ParticleTypes.CRIT, x, y, z, vx * 1.2, vy, vz * 1.2);
                }
            }
        }
        // A layered cross-shaped flash adds a readable center highlight to the particle burst.
        for (int i = 0; i < 12; i++) {
            double angle = Math.PI * 2.0 * i / 12.0;
            double ring = radius * (i % 2 == 0 ? 0.42 : 0.68);
            double x = center.x + Math.cos(angle) * ring;
            double y = center.y + Math.sin(angle * 2.0) * 0.16;
            double z = center.z + Math.sin(angle) * ring;
            DustParticleOptions accent = particleDust(i % 3 == 0 ? 1.25f : 0.82f, i, 12);
            level.addParticle(accent, x, y, z,
                    Math.cos(angle) * 0.018 * speed, 0.012 * speed,
                    Math.sin(angle) * 0.018 * speed);
            if (i % 3 == 0) {
                level.addParticle(ParticleTypes.END_ROD, x, y + 0.045, z,
                        Math.cos(angle) * 0.009 * speed, 0.022 * speed,
                        Math.sin(angle) * 0.009 * speed);
            }
        }
        // A short vertical sparkle column gives the impact depth from side and front views.
        for (int i = 0; i < 7; i++) {
            double y = center.y - 0.28 + i * 0.095;
            double angle = i * 2.399963229728653;
            double r = radius * (0.18 + (i % 3) * 0.08);
            level.addParticle(particleDust(0.72f + (i % 2) * 0.28f, i, 7),
                    center.x + Math.cos(angle) * r, y, center.z + Math.sin(angle) * r,
                    Math.cos(angle) * 0.008 * speed, 0.014 * speed,
                    Math.sin(angle) * 0.008 * speed);
        }
    }

    private static void playHitSound(Minecraft client) {
        if (client.player == null) return;
        switch (Math.floorMod(VisualFeatureSettings.hitSoundStyle, 4)) {
            case 0 -> client.player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.75f, 1.35f);
            case 1 -> client.player.playSound(SoundEvents.NOTE_BLOCK_PLING.value(), 0.8f, 1.55f);
            case 2 -> client.player.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.85f, 1.25f);
            default -> client.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.8f, 0.9f);
        }
    }

    private static void spawnHitColor(ClientLevel level, Entity entity) {
        Vec3 center = entity.position().add(0.0, entity.getBbHeight() * 0.52, 0.0);
        double radius = Math.max(0.32, entity.getBbWidth() * 0.78);
        int color = switch (Math.floorMod(VisualFeatureSettings.hitColorStyle, 4)) {
            case 0 -> 0xFFFF3B4F;
            case 1 -> 0xFF39E8FF;
            case 2 -> 0xFFFF4BC8;
            default -> rainbowColor(0.12f);
        };
        DustParticleOptions flash = new DustParticleOptions(color, 1.35f);
        for (int i = 0; i < 20; i++) {
            double angle = Math.PI * 2.0 * i / 20.0;
            double x = center.x + Math.cos(angle) * radius;
            double z = center.z + Math.sin(angle) * radius;
            double y = center.y + Math.sin(angle * 2.0) * 0.18;
            level.addParticle(flash, x, y, z,
                    Math.cos(angle) * 0.012, 0.018, Math.sin(angle) * 0.012);
        }
    }

    private static DustParticleOptions particleDust(float scale, int index, int count) {
        int color = switch (Math.floorMod(VisualFeatureSettings.hitParticleColor, 4)) {
            case 1 -> 0xFF38F2FF;
            case 2 -> 0xFFFF48D7;
            case 3 -> rainbowColor((float) index / Math.max(1, count));
            default -> switch (Math.floorMod(VisualFeatureSettings.particlesStyle, 3)) {
                case 0 -> 0xFFFF48D7;
                case 1 -> 0xFF38F2FF;
                default -> 0xFFFF3434;
            };
        };
        return new DustParticleOptions(color, scale);
    }

    private static int rainbowColor(float offset) {
        float h = (float) ((offset + (System.currentTimeMillis() % 5000L) / 5000.0) % 1.0) * 6.0f;
        int sector = (int) h;
        float f = h - sector;
        float q = 1.0f - f;
        int r, g, b;
        switch (sector % 6) {
            case 0 -> { r = 255; g = Math.round(f * 255); b = 0; }
            case 1 -> { r = Math.round(q * 255); g = 255; b = 0; }
            case 2 -> { r = 0; g = 255; b = Math.round(f * 255); }
            case 3 -> { r = 0; g = Math.round(q * 255); b = 255; }
            case 4 -> { r = Math.round(f * 255); g = 0; b = 255; }
            default -> { r = 255; g = 0; b = Math.round(q * 255); }
        }
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private static DustParticleOptions trailDust(float scale) {
        int color = switch (Math.floorMod(VisualFeatureSettings.trailsStyle, 3)) {
            case 0 -> 0xFFFFA22E;
            case 1 -> 0xFF19E8F1;
            default -> 0xFF426DFF;
        };
        return new DustParticleOptions(color, scale);
    }

    private static DustParticleOptions jumpDust(float scale) {
        int color = switch (Math.floorMod(VisualFeatureSettings.jumpCirclesStyle, 3)) {
            case 0 -> 0xFF398CFF;
            case 1 -> 0xFF38D6FF;
            default -> 0xFF676BFF;
        };
        return new DustParticleOptions(color, scale);
    }

    private static void updateTargetEsp(Minecraft client) {
        boolean universalEsp = VisualFeatureSettings.enabled("Dog");
        boolean targetRender = VisualFeatureSettings.targeting;
        if (!universalEsp && !targetRender) {
            clearTargetEsp();
            return;
        }

        if (recentTargetTicks > 0) recentTargetTicks--;
        else recentTarget = null;

        // Only the current visible crosshair target is selected automatically.
        // Invisible players are never discovered by scanning.
        Entity crosshairEntity = client.hitResult instanceof EntityHitResult hit
                && !(hit.getEntity() instanceof Player player && player.isInvisible())
                ? hit.getEntity() : null;
        if (crosshairEntity != null) {
            if (crosshairEntity != recentTarget) {
                recentTarget = crosshairEntity;
                recentTargetTicks = VisualFeatureSettings.targetEspDurationSeconds * 20;
            }
            targetEspTarget = crosshairEntity;
        } else {
            targetEspTarget = recentTargetTicks > 0 ? recentTarget : null;
        }

        if (targetEspTarget != null && (targetEspTarget.isRemoved()
                || targetEspTarget.level() != client.level)) {
            clearTargetEsp();
            return;
        }

        if (tick % 2 != 0 || !(client.level instanceof ClientLevel level) || client.player == null) return;

        if (universalEsp) {
            var nearbyEntities = level.getEntities(client.player,
                    client.player.getBoundingBox().inflate(VisualFeatureSettings.entityEspRange),
                    entity -> !entity.isRemoved());
            int color = entityEspColor();
            float size = 0.38f + VisualFeatureSettings.entityEspOutlineWidth * 0.12f;
            for (Entity entity : nearbyEntities) {
                if (entity == client.player) continue;
                // Exception only for a directly attacked invisible target, for a short configurable period.
                if (entity instanceof Player player && player.isInvisible() && entity != targetEspTarget) continue;
                spawnTargetFrame(level, entity, color, size);
            }
        }

        if (targetRender && VisualFeatureSettings.targetEspShowBox && targetEspTarget != null
                && targetEspTarget != client.player) {
            spawnTargetFrame(level, targetEspTarget, targetColor(), 0.9f);
        }
    }

    private static int entityEspColor() {
        return switch (Math.floorMod(VisualFeatureSettings.entityEspColor, 4)) {
            case 0 -> 0xFF39F4FF;
            case 1 -> 0xFFFF38B8;
            case 2 -> 0xFF416CFF;
            default -> rainbowColor(0.18f);
        };
    }

    private static int targetColor() {
        return switch (Math.floorMod(VisualFeatureSettings.targetEspColor, 4)) {
            case 0 -> 0xFF39F4FF;
            case 1 -> 0xFFFF38B8;
            case 2 -> 0xFF416CFF;
            default -> rainbowColor(0.35f);
        };
    }

    private static void spawnTargetFrame(ClientLevel level, Entity target, int color, float scale) {
        var box = target.getBoundingBox();
        double minX = box.minX - 0.025, maxX = box.maxX + 0.025;
        double minY = box.minY + 0.025, maxY = box.maxY - 0.025;
        double minZ = box.minZ - 0.025, maxZ = box.maxZ + 0.025;
        if (maxY <= minY) return;
        DustParticleOptions dust = new DustParticleOptions(color, scale);
        double[][] corners = {
                {minX, minY, minZ}, {maxX, minY, minZ},
                {minX, minY, maxZ}, {maxX, minY, maxZ},
                {minX, maxY, minZ}, {maxX, maxY, minZ},
                {minX, maxY, maxZ}, {maxX, maxY, maxZ}
        };
        int[][] edges = {
                {0, 1}, {0, 2}, {1, 3}, {2, 3},
                {4, 5}, {4, 6}, {5, 7}, {6, 7},
                {0, 4}, {1, 5}, {2, 6}, {3, 7}
        };
        for (int[] edge : edges) {
            double[] a = corners[edge[0]], b = corners[edge[1]];
            for (int step = 0; step <= 2; step++) {
                double t = step / 2.0;
                level.addParticle(dust,
                        a[0] + (b[0] - a[0]) * t,
                        a[1] + (b[1] - a[1]) * t,
                        a[2] + (b[2] - a[2]) * t,
                        0.0, 0.003, 0.0);
            }
        }
        // Corner sparks are intentionally limited to avoid adding excessive particle load.
        for (int i = 0; i < corners.length; i++) {
            double[] corner = corners[i];
            level.addParticle(ParticleTypes.END_ROD, corner[0], corner[1], corner[2],
                    0.0, 0.006, 0.0);
        }
    }

    private static DustParticleOptions targetDust(float scale) {
        int color = switch (Math.floorMod(VisualFeatureSettings.targetEspColor, 4)) {
            case 0 -> 0xFF39F4FF;
            case 1 -> 0xFFFF38B8;
            case 2 -> 0xFF416CFF;
            default -> rainbowColor(0.35f);
        };
        return new DustParticleOptions(color, scale);
    }

    private static void clearTargetEsp() {
        targetEspTarget = null;
        recentTarget = null;
        recentTargetTicks = 0;
    }

    private static void renderTargetHud(net.minecraft.client.gui.GuiGraphics graphics) {
        if (!VisualFeatureSettings.targeting || targetEspTarget == null || Minecraft.getInstance().player == null) return;
        boolean invisiblePlayer = targetEspTarget instanceof Player player && player.isInvisible();
        String label;
        if (invisiblePlayer) {
            label = VisualFeatureSettings.targetEspShowDistance
                    ? String.format(java.util.Locale.ROOT, "Target  •  %.1fm",
                    Minecraft.getInstance().player.distanceTo(targetEspTarget))
                    : "Target";
        } else {
            label = targetEspTarget.getDisplayName().getString();
            if (VisualFeatureSettings.targetEspShowDistance) {
                label += String.format(java.util.Locale.ROOT, "  •  %.1fm",
                        Minecraft.getInstance().player.distanceTo(targetEspTarget));
            }
        }
        int width = Minecraft.getInstance().font.width(label) + 18;
        int centerX = Minecraft.getInstance().getWindow().getGuiScaledWidth() / 2;
        int y = Minecraft.getInstance().getWindow().getGuiScaledHeight() - 62;
        graphics.fill(centerX - width / 2, y - 4, centerX + width / 2, y + 15, 0xB50A151A);
        graphics.fill(centerX - width / 2, y - 4, centerX + width / 2, y - 2, 0xFF45D9D0);
        graphics.drawCenteredString(Minecraft.getInstance().font, label, centerX, y, 0xFFF2FFFF);
    }

    private static void renderAmbience(net.minecraft.client.gui.GuiGraphics graphics) {
        if (!VisualFeatureSettings.ambience) return;
        int tint = switch (Math.floorMod(VisualFeatureSettings.ambienceStyle, 3)) {
            case 0 -> 0x45A90000;
            case 1 -> 0x46E52D76;
            default -> 0x4634E51B;
        };
        Minecraft client = Minecraft.getInstance();
        graphics.fill(0, 0, client.getWindow().getGuiScaledWidth(),
                client.getWindow().getGuiScaledHeight(), tint);
    }

    public static int chinHatColor() {
        return switch (Math.floorMod(VisualFeatureSettings.chinHatStyle, 3)) {
            case 0 -> 0xFFE1A4FF;
            case 1 -> 0xFFFF3434;
            default -> 0xFFE8E8F4;
        };
    }

    public static void notifyToggle(String feature, boolean enabled) {
        Minecraft client = Minecraft.getInstance();
        if (client.player != null) {
            client.player.displayClientMessage(
                    Component.literal(feature + (enabled ? " enabled" : " disabled")), true);
        }
    }

    private static final class JumpRing {
        private final double x, y, z;
        private int age;
        private JumpRing(double x, double y, double z) {
            this.x = x; this.y = y; this.z = z;
        }
    }
}
