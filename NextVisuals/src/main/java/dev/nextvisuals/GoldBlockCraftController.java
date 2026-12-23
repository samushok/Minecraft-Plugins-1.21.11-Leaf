package dev.nextvisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Fills the 3x3 crafting grid with all available gold ingots; never takes the result. */
public final class GoldBlockCraftController {
    private static boolean active;
    private static int containerId = -1;
    private static int sourceSlot = -1;
    private static int nextCell = 1;
    private static int waitTicks;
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
        if (total == 0) {
            status(client, "NO GOLD INGOTS FOUND");
            return;
        }
        active = true;
        containerId = menu.containerId;
        sourceSlot = -1;
        nextCell = 1;
        waitTicks = 0;
        status(client, "ON — FILLING ALL 9 CRAFTING SLOTS");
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

        if (menu.getCarried().isEmpty()) {
            sourceSlot = findGold(menu);
            if (sourceSlot < 0) {
                stop(client, "DONE — ALL GOLD PLACED; TAKE RESULT MANUALLY");
                return;
            }
            click(client, menu, sourceSlot, 0);
            waitTicks = 1;
            return;
        }

        // Spread one ingot into each available cell per pass. The output slot
        // is deliberately never clicked: the player takes the result manually.
        for (int checked = 0; checked < 9 && !menu.getCarried().isEmpty(); checked++) {
            int cell = nextCell;
            nextCell = nextCell == 9 ? 1 : nextCell + 1;
            ItemStack inCell = menu.getSlot(cell).getItem();
            if ((inCell.isEmpty() || inCell.is(Items.GOLD_INGOT))
                    && inCell.getCount() < 64
                    && menu.getSlot(cell).mayPlace(menu.getCarried())) {
                click(client, menu, cell, 1);
            }
        }

        if (menu.getCarried().isEmpty()) {
            sourceSlot = -1;
        } else if (!hasRoomForGold(menu)) {
            // Put any remainder back into the inventory slot it came from.
            if (sourceSlot >= 0 && menu.getSlot(sourceSlot).getItem().isEmpty()) {
                click(client, menu, sourceSlot, 0);
                stop(client, "GRID FULL — REMAINING GOLD LEFT IN INVENTORY");
                return;
            } else {
                stop(client, "GRID FULL — CURSOR NEEDS ATTENTION");
                return;
            }
        }
        waitTicks = 1;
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
    private static boolean hasRoomForGold(CraftingMenu menu) {
        for (int i = 1; i <= 9; i++) {
            ItemStack stack = menu.getSlot(i).getItem();
            if ((stack.isEmpty() || stack.is(Items.GOLD_INGOT)) && stack.getCount() < 64)
                return true;
        }
        return false;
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
        sourceSlot = -1;
        waitTicks = 0;
        status(client, reason);
    }
}
