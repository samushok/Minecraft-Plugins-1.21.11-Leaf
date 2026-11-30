package dev.giddyk.visuals;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Matrix4f;

final class WorldVisualRenderer {
    private static final int[][] BOX_EDGES = {
            {0, 1}, {0, 2}, {1, 3}, {2, 3},
            {4, 5}, {4, 6}, {5, 7}, {6, 7},
            {0, 4}, {1, 5}, {2, 6}, {3, 7}
    };

    private WorldVisualRenderer() {}

    static void register() {
        WorldRenderEvents.BEFORE_DEBUG_RENDER.register(WorldVisualRenderer::render);
    }

    private static void render(WorldRenderContext context) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.level == null || client.screen != null
                || context.consumers() == null) return;

        Vec3 camera = context.worldState().cameraRenderState.pos;
        PoseStack poseStack = context.matrices();
        poseStack.pushPose();
        poseStack.translate(-camera.x, -camera.y, -camera.z);

        boolean blockHighlight = VisualFeatureSettings.enabled("BlockHighLight");
        boolean entityEsp = VisualFeatureSettings.enabled("Dog");
        boolean targetRenderBox = VisualFeatureSettings.targeting && VisualFeatureSettings.targetEspShowBox;
        if (!blockHighlight && !entityEsp && !targetRenderBox) {
            poseStack.popPose();
            return;
        }

        VertexConsumer fills = context.consumers().getBuffer(RenderTypes.debugFilledBox());
        VertexConsumer lines = context.consumers().getBuffer(RenderTypes.lines());
        PoseStack.Pose pose = poseStack.last();
        Matrix4f matrix = pose.pose();

        if (blockHighlight) renderBlockHighlight(client, fills, lines, pose, matrix);
        if (entityEsp || targetRenderBox) {
            renderEntityEsp(client, fills, lines, pose, matrix, entityEsp, targetRenderBox);
        }

        poseStack.popPose();
    }

    private static void renderBlockHighlight(Minecraft client, VertexConsumer fills,
                                             VertexConsumer lines, PoseStack.Pose pose, Matrix4f matrix) {
        if (!(client.hitResult instanceof BlockHitResult hit)) return;
        BlockPos pos = hit.getBlockPos();
        var state = client.level.getBlockState(pos);
        if (state.isAir()) return;

        VoxelShape shape = state.getShape(client.level, pos);
        if (shape.isEmpty()) shape = state.getCollisionShape(client.level, pos);
        if (shape.isEmpty()) return;

        int color = blockColor();
        // A VoxelShape can contain several boxes (stairs, fences, panes, etc.).
        // Render each component instead of expanding the whole shape to one full-size cube.
        for (AABB localBox : shape.toAabbs()) {
            AABB bounds = localBox.move(pos.getX(), pos.getY(), pos.getZ());
            double insetAmount = 0.002;
            AABB inset = new AABB(
                    bounds.minX + insetAmount, bounds.minY + insetAmount, bounds.minZ + insetAmount,
                    bounds.maxX - insetAmount, bounds.maxY - insetAmount, bounds.maxZ - insetAmount);
            if (inset.getXsize() <= 0.0 || inset.getYsize() <= 0.0 || inset.getZsize() <= 0.0) continue;

            if (VisualFeatureSettings.blockHighlightFill) {
                drawFilledBox(fills, matrix, inset, color,
                        VisualFeatureSettings.blockHighlightOpacity / 100.0f);
            }
            float lineWidth = 1.0f + VisualFeatureSettings.blockHighlightOutlineWidth * 0.62f;
            drawOutlinedBox(lines, pose, matrix, inset.inflate(0.0015), color, 0.98f, lineWidth);

            // A second, very faint inner layer gives larger components a glass-like depth.
            if (VisualFeatureSettings.blockHighlightFill && VisualFeatureSettings.blockHighlightInnerGlow
                    && inset.getXsize() > 0.16 && inset.getYsize() > 0.16 && inset.getZsize() > 0.16) {
                AABB inner = new AABB(
                        inset.minX + inset.getXsize() * 0.18, inset.minY + inset.getYsize() * 0.18,
                        inset.minZ + inset.getZsize() * 0.18,
                        inset.maxX - inset.getXsize() * 0.18, inset.maxY - inset.getYsize() * 0.18,
                        inset.maxZ - inset.getZsize() * 0.18);
                drawFilledBox(fills, matrix, inner, color, 0.045f);
            }
        }
    }

    private static void renderEntityEsp(Minecraft client, VertexConsumer fills,
                                        VertexConsumer lines, PoseStack.Pose pose, Matrix4f matrix,
                                        boolean universalEsp, boolean targetRenderBox) {
        Entity retainedTarget = GiddykVisualsClient.targetEspTarget();

        if (universalEsp) {
            var entities = client.level.getEntities(client.player,
                    client.player.getBoundingBox().inflate(VisualFeatureSettings.entityEspRange), Entity::isAlive);
            int color = entityEspColor();
            float fillAlpha = VisualFeatureSettings.entityEspOpacity / 100.0f;
            float lineWidth = 0.85f + VisualFeatureSettings.entityEspOutlineWidth * 0.48f;

            for (Entity entity : entities) {
                if (entity == client.player) continue;
                // Never enumerate or display invisible players unless this exact entity was directly attacked.
                if (entity instanceof Player player && player.isInvisible() && entity != retainedTarget) continue;

                AABB source = entity.getBoundingBox();
                AABB box = new AABB(
                        source.minX - 0.018, source.minY + 0.012, source.minZ - 0.018,
                        source.maxX + 0.018, source.maxY - 0.012, source.maxZ + 0.018);
                if (fillAlpha > 0.0f) drawFilledBox(fills, matrix, box, color, fillAlpha);
                drawOutlinedBox(lines, pose, matrix, box, color, 0.82f, lineWidth);
            }
        }

        // Target Render is independent: it emphasizes only the currently retained target.
        if (targetRenderBox && retainedTarget != null && retainedTarget != client.player
                && !retainedTarget.isRemoved() && retainedTarget.level() == client.level) {
            AABB source = retainedTarget.getBoundingBox();
            AABB targetBox = new AABB(
                    source.minX - 0.032, source.minY + 0.004, source.minZ - 0.032,
                    source.maxX + 0.032, source.maxY - 0.004, source.maxZ + 0.032);
            int color = targetColor();
            drawFilledBox(fills, matrix, targetBox, color, 0.09f);
            drawOutlinedBox(lines, pose, matrix, targetBox, color, 1.0f, 2.2f);
        }
    }

    private static void drawFilledBox(VertexConsumer consumer, Matrix4f matrix,
                                      AABB box, int rgb, float alpha) {
        float red = ((rgb >> 16) & 0xFF) / 255.0f;
        float green = ((rgb >> 8) & 0xFF) / 255.0f;
        float blue = (rgb & 0xFF) / 255.0f;

        float x0 = (float) box.minX, y0 = (float) box.minY, z0 = (float) box.minZ;
        float x1 = (float) box.maxX, y1 = (float) box.maxY, z1 = (float) box.maxZ;

        quad(consumer, matrix, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, red, green, blue, alpha);
        quad(consumer, matrix, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, red, green, blue, alpha);
        quad(consumer, matrix, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, red, green, blue, alpha);
        quad(consumer, matrix, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, red, green, blue, alpha);
        quad(consumer, matrix, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, red, green, blue, alpha);
        quad(consumer, matrix, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, red, green, blue, alpha);
    }

    private static void quad(VertexConsumer consumer, Matrix4f matrix,
                             float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz,
                             float red, float green, float blue, float alpha) {
        consumer.addVertex(matrix, ax, ay, az).setColor(red, green, blue, alpha);
        consumer.addVertex(matrix, bx, by, bz).setColor(red, green, blue, alpha);
        consumer.addVertex(matrix, cx, cy, cz).setColor(red, green, blue, alpha);
        consumer.addVertex(matrix, dx, dy, dz).setColor(red, green, blue, alpha);
    }

    private static void drawOutlinedBox(VertexConsumer consumer, PoseStack.Pose pose,
                                        Matrix4f matrix, AABB box, int rgb,
                                        float alpha, float width) {
        double[][] points = {
                {box.minX, box.minY, box.minZ}, {box.maxX, box.minY, box.minZ},
                {box.minX, box.minY, box.maxZ}, {box.maxX, box.minY, box.maxZ},
                {box.minX, box.maxY, box.minZ}, {box.maxX, box.maxY, box.minZ},
                {box.minX, box.maxY, box.maxZ}, {box.maxX, box.maxY, box.maxZ}
        };
        float red = ((rgb >> 16) & 0xFF) / 255.0f;
        float green = ((rgb >> 8) & 0xFF) / 255.0f;
        float blue = (rgb & 0xFF) / 255.0f;
        consumer.setLineWidth(width);

        for (int[] edge : BOX_EDGES) {
            double[] start = points[edge[0]];
            double[] end = points[edge[1]];
            consumer.addVertex(matrix, (float) start[0], (float) start[1], (float) start[2])
                    .setColor(red, green, blue, alpha).setNormal(pose, 0.0f, 1.0f, 0.0f);
            consumer.addVertex(matrix, (float) end[0], (float) end[1], (float) end[2])
                    .setColor(red, green, blue, alpha).setNormal(pose, 0.0f, 1.0f, 0.0f);
        }
    }

    private static int blockColor() {
        return switch (Math.floorMod(VisualFeatureSettings.blockHighlightColor, 4)) {
            case 0 -> 0xFF42F5E9;
            case 1 -> 0xFFFF4BC8;
            case 2 -> 0xFF568BFF;
            default -> rainbowColor(0.22f);
        };
    }

    private static int entityEspColor() {
        return switch (Math.floorMod(VisualFeatureSettings.entityEspColor, 4)) {
            case 0 -> 0xFF39F4FF;
            case 1 -> 0xFFFF38B8;
            case 2 -> 0xFF416CFF;
            default -> rainbowColor(0.18f);
        };
    }

    private static int targetColor() {
        return switch (Math.floorMod(VisualFeatureSettings.targetEspColor, 4)) {
            case 0 -> 0xFF39F4FF;
            case 1 -> 0xFFFF38B8;
            case 2 -> 0xFF416CFF;
            default -> rainbowColor(0.35f);
        };
    }

    private static int rainbowColor(float offset) {
        float hue = (float) ((offset + (System.currentTimeMillis() % 5000L) / 5000.0) % 1.0);
        return java.awt.Color.HSBtoRGB(hue, 0.82f, 1.0f) & 0xFFFFFF;
    }
}
