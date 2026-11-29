package dev.giddyk.visuals;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerCapeModel;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

public final class GiddykCapeLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final Identifier CAPE_TEXTURE =
            Identifier.fromNamespaceAndPath(GiddykVisualsClient.MOD_ID, "textures/entity/giddyk_cape.png");
    private final PlayerCapeModel cape;

    public GiddykCapeLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent, ModelPart capeRoot) {
        super(parent);
        cape = new PlayerCapeModel(capeRoot);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light,
                       AvatarRenderState state, float limbAngle, float limbDistance) {
        var localPlayer = Minecraft.getInstance().player;
        if (!VisualFeatureSettings.cape || localPlayer == null || state.id != localPlayer.getId()
                || !state.showCape || state.isInvisibleToPlayer || state.isSpectator) return;
        cape.setupAnim(state);
        coloredCutoutModelCopyLayerRender(cape, CAPE_TEXTURE, poseStack, collector, light, state,
                0xFFFFFFFF, OverlayTexture.NO_OVERLAY);
    }
}
