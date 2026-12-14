package dev.giddyk.visuals.mixin;

import dev.giddyk.visuals.GiddykVisualsClient;
import net.minecraft.client.Camera;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Replaces the local player's camera yaw and pitch with the active free-look angles. */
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