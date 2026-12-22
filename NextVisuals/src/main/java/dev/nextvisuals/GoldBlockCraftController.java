package dev.nextvisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Splits all available gold ingots as evenly as possible across the 3x3 grid,
 * then shift-crafts one block every 6 ticks (about 0.3 seconds).
 */
public final class GoldBlockCraftController {
    private static boolean active;
    private static int containerId = -1;
    private static int targetCell = 1;
    private static int stage; // 0 = take next stack, 1 = distribute cursor stack, 2 = craft loop
    private static int waitTicks;
    private static int resultWaitTicks;
    private static int sourceSlot = -1;
    private static String lastStatus = "";

    private GoldBlockCraftController() {}

    public static boolean isActive() { return active; }

    public static void toggle(Minecraft client) {
        if (active) {
            stop(client, "STOPPED");
            return;
        }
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
        targetCell = 1;
        stage = 0;
        waitTicks = 0;
        resultWaitTicks = 0;
        sourceSlot = -1;
        status(client, "DISTRIBUTING GOLD EVENLY");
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

        if (stage == 0) {
            if (!menu.getCarried().isEmpty()) {
                if (!menu.getCarried().is(Items.GOLD_INGOT)) {
                    stop(client, "CURSOR HAS A DIFFERENT ITEM — RETURN IT MANUALLY");
                    return;
                }
                stage = 1;
            } else {
                sourceSlot = findGoldSlot(menu);
                if (sourceSlot < 0) {
                    if (countGoldInGrid(menu) < 9) {
                        stop(client, "FINISHED — NOT ENOUGH GOLD FOR ANOTHER BLOCK");
                    } else {
                        stage = 2;
                        waitTicks = 6;
                        resultWaitTicks = 0;
                        status(client, "GOLD DISTRIBUTED — CRAFTING EVERY 0.3 SEC");
                    }
                    return;
                }
                click(client, menu, sourceSlot, 0, ClickType.PICKUP);
                waitTicks = 2;
                return;
            }
        }

        if (stage == 1) {
            ItemStack carried = menu.getCarried();
            if (carried.isEmpty()) {
                stage = 0;
                sourceSlot = -1;
                waitTicks = 1;
                return;
            }
            if (!carried.is(Items.GOLD_INGOT)) {
                stop(client, "CURSOR HAS A DIFFERENT ITEM — RETURN IT MANUALLY");
                return;
            }
            // Right-click places one ingot per cell, cycling through all nine slots.
            if (menu.getSlot(targetCell).getItem().getCount()
                    >= menu.getSlot(targetCell).getItem().getMaxStackSize()) {
                stop(client, "CRAFTING GRID FULL — STOPPED SAFELY");
                return;
            }
            click(client, menu, targetCell, 1, ClickType.PICKUP);
            targetCell++;
            if (targetCell > 9) targetCell = 1;
            waitTicks = 1;
            return;
        }

        if (stage == 2) {
            if (menu.getSlot(0).getItem().is(Items.GOLD_BLOCK)) {
                click(client, menu, 0, 0, ClickType.QUICK_MOVE);
                waitTicks = 6;
                resultWaitTicks = 0;
                return;
            }
            if (countGoldInGrid(menu) < 9) {
                stop(client, "FINISHED — ALL AVAILABLE GOLD CRAFTED");
                return;
            }
            if (++resultWaitTicks > 20) {
                stop(client, "CRAFT RESULT DID NOT SYNC — CHECK GRID");
            } else {
                waitTicks = 1;
            }
        }
    }

    private static int countGoldInInventory(CraftingMenu menu) {
        int count = 0;
        for (int i = 10; i < menu.slots.size(); i++) {
            ItemStack stack = menu.getSlot(i).getItem();
            if (stack.is(Items.GOLD_INGOT)) count += stack.getCount();
        }
        return count;
    }

    private static int countGoldInGrid(CraftingMenu menu) {
        int count = 0;
        for (int slot = 1; slot <= 9; slot++) {
            ItemStack stack = menu.getSlot(slot).getItem();
            if (stack.is(Items.GOLD_INGOT)) count += stack.getCount();
        }
        return count;
    }

    private static boolean gridIsEmpty(CraftingMenu menu) {
        for (int slot = 1; slot <= 9; slot++) {
            if (!menu.getSlot(slot).getItem().isEmpty()) return false;
        }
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
        if (client.player != null) {
            client.player.displayClientMessage(Component.literal("Gold Craft: " + message), true);
        }
    }

    private static void stop(Minecraft client, String reason) {
        active = false;
        containerId = -1;
        targetCell = 1;
        stage = 0;
        waitTicks = 0;
        resultWaitTicks = 0;
        sourceSlot = -1;
        status(client, reason);
    }
}
