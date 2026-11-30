package dev.giddyk.visuals;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

public final class ChinHatLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(GiddykVisualsClient.MOD_ID, "textures/white.png");
    private final ChinHatModel hat;

    public ChinHatLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent, ModelPart root) {
        super(parent);
        hat = new ChinHatModel(root);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light,
                       AvatarRenderState state, float limbAngle, float limbDistance) {
        var localPlayer = Minecraft.getInstance().player;
        if (!VisualFeatureSettings.chinHat || localPlayer == null || state.id != localPlayer.getId()
                || state.isInvisibleToPlayer || state.isSpectator) return;
        hat.setupAnim(state);
        poseStack.pushPose();
        getParentModel().head.translateAndRotate(poseStack);
        float scale = (float) VisualFeatureSettings.chinHatScale;
        poseStack.scale(scale, scale, scale);
        coloredCutoutModelCopyLayerRender(hat, TEXTURE, poseStack, collector, light, state,
                GiddykVisualsClient.chinHatColor(), OverlayTexture.NO_OVERLAY);
        poseStack.popPose();
    }
}
