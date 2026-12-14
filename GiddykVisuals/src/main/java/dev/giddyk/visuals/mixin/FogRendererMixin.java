package dev.giddyk.visuals.mixin;

import dev.giddyk.visuals.VisualFeatureSettings;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.world.level.material.FogType;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Adjusts the client-computed world fog color when the World Fog feature is enabled. */
@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {
    @Inject(method = "computeFogColor", at = @At("RETURN"))
    private void giddyk$customizeWorldFog(Camera camera, float tickProgress,
                                           ClientLevel level, int viewDistance, float skyDarkness,
                                           CallbackInfoReturnable<Vector4f> cir) {
        if (!VisualFeatureSettings.enabled("World Fog")
                || camera.getFluidInCamera() != FogType.NONE
                || VisualFeatureSettings.worldFogStrength <= 0) {
            return;
        }
        Vector4f fog = cir.getReturnValue();
        if (fog == null) return;
        int color = switch (Math.floorMod(VisualFeatureSettings.worldFogStyle, 4)) {
            case 0 -> 0xF23A86;
            case 1 -> 0xFF547D;
            case 2 -> 0x9B4BFF;
            default -> 0x65C7FF;
        };
        float strength = VisualFeatureSettings.worldFogStrength / 100.0f;
        float red = ((color >> 16) & 0xFF) / 255.0f;
        float green = ((color >> 8) & 0xFF) / 255.0f;
        float blue = (color & 0xFF) / 255.0f;
        fog.set(fog.x + (red - fog.x) * strength,
                fog.y + (green - fog.y) * strength,
                fog.z + (blue - fog.z) * strength, fog.w);
    }
}
