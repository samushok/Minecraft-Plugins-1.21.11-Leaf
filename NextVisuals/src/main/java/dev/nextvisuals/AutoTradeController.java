package dev.nextvisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Deposits emeralds into merchant payment slot 0. It never selects or completes a trade. */
public final class AutoTradeController {
    private static int sourceSlot = -1;
    private static int stage;
    private static int waitTicks;
    private static int menuId = -1;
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
            reset();
            menuId = menu.containerId;
        }
        if (waitTicks > 0) {
            waitTicks--;
            return;
        }

        ItemStack payment = menu.getSlot(0).getItem();
        if (!payment.isEmpty() && !payment.is(Items.EMERALD)) {
            setStatus(client, "PAYMENT SLOT HAS A DIFFERENT ITEM");
            return;
        }

        if (stage == 1) {
            if (!menu.getCarried().isEmpty()) {
                if (!menu.getCarried().is(Items.EMERALD)) {
                    setStatus(client, "CURSOR HAS A DIFFERENT ITEM — RETURN IT MANUALLY");
                    reset();
                    return;
                }
                click(client, menu, 0, 0);
                stage = 2;
                waitTicks = 2;
                return;
            }
            stage = 0;
            sourceSlot = -1;
            waitTicks = 1;
            return;
        }

        if (stage == 2) {
            if (!menu.getCarried().isEmpty()) {
                click(client, menu, sourceSlot, 0);
                waitTicks = 2;
                return;
            }
            stage = 0;
            sourceSlot = -1;
            waitTicks = 1;
            return;
        }

        if (payment.getCount() >= payment.getMaxStackSize()) {
            setStatus(client, "EMERALD SLOT FULL — CHOOSE A TRADE YOURSELF");
            return;
        }
        sourceSlot = findEmeraldSlot(menu);
        if (sourceSlot < 0) {
            setStatus(client, payment.isEmpty()
                    ? "WAITING FOR EMERALDS IN INVENTORY"
                    : "EMERALDS LOADED — CHOOSE A TRADE YOURSELF");
            return;
        }

        click(client, menu, sourceSlot, 0);
        stage = 1;
        waitTicks = 2;
        setStatus(client, "LOADING EMERALDS — TRADE IS MANUAL");
    }

    private static int findEmeraldSlot(MerchantMenu menu) {
        for (int slot = 3; slot < menu.slots.size(); slot++) {
            if (menu.getSlot(slot).getItem().is(Items.EMERALD)) return slot;
        }
        return -1;
    }

    private static void click(Minecraft client, MerchantMenu menu, int slot, int button) {
        client.gameMode.handleInventoryMouseClick(menu.containerId, slot, button,
                ClickType.PICKUP, client.player);
    }

    private static void setStatus(Minecraft client, String message) {
        if (message.equals(lastStatus)) return;
        lastStatus = message;
        client.player.displayClientMessage(Component.literal("Auto Trade: " + message), true);
    }

    private static void reset() {
        sourceSlot = -1;
        stage = 0;
        waitTicks = 0;
        menuId = -1;
        lastStatus = "";
    }
}
