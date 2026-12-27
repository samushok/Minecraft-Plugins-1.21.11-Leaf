package dev.nextvisuals.mixin;

import dev.nextvisuals.LoadoutInventoryPanel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(InventoryScreen.class)
public abstract class InventoryScreenLoadoutMixin {
    @Inject(method = "init", at = @At("TAIL"))
    private void nextvisuals$openLoadouts(CallbackInfo ci) {
        LoadoutInventoryPanel.open();
    }

    @Inject(method = "removed", at = @At("TAIL"))
    private void nextvisuals$closeLoadouts(CallbackInfo ci) {
        LoadoutInventoryPanel.close();
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void nextvisuals$renderLoadouts(GuiGraphics graphics, int mouseX, int mouseY,
                                            float partialTick, CallbackInfo ci) {
        AbstractContainerScreenAccessor accessor = (AbstractContainerScreenAccessor) (Object) this;
        Minecraft mc = Minecraft.getInstance();
        LoadoutInventoryPanel.render(graphics, mc.font,
                mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight(),
                accessor.nextvisuals$getLeftPos(), accessor.nextvisuals$getTopPos(),
                accessor.nextvisuals$getImageWidth(), mouseX, mouseY);
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void nextvisuals$loadoutClick(MouseButtonEvent event, boolean doubleClick,
                                          CallbackInfoReturnable<Boolean> cir) {
        if (LoadoutInventoryPanel.mouseClicked(event.x(), event.y(), event.button())) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "mouseScrolled", at = @At("HEAD"), cancellable = true)
    private void nextvisuals$loadoutScroll(double mouseX, double mouseY, double scrollX, double scrollY,
                                           CallbackInfoReturnable<Boolean> cir) {
        if (LoadoutInventoryPanel.mouseScrolled(mouseX, mouseY, scrollY)) {
            cir.setReturnValue(true);
        }
    }
}
