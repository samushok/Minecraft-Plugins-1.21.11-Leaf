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
    private final ModelPart[] umbrellaParts = new ModelPart[14];
    private final ModelPart[] capParts = new ModelPart[5];

    public ChinHatModel(ModelPart root) {
        super(root, RenderTypes::entityCutoutNoCull);
        String[] umbrellaNames = {
                "umbrella_brim", "umbrella_underbrim", "umbrella_top",
                "umbrella_mid", "umbrella_peak", "umbrella_crown",
                "umbrella_rib_0", "umbrella_rib_1", "umbrella_rib_2", "umbrella_rib_3",
                "umbrella_rib_4", "umbrella_rib_5", "umbrella_rib_6", "umbrella_rib_7"
        };
        for (int i = 0; i < umbrellaNames.length; i++) {
            umbrellaParts[i] = root.getChild(umbrellaNames[i]);
        }
        String[] capNames = {"cap_crown", "cap_visor", "cap_band", "cap_button", "cap_visor_under"};
        for (int i = 0; i < capNames.length; i++) {
            capParts[i] = root.getChild(capNames[i]);
        }
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // A broad, gently stepped Chinese umbrella silhouette with a clean lower lip.
        root.addOrReplaceChild("umbrella_brim",
                CubeListBuilder.create().texOffs(0, 0)
                        .addBox(-10.0F, -8.15F, -10.0F, 20.0F, 1.0F, 20.0F), PartPose.ZERO);
        root.addOrReplaceChild("umbrella_underbrim",
                CubeListBuilder.create().texOffs(0, 0)
                        .addBox(-9.2F, -7.65F, -9.2F, 18.4F, 0.45F, 18.4F), PartPose.ZERO);
        root.addOrReplaceChild("umbrella_top",
                CubeListBuilder.create().texOffs(0, 0)
                        .addBox(-8.0F, -9.0F, -8.0F, 16.0F, 1.0F, 16.0F), PartPose.ZERO);
        root.addOrReplaceChild("umbrella_mid",
                CubeListBuilder.create().texOffs(0, 0)
                        .addBox(-6.0F, -10.0F, -6.0F, 12.0F, 1.0F, 12.0F), PartPose.ZERO);
        root.addOrReplaceChild("umbrella_peak",
                CubeListBuilder.create().texOffs(0, 0)
                        .addBox(-4.0F, -11.0F, -4.0F, 8.0F, 1.0F, 8.0F), PartPose.ZERO);
        root.addOrReplaceChild("umbrella_crown",
                CubeListBuilder.create().texOffs(0, 0)
                        .addBox(-1.5F, -12.0F, -1.5F, 3.0F, 1.0F, 3.0F), PartPose.ZERO);

        // Eight subtle radial ribs make the canopy read as a crafted hat instead of a stack of cubes.
        for (int i = 0; i < 8; i++) {
            float angle = (float) (Math.PI * 2.0 * i / 8.0);
            root.addOrReplaceChild("umbrella_rib_" + i,
                    CubeListBuilder.create().texOffs(0, 0)
                            .addBox(-0.22F, -8.75F, -8.7F, 0.44F, 0.32F, 7.0F),
                    PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, angle, 0.0F));
        }

        // A compact peaked cap with a curved-looking stepped crown, band and layered visor.
        root.addOrReplaceChild("cap_crown",
                CubeListBuilder.create().texOffs(0, 0)
                        .addBox(-4.2F, -11.0F, -4.2F, 8.4F, 4.0F, 8.4F), PartPose.ZERO);
        root.addOrReplaceChild("cap_visor",
                CubeListBuilder.create().texOffs(0, 0)
                        .addBox(-5.5F, -8.35F, -8.0F, 11.0F, 0.9F, 6.0F), PartPose.ZERO);
        root.addOrReplaceChild("cap_band",
                CubeListBuilder.create().texOffs(0, 0)
                        .addBox(-4.35F, -8.0F, -4.35F, 8.7F, 0.65F, 8.7F), PartPose.ZERO);
        root.addOrReplaceChild("cap_button",
                CubeListBuilder.create().texOffs(0, 0)
                        .addBox(-0.65F, -11.35F, -0.65F, 1.3F, 0.45F, 1.3F), PartPose.ZERO);
        root.addOrReplaceChild("cap_visor_under",
                CubeListBuilder.create().texOffs(0, 0)
                        .addBox(-5.0F, -7.95F, -7.65F, 10.0F, 0.35F, 5.3F), PartPose.ZERO);

        return LayerDefinition.create(mesh, 64, 32);
    }

    @Override
    public void setupAnim(AvatarRenderState state) {
        root().resetPose();
        boolean cap = Math.floorMod(VisualFeatureSettings.chinHatStyle, 3) == 1;
        for (ModelPart part : umbrellaParts) part.visible = !cap;
        for (ModelPart part : capParts) part.visible = cap;
    }
}
