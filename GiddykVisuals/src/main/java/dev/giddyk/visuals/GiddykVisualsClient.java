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
    private static final int[] WATERMARK_GRADIENT_STOPS = {
            0xFF6366F1, 0xFFA855F7, 0xFFF0ABFC, 0xFFA855F7, 0xFF6366F1
    };

    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath(MOD_ID, "main"));
    private static final KeyMapping OPEN_MENU = KeyBindingHelper.registerKeyBinding(
            new KeyMapping("key.giddyk_visuals.open_menu", InputConstants.Type.KEYSYM,
                    GLFW.GLFW_KEY_RIGHT_CONTROL, CATEGORY));
    private static Entity recentTarget;
    private static Entity targetEspTarget;
    private static int recentTargetTicks;
    private static Entity killBurstTarget;
    private static int killBurstTargetTicks;
    private static Entity combatTarget;
    private static int combatTargetTicks;
    private static boolean damageRetargetPending;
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
                if (VisualFeatureSettings.targeting || VisualFeatureSettings.enabled("Entity ESP")) {
                    // Directly attacked entities become the temporary ESP target.
                    // Invisible players are only retained after this explicit attack; no scanning is performed.
                    recentTarget = entity;
                    recentTargetTicks = VisualFeatureSettings.targetEspDurationSeconds * 20;
                    targetEspTarget = entity;
                }
                boolean critical = isCriticalAttack(player, entity);
                combatTarget = entity;
                combatTargetTicks = 120;
                if (VisualFeatureSettings.enabled("Kill Effect")) {
                    killBurstTarget = entity;
                    killBurstTargetTicks = Math.max(20, VisualFeatureSettings.targetEspDurationSeconds * 20);
                }
                if (VisualFeatureSettings.particles) {
                    GiddykParticleEffects.spawnHitBurst(level, entity, critical);
                }
                if (VisualFeatureSettings.enabled("Hit Sound")) playHitSound(client);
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
            clearCombatTarget();
            clearKillBurstTarget();
            clearCombatTarget();
            GiddykParticleEffects.resetActiveParticles();
            GiddykWorldEffects.reset();
            wasOnGround = true;
            return;
        }

        var player = client.player;
        ClientLevel level = client.level;
        boolean worldChanged = GiddykWorldEffects.tick(client);
        if (worldChanged) {
            wasOnGround = player.onGround();
            clearKillBurstTarget();
            GiddykParticleEffects.resetActiveParticles();
        }

        // Track landings even while a GUI is open. Otherwise the ground-state
        // transition is missed and a stale landing ring can appear when the GUI closes.
        boolean onGround = player.onGround();
        if (VisualFeatureSettings.jumpCircles && !wasOnGround && onGround) {
            GiddykWorldEffects.addLandingRing(
                    player.getX(), player.getY() + 0.012, player.getZ(),
                    VisualFeatureSettings.jumpCirclesStyle
            );
        }
        if (!VisualFeatureSettings.jumpCircles) GiddykWorldEffects.clearLandingRings();
        wasOnGround = onGround;
        tickCombatTarget(client);
        tickKillBurst(client);

        if (client.screen != null) {
            targetEspTarget = null;
            return;
        }

        tick++;
        updateTargetEsp(client);
        tickBlockHighlight(client);
    }

    private static void tickCombatTarget(Minecraft client) {
        if (combatTarget == null || combatTargetTicks <= 0
                || combatTarget.isRemoved() || combatTarget.level() != client.level
                || !client.player.hasLineOfSight(combatTarget)) {
            clearCombatTarget();
            return;
        }
        combatTargetTicks--;
    }

    private static void clearCombatTarget() {
        combatTarget = null;
        combatTargetTicks = 0;
    }

    private static void tickKillBurst(Minecraft client) {
        if (!VisualFeatureSettings.enabled("Kill Effect")) {
            clearKillBurstTarget();
            return;
        }
        if (killBurstTarget == null) return;
        if (killBurstTarget.level() != client.level) {
            clearKillBurstTarget();
            return;
        }

        boolean dead = killBurstTarget instanceof net.minecraft.world.entity.LivingEntity living
                && living.getHealth() <= 0.0f;
        if (dead || killBurstTarget.isRemoved()) {
            Vec3 center = killBurstTarget.position().add(0.0, killBurstTarget.getBbHeight() * 0.5, 0.0);
            GiddykWorldEffects.addKillBurst(center.x, center.y, center.z, killBurstTarget.getY());
            clearKillBurstTarget();
            return;
        }

        if (--killBurstTargetTicks <= 0) clearKillBurstTarget();
    }

    private static void clearKillBurstTarget() {
        killBurstTarget = null;
        killBurstTargetTicks = 0;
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
        // Keep the actual voxel-shape bounds here; renderBlockHighlight expands them outward.
        double minX = bounds.minX, minY = bounds.minY, minZ = bounds.minZ;
        double maxX = bounds.maxX, maxY = bounds.maxY, maxZ = bounds.maxZ;
        if (maxX <= minX || maxY <= minY || maxZ <= minZ) {
            GiddykWorldEffects.setBlockHighlight(null);
            return;
        }

        GiddykWorldEffects.setBlockHighlight(
                new net.minecraft.world.phys.AABB(minX, minY, minZ, maxX, maxY, maxZ), hit.getDirection());
    }

    public static void onLocalPlayerHurtBy(Entity attacker) {
        Minecraft client = Minecraft.getInstance();
        if (!VisualFeatureSettings.enabled("Retarget On Hit")
                || client.player == null || client.level == null
                || !(attacker instanceof net.minecraft.world.entity.LivingEntity living)
                || !living.isAlive() || attacker == client.player
                || attacker.level() != client.level) {
            return;
        }

        // Keep the same target lifetime values used by the normal attack callback.
        recentTarget = attacker;
        recentTargetTicks = VisualFeatureSettings.targetEspDurationSeconds * 20;
        targetEspTarget = attacker;
        damageRetargetPending = true;
        combatTarget = attacker;
        combatTargetTicks = 120;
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

    private static void updateTargetEsp(Minecraft client) {
        boolean universalEsp = VisualFeatureSettings.enabled("Entity ESP");
        boolean targetRender = VisualFeatureSettings.targeting;
        if (!universalEsp && !targetRender) {
            clearTargetEsp();
            damageRetargetPending = false;
            return;
        }

        if (damageRetargetPending) {
            damageRetargetPending = false;
            if (recentTarget != null && !recentTarget.isRemoved()
                    && recentTarget.level() == client.level && recentTargetTicks > 0) {
                targetEspTarget = recentTarget;
                recentTargetTicks--;
                return;
            }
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

    /** Last entity directly attacked by the local player, retained briefly for combat visuals. */
    public static Entity currentCombatTarget() {
        return combatTargetTicks > 0 ? combatTarget : null;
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
        String ping = "--";
        if (client.player != null && client.getConnection() != null) {
            var info = client.getConnection().getPlayerInfo(client.player.getUUID());
            if (info != null && info.getLatency() >= 0) ping = Integer.toString(info.getLatency());
        }

        String prefix = "GIDDYK ";
        String separator = "·";
        String middle = " " + fps + " FPS ";
        String suffix = " " + ping + " ms";
        int textWidth = client.font.width(prefix) + client.font.width(separator)
                + client.font.width(middle) + client.font.width(separator)
                + client.font.width(suffix);
        int center = client.getWindow().getGuiScaledWidth() / 2;
        int textX = center - textWidth / 2;
        int textY = 5;
        String fullText = "GIDDYK · " + fps + " FPS · " + ping + " ms";

        int barWidth = textWidth + 24;
        int barX = center - barWidth / 2;
        int barY = textY + client.font.lineHeight + 3;
        int segmentWidth = Math.max(1, (barWidth - 22) / 12);
        int meterWidth = segmentWidth * 12 + 22;
        int meterX = center - meterWidth / 2;
        int meterY = barY + 2 + 5;
        if (VisualFeatureSettings.enabled("Watermark Background")) {
            int panelLeft = barX - 7;
            int panelTop = textY - 3;
            int panelRight = barX + barWidth + 7;
            int panelBottom = meterY + 5;
            graphics.fill(panelLeft - 1, panelTop - 1, panelRight + 1, panelBottom + 1, 0x805B21A8);
            graphics.fill(panelLeft, panelTop, panelRight, panelBottom, 0xB30D0918);
            graphics.fill(panelLeft + 3, panelTop, panelRight - 3, panelTop + 1, 0xA8555ACF);
        }

        int glowColor = 0x40A855F7;
        graphics.drawString(client.font, fullText, textX - 1, textY, glowColor, false);
        graphics.drawString(client.font, fullText, textX + 1, textY, glowColor, false);
        graphics.drawString(client.font, fullText, textX, textY - 1, glowColor, false);
        graphics.drawString(client.font, fullText, textX, textY + 1, glowColor, false);

        int x = textX;
        graphics.drawString(client.font, prefix, x, textY, 0xFFF5F3FF, true);
        x += client.font.width(prefix);
        graphics.drawString(client.font, separator, x, textY, 0xFFA78BFA, true);
        x += client.font.width(separator);
        graphics.drawString(client.font, middle, x, textY, 0xFFF5F3FF, true);
        x += client.font.width(middle);
        graphics.drawString(client.font, separator, x, textY, 0xFFA78BFA, true);
        x += client.font.width(separator);
        graphics.drawString(client.font, suffix, x, textY, 0xFFF5F3FF, true);

        graphics.fill(barX - 2, barY - 2, barX + barWidth + 2, barY + 4, 0x18A855F7);
        graphics.fill(barX - 1, barY - 1, barX + barWidth + 1, barY + 3, 0x30A855F7);

        long cycleNanos = 2_500_000_000L;
        double phase = (System.nanoTime() % cycleNanos) / (double) cycleNanos;
        for (int offset = 0; offset < barWidth; offset += 4) {
            int fillRight = Math.min(barWidth, offset + 4);
            double position = (offset / (double) barWidth + phase) % 1.0;
            int color = watermarkGradientColor(position);
            graphics.fill(barX + offset, barY, barX + fillRight, barY + 2, color);
        }

        int litSegments = Math.round(Math.min(fps, 160) / 160.0f * 12.0f);
        for (int i = 0; i < 12; i++) {
            int left = meterX + i * (segmentWidth + 2);
            if (i < litSegments) {
                graphics.fill(left - 1, meterY - 1, left + segmentWidth + 1, meterY + 3, 0x30C4B5FD);
                graphics.fill(left, meterY, left + segmentWidth, meterY + 2, 0xFFC4B5FD);
            } else {
                graphics.fill(left, meterY, left + segmentWidth, meterY + 2, 0x38C4B5FD);
            }
        }
    }

    private static int watermarkGradientColor(double position) {
        double scaled = position * 4.0;
        int index = Math.min(3, (int) scaled);
        double amount = scaled - index;
        int a = WATERMARK_GRADIENT_STOPS[index];
        int b = WATERMARK_GRADIENT_STOPS[index + 1];
        int red = (int) (((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * amount);
        int green = (int) (((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * amount);
        int blue = (int) ((a & 255) + ((b & 255) - (a & 255)) * amount);
        return 0xFF000000 | (red << 16) | (green << 8) | blue;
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
