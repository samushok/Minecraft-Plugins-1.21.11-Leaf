package dev.giddyk.visuals;

import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4fc;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Small OBJ reader for the supplied Giddyk reference pack.
 *
 * It keeps each object's declared local origin, triangulates polygon faces,
 * and retains OBJ line records separately (the block outline is line geometry).
 * Meshes are loaded once and reused; nothing is parsed per frame.
 */
final class ReferenceModelPack {
    private static final String RESOURCE =
            "/assets/" + GiddykVisualsClient.MOD_ID + "/models/reference_pack.obj";
    private static final String MATERIAL_RESOURCE =
            "/assets/" + GiddykVisualsClient.MOD_ID + "/models/giddyk_visuals_pack.mtl";
    private static final Map<String, Mesh> MESHES = load();
    private static final Map<String, Float> MATERIAL_OPACITY = loadMaterialOpacity();

    private ReferenceModelPack() {}

    static void initialize() {
        GiddykVisualsClient.LOGGER.info("Loaded {} reference OBJ objects.", MESHES.size());
        if (MESHES.size() != 14) {
            GiddykVisualsClient.LOGGER.warn("Reference OBJ pack object count differs from the updated 14-object pack: {}.",
                    MESHES.size());
        }
    }

    static boolean render(String objectName, VertexConsumer out, Matrix4fc matrix,
                          double centerX, double centerY, double centerZ,
                          double scaleX, double scaleY, double scaleZ,
                          double yaw, double tiltZ, int color, float alpha) {
        return render(objectName, out, matrix, centerX, centerY, centerZ,
                scaleX, scaleY, scaleZ, yaw, tiltZ, 0.0, color, alpha);
    }

    /** Render a model with explicit yaw, local spin and pitch orientation. */
    static boolean renderOriented(String objectName, VertexConsumer out, Matrix4fc matrix,
                                  double centerX, double centerY, double centerZ,
                                  double scaleX, double scaleY, double scaleZ,
                                  double yaw, double spin, double pitch,
                                  int color, float alpha) {
        return render(objectName, out, matrix, centerX, centerY, centerZ,
                scaleX, scaleY, scaleZ, yaw, spin, pitch, color, alpha);
    }

    /** Render a flat OBJ sprite as a camera-facing billboard. */
    static boolean renderBillboard(String objectName, VertexConsumer out, Matrix4fc matrix,
                                   double centerX, double centerY, double centerZ,
                                   double scale, double yaw, double pitch,
                                   int color, float alpha) {
        return renderBillboard(objectName, out, matrix, centerX, centerY, centerZ,
                scale, yaw, pitch, 0.0, color, alpha);
    }

    /** Render a camera-facing billboard with an additional spin in its own plane. */
    static boolean renderBillboard(String objectName, VertexConsumer out, Matrix4fc matrix,
                                   double centerX, double centerY, double centerZ,
                                   double scale, double yaw, double pitch, double rotation,
                                   int color, float alpha) {
        return render(objectName, out, matrix, centerX, centerY, centerZ,
                scale, scale, scale, yaw, rotation, pitch, color, alpha);
    }

    private static boolean render(String objectName, VertexConsumer out, Matrix4fc matrix,
                                  double centerX, double centerY, double centerZ,
                                  double scaleX, double scaleY, double scaleZ,
                                  double yaw, double tiltZ, double pitch,
                                  int color, float alpha) {
        Mesh mesh = MESHES.get(objectName);
        if (mesh == null || mesh.parts.isEmpty()) return false;

        int red = (color >>> 16) & 255;
        int green = (color >>> 8) & 255;
        int blue = color & 255;

        double cy = Math.cos(yaw), sy = Math.sin(yaw);
        double cz = Math.cos(tiltZ), sz = Math.sin(tiltZ);
        for (Part part : mesh.parts) {
            float[] triangles = part.triangles;
            int partColor = materialColor(objectName, part.material, color);
            int a = clamp(Math.round(alpha * MATERIAL_OPACITY.getOrDefault(part.material, 1.0f) * 255.0f));
            int partRed = (partColor >>> 16) & 255;
            int partGreen = (partColor >>> 8) & 255;
            int partBlue = partColor & 255;
            for (int i = 0; i + 8 < triangles.length; i += 9) {
                float[] p0 = transform(triangles, i, centerX, centerY, centerZ,
                        scaleX, scaleY, scaleZ, cy, sy, cz, sz, pitch);
                float[] p1 = transform(triangles, i + 3, centerX, centerY, centerZ,
                        scaleX, scaleY, scaleZ, cy, sy, cz, sz, pitch);
                float[] p2 = transform(triangles, i + 6, centerX, centerY, centerZ,
                        scaleX, scaleY, scaleZ, cy, sy, cz, sz, pitch);

                out.addVertex(matrix, p0[0], p0[1], p0[2]).setColor(partRed, partGreen, partBlue, a);
                out.addVertex(matrix, p1[0], p1[1], p1[2]).setColor(partRed, partGreen, partBlue, a);
                out.addVertex(matrix, p2[0], p2[1], p2[2]).setColor(partRed, partGreen, partBlue, a);
                // debugQuads uses QUADS; duplicate the final corner to submit one triangle.
                out.addVertex(matrix, p2[0], p2[1], p2[2]).setColor(partRed, partGreen, partBlue, a);
            }
        }
        return true;
    }

    /** Returns XYZ endpoints for each OBJ "l" segment, already shifted to the object's local origin. */
    static float[] lineSegments(String objectName) {
        Mesh mesh = MESHES.get(objectName);
        return mesh == null ? new float[0] : mesh.lines;
    }

    private static float[] transform(float[] source, int offset,
                                     double centerX, double centerY, double centerZ,
                                     double scaleX, double scaleY, double scaleZ,
                                     double cy, double sy, double cz, double sz, double pitch) {
        double x = source[offset] * scaleX;
        double y = source[offset + 1] * scaleY;
        double z = source[offset + 2] * scaleZ;

        // Lean the shard around its local Z axis, then orbit it around the target on Y.
        double tiltedX = x * cz - y * sz;
        double tiltedY = x * sz + y * cz;
        double cp = Math.cos(pitch), sp = Math.sin(pitch);
        double pitchedY = tiltedY * cp - z * sp;
        double pitchedZ = tiltedY * sp + z * cp;
        double worldX = tiltedX * cy + pitchedZ * sy;
        double worldZ = -tiltedX * sy + pitchedZ * cy;
        return new float[]{
                (float) (centerX + worldX),
                (float) (centerY + pitchedY),
                (float) (centerZ + worldZ)
        };
    }

    /** Read the MTL transparency values once; OBJ geometry remains cached separately. */
    private static Map<String, Float> loadMaterialOpacity() {
        Map<String, Float> opacity = new LinkedHashMap<>();
        try (InputStream stream = ReferenceModelPack.class.getResourceAsStream(MATERIAL_RESOURCE)) {
            if (stream == null) throw new IllegalStateException("Missing " + MATERIAL_RESOURCE);
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String current = null;
                String line;
                while ((line = reader.readLine()) != null) {
                    String value = line.trim();
                    if (value.startsWith("newmtl ")) {
                        current = value.substring(7).trim();
                    } else if (current != null && value.startsWith("d ")) {
                        opacity.put(current, Math.max(0.0f, Math.min(1.0f,
                                Float.parseFloat(value.substring(2).trim()))));
                    } else if (current != null && value.startsWith("Tr ") && !opacity.containsKey(current)) {
                        opacity.put(current, Math.max(0.0f, Math.min(1.0f,
                                1.0f - Float.parseFloat(value.substring(3).trim()))));
                    }
                }
            }
        } catch (Exception exception) {
            GiddykVisualsClient.LOGGER.warn("Could not parse Giddyk MTL opacity values; using opaque material defaults.", exception);
        }
        return Map.copyOf(opacity);
    }

    private static int materialColor(String objectName, String material, int fallback) {
        if ("snowflake_particle".equals(objectName) && "snow_white".equals(material)) {
            return 0xFFCCEBFF;
        }
        return fallback;
    }

    private static int clamp(int value) {
        return Math.max(0, Math.min(255, value));
    }

    private static Map<String, Mesh> load() {
        Map<String, Mesh> result = new LinkedHashMap<>();
        try (InputStream stream = ReferenceModelPack.class.getResourceAsStream(RESOURCE)) {
            if (stream == null) throw new IllegalStateException("Missing " + RESOURCE);
            List<double[]> vertices = new ArrayList<>();
            Builder current = null;

            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    String s = line.trim();
                    if (s.isEmpty()) continue;

                    if (s.startsWith("o ")) {
                        if (current != null) result.put(current.name, current.finish());
                        current = new Builder(s.substring(2).trim());
                    } else if (s.startsWith("# local origin") && current != null) {
                        int open = s.indexOf('('), close = s.indexOf(')');
                        if (open >= 0 && close > open) {
                            String[] values = s.substring(open + 1, close).split(",");
                            if (values.length == 3) {
                                current.origin[0] = Double.parseDouble(values[0].trim());
                                current.origin[1] = Double.parseDouble(values[1].trim());
                                current.origin[2] = Double.parseDouble(values[2].trim());
                            }
                        }
                    } else if (s.startsWith("v ")) {
                        String[] p = s.split("\\s+");
                        vertices.add(new double[]{
                                Double.parseDouble(p[1]), Double.parseDouble(p[2]), Double.parseDouble(p[3])
                        });
                    } else if (s.startsWith("usemtl ") && current != null) {
                        current.material = s.substring(7).trim();
                    } else if (s.startsWith("f ") && current != null) {
                        String[] tokens = s.substring(2).trim().split("\\s+");
                        if (tokens.length >= 3) {
                            int[] face = new int[tokens.length];
                            for (int i = 0; i < tokens.length; i++) {
                                String index = tokens[i].split("/", 2)[0];
                                int raw = Integer.parseInt(index);
                                face[i] = raw > 0 ? raw - 1 : vertices.size() + raw;
                            }
                            for (int i = 1; i < face.length - 1; i++) {
                                current.addTriangle(vertices, face[0], face[i], face[i + 1]);
                            }
                        }
                    } else if (s.startsWith("l ") && current != null) {
                        String[] tokens = s.substring(2).trim().split("\\s+");
                        int previous = -1;
                        for (String token : tokens) {
                            String index = token.split("/", 2)[0];
                            int raw = Integer.parseInt(index);
                            int next = raw > 0 ? raw - 1 : vertices.size() + raw;
                            if (previous >= 0) current.addLine(vertices, previous, next);
                            previous = next;
                        }
                    }
                }
            }
            if (current != null) result.put(current.name, current.finish());
        } catch (Exception exception) {
            GiddykVisualsClient.LOGGER.error("Could not parse supplied Giddyk reference OBJ pack.", exception);
            return Map.of();
        }
        return Map.copyOf(result);
    }

    private static final class Builder {
        private final String name;
        private final double[] origin = new double[3];
        private String material = "default";
        private final Map<String, List<Float>> triangles = new LinkedHashMap<>();
        private final List<Float> lines = new ArrayList<>();

        private Builder(String name) { this.name = name; }

        private void addTriangle(List<double[]> vertices, int a, int b, int c) {
            List<Float> out = triangles.computeIfAbsent(material, ignored -> new ArrayList<>());
            addLocal(out, vertices, a);
            addLocal(out, vertices, b);
            addLocal(out, vertices, c);
        }

        private void addLine(List<double[]> vertices, int a, int b) {
            addLocal(lines, vertices, a);
            addLocal(lines, vertices, b);
        }

        private void addLocal(List<Float> out, List<double[]> vertices, int index) {
            if (index < 0 || index >= vertices.size()) {
                throw new IllegalArgumentException("OBJ index outside vertex table in " + name);
            }
            double[] v = vertices.get(index);
            out.add((float) (v[0] - origin[0]));
            out.add((float) (v[1] - origin[1]));
            out.add((float) (v[2] - origin[2]));
        }

        private Mesh finish() {
            List<Part> parts = new ArrayList<>();
            for (Map.Entry<String, List<Float>> entry : triangles.entrySet()) {
                float[] values = new float[entry.getValue().size()];
                for (int i = 0; i < values.length; i++) values[i] = entry.getValue().get(i);
                parts.add(new Part(entry.getKey(), values));
            }
            float[] lineValues = new float[lines.size()];
            for (int i = 0; i < lineValues.length; i++) lineValues[i] = lines.get(i);
            return new Mesh(List.copyOf(parts), lineValues);
        }
    }

    private record Part(String material, float[] triangles) {}
    private record Mesh(List<Part> parts, float[] lines) {}
}
