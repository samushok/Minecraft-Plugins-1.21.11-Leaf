package dev.nextvisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.Items;

/**
 * Crafts gold blocks through the regular crafting menu slots and normal
 * inventory click handling. One completed block is taken approximately once
 * per second. The player can stop it with the same crafting-screen button.
 */
public final class GoldBlockCraftController {
    private static boolean active;
    private static int waitTicks;
    private static int resultWaitTicks;
    private static int containerId = -1;
    private static Phase phase = Phase.FILL;
    private static String lastStatus = "";

    private enum Phase { FILL, RESULT }

    private GoldBlockCraftController() {}

    public static boolean isActive() { return active; }

    public static void toggle(Minecraft client) {
        if (active) {
            stop(client, "STOPPED");
            return;
        }
        if (client.player == null || !(client.player.containerMenu instanceof CraftingMenu)) {
            return;
        }
        active = true;
        waitTicks = 0;
        resultWaitTicks = 0;
        containerId = client.player.containerMenu.containerId;
        phase = Phase.FILL;
        status(client, "STARTED");
    }

    public static void tick(Minecraft client) {
        if (!active) return;
        if (client.player == null || client.gameMode == null
                || !(client.player.containerMenu instanceof CraftingMenu menu)
                || menu.containerId != containerId) {
            stop(client, "CRAFTING TABLE CLOSED");
            return;
        }

        if (waitTicks > 0) {
            waitTicks--;
            return;
        }

        if (phase == Phase.RESULT) {
            if (menu.getSlot(0).getItem().is(Items.GOLD_BLOCK)) {
                client.gameMode.handleInventoryMouseClick(menu.containerId, 0, 0,
                        ClickType.QUICK_MOVE, client.player);
                phase = Phase.FILL;
                waitTicks = 20;
                resultWaitTicks = 0;
                status(client, "CRAFTING — 1 BLOCK / SECOND");
                return;
            }
            if (++resultWaitTicks <= 10) {
                waitTicks = 1;
                return;
            }
            stop(client, "RECIPE RESULT NOT SYNCED");
            return;
        }

        if (!menu.getCarried().isEmpty()) {
            stop(client, "EMPTY CURSOR FIRST");
            return;
        }
        for (int slot = 1; slot <= 9; slot++) {
            if (!menu.getSlot(slot).getItem().isEmpty()) {
                stop(client, "CLEAR THE 3×3 GRID FIRST");
                return;
            }
        }

        if (countGold(menu) < 9) {
            stop(client, "NEED 9 GOLD INGOTS");
            return;
        }

        // Put exactly one ingot into each crafting cell, returning any remainder
        // to its original inventory slot after each placement.
        for (int target = 1; target <= 9; target++) {
            int source = findGoldSlot(menu);
            if (source < 0) {
                stop(client, "NOT ENOUGH GOLD INGOTS");
                return;
            }
            click(client, menu, source, 0);
            click(client, menu, target, 1);
            if (!menu.getCarried().isEmpty()) click(client, menu, source, 0);
        }

        phase = Phase.RESULT;
        resultWaitTicks = 0;
        waitTicks = 2;
    }

    private static int countGold(CraftingMenu menu) {
        int count = 0;
        for (int i = 10; i < menu.slots.size(); i++) {
            var stack = menu.getSlot(i).getItem();
            if (stack.is(Items.GOLD_INGOT)) count += stack.getCount();
        }
        return count;
    }

    private static int findGoldSlot(CraftingMenu menu) {
        for (int i = 10; i < menu.slots.size(); i++) {
            if (menu.getSlot(i).getItem().is(Items.GOLD_INGOT)) return i;
        }
        return -1;
    }

    private static void click(Minecraft client, CraftingMenu menu, int slot, int button) {
        client.gameMode.handleInventoryMouseClick(menu.containerId, slot, button,
                ClickType.PICKUP, client.player);
    }

    private static void status(Minecraft client, String message) {
        if (message.equals(lastStatus)) return;
        lastStatus = message;
        if (client.player != null) {
            client.player.displayClientMessage(Component.literal("Gold Craft: " + message), true);
        }
    }

    private static void stop(Minecraft client, String reason) {
        active = false;
        waitTicks = 0;
        resultWaitTicks = 0;
        containerId = -1;
        phase = Phase.FILL;
        status(client, reason);
    }
}