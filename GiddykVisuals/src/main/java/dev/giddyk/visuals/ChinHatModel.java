package dev.giddyk.visuals;

import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;

public final class ChinHatModel extends Model<AvatarRenderState> {
    private final ModelPart umbrellaBrim;
    private final ModelPart umbrellaTop;
    private final ModelPart umbrellaCrown;
    private final ModelPart capCrown;
    private final ModelPart capVisor;

    public ChinHatModel(ModelPart root) {
        super(root, RenderTypes::entityCutoutNoCull);
        umbrellaBrim = root.getChild("umbrella_brim");
        umbrellaTop = root.getChild("umbrella_top");
        umbrellaCrown = root.getChild("umbrella_crown");
        capCrown = root.getChild("cap_crown");
        capVisor = root.getChild("cap_visor");
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("umbrella_brim",
                CubeListBuilder.create().texOffs(0, 0)
                        .addBox(-10.0F, -8.4F, -10.0F, 20.0F, 1.0F, 20.0F), PartPose.ZERO);
        root.addOrReplaceChild("umbrella_top",
                CubeListBuilder.create().texOffs(0, 0)
                        .addBox(-7.0F, -9.2F, -7.0F, 14.0F, 1.0F, 14.0F), PartPose.ZERO);
        root.addOrReplaceChild("umbrella_crown",
                CubeListBuilder.create().texOffs(0, 0)
                        .addBox(-4.0F, -12.5F, -4.0F, 8.0F, 3.5F, 8.0F), PartPose.ZERO);
        root.addOrReplaceChild("cap_crown",
                CubeListBuilder.create().texOffs(0, 0)
                        .addBox(-4.2F, -11.0F, -4.2F, 8.4F, 4.0F, 8.4F), PartPose.ZERO);
        root.addOrReplaceChild("cap_visor",
                CubeListBuilder.create().texOffs(0, 0)
                        .addBox(-5.5F, -8.4F, -7.5F, 11.0F, 1.0F, 5.5F), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 32);
    }

    @Override
    public void setupAnim(AvatarRenderState state) {
        root().resetPose();
        boolean cap = Math.floorMod(VisualFeatureSettings.chinHatStyle, 3) == 1;
        umbrellaBrim.visible = !cap;
        umbrellaTop.visible = !cap;
        umbrellaCrown.visible = !cap;
        capCrown.visible = cap;
        capVisor.visible = cap;
    }
}
