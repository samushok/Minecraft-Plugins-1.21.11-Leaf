package dev.nextvisuals.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.nextvisuals.VisualFeatureSettings;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Applies local-only shape adjustments to the first-person player arm.
 * The pose stack is isolated so the transform cannot leak into later rendering.
 */
// Changes the local first-person arm pose while rendering the player's hand.
@Mixin(ItemInHandRenderer.class)
public abstract class CustomHandRendererMixin {
    @Inject(method = "renderPlayerArm", at = @At("HEAD"))
    private void nextvisuals$customizeFirstPersonArm(
            PoseStack poseStack,
            SubmitNodeCollector collector,
            int packedLight,
            float equipProgress,
            float swingProgress,
            HumanoidArm arm,
            CallbackInfo ci
    ) {
        poseStack.pushPose();

        if (!VisualFeatureSettings.customHand) {
            return;
        }

        float userScale = VisualFeatureSettings.customHandScale / 100.0F;
        float scaleX;
        float scaleY;
        float scaleZ;

        switch (Math.floorMod(VisualFeatureSettings.customHandStyle, 4)) {
            case 1 -> {
                scaleX = 0.88F;
                scaleY = 1.04F;
                scaleZ = 0.88F;
            }
            case 2 -> {
                scaleX = 1.12F;
                scaleY = 0.96F;
                scaleZ = 1.12F;
            }
            case 3 -> {
                scaleX = 0.94F;
                scaleY = 1.14F;
                scaleZ = 0.94F;
            }
            default -> {
                scaleX = 1.0F;
                scaleY = 1.0F;
                scaleZ = 1.0F;
            }
        }

        float side = arm == HumanoidArm.LEFT ? -1.0F : 1.0F;
        poseStack.translate(side * 0.004F, 0.0F, 0.0F);
        poseStack.scale(scaleX * userScale, scaleY * userScale, scaleZ * userScale);
    }

    @Inject(method = "renderPlayerArm", at = @At("RETURN"))
    private void nextvisuals$restoreHandPose(
            PoseStack poseStack,
            SubmitNodeCollector collector,
            int packedLight,
            float equipProgress,
            float swingProgress,
            HumanoidArm arm,
            CallbackInfo ci
    ) {
        poseStack.popPose();
    }
}
