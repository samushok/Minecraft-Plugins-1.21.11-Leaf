package dev.giddyk.visuals;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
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
        ReferenceModelPack.initialize();
        GiddykParticleEffects.registerFactories();
        WorldRenderEvents.AFTER_ENTITIES.register(GiddykWorldEffects::render);
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof net.minecraft.client.renderer.entity.player.AvatarRenderer<?> avatarRenderer) {
                helper.register(new ChinHatLayer(avatarRenderer));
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
                if (VisualFeatureSettings.particles) {
                    spawnHitBurst(level, entity, critical);
                    Vec3 burstCenter = entity.position().add(0.0, entity.getBbHeight() * 0.52, 0.0);
                    GiddykWorldEffects.addReferenceHitBurst(burstCenter.x, burstCenter.y, burstCenter.z);
                }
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
                    renderWatermark(graphics);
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
                new net.minecraft.world.phys.AABB(minX, minY, minZ, maxX, maxY, maxZ), hit.getDirection());
    }

    private static void spawnHitBurst(ClientLevel level, Entity entity, boolean critical) {
        if (critical) {
            spawnCriticalHitBurst(level, entity);
            return;
        }

        Vec3 center = entity.position().add(0.0, entity.getBbHeight() * 0.52, 0.0);
        double spread = VisualFeatureSettings.hitParticleSpread;
        double radius = Math.max(0.25, entity.getBbWidth() * 0.62) * spread;
        int style = Math.floorMod(VisualFeatureSettings.particlesStyle, 13);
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
                case 11 -> i % 3 == 0 ? GiddykParticleEffects.Shape.FLARE : GiddykParticleEffects.Shape.SHARD;
                default -> i % 3 == 0 ? GiddykParticleEffects.Shape.STAR : GiddykParticleEffects.Shape.SHARD;
            };

            int particlePalette = style == 12
                    ? (i % 4 == 0 ? 7 : (i % 2 == 0 ? 5 : 1))
                    : (i % 5 == 0 ? 7 : (i % 11 == 0 ? 4 : palette));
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

        // Reference-pack accent pass: pale six-arm snowflakes plus small five-petal flowers.
        // Reuse the existing sprite atlas so the additions stay light on the GPU.
        for (int i = 0; i < 8; i++) {
            double angle = i * (Math.PI * 2.0 / 8.0);
            double r = radius * (0.48 + (i % 3) * 0.10);
            GiddykParticleEffects.spawn(level, GiddykParticleEffects.Shape.CROSS, 7,
                    center.x + Math.cos(angle) * r,
                    center.y + ((i % 3) - 1) * 0.12,
                    center.z + Math.sin(angle) * r,
                    Math.cos(angle) * 0.018 * speed,
                    0.012 * speed,
                    Math.sin(angle) * 0.018 * speed);
        }
        for (int flower = 0; flower < 3; flower++) {
            double angle = flower * Math.PI * 2.0 / 3.0 + 0.35;
            double fx = center.x + Math.cos(angle) * radius * 0.28;
            double fy = center.y + 0.04 + (flower % 2) * 0.08;
            double fz = center.z + Math.sin(angle) * radius * 0.28;
            for (int petal = 0; petal < 5; petal++) {
                double a = petal * Math.PI * 2.0 / 5.0;
                GiddykParticleEffects.spawn(level, GiddykParticleEffects.Shape.STAR, 1,
                        fx + Math.cos(a) * 0.038, fy, fz + Math.sin(a) * 0.038,
                        Math.cos(angle) * 0.006 * speed,
                        0.006 * speed,
                        Math.sin(angle) * 0.006 * speed);
            }
            GiddykParticleEffects.spawn(level, GiddykParticleEffects.Shape.SPARK, 4,
                    fx, fy + 0.001, fz, 0.0, 0.003 * speed, 0.0);
        }
    }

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
                case 12 -> 5;
                default -> 6;
            };
        };
    }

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
        if (!VisualFeatureSettings.targeting || targetEspTarget == null
                || Minecraft.getInstance().player == null) return;

        Minecraft client = Minecraft.getInstance();
        boolean invisiblePlayer = targetEspTarget instanceof Player player && player.isInvisible();
        String name = invisiblePlayer ? "Target" : targetEspTarget.getDisplayName().getString();
        if (VisualFeatureSettings.targetEspShowDistance) {
            name += String.format(java.util.Locale.ROOT, "  •  %.1fm",
                    client.player.distanceTo(targetEspTarget));
        }

        boolean livingTarget = targetEspTarget instanceof net.minecraft.world.entity.LivingEntity;
        net.minecraft.world.entity.LivingEntity living = livingTarget
                ? (net.minecraft.world.entity.LivingEntity) targetEspTarget : null;
        float hp = living == null ? 0.0f : Math.max(0.0f, living.getHealth());
        float maxHp = living == null ? 1.0f : Math.max(1.0f, living.getMaxHealth());
        float healthRatio = Math.max(0.0f, Math.min(1.0f, hp / maxHp));
        String healthText = living == null ? "TARGET LOCKED"
                : String.format(java.util.Locale.ROOT, "HP  %.1f / %.1f", hp, maxHp);

        int themeColor = 0xFF000000 | GiddykWorldEffects.themeColor(System.nanoTime());
        int panelWidth = Math.max(168, Math.min(246, client.font.width(name) + 72));
        int panelHeight = 42;
        int left = (client.getWindow().getGuiScaledWidth() - panelWidth) / 2;
        int top = client.getWindow().getGuiScaledHeight() - 66;
        int right = left + panelWidth;
        int bottom = top + panelHeight;

        // Rounded-panel silhouette built from layered fills; the thin violet/cyan rail
        // mirrors the target_plate_bg and target_hp_bar parts in the supplied OBJ pack.
        graphics.fill(left + 3, top, right - 3, bottom, 0xD90A0D18);
        graphics.fill(left, top + 4, left + 3, bottom - 4, 0xD90A0D18);
        graphics.fill(right - 3, top + 4, right, bottom - 4, 0xD90A0D18);
        graphics.fill(left + 3, top + 1, right - 3, top + 2, themeColor);
        graphics.fill(left + 3, bottom - 2, right - 3, bottom - 1, (0xFF000000 | GiddykWorldEffects.themeColor(System.nanoTime() + 2_000_000_000L)));

        graphics.fill(left + 7, top + 8, left + 29, top + 30, 0xFF25243C);
        graphics.fill(left + 8, top + 9, left + 28, top + 10, 0xFF7764D9);
        graphics.drawCenteredString(client.font, "◆", left + 18, top + 14, 0xFFE8DFFF);

        graphics.drawString(client.font, name, left + 36, top + 6, 0xFFF5F2FF, false);
        graphics.drawString(client.font, healthText, left + 36, top + 19, 0xFFB9B5D5, false);

        int barLeft = left + 36;
        int barRight = right - 9;
        int barY = top + 31;
        graphics.fill(barLeft, barY, barRight, barY + 5, 0xFF343247);
        int filled = Math.round((barRight - barLeft) * healthRatio);
        if (filled > 0) {
            graphics.fill(barLeft, barY, barLeft + filled, barY + 5,
                    healthRatio > 0.5f ? themeColor : 0xFFE36A9B);
            if (filled > 2) graphics.fill(barLeft, barY, barLeft + filled, barY + 1, 0xFFDED0FF);
        }
    }

    private static void renderWatermark(net.minecraft.client.gui.GuiGraphics graphics) {
        if (!VisualFeatureSettings.watermark) return;
        Minecraft client = Minecraft.getInstance();
        int fps = Math.max(0, client.getFps());
        String pingText = "-- ms";
        if (client.player != null && client.getConnection() != null) {
            var info = client.getConnection().getPlayerInfo(client.player.getUUID());
            if (info != null && info.getLatency() >= 0) pingText = info.getLatency() + " ms";
        }

        String label = "GIDDYK  •  " + fps + " FPS  •  " + pingText;
        int themeColor = GiddykWorldEffects.themeColor(System.nanoTime());
        int width = client.font.width(label) + 35;
        int center = client.getWindow().getGuiScaledWidth() / 2;
        int left = center - width / 2;
        int top = 7;
        graphics.fill(left + 4, top, left + width - 4, top + 19, 0xD90A0D18);
        graphics.fill(left, top + 4, left + 4, top + 15, 0xD90A0D18);
        graphics.fill(left + width - 4, top + 4, left + width, top + 15, 0xD90A0D18);
        graphics.fill(left + 5, top + 1, left + width - 5, top + 2, themeColor);
        graphics.fill(left + 7, top + 5, left + 19, top + 17, themeColor);
        graphics.drawCenteredString(client.font, "G", left + 13, top + 7, 0xFFFFFFFF);
        graphics.drawString(client.font, label, left + 24, top + 6, 0xFFF1EDFF, false);
    }

    private static void renderAmbience(net.minecraft.client.gui.GuiGraphics graphics) {
        if (!VisualFeatureSettings.ambience) return;
        int rgb = switch (Math.floorMod(VisualFeatureSettings.ambienceStyle, 4)) {
            case 0 -> 0xF23A86; // Pulse: saturated rose wash
            case 1 -> 0xFF547D; // hot pink/red KFG
            case 2 -> 0x9B4BFF; // violet alternative
            default -> 0x65C7FF; // ice blue
        };
        int alpha = Math.round(VisualFeatureSettings.ambienceOpacity * 255.0f / 100.0f);
        if (alpha <= 0) return;
        int tint = (alpha << 24) | rgb;
        Minecraft client = Minecraft.getInstance();
        graphics.fill(0, 0, client.getWindow().getGuiScaledWidth(),
                client.getWindow().getGuiScaledHeight(), tint);
    }

    public static int chinHatColor() {
        // The supplied OBJ is rendered as a translucent violet cosmetic.
        return switch (Math.floorMod(VisualFeatureSettings.chinHatStyle, 4)) {
            case 0 -> 0xD98B5CFF; // violet glass
            case 1 -> 0xD9B56BFF; // orchid violet
            case 2 -> 0xD9787DFF; // periwinkle
            default -> 0xD9C17CFF; // lavender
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
