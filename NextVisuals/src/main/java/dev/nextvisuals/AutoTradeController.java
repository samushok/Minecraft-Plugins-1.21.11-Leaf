package dev.nextvisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.Items;

/**
 * Shift-moves emeralds into the merchant's first payment slot.
 * Never clicks the offer selector or the result/complete-trade slot.
 */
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

        var payment = menu.getSlot(0).getItem();
        if (!payment.isEmpty() && !payment.is(Items.EMERALD)) {
            setStatus(client, "PAYMENT SLOT HAS A DIFFERENT ITEM");
            return;
        }
        if (payment.getCount() >= payment.getMaxStackSize()) {
            setStatus(client, "PAYMENT SLOT FULL — TRADE REMAINS MANUAL");
            return;
        }

        int source = findEmeraldSlot(menu);
        if (source < 0) {
            setStatus(client, payment.isEmpty()
                    ? "WAITING FOR EMERALDS IN INVENTORY"
                    : "EMERALDS LOADED — CHOOSE A TRADE YOURSELF");
            return;
        }

        // QUICK_MOVE routes the stack through MerchantMenu's input-slot logic;
        // no client cursor pickup/drop sequence is used.
        client.gameMode.handleInventoryMouseClick(menu.containerId, source, 0,
                ClickType.QUICK_MOVE, client.player);
        waitTicks = 2;
        setStatus(client, "LOADING PAYMENT SLOT — TRADE IS MANUAL");
    }

    private static int findEmeraldSlot(MerchantMenu menu) {
        for (int slot = 3; slot < menu.slots.size(); slot++) {
            if (menu.getSlot(slot).getItem().is(Items.EMERALD)) return slot;
        }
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
