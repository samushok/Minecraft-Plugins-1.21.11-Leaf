package dev.nextvisuals.mixin;

import dev.nextvisuals.NextVisualsClient;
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
    private void nextvisuals$freeLookTurn(double dx, double dy, CallbackInfo ci) {
        if ((Object) this instanceof LocalPlayer
                && NextVisualsClient.FREELOOK.look().isActive()) {
            NextVisualsClient.FREELOOK.look().turn(dx, dy);
            ci.cancel();
        }
    }
}