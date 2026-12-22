package dev.nextvisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;

/**
 * Uses the normal merchant menu autofill and inventory-click paths.
 * No inventory contents are edited locally and no custom trade packets are sent.
 */
public final class AutoTradeController {
    private static int activeContainerId = -1;
    private static int waitTicks;
    private static int stalledTicks;
    private static int offerIndex = -1;
    private static String lastStatus = "";

    private AutoTradeController() {}

    public static void tick(Minecraft client) {
        if (!VisualFeatureSettings.enabled("Auto Trade") || client.player == null
                || client.gameMode == null
                || !(client.player.containerMenu instanceof MerchantMenu menu)) {
            resetSession();
            return;
        }

        if (activeContainerId != menu.containerId) {
            activeContainerId = menu.containerId;
            waitTicks = 0;
            stalledTicks = 0;
            offerIndex = -1;
        }

        // Offers can arrive just after the merchant screen opens. Keep searching
        // until the exact emerald -> gold offer is present.
        if (offerIndex < 0 || offerIndex >= menu.getOffers().size()
                || !isEmeraldToGoldOffer(menu.getOffers().get(offerIndex))) {
            offerIndex = findEmeraldToGoldOffer(menu);
            if (offerIndex < 0) {
                setStatus(client, "FINDING EMERALD → GOLD TRADE");
                return;
            }
            setStatus(client, "GOLD TRADE FOUND");
        }
        MerchantOffer offer = menu.getOffers().get(offerIndex);

        // The offer state is synchronized by the server; never bypass its cooldown.
        if (offer.isOutOfStock()) {
            setStatus(client, "VILLAGER ON COOLDOWN");
            return;
        }

        if (waitTicks > 0) {
            waitTicks--;
            return;
        }

        ItemStack result = menu.getSlot(2).getItem();
        if (!result.isEmpty()) {
            // Never take an output unless the server has synchronized the exact
            // requested result and the payment slot still contains emeralds.
            if (!result.is(Items.GOLD_INGOT)) {
                setStatus(client, "WRONG OFFER RESULT - STOPPED");
                return;
            }
            if (!menu.getSlot(0).getItem().is(Items.EMERALD)
                    || !menu.getSlot(1).getItem().isEmpty()) {
                setStatus(client, "PAYMENT MISMATCH - STOPPED");
                return;
            }
            client.gameMode.handleInventoryMouseClick(menu.containerId, 2, 0,
                    ClickType.QUICK_MOVE, client.player);
            waitTicks = 3;
            stalledTicks = 0;
            setStatus(client, "TRADING");
            return;
        }

        // Let the server finish calculating a trade if its payment slots are filled.
        if (!menu.getSlot(0).getItem().isEmpty() || !menu.getSlot(1).getItem().isEmpty()) {
            if (++stalledTicks > 40) setStatus(client, "WAITING FOR SERVER");
            else setStatus(client, "TRADING");
            waitTicks = 1;
            return;
        }

        if (countItem(client.player.getInventory(), Items.EMERALD) <= 0) {
            setStatus(client, "OUT OF EMERALDS");
            return;
        }

        // Set the recipe-selection hint explicitly before the normal merchant
        // autofill path. This prevents the menu from falling back to another
        // matching emerald offer when it recalculates the result slot.
        menu.setSelectionHint(offerIndex);
        menu.tryMoveItems(offerIndex);
        waitTicks = 3;
        stalledTicks = 0;
        setStatus(client, "TRADING");
    }

    private static int findEmeraldToGoldOffer(MerchantMenu menu) {
        for (int i = 0; i < menu.getOffers().size(); i++) {
            if (isEmeraldToGoldOffer(menu.getOffers().get(i))) {
                return i;
            }
        }
        return -1;
    }

    private static boolean isEmeraldToGoldOffer(MerchantOffer offer) {
        return offer != null
                && offer.getCostA().is(Items.EMERALD)
                && offer.getCostB().isEmpty()
                && offer.getResult().is(Items.GOLD_INGOT);
    }

    private static int countItem(Inventory inventory, Item item) {
        int count = 0;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.is(item)) count += stack.getCount();
        }
        return count;
    }

    private static void setStatus(Minecraft client, String status) {
        if (status.equals(lastStatus)) return;
        lastStatus = status;
        if (client.player != null) {
            client.player.displayClientMessage(Component.literal("Auto Trade: " + status), true);
        }
    }

    private static void resetSession() {
        activeContainerId = -1;
        waitTicks = 0;
        stalledTicks = 0;
        offerIndex = -1;
        lastStatus = "";
    }
}