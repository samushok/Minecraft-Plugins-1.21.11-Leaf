package dev.giddyk.visuals.mixin;

import com.mojang.blaze3d.buffers.Std140Builder;
import dev.giddyk.visuals.VisualFeatureSettings;
import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client-only lightmap adjustment. It never changes world or server state.
 */
// Changes the client lightmap values used for local fullbright rendering.
@Mixin(LightTexture.class)
public abstract class FullbrightLightTextureMixin {
    private static final String PUT_FLOAT =
            "Lcom/mojang/blaze3d/buffers/Std140Builder;putFloat(F)Lcom/mojang/blaze3d/buffers/Std140Builder;";

    @Shadow
    private boolean updateLightTexture;

    private float giddyk$lastStrength = -1.0F;

    @Inject(method = "updateLightTexture", at = @At("HEAD"))
    private void giddyk$refreshWhenStrengthChanges(float partialTick, CallbackInfo ci) {
        float strength = VisualFeatureSettings.fullbright
                ? VisualFeatureSettings.fullbrightStrength / 100.0F * 12.0F
                : 0.0F;
        if (Float.compare(strength, giddyk$lastStrength) != 0) {
            giddyk$lastStrength = strength;
            updateLightTexture = true;
        }
    }

    @ModifyArg(method = "updateLightTexture",
            at = @At(value = "INVOKE", target = PUT_FLOAT, ordinal = 4), index = 0)
    private float giddyk$removeDarknessFog(float original) {
        return VisualFeatureSettings.fullbright ? 0.0F : original;
    }

    @ModifyArg(method = "updateLightTexture",
            at = @At(value = "INVOKE", target = PUT_FLOAT, ordinal = 5), index = 0)
    private float giddyk$removeWorldDarkness(float original) {
        return VisualFeatureSettings.fullbright ? 0.0F : original;
    }

    @ModifyArg(method = "updateLightTexture",
            at = @At(value = "INVOKE", target = PUT_FLOAT, ordinal = 6), index = 0)
    private float giddyk$raiseBlockBrightness(float original) {
        if (!VisualFeatureSettings.fullbright) return original;
        float strength = VisualFeatureSettings.fullbrightStrength / 100.0F * 12.0F;
        return Math.max(original, strength);
    }
}
