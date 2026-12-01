package dev.giddyk.visuals;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.zip.GZIPInputStream;

/** Loads the supplied OBJ as a compact triangle mesh and submits it through Minecraft's deferred renderer. */
final class ChinHatObjMesh {
    private static final float HAT_SCALE = 6.5F / 16.0F; // Convert OBJ model pixels to entity-local blocks.
    private static final Mesh MESH = load();

    private ChinHatObjMesh() {}

    static void render(PoseStack.Pose pose, VertexConsumer buffer, int argb) {
        Mesh mesh = MESH;
        if (mesh == null) return;

        int red = (argb >>> 16) & 0xFF;
        int green = (argb >>> 8) & 0xFF;
        int blue = argb & 0xFF;
        int alpha = (argb >>> 24) & 0xFF;

        // The OBJ's brim spans 2 units. Ten model pixels per OBJ unit gives the intended
        // ~20-pixel brim; the base sits just above the player's head.
        for (int i = 0; i < mesh.indices.length; i += 3) {
            // Y is inverted for Minecraft model space, so reverse winding to keep front faces visible.
            emit(mesh, mesh.indices[i], pose, buffer, red, green, blue, alpha);
            emit(mesh, mesh.indices[i + 2], pose, buffer, red, green, blue, alpha);
            emit(mesh, mesh.indices[i + 1], pose, buffer, red, green, blue, alpha);
        }
    }

    private static void emit(Mesh mesh, int index, PoseStack.Pose pose, VertexConsumer buffer,
                             int red, int green, int blue, int alpha) {
        int p = index * 3;
        float x = mesh.positions[p] * HAT_SCALE;
        float y = -mesh.positions[p + 1] * HAT_SCALE - 8.5F / 16.0F;
        float z = mesh.positions[p + 2] * HAT_SCALE;
        float nx = mesh.normals[p];
        float ny = -mesh.normals[p + 1];
        float nz = mesh.normals[p + 2];

        buffer.addVertex(pose, x, y, z)
                .setColor(red, green, blue, alpha)
                .setUv(0.0F, 0.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(pose, nx, ny, nz);
    }

    private static Mesh load() {
        String path = "/assets/" + GiddykVisualsClient.MOD_ID + "/models/china_hat.mesh.gz";
        try (InputStream resource = ChinHatObjMesh.class.getResourceAsStream(path)) {
            if (resource == null) throw new IllegalStateException("Missing resource " + path);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (GZIPInputStream gzip = new GZIPInputStream(resource)) {
                gzip.transferTo(out);
            }
            ByteBuffer data = ByteBuffer.wrap(out.toByteArray()).order(ByteOrder.LITTLE_ENDIAN);
            if (data.get() != 'G' || data.get() != 'V' || data.get() != 'M' || data.get() != '2') {
                throw new IllegalStateException("Invalid China Hat mesh header");
            }
            int vertexCount = Short.toUnsignedInt(data.getShort());
            int triangleCount = Short.toUnsignedInt(data.getShort());
            float[] positions = new float[vertexCount * 3];
            float[] normals = new float[vertexCount * 3];

            for (int i = 0; i < vertexCount; i++) {
                int p = i * 3;
                positions[p] = data.getShort() / 32767.0F;
                positions[p + 1] = data.getShort() / 32767.0F;
                positions[p + 2] = data.getShort() / 32767.0F;
                float ox = data.get() / 127.0F;
                float oy = data.get() / 127.0F;
                float oz = 1.0F - Math.abs(ox) - Math.abs(oy);
                if (oz < 0.0F) {
                    float oldX = ox;
                    ox = (1.0F - Math.abs(oy)) * Math.signum(oldX);
                    oy = (1.0F - Math.abs(oldX)) * Math.signum(oy);
                }
                float length = (float) Math.sqrt(ox * ox + oy * oy + oz * oz);
                normals[p] = ox / length;
                normals[p + 1] = oy / length;
                normals[p + 2] = oz / length;
            }

            int[] indices = new int[triangleCount * 3];
            int previous = 0;
            for (int i = 0; i < indices.length; i++) {
                int encoded = 0;
                int shift = 0;
                int next;
                do {
                    next = Byte.toUnsignedInt(data.get());
                    encoded |= (next & 0x7F) << shift;
                    shift += 7;
                } while ((next & 0x80) != 0 && shift < 35);
                int delta = (encoded >>> 1) ^ -(encoded & 1);
                previous += delta;
                if (previous < 0 || previous >= vertexCount) {
                    throw new IllegalStateException("China Hat mesh index out of range");
                }
                indices[i] = previous;
            }
            GiddykVisualsClient.LOGGER.info("Loaded supplied China Hat OBJ mesh: {} vertices, {} triangles",
                    vertexCount, triangleCount);
            return new Mesh(positions, normals, indices);
        } catch (Exception exception) {
            GiddykVisualsClient.LOGGER.error("Could not load supplied China Hat OBJ mesh.", exception);
            return null;
        }
    }

    private record Mesh(float[] positions, float[] normals, int[] indices) {}
}
