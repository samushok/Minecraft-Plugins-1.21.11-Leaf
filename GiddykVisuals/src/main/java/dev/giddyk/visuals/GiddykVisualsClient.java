package dev.giddyk.visuals;

import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.EntityHitResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Locale;

public final class GiddykVisualsClient implements ClientModInitializer {
    public static final String MOD_ID = "giddyk_visuals";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath(MOD_ID, "main")
    );

    private static final KeyMapping OPEN_MENU = KeyBindingHelper.registerKeyBinding(
            new KeyMapping(
                    "key.giddyk_visuals.open_menu",
                    InputConstants.Type.KEYSYM,
                    GLFW.GLFW_KEY_RIGHT_CONTROL,
                    CATEGORY
            )
    );

    private static int ticks;
    private static boolean wasOnGround = true;

    @Override
    public void onInitializeClient() {
        VisualFeatureSettings.load();
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (OPEN_MENU.consumeClick()) {
                client.setScreen(new GiddykVisualsScreen());
            }
            tickVisuals(client);
        });

        HudElementRegistry.addLast(
                Identifier.fromNamespaceAndPath(MOD_ID, "target_info"),
                (graphics, deltaTracker) -> renderTargetInfo(graphics)
        );

        LOGGER.info("Giddyk Visuals initialized for Minecraft 1.21.11.");
    }

    private static void tickVisuals(Minecraft client) {
        if (client.player == null || client.level == null || client.screen != null) {
            return;
        }

        var player = client.player;
        var level = client.level;
        ticks++;

        if (VisualFeatureSettings.particles && ticks % 3 == 0) {
            double angle = ticks * 0.19;
            double radius = 0.48;
            level.addParticle(
                    ParticleTypes.END_ROD,
                    player.getX() + Math.cos(angle) * radius,
                    player.getY() + 0.65 + Math.sin(ticks * 0.08) * 0.08,
                    player.getZ() + Math.sin(angle) * radius,
                    0.0, 0.015, 0.0
            );
        }

        if (VisualFeatureSettings.trails && ticks % 2 == 0) {
            var movement = player.getDeltaMovement();
            double horizontalSpeedSquared = movement.x * movement.x + movement.z * movement.z;
            if (horizontalSpeedSquared > 0.0025) {
                level.addParticle(
                        ParticleTypes.ENCHANT,
                        player.getX() - movement.x * 1.35,
                        player.getY() + 0.18,
                        player.getZ() - movement.z * 1.35,
                        0.0, 0.025, 0.0
                );
            }
        }

        if (VisualFeatureSettings.ambience && ticks % 8 == 0) {
            double phase = ticks * 0.13;
            level.addParticle(
                    ParticleTypes.HAPPY_VILLAGER,
                    player.getX() + Math.sin(phase) * 1.35,
                    player.getY() + 0.8 + Math.cos(phase * 0.7) * 0.65,
                    player.getZ() + Math.cos(phase) * 1.35,
                    0.0, 0.012, 0.0
            );
        }

        if (VisualFeatureSettings.chinHat && ticks % 4 == 0) {
            double angle = ticks * 0.16;
            double radius = 0.34;
            level.addParticle(
                    ParticleTypes.END_ROD,
                    player.getX() + Math.cos(angle) * radius,
                    player.getY() + player.getBbHeight() + 0.16,
                    player.getZ() + Math.sin(angle) * radius,
                    0.0, 0.0, 0.0
            );
        }

        // Cape trail: a lightweight flying-only particle accent; no remote cape texture is installed.
        if (VisualFeatureSettings.capeTrail && player.isFallFlying() && ticks % 3 == 0) {
            var movement = player.getDeltaMovement();
            level.addParticle(
                    ParticleTypes.PORTAL,
                    player.getX() - movement.x * 1.4,
                    player.getY() + 0.95,
                    player.getZ() - movement.z * 1.4,
                    0.0, 0.01, 0.0
            );
        }

        boolean onGround = player.onGround();
        if (VisualFeatureSettings.jumpCircles && wasOnGround && !onGround
                && player.getDeltaMovement().y > 0.05) {
            for (int i = 0; i < 18; i++) {
                double angle = Math.PI * 2.0 * i / 18.0;
                double radius = 0.86;
                level.addParticle(
                        ParticleTypes.CRIT,
                        player.getX() + Math.cos(angle) * radius,
                        player.getY() + 0.06,
                        player.getZ() + Math.sin(angle) * radius,
                        0.0, 0.015, 0.0
                );
            }
        }
        wasOnGround = onGround;
    }

    private static void renderTargetInfo(net.minecraft.client.gui.GuiGraphics graphics) {
        if (!VisualFeatureSettings.targeting) {
            return;
        }

        Minecraft client = Minecraft.getInstance();
        if (client.player == null || !(client.hitResult instanceof EntityHitResult entityHit)) {
            return;
        }

        Entity target = entityHit.getEntity();
        double distance = client.player.distanceTo(target);
        String title = "TARGET  " + target.getName().getString();
        String subtitle = String.format(Locale.ROOT, "%.1f blocks", distance);

        int x = 10;
        int y = 12;
        int width = Math.max(client.font.width(title), client.font.width(subtitle));
        graphics.fill(x - 5, y - 4, x + width + 7, y + 29, 0xB8101422);
        graphics.fill(x - 5, y - 4, x - 2, y + 29, 0xFF71D8FF);
        graphics.drawString(client.font, title, x, y, 0xFFFFFFFF);
        graphics.drawString(client.font, subtitle, x, y + 13, 0xFF9ADFFF);
    }

    public static void notifyToggle(String feature, boolean enabled) {
        Minecraft client = Minecraft.getInstance();
        if (client.player != null) {
            client.player.displayClientMessage(
                    Component.literal(feature + (enabled ? " enabled" : " disabled")),
                    true
            );
        }
    }
}
