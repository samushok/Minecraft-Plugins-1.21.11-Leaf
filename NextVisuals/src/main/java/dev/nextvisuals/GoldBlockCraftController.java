package dev.nextvisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Crafts gold blocks in batches of nine, returning the temporary cursor stack immediately. */
public final class GoldBlockCraftController {
    private static boolean active;
    private static int containerId = -1;
    private static int nextCell = 1;
    private static int waitTicks;
    private static int resultWaitTicks;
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
        nextCell = 1;
        waitTicks = 0;
        resultWaitTicks = 0;
        status(client, "AUTO CRAFT ACTIVE — CURSOR CLEARED AFTER EACH INGOT");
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

        if (nextCell <= 9) {
            int source = findGoldSlot(menu);
            if (source < 0) {
                if (nextCell == 1) stop(client, "FINISHED — ALL COMPLETE BLOCKS CRAFTED");
                else stop(client, "NOT ENOUGH GOLD FOR A COMPLETE 9-INGOT RECIPE");
                return;
            }
            if (!menu.getSlot(nextCell).getItem().isEmpty()) {
                stop(client, "GRID WAS MODIFIED — STOPPED SAFELY");
                return;
            }

            // One ingot is right-clicked into the next empty cell. The remainder is
            // returned to its original inventory slot in the same client tick.
            click(client, menu, source, 0, ClickType.PICKUP);
            click(client, menu, nextCell, 1, ClickType.PICKUP);
            click(client, menu, source, 0, ClickType.PICKUP);
            if (!menu.getCarried().isEmpty()) {
                stop(client, "COULD NOT CLEAR TEMPORARY CURSOR — STOPPED SAFELY");
                return;
            }
            nextCell++;
            waitTicks = 1;
            return;
        }

        if (menu.getSlot(0).getItem().is(Items.GOLD_BLOCK)) {
            click(client, menu, 0, 0, ClickType.QUICK_MOVE);
            nextCell = 1;
            resultWaitTicks = 0;
            waitTicks = 6;
            status(client, "CRAFTING — NEXT BLOCK IN ABOUT 0.3 SEC");
            return;
        }
        if (++resultWaitTicks > 20) stop(client, "CRAFT RESULT DID NOT SYNC — CHECK GRID");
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
        for (int slot = 1; slot <= 9; slot++) if (!menu.getSlot(slot).getItem().isEmpty()) return false;
        return true;
    }

    private static int findGoldSlot(CraftingMenu menu) {
        for (int i = 10; i < menu.slots.size(); i++) {
            if (menu.getSlot(i).getItem().is(Items.GOLD_INGOT)) return i;
        }
        return -1;
    }

    private static void click(Minecraft client, CraftingMenu menu, int slot, int button, ClickType type) {
        client.gameMode.handleInventoryMouseClick(menu.containerId, slot, button, type, client.player);
    }

    private static void status(Minecraft client, String message) {
        if (message.equals(lastStatus)) return;
        lastStatus = message;
        if (client.player != null) client.player.displayClientMessage(Component.literal("Gold Craft: " + message), true);
    }

    private static void stop(Minecraft client, String reason) {
        active = false;
        containerId = -1;
        nextCell = 1;
        waitTicks = 0;
        resultWaitTicks = 0;
        status(client, reason);
    }
}
