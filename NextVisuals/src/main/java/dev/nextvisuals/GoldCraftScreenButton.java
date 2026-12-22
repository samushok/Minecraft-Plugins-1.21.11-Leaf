package dev.nextvisuals;

import dev.nextvisuals.mixin.ScreenAccessorMixin;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.network.chat.Component;

/** Adds the gold-block automation control beside the crafting-table window. */
public final class GoldCraftScreenButton {
    private GoldCraftScreenButton() {}

    public static void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (!(screen instanceof CraftingScreen)) return;
            Button button = Button.builder(label(), pressed -> {
                GoldBlockCraftController.toggle(client);
                pressed.setMessage(label());
            }).bounds(Math.min(scaledWidth - 118, scaledWidth / 2 + 90),
                    Math.max(8, scaledHeight / 2 - 82), 112, 20).build();
            ((ScreenAccessorMixin) screen).nextvisuals$addRenderableWidget(button);
        });
    }

    private static Component label() {
        return Component.literal(GoldBlockCraftController.isActive()
                ? "STOP GOLD CRAFT" : "AUTO GOLD CRAFT");
    }
}
