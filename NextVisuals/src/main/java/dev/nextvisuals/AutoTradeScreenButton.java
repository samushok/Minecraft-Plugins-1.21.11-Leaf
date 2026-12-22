package dev.nextvisuals;

import dev.nextvisuals.mixin.ScreenAccessorMixin;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.network.chat.Component;

/** Adds a dedicated Auto Trade toggle beside the merchant window, not in an inventory slot. */
public final class AutoTradeScreenButton {
    private AutoTradeScreenButton() {}

    public static void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (!(screen instanceof MerchantScreen)) return;
            Button button = Button.builder(label(), pressed -> {
                boolean enabled = !VisualFeatureSettings.enabled("Auto Trade");
                VisualFeatureSettings.setEnabled("Auto Trade", enabled);
                VisualFeatureSettings.save();
                pressed.setMessage(label());
                if (client.player != null) {
                    client.player.displayClientMessage(Component.literal(
                            "Auto Trade: " + (enabled ? "ON — EMERALDS ONLY" : "OFF")), true);
                }
            }).bounds(Math.min(scaledWidth - 106, scaledWidth / 2 + 145),
                    Math.max(8, scaledHeight / 2 - 82), 100, 20).build();
            ((ScreenAccessorMixin) screen).nextvisuals$addRenderableWidget(button);
        });
    }

    private static Component label() {
        return Component.literal("AUTO TRADE: "
                + (VisualFeatureSettings.enabled("Auto Trade") ? "ON" : "OFF"));
    }
}
