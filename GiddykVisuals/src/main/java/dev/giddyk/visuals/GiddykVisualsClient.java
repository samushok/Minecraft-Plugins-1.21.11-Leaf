package dev.giddyk.visuals;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.multiplayer.ClientLevel;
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
    private static Entity recentTarget;
    private static Entity targetEspTarget;
    private static int recentTargetTicks;
    private static boolean wasOnGround = true;
    private static int tick;

    @Override
    public void onInitializeClient() {
        VisualFeatureSettings.load();
        GiddykParticleEffects.registerFactories();
        WorldRenderEvents.AFTER_ENTITIES.register(GiddykWorldEffects::render);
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
                boolean critical = isCriticalAttack(player, entity);
                if (VisualFeatureSettings.particles) spawnHitBurst(level, entity, critical);
                if (VisualFeatureSettings.enabled("Hit Color")) spawnHitColor(level, entity, critical);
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
            GiddykWorldEffects.reset();
            wasOnGround = true;
            return;
        }

        var player = client.player;
        ClientLevel level = client.level;
        boolean worldChanged = GiddykWorldEffects.tick(client);
        if (worldChanged) wasOnGround = player.onGround();

        if (client.screen != null) {
            targetEspTarget = null;
            return;
        }

        tick++;
        updateTargetEsp(client);
        tickBlockHighlight(client);

        boolean onGround = player.onGround();
        if (VisualFeatureSettings.jumpCircles && !wasOnGround && onGround) {
            GiddykWorldEffects.addLandingRing(
                    player.getX(), player.getY() + 0.012, player.getZ(),
                    VisualFeatureSettings.jumpCirclesStyle
            );
            if (VisualFeatureSettings.jumpCircleStars) spawnLandingStars(level, player);
        }
        if (!VisualFeatureSettings.jumpCircles) GiddykWorldEffects.clearLandingRings();
        wasOnGround = onGround;
    }

    private static void tickBlockHighlight(Minecraft client) {
        if (!VisualFeatureSettings.enabled("BlockHighLight")
                || !(client.hitResult instanceof BlockHitResult hit)
                || client.level == null) {
            GiddykWorldEffects.setBlockHighlight(null);
            return;
        }

        var pos = hit.getBlockPos();
        var state = client.level.getBlockState(pos);
        if (state.isAir()) {
            GiddykWorldEffects.setBlockHighlight(null);
            return;
        }

        var shape = state.getShape(client.level, pos);
        if (shape.isEmpty()) shape = state.getCollisionShape(client.level, pos);
        if (shape.isEmpty()) {
            GiddykWorldEffects.setBlockHighlight(null);
            return;
        }

        var bounds = shape.bounds().move(pos.getX(), pos.getY(), pos.getZ());
        double minX = bounds.minX + 0.006, minY = bounds.minY + 0.006, minZ = bounds.minZ + 0.006;
        double maxX = bounds.maxX - 0.006, maxY = bounds.maxY - 0.006, maxZ = bounds.maxZ - 0.006;
        if (maxX <= minX || maxY <= minY || maxZ <= minZ) {
            GiddykWorldEffects.setBlockHighlight(null);
            return;
        }

        GiddykWorldEffects.setBlockHighlight(
                new net.minecraft.world.phys.AABB(minX, minY, minZ, maxX, maxY, maxZ));
    }

    private static void spawnLandingStars(ClientLevel level, Player player) {
        int count = VisualFeatureSettings.jumpCircleStarCount;
        int palette = switch (Math.floorMod(VisualFeatureSettings.jumpCirclesStyle, 4)) {
            case 1 -> 2;
            case 2 -> 1;
            case 3 -> 7;
            default -> 0;
        };

        for (int i = 0; i < count; i++) {
            double angle = Math.PI * 2.0 * i / count;
            double radius = 0.36 + (i % 3) * 0.12;
            double x = player.getX() + Math.cos(angle) * radius;
            double z = player.getZ() + Math.sin(angle) * radius;
            GiddykParticleEffects.Shape shape = i % 4 == 0
                    ? GiddykParticleEffects.Shape.STAR
                    : (i % 3 == 0 ? GiddykParticleEffects.Shape.CROSS : GiddykParticleEffects.Shape.DIAMOND);
            int color = i % 5 == 0 ? 7 : palette;
            GiddykParticleEffects.spawn(level, shape, color,
                    x, player.getY() + 0.045 + (i % 2) * 0.035, z,
                    Math.cos(angle) * 0.003, 0.0035, Math.sin(angle) * 0.003);
        }
    }

private static void spawnHitBurst

    private static void spawnHitBurst(ClientLevel level, Entity entity, boolean critical) {
        if (critical) {
            spawnCriticalHitBurst(level, entity);
            return;
        }

        Vec3 center = entity.position().add(0.0, entity.getBbHeight() * 0.52, 0.0);
        double spread = VisualFeatureSettings.hitParticleSpread;
        double radius = Math.max(0.25, entity.getBbWidth() * 0.62) * spread;
        int style = Math.floorMod(VisualFeatureSettings.particlesStyle, 12);
        int count = Math.max(8, Math.min(96, VisualFeatureSettings.hitParticleCount));
        double speed = VisualFeatureSettings.hitParticleSpeed * spread;
        int palette = hitParticlePalette(style);

        for (int i = 0; i < count; i++) {
            double angle = Math.PI * 2.0 * i / count;
            double vertical = ((i % 7) - 3) * 0.075 * spread;
            double vx = Math.cos(angle) * 0.022 * speed;
            double vy = (0.018 + (i % 3) * 0.008) * speed;
            double vz = Math.sin(angle) * 0.022 * speed;
            double x = center.x + Math.cos(angle) * radius;
            double y = center.y + vertical;
            double z = center.z + Math.sin(angle) * radius;

            GiddykParticleEffects.Shape shape = switch (style) {
                case 0 -> i % 4 == 0 ? GiddykParticleEffects.Shape.STAR : GiddykParticleEffects.Shape.SHARD;
                case 1 -> i % 5 == 0 ? GiddykParticleEffects.Shape.FLARE : GiddykParticleEffects.Shape.DIAMOND;
                case 2 -> i % 3 == 0 ? GiddykParticleEffects.Shape.GLYPH : GiddykParticleEffects.Shape.CROSS;
                case 3 -> i % 2 == 0 ? GiddykParticleEffects.Shape.SPARK : GiddykParticleEffects.Shape.FLARE;
                case 4 -> i % 3 == 0 ? GiddykParticleEffects.Shape.RING : GiddykParticleEffects.Shape.STAR;
                case 5 -> i % 3 == 0 ? GiddykParticleEffects.Shape.PRISM : GiddykParticleEffects.Shape.DIAMOND;
                case 6 -> i % 4 == 0 ? GiddykParticleEffects.Shape.FLARE : GiddykParticleEffects.Shape.STAR;
                case 7 -> i % 2 == 0 ? GiddykParticleEffects.Shape.PIXEL : GiddykParticleEffects.Shape.DIAMOND;
                case 8 -> i % 4 == 0 ? GiddykParticleEffects.Shape.GLYPH : GiddykParticleEffects.Shape.PRISM;
                case 9 -> i % 5 == 0 ? GiddykParticleEffects.Shape.RING : GiddykParticleEffects.Shape.CROSS;
                case 10 -> i % 2 == 0 ? GiddykParticleEffects.Shape.STAR : GiddykParticleEffects.Shape.DIAMOND;
                default -> i % 3 == 0 ? GiddykParticleEffects.Shape.FLARE : GiddykParticleEffects.Shape.SHARD;
            };

            int particlePalette = i % 5 == 0 ? 7 : (i % 11 == 0 ? 4 : palette);
            double velocityX = style == 2 ? -vx * 0.55 : vx;
            double velocityZ = style == 2 ? -vz * 0.55 : vz;
            GiddykParticleEffects.spawn(level, shape, particlePalette, x, y, z,
                    velocityX, vy, velocityZ);
        }

        for (int i = 0; i < 10; i++) {
            double angle = Math.PI * 2.0 * i / 10.0;
            GiddykParticleEffects.spawn(level, GiddykParticleEffects.Shape.SPARK,
                    i % 3 == 0 ? 7 : palette,
                    center.x + Math.cos(angle) * radius * 0.34,
                    center.y + ((i % 3) - 1) * 0.10,
                    center.z + Math.sin(angle) * radius * 0.34,
                    Math.cos(angle) * 0.012 * speed, 0.008 * speed,
                    Math.sin(angle) * 0.012 * speed);
        }
    }

private static void spawnCriticalHitBurst

    private static void spawnCriticalHitBurst(ClientLevel level, Entity entity) {
        Vec3 center = entity.position().add(0.0, entity.getBbHeight() * 0.54, 0.0);
        double spread = VisualFeatureSettings.hitParticleSpread;
        double radius = Math.max(0.34, entity.getBbWidth() * 0.78) * spread;
        int count = Math.max(20, Math.min(96, VisualFeatureSettings.hitParticleCount + 12));
        double speed = VisualFeatureSettings.hitParticleSpeed * 1.35 * spread;
        int critPalette = switch (Math.floorMod(VisualFeatureSettings.criticalParticleColor, 4)) {
            case 1 -> 0;
            case 2 -> 4;
            case 3 -> 3;
            default -> 6;
        };

        // Critical hits get a distinct rising faceted crystal burst and two quick halos.
        for (int i = 0; i < count; i++) {
            double angle = i * 2.399963229728653;
            double verticalBand = ((i % 9) - 4) / 4.0;
            double radial = 0.55 + (i % 4) * 0.12;
            double x = center.x + Math.cos(angle) * radius * radial;
            double y = center.y + verticalBand * entity.getBbHeight() * 0.24;
            double z = center.z + Math.sin(angle) * radius * radial;
            double vx = Math.cos(angle) * 0.045 * speed;
            double vy = (0.034 + (i % 4) * 0.012) * speed;
            double vz = Math.sin(angle) * 0.045 * speed;

            GiddykParticleEffects.Shape shape = i % 7 == 0
                    ? GiddykParticleEffects.Shape.FLARE
                    : (i % 3 == 0 ? GiddykParticleEffects.Shape.PRISM
                    : (i % 2 == 0 ? GiddykParticleEffects.Shape.DIAMOND : GiddykParticleEffects.Shape.SHARD));
            GiddykParticleEffects.spawn(level, shape, i % 4 == 0 ? 7 : critPalette,
                    x, y, z, vx, vy, vz);
        }

        for (int i = 0; i < 12; i++) {
            double angle = Math.PI * 2.0 * i / 12.0;
            double r = radius * 0.32;
            GiddykParticleEffects.spawn(level, GiddykParticleEffects.Shape.RING, critPalette,
                    center.x + Math.cos(angle) * r,
                    center.y + Math.sin(angle * 2.0) * 0.12,
                    center.z + Math.sin(angle) * r,
                    Math.cos(angle) * 0.018 * speed,
                    0.018 * speed,
                    Math.sin(angle) * 0.018 * speed);
        }
        for (int i = 0; i < 10; i++) {
            double angle = Math.PI * 2.0 * i / 10.0;
            GiddykParticleEffects.spawn(level, GiddykParticleEffects.Shape.SPARK, 7,
                    center.x + Math.cos(angle) * radius * 0.52,
                    center.y + 0.08 + (i % 2) * 0.08,
                    center.z + Math.sin(angle) * radius * 0.52,
                    Math.cos(angle) * 0.025 * speed,
                    0.035 * speed,
                    Math.sin(angle) * 0.025 * speed);
        }
    }

private static int hitParticlePalette

    private static int hitParticlePalette(int style) {
        return switch (Math.floorMod(VisualFeatureSettings.hitParticleColor, 4)) {
            case 1 -> 0;
            case 2 -> 1;
            case 3 -> 3;
            default -> switch (style) {
                case 0, 10 -> 0;
                case 1, 4 -> 2;
                case 2, 6 -> 1;
                case 3, 5, 8 -> 3;
                case 7 -> 4;
                case 9 -> 5;
                default -> 6;
            };
        };
    }

private static boolean isCriticalAttack

    private static boolean isCriticalAttack(Player attacker, Entity target) {
        return target instanceof net.minecraft.world.entity.LivingEntity
                && attacker.fallDistance > 0.0F
                && attacker.getDeltaMovement().y < -0.02
                && !attacker.onGround()
                && !attacker.onClimbable()
                && !attacker.isInWater()
                && !attacker.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS)
                && !attacker.isPassenger();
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

    private static void spawnHitColor(ClientLevel level, Entity entity, boolean critical) {
        Vec3 center = entity.position().add(0.0, entity.getBbHeight() * 0.52, 0.0);
        double radius = Math.max(0.30, entity.getBbWidth() * 0.72);
        int palette = critical ? 6 : switch (Math.floorMod(VisualFeatureSettings.hitColorStyle, 4)) {
            case 0 -> 5;
            case 1 -> 0;
            case 2 -> 1;
            default -> 3;
        };
        for (int i = 0; i < 18; i++) {
            double angle = Math.PI * 2.0 * i / 18.0;
            double x = center.x + Math.cos(angle) * radius;
            double z = center.z + Math.sin(angle) * radius;
            double y = center.y + Math.sin(angle * 2.0) * 0.13;
            GiddykParticleEffects.Shape shape = critical
                    ? (i % 3 == 0 ? GiddykParticleEffects.Shape.GLYPH : GiddykParticleEffects.Shape.SPARK)
                    : (i % 4 == 0 ? GiddykParticleEffects.Shape.GLYPH : GiddykParticleEffects.Shape.RING);
            GiddykParticleEffects.spawn(level, shape, palette, x, y, z,
                    Math.cos(angle) * (critical ? 0.020 : 0.012),
                    critical ? 0.026 : 0.012,
                    Math.sin(angle) * (critical ? 0.020 : 0.012));
        }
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

        // The universal Dog ESP is drawn as world-space boxes by GiddykWorldEffects.
        // Sprite particles are deliberately restricted to the one active target.
        if (tick % 3 != 0 || client.level == null || client.player == null) return;
        if (VisualFeatureSettings.targetAuraEnabled && targetEspTarget != null
                && targetEspTarget != client.player) {
            spawnTargetAura(client.level, targetEspTarget);
        }

        if (targetRender && VisualFeatureSettings.targetEspShowBox && targetEspTarget != null
                && targetEspTarget != client.player) {
            spawnTargetFrame(client.level, targetEspTarget,
                    Math.floorMod(VisualFeatureSettings.targetEspColor, 4),
                    4, true, 5);
        }
    }

    private static void spawnTargetAura(ClientLevel level, Entity target) {
        int count = Math.max(6, Math.min(32, VisualFeatureSettings.targetAuraDensity));
        double scale = VisualFeatureSettings.targetAuraScale;
        double radius = Math.max(0.28, target.getBbWidth() * 0.72) * scale;
        double height = Math.max(0.60, target.getBbHeight());
        Vec3 center = target.position().add(0.0, height * 0.48, 0.0);
        int palette = Math.floorMod(VisualFeatureSettings.targetEspColor, 4);
        double phase = tick * 0.12;

        for (int i = 0; i < count; i++) {
            double angle = Math.PI * 2.0 * i / count + phase;
            double vertical = 0.18 + (0.5 + 0.5 * Math.sin(angle * 2.0 + phase)) * height * 0.68;
            double x = center.x + Math.cos(angle) * radius;
            double z = center.z + Math.sin(angle) * radius;
            GiddykParticleEffects.Shape shape = switch (Math.floorMod(VisualFeatureSettings.targetingStyle + i, 5)) {
                case 0 -> GiddykParticleEffects.Shape.STAR;
                case 1 -> GiddykParticleEffects.Shape.DIAMOND;
                case 2 -> GiddykParticleEffects.Shape.CROSS;
                case 3 -> GiddykParticleEffects.Shape.FLARE;
                default -> GiddykParticleEffects.Shape.SHARD;
            };
            GiddykParticleEffects.spawn(level, shape, i % 4 == 0 ? 7 : palette,
                    x, target.getY() + vertical, z,
                    -Math.sin(angle) * 0.004, 0.0018,
                    Math.cos(angle) * 0.004);
        }
    }

private static void spawnTargetFrame

    private static void spawnTargetFrame(ClientLevel level, Entity target, int palette,
                                         int outlineWidth, boolean detailedEdges, int glowCount) {
        var box = target.getBoundingBox();
        double minX = box.minX - 0.025, maxX = box.maxX + 0.025;
        double minY = box.minY + 0.025, maxY = box.maxY - 0.025;
        double minZ = box.minZ - 0.025, maxZ = box.maxZ + 0.025;
        if (maxY <= minY) return;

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

        GiddykParticleEffects.Shape cornerShape = outlineWidth >= 3
                ? GiddykParticleEffects.Shape.GLYPH : GiddykParticleEffects.Shape.SHARD;
        for (double[] corner : corners) {
            GiddykParticleEffects.spawn(level, cornerShape, palette,
                    corner[0], corner[1], corner[2], 0.0, 0.0, 0.0);
        }
        if (detailedEdges) {
            for (int[] edge : edges) {
                double[] a = corners[edge[0]], b = corners[edge[1]];
                GiddykParticleEffects.spawn(level, GiddykParticleEffects.Shape.SPARK, palette,
                        (a[0] + b[0]) * 0.5, (a[1] + b[1]) * 0.5, (a[2] + b[2]) * 0.5,
                        0.0, 0.0, 0.0);
            }
        }

        double cx = (minX + maxX) * 0.5, cy = (minY + maxY) * 0.5, cz = (minZ + maxZ) * 0.5;
        int count = Math.max(0, Math.min(5, glowCount));
        for (int i = 0; i < count; i++) {
            double angle = Math.PI * 2.0 * i / Math.max(1, count);
            GiddykParticleEffects.spawn(level, GiddykParticleEffects.Shape.STAR, palette,
                    cx + Math.cos(angle) * (maxX - minX) * 0.22,
                    cy + Math.sin(angle * 2.0) * (maxY - minY) * 0.18,
                    cz + Math.sin(angle) * (maxZ - minZ) * 0.22,
                    0.0, 0.002, 0.0);
        }
    }

    public static Entity currentTarget() {
        return targetEspTarget;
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

}
