package dev.nextvisuals;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import dev.nextvisuals.mixin.ScreenAccessorMixin;
import net.minecraft.network.chat.Component;

/** Adds the gold-block automation control directly to the crafting-table screen. */
public final class GoldCraftScreenButton {
    private GoldCraftScreenButton() {}

    public static void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (!(screen instanceof CraftingScreen)) return;
            Button button = Button.builder(Component.literal("CRAFT GOLD BLOCKS"), pressed -> {
                GoldBlockCraftController.toggle(client);
                pressed.setMessage(Component.literal(GoldBlockCraftController.isActive()
                        ? "STOP GOLD CRAFT" : "CRAFT GOLD BLOCKS"));
            }).bounds(scaledWidth / 2 + 34, scaledHeight / 2 + 48, 112, 20).build();
            ((ScreenAccessorMixin) screen).nextvisuals$addRenderableWidget(button);
        });
    }
}