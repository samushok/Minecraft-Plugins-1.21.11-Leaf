package dev.nextvisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Repeatedly fills all nine crafting cells and quick-moves every result. */
public final class GoldBlockCraftController {
    private static boolean active;
    private static int containerId = -1;
    private static int waitTicks;
    private static int syncWait;
    private static String lastStatus = "";

    private GoldBlockCraftController() {}
    public static boolean isActive() { return active; }

    public static void toggle(Minecraft client) {
        if (active) { stop(client, "STOPPED"); return; }
        if (client.player == null || client.gameMode == null
                || !(client.player.containerMenu instanceof CraftingMenu menu)) return;
        if (!menu.getCarried().isEmpty() || !gridIsEmpty(menu)) {
            status(client, "EMPTY CURSOR AND 3x3 GRID FIRST");
            return;
        }
        int total = countGold(menu);
        if (total < 9) {
            status(client, "NEED 9+ GOLD INGOTS — FOUND " + total);
            return;
        }
        active = true;
        containerId = menu.containerId;
        waitTicks = 0;
        syncWait = 0;
        status(client, "ON — CRAFTING ALL AVAILABLE GOLD");
    }

    public static void tick(Minecraft client) {
        if (!active) return;
        if (client.player == null || client.gameMode == null
                || !(client.player.containerMenu instanceof CraftingMenu menu)
                || menu.containerId != containerId) {
            stop(client, "CRAFTING TABLE CLOSED");
            return;
        }
        if (waitTicks > 0) { waitTicks--; return; }

        if (gridIsEmpty(menu)) {
            int total = countGold(menu);
            if (total < 9) {
                stop(client, "DONE — CRAFTED ALL FULL SETS");
                return;
            }
            // Each recipe cell receives one ingot. The remaining stack is
            // returned to its original inventory slot immediately.
            for (int cell = 1; cell <= 9; cell++) {
                int source = findGold(menu);
                if (source < 0) {
                    stop(client, "GOLD INVENTORY CHANGED — STOPPED");
                    return;
                }
                click(client, menu, source, 0);
                click(client, menu, cell, 1);
                click(client, menu, source, 0);
                if (!menu.getCarried().isEmpty()) {
                    stop(client, "CURSOR NOT EMPTY — STOPPED SAFELY");
                    return;
                }
            }
            waitTicks = 2;
            syncWait = 0;
            return;
        }

        if (menu.getSlot(0).getItem().is(Items.GOLD_BLOCK)) {
            click(client, menu, 0, 0);
            waitTicks = 2;
            syncWait = 0;
            return;
        }

        if (++syncWait > 20) stop(client, "CRAFT RESULT DID NOT APPEAR");
        else waitTicks = 1;
    }

    private static int countGold(CraftingMenu menu) {
        int count = 0;
        for (int i = 10; i < menu.slots.size(); i++) {
            ItemStack stack = menu.getSlot(i).getItem();
            if (stack.is(Items.GOLD_INGOT)) count += stack.getCount();
        }
        return count;
    }
    private static boolean gridIsEmpty(CraftingMenu menu) {
        for (int i = 1; i <= 9; i++)
            if (!menu.getSlot(i).getItem().isEmpty()) return false;
        return true;
    }
    private static int findGold(CraftingMenu menu) {
        for (int i = 10; i < menu.slots.size(); i++)
            if (menu.getSlot(i).getItem().is(Items.GOLD_INGOT)) return i;
        return -1;
    }
    private static void click(Minecraft client, CraftingMenu menu, int slot, int button) {
        client.gameMode.handleInventoryMouseClick(menu.containerId, slot, button,
                ClickType.PICKUP, client.player);
    }
    private static void status(Minecraft client, String message) {
        if (message.equals(lastStatus)) return;
        lastStatus = message;
        if (client.player != null)
            client.player.displayClientMessage(Component.literal("Gold Craft: " + message), true);
    }
    private static void stop(Minecraft client, String reason) {
        active = false;
        containerId = -1;
        waitTicks = 0;
        syncWait = 0;
        status(client, reason);
    }
}