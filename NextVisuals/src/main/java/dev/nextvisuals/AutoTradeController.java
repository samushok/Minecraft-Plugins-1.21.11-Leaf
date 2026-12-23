package dev.nextvisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Moves emerald stacks into valid merchant payment slots without taking the result. */
public final class AutoTradeController {
    private static int menuId = -1;
    private static int waitTicks;
    private static String lastStatus = "";

    private AutoTradeController() {}

    public static void tick(Minecraft client) {
        if (client.player == null || client.gameMode == null
                || !(client.player.containerMenu instanceof MerchantMenu menu)
                || !VisualFeatureSettings.enabled("Auto Trade")) {
            reset();
            return;
        }
        if (menuId != menu.containerId) {
            menuId = menu.containerId;
            waitTicks = 0;
            lastStatus = "";
        }
        if (waitTicks > 0) { waitTicks--; return; }

        if (!menu.getCarried().isEmpty()) {
            setStatus(client, "CLEAR CURSOR FIRST");
            return;
        }

        int source = findEmerald(menu);
        if (source < 0) {
            setStatus(client, "ALL EMERALDS LOADED");
            return;
        }

        ItemStack stack = menu.getSlot(source).getItem();
        int target = findPaymentSlot(menu, stack);
        if (target < 0) {
            setStatus(client, "CURRENT OFFER CANNOT ACCEPT MORE EMERALDS");
            return;
        }

        // Use ordinary pickup clicks, not QUICK_MOVE. Only payment slots 0/1
        // are targets; result slot 2 is never touched or confirmed.
        click(client, menu, source, 0);
        click(client, menu, target, 0);

        // If the payment slot was full, put any remainder back into its source.
        if (!menu.getCarried().isEmpty()) {
            click(client, menu, source, 0);
        }
        waitTicks = 2;
        setStatus(client, "DEPOSITING EMERALDS — TRADE NOT CONFIRMED");
    }

    private static int findEmerald(MerchantMenu menu) {
        for (int i = 3; i < menu.slots.size(); i++)
            if (menu.getSlot(i).getItem().is(Items.EMERALD)) return i;
        return -1;
    }
    private static int findPaymentSlot(MerchantMenu menu, ItemStack stack) {
        for (int i = 0; i <= 1; i++) {
            var slot = menu.getSlot(i);
            if (slot.mayPlace(stack)
                    && (slot.getItem().isEmpty()
                    || (ItemStack.isSameItemSameComponents(slot.getItem(), stack)
                    && slot.getItem().getCount() < slot.getMaxStackSize()))) return i;
        }
        return -1;
    }
    private static void click(Minecraft client, MerchantMenu menu, int slot, int button) {
        client.gameMode.handleInventoryMouseClick(menu.containerId, slot, button,
                ClickType.PICKUP, client.player);
    }
    private static void setStatus(Minecraft client, String message) {
        if (message.equals(lastStatus)) return;
        lastStatus = message;
        client.player.displayClientMessage(Component.literal("Auto Trade: " + message), true);
    }
    private static void reset() {
        menuId = -1;
        waitTicks = 0;
        lastStatus = "";
    }
}