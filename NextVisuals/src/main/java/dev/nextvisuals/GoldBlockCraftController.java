package dev.nextvisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Repeatedly crafts gold blocks using ordinary vanilla pickup clicks.
 * The cursor is expected to hold gold temporarily between state-machine steps;
 * it is not treated as an error while a transfer is in progress.
 */
public final class GoldBlockCraftController {
    private static boolean active;
    private static int containerId = -1;
    private static int targetCell = 1;
    private static int stage;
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
        if (client.player == null || !(client.player.containerMenu instanceof CraftingMenu menu)) return;
        if (!menu.getCarried().isEmpty() || !gridIsEmpty(menu)) {
            status(client, "CLEAR CURSOR AND 3x3 GRID FIRST");
            return;
        }
        if (countGold(menu) < 9) {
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
        status(client, "STARTED — CRAFTING GOLD BLOCKS");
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

        // A non-empty cursor is normal in stages 1 and 2: stage 1 has picked
        // up a gold stack; stage 2 is placing one ingot and returning the rest.
        if (stage == 0 || stage == 3) {
            if (!menu.getCarried().isEmpty()) {
                recoverCursor(client, menu);
                return;
            }
        } else if (!menu.getCarried().isEmpty() && !menu.getCarried().is(Items.GOLD_INGOT)) {
            recoverCursor(client, menu);
            return;
        }

        if (stage == 5) {
            if (!menu.getCarried().isEmpty()) {
                waitTicks = 1;
                return;
            }
            stage = 0;
            waitTicks = 1;
            return;
        }

        if (stage == 4) {
            if (!menu.getCarried().isEmpty()) {
                waitTicks = 1;
                return;
            }
            targetCell++;
            stage = 0;
            sourceSlot = -1;
            waitTicks = 1;
            if (targetCell > 9) {
                stage = 3;
                resultWaitTicks = 0;
            }
            return;
        }

        if (stage == 3) {
            if (menu.getSlot(0).getItem().is(Items.GOLD_BLOCK)) {
                client.gameMode.handleInventoryMouseClick(menu.containerId, 0, 0,
                        ClickType.QUICK_MOVE, client.player);
                targetCell = 1;
                stage = 0;
                resultWaitTicks = 0;
                waitTicks = 3;
                status(client, "CRAFTING — CONTINUING");
                return;
            }
            if (++resultWaitTicks > 30) {
                stop(client, "RESULT DID NOT APPEAR — CHECK GRID");
            } else {
                waitTicks = 1;
            }
            return;
        }

        if (stage == 0) {
            if (targetCell == 1 && countGold(menu) < 9) {
                stop(client, "FINISHED — LESS THAN 9 GOLD INGOTS LEFT");
                return;
            }
            sourceSlot = findGoldSlot(menu);
            if (sourceSlot < 0) {
                stop(client, "NO GOLD INGOTS FOUND");
                return;
            }
            click(client, menu, sourceSlot, 0);
            stage = 1;
            waitTicks = 2;
            return;
        }

        if (stage == 1) {
            ItemStack carried = menu.getCarried();
            if (!carried.is(Items.GOLD_INGOT)) {
                // If the server has not synchronized the pickup yet, wait
                // instead of interpreting the temporary empty cursor as failure.
                if (++resultWaitTicks > 20) stop(client, "GOLD PICKUP DID NOT SYNC");
                else waitTicks = 1;
                return;
            }
            resultWaitTicks = 0;
            click(client, menu, targetCell, 1);
            stage = 2;
            waitTicks = 2;
            return;
        }

        if (stage == 2) {
            if (!menu.getCarried().isEmpty()) {
                if (!menu.getCarried().is(Items.GOLD_INGOT)) {
                    recoverCursor(client, menu);
                    return;
                }
                // Return the unplaced remainder to the exact source slot.
                click(client, menu, sourceSlot, 0);
                stage = 4;
                waitTicks = 2;
                return;
            }
            targetCell++;
            stage = 0;
            sourceSlot = -1;
            waitTicks = 2;
            if (targetCell > 9) {
                stage = 3;
                resultWaitTicks = 0;
            }
        }
    }

    private static void recoverCursor(Minecraft client, CraftingMenu menu) {
        ItemStack carried = menu.getCarried();
        if (carried.isEmpty()) return;
        if (carried.is(Items.GOLD_INGOT) && sourceSlot >= 10
                && sourceSlot < menu.slots.size()) {
            click(client, menu, sourceSlot, 0);
            stage = 5;
            waitTicks = 2;
            status(client, "RETURNING GOLD TO INVENTORY");
        } else {
            stop(client, "CURSOR HAS UNEXPECTED ITEM — RETURN IT MANUALLY");
        }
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
        containerId = -1;
        targetCell = 1;
        stage = 0;
        waitTicks = 0;
        resultWaitTicks = 0;
        sourceSlot = -1;
        status(client, reason);
    }
}
