package dev.nextvisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.Items;

/** Automatically shift-moves emeralds into the merchant payment inputs only. */
public final class AutoTradeController {
    private static int menuId = -1;
    private static int waitTicks;
    private static String lastStatus = "";

    private AutoTradeController() {}

    public static void tick(Minecraft client) {
        if (client.player == null || client.gameMode == null
                || !(client.player.containerMenu instanceof MerchantMenu menu)
                || !VisualFeatureSettings.enabled("Auto Trade")) {
            reset();
            return;
        }
        if (menuId != menu.containerId) {
            menuId = menu.containerId;
            waitTicks = 0;
            lastStatus = "";
        }
        if (waitTicks > 0) { waitTicks--; return; }

        // Merchant input slots are 0 and 1; slot 2 is the output and is never clicked.
        for (int input = 0; input <= 1; input++) {
            var stack = menu.getSlot(input).getItem();
            if (!stack.isEmpty() && !stack.is(Items.EMERALD)) {
                setStatus(client, "PAYMENT INPUT CONTAINS A DIFFERENT ITEM");
                return;
            }
        }

        int source = findEmeraldSlot(menu);
        if (source < 0) {
            setStatus(client, "NO EMERALDS LEFT IN INVENTORY");
            return;
        }

        // MerchantMenu's QUICK_MOVE routes inventory stacks to its payment inputs.
        // Repeat on subsequent ticks until all available emeralds have been moved.
        client.gameMode.handleInventoryMouseClick(menu.containerId, source, 0,
                ClickType.QUICK_MOVE, client.player);
        waitTicks = 1;
        setStatus(client, "MOVING EMERALDS INTO PAYMENT INPUTS");
    }

    private static int findEmeraldSlot(MerchantMenu menu) {
        for (int slot = 3; slot < menu.slots.size(); slot++)
            if (menu.getSlot(slot).getItem().is(Items.EMERALD)) return slot;
        return -1;
    }
    private static void setStatus(Minecraft client, String message) {
        if (message.equals(lastStatus)) return;
        lastStatus = message;
        client.player.displayClientMessage(Component.literal("Auto Trade: " + message), true);
    }
    private static void reset() {
        menuId = -1;
        waitTicks = 0;
        lastStatus = "";
    }
}
