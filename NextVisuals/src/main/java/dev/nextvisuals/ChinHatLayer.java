package dev.nextvisuals;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

public final class ChinHatLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(NextVisualsClient.MOD_ID, "textures/white.png");

    public ChinHatLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light,
                       AvatarRenderState state, float limbAngle, float limbDistance) {
        var localPlayer = Minecraft.getInstance().player;
        if (!VisualFeatureSettings.chinHat || localPlayer == null || state.id != localPlayer.getId()
                || state.isInvisibleToPlayer || state.isSpectator) return;

        poseStack.pushPose();
        try {
            getParentModel().head.translateAndRotate(poseStack);
            float scale = (float) VisualFeatureSettings.chinHatScale;
            poseStack.scale(scale, scale, scale);

            int color = NextVisualsClient.chinHatColor();
            collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(TEXTURE),
                    (pose, buffer) -> ChinHatObjMesh.render(pose, buffer, color));
        } finally {
            poseStack.popPose();
        }
    }
}
