package dev.giddyk.visuals.mixin;

import dev.giddyk.visuals.GiddykVisualsClient;
import net.minecraft.client.Camera;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

// Overrides local-player camera yaw and pitch while the client-side FreeLook mode is active.
@Mixin(Camera.class)
public abstract class CameraFreeLookMixin {
    @Redirect(method = "setup",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getViewYRot(F)F"))
    private float giddyk$freeLookYaw(Entity entity, float partialTick) {
        var look = GiddykVisualsClient.FREELOOK.look();
        return entity instanceof LocalPlayer && look.overridesCamera()
                ? look.yaw() : entity.getViewYRot(partialTick);
    }

    @Redirect(method = "setup",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getViewXRot(F)F"))
    private float giddyk$freeLookPitch(Entity entity, float partialTick) {
        var look = GiddykVisualsClient.FREELOOK.look();
        return entity instanceof LocalPlayer && look.overridesCamera()
                ? look.pitch() : entity.getViewXRot(partialTick);
    }
}