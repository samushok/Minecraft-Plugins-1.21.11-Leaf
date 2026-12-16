package dev.nextvisuals;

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

public final class NextVisualsCapeLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final Identifier CAPE_TEXTURE =
            Identifier.fromNamespaceAndPath(NextVisualsClient.MOD_ID, "textures/entity/nextvisuals_cape.png");
    private final PlayerCapeModel cape;

    public NextVisualsCapeLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent, ModelPart capeRoot) {
        super(parent);
        cape = new PlayerCapeModel(capeRoot);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light,
                       AvatarRenderState state, float limbAngle, float limbDistance) {
        // Disabled in the reference v1.0.10 task pack; keep the layer registered for compatibility.
    }}
