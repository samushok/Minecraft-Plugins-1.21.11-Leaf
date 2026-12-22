package dev.nextvisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;

/**
 * Selects and fills only the emerald -> gold ingot offer.
 * The player always takes the result manually; this controller never clicks slot 2.
 */
public final class AutoTradeController {
    private static int activeContainerId = -1;
    private static int offerIndex = -1;
    private static int waitTicks;
    private static boolean prepared;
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
            prepared = false;
            lastStatus = "";
        }

        if (waitTicks > 0) {
            waitTicks--;
            return;
        }

        if (offerIndex < 0 || offerIndex >= menu.getOffers().size()
                || !isEmeraldToGoldOffer(menu.getOffers().get(offerIndex))) {
            offerIndex = findEmeraldToGoldOffer(menu);
            prepared = false;
            if (offerIndex < 0) {
                setStatus(client, "FINDING EMERALD → GOLD TRADE");
                waitTicks = 10;
                return;
            }
        }

        MerchantOffer offer = menu.getOffers().get(offerIndex);
        menu.setSelectionHint(offerIndex);

        if (offer.isOutOfStock()) {
            prepared = false;
            setStatus(client, "GOLD TRADE OUT OF STOCK");
            waitTicks = 20;
            return;
        }

        if (!prepared) {
            // The normal menu method selects the offer and moves payment items.
            // No output-slot click is issued here: the player confirms each trade.
            menu.tryMoveItems(offerIndex);
            prepared = true;
            waitTicks = 4;
            setStatus(client, "GOLD OFFER SELECTED — CLICK OUTPUT TO TRADE");
            return;
        }

        if (menu.getSlot(2).getItem().is(Items.GOLD_INGOT)) {
            setStatus(client, "READY — CLICK GOLD OUTPUT YOURSELF");
        } else if (!menu.getSlot(0).getItem().isEmpty()
                || !menu.getSlot(1).getItem().isEmpty()) {
            setStatus(client, "WAITING FOR GOLD OFFER");
        } else {
            // Refill only if the player manually took the previous output and
            // the merchant menu has cleared its payment slots.
            prepared = false;
            waitTicks = 4;
        }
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
        prepared = false;
        lastStatus = "";
    }
}