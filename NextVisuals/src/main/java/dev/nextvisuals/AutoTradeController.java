package dev.nextvisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;

/**
 * Selects the emerald -> gold offer and asks the vanilla merchant menu to
 * prepare its payment slots once. It never clicks the result slot and never
 * repeatedly retries item movement while the same merchant screen is open.
 */
public final class AutoTradeController {
    private static int activeContainerId = -1;
    private static int offerIndex = -1;
    private static int waitTicks;
    private static boolean prepareAttempted;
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
            offerIndex = -1;
            waitTicks = 0;
            prepareAttempted = false;
            lastStatus = "";
        }

        if (waitTicks > 0) {
            waitTicks--;
            return;
        }

        if (offerIndex < 0 || offerIndex >= menu.getOffers().size()
                || !isEmeraldToGoldOffer(menu.getOffers().get(offerIndex))) {
            offerIndex = findEmeraldToGoldOffer(menu);
            prepareAttempted = false;
            if (offerIndex < 0) {
                setStatus(client, "NO EMERALD → GOLD OFFER");
                waitTicks = 20;
                return;
            }
        }

        MerchantOffer offer = menu.getOffers().get(offerIndex);
        menu.setSelectionHint(offerIndex);

        if (offer.isOutOfStock()) {
            setStatus(client, "GOLD TRADE OUT OF STOCK");
            waitTicks = 20;
            return;
        }

        // Never touch occupied payment slots: they may contain items placed by
        // the player or another menu action. Never move items while the output
        // is already available.
        if (menu.getSlot(2).hasItem()) {
            setStatus(client, "READY — TAKE GOLD OUTPUT MANUALLY");
            return;
        }

        if (menu.getSlot(0).hasItem() || menu.getSlot(1).hasItem()) {
            setStatus(client, "PAYMENT SLOT OCCUPIED — NO AUTO MOVE");
            return;
        }

        if (prepareAttempted) {
            setStatus(client, "OFFER SELECTED — NO REPEATED ITEM MOVES");
            return;
        }

        if (!hasEnoughEmeralds(menu, offer.getCostA().getCount())) {
            setStatus(client, "NOT ENOUGH EMERALDS");
            prepareAttempted = true;
            return;
        }

        // Use the same vanilla MerchantMenu preparation method as the
        // merchant screen. Make exactly one attempt per opened merchant menu.
        prepareAttempted = true;
        menu.tryMoveItems(offerIndex);
        waitTicks = 5;
        setStatus(client, "GOLD OFFER PREPARED — TAKE OUTPUT MANUALLY");
    }

    private static boolean hasEnoughEmeralds(MerchantMenu menu, int required) {
        int count = 0;
        // MerchantMenu inventory slots start after its two payment slots and
        // result slot. Count only player inventory emerald stacks.
        for (int i = 3; i < menu.slots.size(); i++) {
            var stack = menu.getSlot(i).getItem();
            if (stack.is(Items.EMERALD)) count += stack.getCount();
            if (count >= required) return true;
        }
        return false;
    }

    private static int findEmeraldToGoldOffer(MerchantMenu menu) {
        for (int i = 0; i < menu.getOffers().size(); i++) {
            if (isEmeraldToGoldOffer(menu.getOffers().get(i))) return i;
        }
        return -1;
    }

    private static boolean isEmeraldToGoldOffer(MerchantOffer offer) {
        return offer != null && offer.getCostA().is(Items.EMERALD)
                && offer.getCostB().isEmpty() && offer.getResult().is(Items.GOLD_INGOT);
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
        offerIndex = -1;
        waitTicks = 0;
        prepareAttempted = false;
        lastStatus = "";
    }
}
