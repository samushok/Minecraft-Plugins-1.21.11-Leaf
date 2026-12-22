package dev.nextvisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.Items;

/**
 * Repeatedly crafts gold blocks from the player's available gold ingots.
 * Uses paced vanilla inventory clicks and waits for the server-synced result
 * before moving to the next recipe. It never moves non-gold items.
 */
public final class GoldBlockCraftController {
    private static boolean active;
    private static int containerId = -1;
    private static int targetCell;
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
        active = true;
        containerId = menu.containerId;
        targetCell = 1;
        stage = 0;
        waitTicks = 0;
        resultWaitTicks = 0;
        status(client, "STARTED — CRAFTING ALL AVAILABLE GOLD");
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
        if (!menu.getCarried().isEmpty()) {
            stop(client, "CURSOR NOT EMPTY — STOPPED SAFELY");
            return;
        }

        // stage 3 means the complete 3x3 recipe has been placed.
        if (stage == 3) {
            if (menu.getSlot(0).getItem().is(Items.GOLD_BLOCK)) {
                client.gameMode.handleInventoryMouseClick(menu.containerId, 0, 0,
                        ClickType.QUICK_MOVE, client.player);
                targetCell = 1;
                stage = 0;
                resultWaitTicks = 0;
                waitTicks = 2;
                status(client, "CRAFTING — CONTINUING WITH REMAINING GOLD");
                return;
            }
            if (++resultWaitTicks > 20) {
                stop(client, "GOLD BLOCK RESULT NOT SYNCED");
            } else {
                waitTicks = 1;
            }
            return;
        }

        if (targetCell > 9) {
            stage = 3;
            waitTicks = 2;
            return;
        }

        if (stage == 0) {
            sourceSlot = findGoldSlot(menu);
            if (sourceSlot < 0) {
                stop(client, "FINISHED — LESS THAN 9 GOLD INGOTS LEFT");
                return;
            }
            click(client, menu, sourceSlot, 0);
            stage = 1;
            waitTicks = 1;
            return;
        }
        if (stage == 1) {
            if (!menu.getCarried().is(Items.GOLD_INGOT)) {
                stop(client, "GOLD STACK NOT ON CURSOR — STOPPED SAFELY");
                return;
            }
            click(client, menu, targetCell, 1);
            stage = 2;
            waitTicks = 1;
            return;
        }
        if (stage == 2) {
            if (!menu.getCarried().isEmpty()) {
                click(client, menu, sourceSlot, 0);
            }
            targetCell++;
            stage = 0;
            waitTicks = 1;
        }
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