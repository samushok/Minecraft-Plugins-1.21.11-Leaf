package dev.nextvisuals;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.CameraType;
import dev.nextvisuals.camera.FreeLookController;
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
import dev.nextvisuals.perf.*;
import dev.nextvisuals.hud.HudDraw;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class NextVisualsClient implements ClientModInitializer {
    public static final String MOD_ID = "next_visuals";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath(MOD_ID, "main"));
    private static final KeyMapping OPEN_MENU = KeyBindingHelper.registerKeyBinding(
            new KeyMapping("key.next_visuals.open_menu", InputConstants.Type.KEYSYM,
                    GLFW.GLFW_KEY_RIGHT_CONTROL, CATEGORY));
    private static final KeyMapping FREELOOK_KEY = KeyBindingHelper.registerKeyBinding(
            new KeyMapping("key.next_visuals.toggle_freelook", InputConstants.Type.KEYSYM,
                    GLFW.GLFW_KEY_LEFT_ALT, CATEGORY));
    public static final FreeLookController FREELOOK = new FreeLookController();
    private static final KeyMapping CYCLE_PERF = KeyBindingHelper.registerKeyBinding(
            new KeyMapping("key.next_visuals.performance_preset", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F8, CATEGORY));
    private static final KeyMapping CYCLE_TARGET_FPS = KeyBindingHelper.registerKeyBinding(
            new KeyMapping("key.next_visuals.performance_target", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F9, CATEGORY));
    private static final KeyMapping TOGGLE_INVENTORY = KeyBindingHelper.registerKeyBinding(
            new KeyMapping("key.next_visuals.toggle_inventory", InputConstants.Type.KEYSYM,
                    InputConstants.UNKNOWN.getValue(), CATEGORY));
    private static final KeyMapping TOGGLE_HUMAN_BOT = KeyBindingHelper.registerKeyBinding(
            new KeyMapping("key.next_visuals.toggle_human_bot", InputConstants.Type.KEYSYM,
                    InputConstants.UNKNOWN.getValue(), CATEGORY));
    private static final dev.nextvisuals.hud.NeonTargetPanel TARGET_PANEL = new dev.nextvisuals.hud.NeonTargetPanel();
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
    public static final QualityGovernor PERF_GOV = new QualityGovernor();
    public static final FrameStats PERF_STATS = new FrameStats();
    public static final ModTimer MOD_TIMER = new ModTimer();
    public static volatile Quality Q = Quality.of(Quality.Level.HIGH);
    private static long lastPerfFrameNanos;
    private static int autoChatTicks;
    private static int autoChatDelayTicks = 700;
    private static int autoChatMessageIndex;
    private static final java.util.Random AUTO_CHAT_RANDOM = new java.util.Random();
    private static final Set<String> FAILED_FEATURES = ConcurrentHashMap.newKeySet();

    /** Isolates a failing visual subsystem so it cannot repeatedly crash the client loop. */
    private static void runSafely(String feature, Runnable action) {
        if (FAILED_FEATURES.contains(feature)) return;
        try {
            action.run();
        } catch (RuntimeException | LinkageError failure) {
            if (FAILED_FEATURES.add(feature)) {
                LOGGER.error("NextVisuals disabled '" + feature + "' for this client session after an internal error.", failure);
            }
        }
    }

    @Override
    public void onInitializeClient() {
        runSafely("settings load", VisualFeatureSettings::load);
        PERF_GOV.setPreset(QualityGovernor.Preset.values()[Math.max(0, Math.min(4, VisualFeatureSettings.performancePreset))]);
        PERF_GOV.setTargetFps(VisualFeatureSettings.performanceTargetFps);
        Q = PERF_GOV.quality();
        HudDraw.gradientStep = Q.gradientStep;
        runSafely("reference model initialization", ReferenceModelPack::initialize);
        runSafely("hit particle factory registration", NextVisualsParticleEffects::registerFactories);
        WorldRenderEvents.AFTER_ENTITIES.register(context -> {
            MOD_TIMER.begin(System.nanoTime());
            try {
                runSafely("world rendering", () -> NextVisualsWorldEffects.render(context));
                runSafely("human-bot rendering", () -> HumanBotClient.render(context));
            } finally { MOD_TIMER.end(System.nanoTime()); }
        });
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) ->
                runSafely("cosmetic layer registration", () -> {
                    if (renderer instanceof net.minecraft.client.renderer.entity.player.AvatarRenderer<?> avatarRenderer) {
                        helper.register(new ChinHatLayer(avatarRenderer));
                        helper.register(new NextVisualsCapeLayer(avatarRenderer, context.bakeLayer(ModelLayers.PLAYER_CAPE)));
                    }
                }));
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
                    runSafely("hit particle burst", () -> NextVisualsParticleEffects.spawnHitBurst(level, entity, critical));
                }
                if (VisualFeatureSettings.enabled("Hit Sound")) runSafely("hit sound", () -> playHitSound(client));
            }
            return InteractionResult.PASS;
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (OPEN_MENU.consumeClick()) runSafely("menu open", () -> client.setScreen(new NextVisualsMenuScreen(null)));
            while (TOGGLE_HUMAN_BOT.consumeClick()) runSafely("human-bot toggle", () -> HumanBotClient.toggle(client));
            runSafely("human-bot tick", () -> HumanBotClient.tick(client));
            while (CYCLE_PERF.consumeClick()) runSafely("performance preset hotkey", () -> {
                VisualFeatureSettings.performancePreset = (VisualFeatureSettings.performancePreset + 1) % 5;
                PERF_GOV.setPreset(QualityGovernor.Preset.values()[VisualFeatureSettings.performancePreset]);
                Q = PERF_GOV.quality(); HudDraw.gradientStep = Q.gradientStep; VisualFeatureSettings.save();
                if (client.player != null) client.player.displayClientMessage(Component.literal("Performance: " + PERF_GOV.preset()), true);
            });
            while (CYCLE_TARGET_FPS.consumeClick()) runSafely("target FPS hotkey", () -> {
                int[] rates = {60, 90, 120, 144};
                int at = 0; for (int i=0;i<rates.length;i++) if (rates[i] == VisualFeatureSettings.performanceTargetFps) at = i;
                VisualFeatureSettings.performanceTargetFps = rates[(at + 1) % rates.length];
                PERF_GOV.setTargetFps(VisualFeatureSettings.performanceTargetFps); VisualFeatureSettings.save();
                if (client.player != null) client.player.displayClientMessage(Component.literal("Perf target: " + VisualFeatureSettings.performanceTargetFps + " FPS"), true);
            });
            while (TOGGLE_INVENTORY.consumeClick()) runSafely("inventory HUD hotkey", () -> {
                boolean enabled = !VisualFeatureSettings.enabled("Inventory HUD");
                VisualFeatureSettings.setEnabled("Inventory HUD", enabled);
                VisualFeatureSettings.save();
                if (client.player != null) client.player.displayClientMessage(
                        Component.literal("Inventory HUD: " + (enabled ? "ON" : "OFF")), true);
            });
            runSafely("loadout apply tick", LoadoutInventoryPanel::tickApply);
            runSafely("auto chat tick", () -> tickAutoChat(client));
            runSafely("free look tick", () -> tickFreeLook(client));
            runSafely("visual state tick", () -> tickVisuals(client));
        });
        HudElementRegistry.addFirst(Identifier.fromNamespaceAndPath(MOD_ID, "visual_overlays"),
                (graphics, deltaTracker) -> {
                    runSafely("performance frame tracking", NextVisualsClient::perfFrame);
                    MOD_TIMER.begin(System.nanoTime());
                    try {
                        runSafely("screen ambience", () -> renderAmbience(graphics));
                        runSafely("HUD rendering", () -> HudV4Renderer.render(graphics, false));
                        if (VisualFeatureSettings.enabled("Perf Debug")) {
                            runSafely("performance HUD", () -> dev.nextvisuals.perf.PerfOverlay.render(
                                    new dev.nextvisuals.hud.GuiGraphicsCanvas(graphics, Minecraft.getInstance().font),
                                    PERF_STATS, PERF_GOV, 8, 34));
                        }
                    } finally { MOD_TIMER.end(System.nanoTime()); }
                });
        LOGGER.info("NextVisuals initialized. Local cosmetics, reconstructed visuals and custom render layers registered.");
    }

    private static void tickAutoChat(Minecraft client) {
        if (!VisualFeatureSettings.autoChatEnabled || client.player == null || client.level == null
                || client.getConnection() == null) {
            autoChatTicks = 0;
            return;
        }
        // Auto Chat intentionally continues while GUIs are open (chests, inventory, etc.).
        if (++autoChatTicks < autoChatDelayTicks) return;
        autoChatTicks = 0;

        String[] configured = VisualFeatureSettings.autoChatMessages;
        int checked = 0;
        while (checked < configured.length) {
            String message = configured[Math.floorMod(autoChatMessageIndex++, configured.length)].trim();
            checked++;
            if (message.isEmpty()) continue;
            if (message.startsWith("/")) client.getConnection().sendCommand(message.substring(1));
            else client.getConnection().sendChat(message);
            int min = Math.max(10, VisualFeatureSettings.autoChatMinSeconds);
            int max = Math.max(min, VisualFeatureSettings.autoChatMaxSeconds);
            autoChatDelayTicks = (min + AUTO_CHAT_RANDOM.nextInt(max - min + 1)) * 20;
            return;
        }
        // No non-empty messages configured: stay idle without repeatedly checking.
        autoChatDelayTicks = 20 * 10;
    }

    public static void perfFrame() {
        long now = System.nanoTime();
        if (lastPerfFrameNanos != 0L) {
            double frameMs = (now - lastPerfFrameNanos) / 1e6;
            PERF_STATS.add(frameMs);
            PERF_GOV.frame(frameMs, MOD_TIMER.takeMs(), now);
        }
        lastPerfFrameNanos = now;
        Q = PERF_GOV.quality();
        HudDraw.gradientStep = Q.gradientStep;
    }

    private static void tickFreeLook(Minecraft mc) {
        var player = mc.player;
        boolean allowed = player != null && mc.level != null && mc.screen == null && player.isAlive();
        float playerYaw = player != null ? player.getYRot() : 0.0f;
        float playerPitch = player != null ? player.getXRot() : 0.0f;

        FREELOOK.setSmoothReturn(VisualFeatureSettings.enabled("FreeLook Smooth Return"));
        FreeLookController.Event event = FREELOOK.update(
                VisualFeatureSettings.enabled("FreeLook"),
                FreeLookController.Mode.TOGGLE,
                FREELOOK_KEY.isDown(),
                allowed,
                playerYaw,
                playerPitch,
                mc.options.getCameraType().ordinal(),
                FreeLookController.THIRD_BACK);

        if (event == FreeLookController.Event.BEGIN) {
            mc.options.setCameraType(CameraType.values()[FREELOOK.perspectiveToApply()]);
            if (player != null) player.displayClientMessage(Component.literal("FreeLook: ON"), true);
        } else if (event == FreeLookController.Event.END) {
            mc.options.setCameraType(CameraType.values()[FREELOOK.perspectiveToRestore()]);
            if (player != null && allowed) player.displayClientMessage(Component.literal("FreeLook: OFF"), true);
        }

        FREELOOK.look().tick(0.05f, playerYaw, playerPitch);
    }

    private static void tickVisuals(Minecraft client) {
        if (client.player == null || client.level == null) {
            clearTargetEsp();
            clearCombatTarget();
            clearKillBurstTarget();
            clearCombatTarget();
            NextVisualsParticleEffects.resetActiveParticles();
            NextVisualsWorldEffects.reset();
            wasOnGround = true;
            return;
        }

        var player = client.player;
        ClientLevel level = client.level;
        boolean worldChanged = NextVisualsWorldEffects.tick(client);
        if (worldChanged) {
            wasOnGround = player.onGround();
            clearKillBurstTarget();
            NextVisualsParticleEffects.resetActiveParticles();
        }

        // Track landings even while a GUI is open. Otherwise the ground-state
        // transition is missed and a stale landing ring can appear when the GUI closes.
        boolean onGround = player.onGround();
        if (VisualFeatureSettings.jumpCircles && !wasOnGround && onGround) {
            NextVisualsWorldEffects.addLandingRing(
                    player.getX(), player.getY() + 0.012, player.getZ(),
                    VisualFeatureSettings.jumpCirclesStyle
            );
        }
        if (!VisualFeatureSettings.jumpCircles) NextVisualsWorldEffects.clearLandingRings();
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
            NextVisualsWorldEffects.addKillBurst(center.x, center.y, center.z, killBurstTarget.getY());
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
            NextVisualsWorldEffects.setBlockHighlight(null);
            return;
        }

        var pos = hit.getBlockPos();
        var state = client.level.getBlockState(pos);
        if (state.isAir()) {
            NextVisualsWorldEffects.setBlockHighlight(null);
            return;
        }

        var shape = state.getShape(client.level, pos);
        if (shape.isEmpty()) shape = state.getCollisionShape(client.level, pos);
        if (shape.isEmpty()) {
            NextVisualsWorldEffects.setBlockHighlight(null);
            return;
        }

        var bounds = shape.bounds().move(pos.getX(), pos.getY(), pos.getZ());
        // Keep the actual voxel-shape bounds here; renderBlockHighlight expands them outward.
        double minX = bounds.minX, minY = bounds.minY, minZ = bounds.minZ;
        double maxX = bounds.maxX, maxY = bounds.maxY, maxZ = bounds.maxZ;
        if (maxX <= minX || maxY <= minY || maxZ <= minZ) {
            NextVisualsWorldEffects.setBlockHighlight(null);
            return;
        }

        NextVisualsWorldEffects.setBlockHighlight(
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

    public static void onHumanBotHit(Entity dummy, boolean critical, boolean killed) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.level == null || dummy == null) return;
        combatTarget = dummy;
        combatTargetTicks = 120;
        recentTarget = dummy;
        recentTargetTicks = VisualFeatureSettings.targetEspDurationSeconds * 20;
        targetEspTarget = dummy;
        if (VisualFeatureSettings.particles) {
            runSafely("human-bot hit particles", () -> NextVisualsParticleEffects.spawnHitBurst(client.level, dummy, critical));
        }
        if (VisualFeatureSettings.enabled("Hit Sound")) runSafely("human-bot hit sound", () -> playHitSound(client));
        if (killed && VisualFeatureSettings.enabled("Kill Effect")) {
            double centerY = dummy.getY() + dummy.getBbHeight() * 0.5;
            NextVisualsWorldEffects.addKillBurst(dummy.getX(), centerY, dummy.getZ(), dummy.getY());
        }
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
                || Minecraft.getInstance().player == null) {
            TARGET_PANEL.reset();
            return;
        }

        Minecraft client = Minecraft.getInstance();
        if (!(targetEspTarget instanceof net.minecraft.world.entity.LivingEntity living)) {
            TARGET_PANEL.reset();
            return;
        }

        dev.nextvisuals.hud.NeonTargetPanel.Info info =
                new dev.nextvisuals.hud.NeonTargetPanel.Info();
        if (living instanceof Player player && player.isInvisible()) {
            TARGET_PANEL.reset();
            return;
        }

        info.id = living.getId();
        info.name = living.getDisplayName().getString();
        info.health = living.getHealth();
        info.maxHealth = living.getMaxHealth();
        info.absorption = living.getAbsorptionAmount();
        info.armor = living.getArmorValue();
        info.distance = client.player.distanceTo(living);
        info.showDistance = VisualFeatureSettings.targetEspShowDistance;

        TARGET_PANEL.render(new dev.nextvisuals.hud.GuiGraphicsCanvas(graphics, client.font), info,
                hudPosition(VisualFeatureSettings.targetPanelPositionX, client.getWindow().getGuiScaledWidth() / 2, client.getWindow().getGuiScaledWidth()),
                hudPosition(VisualFeatureSettings.targetPanelPositionY, client.getWindow().getGuiScaledHeight() - 74, client.getWindow().getGuiScaledHeight()),
                System.nanoTime(), 1.0f);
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

        // Preserve the existing optional background setting; the core renderer itself stays transparent.
        if (VisualFeatureSettings.enabled("Watermark Background")) {
            String fpsText = fps + " FPS";
            String pingText = ping + " ms";
            int textWidth = client.font.width("NEXTVISUALS") + client.font.width(" · ")
                    + client.font.width(fpsText) + client.font.width(" · ") + client.font.width(pingText);
            int barWidth = textWidth + 24;
            int centerX = hudPosition(VisualFeatureSettings.watermarkPositionX, client.getWindow().getGuiScaledWidth() / 2, client.getWindow().getGuiScaledWidth());
            int watermarkY = hudPosition(VisualFeatureSettings.watermarkPositionY, 9, client.getWindow().getGuiScaledHeight());
            int left = centerX - barWidth / 2 - 7;
            int top = watermarkY - 3;
            int right = left + barWidth + 14;
            int bottom = watermarkY + 25;
            graphics.fill(left - 1, top - 1, right + 1, bottom + 1, 0x805B21A8);
            graphics.fill(left, top, right, bottom, 0xB30D0918);
            graphics.fill(left + 3, top, right - 3, top + 1, 0xA8555ACF);
        }

        dev.nextvisuals.hud.NeonWatermark.render(
                new dev.nextvisuals.hud.GuiGraphicsCanvas(graphics, client.font),
                fps, ping.equals("--") ? -1 : Integer.parseInt(ping), System.nanoTime(),
                hudPosition(VisualFeatureSettings.watermarkPositionX, client.getWindow().getGuiScaledWidth() / 2, client.getWindow().getGuiScaledWidth()),
                hudPosition(VisualFeatureSettings.watermarkPositionY, 9, client.getWindow().getGuiScaledHeight()));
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

    private static int hudPosition(int configured, int fallback, int screenSize) {
        if (configured < 0) return fallback;
        return Math.max(0, Math.min(Math.max(0, screenSize - 1), configured));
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

    public static Entity currentHudTarget() { return targetEspTarget; }

    public static void notifyToggle(String feature, boolean enabled) {
        Minecraft client = Minecraft.getInstance();
        if (client.player != null) {
            client.player.displayClientMessage(
                    Component.literal(feature + (enabled ? " enabled" : " disabled")), true);
        }
    }

}
