package dev.giddyk.visuals.mixin;

import dev.giddyk.visuals.GiddykVisualsClient;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Overrides local-player turn input while the client-side FreeLook mode is active.
@Mixin(Entity.class)
public abstract class EntityFreeLookMixin {
    @Inject(method = "turn", at = @At("HEAD"), cancellable = true)
    private void giddyk$freeLookTurn(double dx, double dy, CallbackInfo ci) {
        if ((Object) this instanceof LocalPlayer
                && GiddykVisualsClient.FREELOOK.look().isActive()) {
            GiddykVisualsClient.FREELOOK.look().turn(dx, dy);
            ci.cancel();
        }
    }
}