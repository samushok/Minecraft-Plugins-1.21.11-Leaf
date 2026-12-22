package dev.nextvisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.MerchantMenu;

/**
 * Auto Trade intentionally leaves merchant interaction to the player.
 * It never selects an offer, moves payment items, or takes the result.
 */
public final class AutoTradeController {
    private static String lastStatus = "";

    private AutoTradeController() {}

    public static void tick(Minecraft client) {
        if (!VisualFeatureSettings.enabled("Auto Trade") || client.player == null
                || !(client.player.containerMenu instanceof MerchantMenu)) {
            lastStatus = "";
            return;
        }
        setStatus(client, "CHOOSE AN OFFER AND TRADE MANUALLY");
    }

    private static void setStatus(Minecraft client, String message) {
        if (message.equals(lastStatus)) return;
        lastStatus = message;
        client.player.displayClientMessage(Component.literal("Auto Trade: " + message), true);
    }
}
