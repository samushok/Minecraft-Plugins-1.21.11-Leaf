package dev.nextvisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Fills the complete 3x3 recipe in one client tick and crafts continuously. */
public final class GoldBlockCraftController {
    private static boolean active;
    private static int containerId = -1;
    private static int phase;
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
            status(client, "CLEAR CURSOR AND 3x3 GRID FIRST");
            return;
        }
        if (countGoldInInventory(menu) < 9) {
            status(client, "NEED AT LEAST 9 GOLD INGOTS");
            return;
        }
        active = true;
        containerId = menu.containerId;
        phase = 0;
        waitTicks = 0;
        syncWait = 0;
        status(client, "AUTO CRAFT ON — BATCH MODE");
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

        if (phase == 0) {
            if (countGoldInInventory(menu) < 9) {
                stop(client, gridIsEmpty(menu)
                        ? "FINISHED — NO MORE COMPLETE BLOCKS"
                        : "NOT ENOUGH GOLD FOR NEXT RECIPE");
                return;
            }
            if (!gridIsEmpty(menu)) {
                stop(client, "GRID WAS MODIFIED — STOPPED SAFELY");
                return;
            }

            // Fill all nine cells immediately. Each triplet puts exactly one
            // ingot in a cell and returns the remainder to its source slot.
            for (int cell = 1; cell <= 9; cell++) {
                int source = findGoldSlot(menu);
                if (source < 0 || !menu.getSlot(cell).getItem().isEmpty()) {
                    stop(client, "GOLD STACK CHANGED — STOPPED SAFELY");
                    return;
                }
                click(client, menu, source, 0, ClickType.PICKUP);
                click(client, menu, cell, 1, ClickType.PICKUP);
                click(client, menu, source, 0, ClickType.PICKUP);
                if (!menu.getCarried().isEmpty()) {
                    stop(client, "CURSOR DID NOT CLEAR — STOPPED SAFELY");
                    return;
                }
            }
            phase = 1;
            waitTicks = 1;
            return;
        }

        if (menu.getSlot(0).getItem().is(Items.GOLD_BLOCK)) {
            click(client, menu, 0, 0, ClickType.QUICK_MOVE);
            phase = 0;
            waitTicks = 1;
            syncWait = 0;
            return;
        }
        if (++syncWait > 10) stop(client, "CRAFT RESULT NOT SYNCED — STOPPED");
        else waitTicks = 1;
    }

    private static int countGoldInInventory(CraftingMenu menu) {
        int count = 0;
        for (int i = 10; i < menu.slots.size(); i++) {
            ItemStack stack = menu.getSlot(i).getItem();
            if (stack.is(Items.GOLD_INGOT)) count += stack.getCount();
        }
        return count;
    }
    private static boolean gridIsEmpty(CraftingMenu menu) {
        for (int slot = 1; slot <= 9; slot++)
            if (!menu.getSlot(slot).getItem().isEmpty()) return false;
        return true;
    }
    private static int findGoldSlot(CraftingMenu menu) {
        for (int i = 10; i < menu.slots.size(); i++)
            if (menu.getSlot(i).getItem().is(Items.GOLD_INGOT)) return i;
        return -1;
    }
    private static void click(Minecraft client, CraftingMenu menu, int slot, int button, ClickType type) {
        client.gameMode.handleInventoryMouseClick(menu.containerId, slot, button, type, client.player);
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
        phase = 0;
        waitTicks = 0;
        syncWait = 0;
        status(client, reason);
    }
}
