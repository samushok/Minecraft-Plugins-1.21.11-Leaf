package dev.giddyk.visuals.overlay;

/**
 * Block overlay "Glass Fill": a translucent cube around the targeted block with a soft animated nebula tint and brighter,
 * glowing edges. Pure Java, no Minecraft classes. The cube is built from small quads with a colour (ARGB) at every vertex,
 * so Minecraft only has to draw translucent coloured quads: no custom shader.
 *
 * Coordinates: the mesh is expressed relative to the MIN CORNER of the block (0..1 is the block). The cube is 1.006 wide,
 * i.e. it sits 0.003 OUTSIDE the block on every side, so it is never hidden inside the block. NEVER shrink it.
 * World position of a vertex = blockPos + vertex. Minecraft rendering is camera-relative: subtract the camera position.
 */
public final class GlassOverlay {
    private GlassOverlay() {}

    /** Half size of the cube: 0.5 (half a block) + 0.003. */
    public static final float HALF = 0.503f;
    /** Grid cells per face edge. */
    public static final int N = 16;

    private static final float[][] NORMAL = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
    private static final float[][] U = {{0, 1, 0}, {0, 0, 1}, {0, 0, 1}, {1, 0, 0}, {1, 0, 0}, {0, 1, 0}};
    private static final float[][] V = {{0, 0, 1}, {0, 1, 0}, {1, 0, 0}, {0, 0, 1}, {0, 1, 0}, {1, 0, 0}};
    // u x v = normal for every face, so (i,j) (i+1,j) (i+1,j+1) (i,j+1) is counter-clockwise seen from outside.

    /** Output buffer. Reuse one instance every frame. */
    public static final class Mesh {
        /** x, y, z per vertex, relative to the block's min corner. */
        public final float[] pos = new float[6 * N * N * 4 * 3];
        /** ARGB per vertex. */
        public final int[] argb = new int[6 * N * N * 4];
        /** Number of vertices written (a multiple of 4: GL_QUADS). */
        public int vertices;
        private final float[] gp = new float[(N + 1) * (N + 1) * 3];
        private final int[] gc = new int[(N + 1) * (N + 1)];
    }

    private static float clamp01(float v) { return v < 0f ? 0f : (v > 1f ? 1f : v); }
    private static float lerp(float a, float b, float t) { return a + (b - a) * t; }
    private static float smoothstep(float a, float b, float x) {
        float t = clamp01((x - a) / (b - a));
        return t * t * (3f - 2f * t);
    }
    private static int ch(float v) { return Math.round(clamp01(v) * 255f); }

    /**
     * Colour of the glass at a point of the cube surface.
     * @param px,py,pz point relative to the block CENTRE, |component| <= HALF
     * @param t        time in seconds
     * @param alpha    overall opacity multiplier (1 = default)
     */
    public static int colorAt(float px, float py, float pz, float t, float alpha) {
        float ax = Math.abs(px) / HALF, ay = Math.abs(py) / HALF, az = Math.abs(pz) / HALF;
        float mx = Math.max(ax, Math.max(ay, az)), mn = Math.min(ax, Math.min(ay, az));
        float md = ax + ay + az - mx - mn;
        float edge = smoothstep(0.78f, 1.0f, md);
        float n = (float) (StrictMath.sin(px * 7f + t * 1.3f) + StrictMath.sin(py * 8f - t * 1.1f) + StrictMath.sin(pz * 6f + t * 0.9f));
        n = clamp01(n * 0.16f + 0.5f);
        float r = lerp(0.39f, 0.94f, n) + edge * 0.25f;
        float g = lerp(0.40f, 0.67f, n) + edge * 0.25f;
        float b = lerp(0.95f, 0.99f, n) + edge * 0.25f;
        float a = (0.20f + 0.14f * n + 0.45f * edge) * alpha;
        return (ch(a) << 24) | (ch(r) << 16) | (ch(g) << 8) | ch(b);
    }

    /**
     * Fill the mesh with the faces the camera can see.
     * @param t time in seconds
     * @param alpha opacity multiplier
     * @param camX,camY,camZ camera position relative to the block CENTRE
     */
    public static void build(Mesh m, float t, float alpha, float camX, float camY, float camZ) {
        m.vertices = 0;
        float[] cam = {camX, camY, camZ};
        for (int f = 0; f < 6; f++) {
            float[] n = NORMAL[f], u = U[f], v = V[f];
            if (cam[0] * n[0] + cam[1] * n[1] + cam[2] * n[2] <= HALF) continue;
            for (int j = 0; j <= N; j++) {
                for (int i = 0; i <= N; i++) {
                    float a = (i / (float) N * 2f - 1f) * HALF, b = (j / (float) N * 2f - 1f) * HALF;
                    int k = j * (N + 1) + i;
                    float x = n[0] * HALF + u[0] * a + v[0] * b;
                    float y = n[1] * HALF + u[1] * a + v[1] * b;
                    float z = n[2] * HALF + u[2] * a + v[2] * b;
                    m.gp[k * 3] = x; m.gp[k * 3 + 1] = y; m.gp[k * 3 + 2] = z;
                    m.gc[k] = colorAt(x, y, z, t, alpha);
                }
            }
            for (int j = 0; j < N; j++) {
                for (int i = 0; i < N; i++) {
                    int[] ks = {j * (N + 1) + i, j * (N + 1) + i + 1, (j + 1) * (N + 1) + i + 1, (j + 1) * (N + 1) + i};
                    for (int q = 0; q < 4; q++) {
                        int k = ks[q], o = m.vertices++;
                        m.pos[o * 3] = m.gp[k * 3] + 0.5f;
                        m.pos[o * 3 + 1] = m.gp[k * 3 + 1] + 0.5f;
                        m.pos[o * 3 + 2] = m.gp[k * 3 + 2] + 0.5f;
                        m.argb[o] = m.gc[k];
                    }
                }
            }
        }
    }

    /** Fit a mesh to a non-full block shape; the result remains 0.003 outside the bounds. */
    public static void fitToBounds(Mesh m, float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
        float ex = maxX - minX + 0.006f, ey = maxY - minY + 0.006f, ez = maxZ - minZ + 0.006f;
        for (int i = 0; i < m.vertices; i++) {
            m.pos[i * 3] = minX - 0.003f + (m.pos[i * 3] + 0.003f) / 1.006f * ex;
            m.pos[i * 3 + 1] = minY - 0.003f + (m.pos[i * 3 + 1] + 0.003f) / 1.006f * ey;
            m.pos[i * 3 + 2] = minZ - 0.003f + (m.pos[i * 3 + 2] + 0.003f) / 1.006f * ez;
        }
    }
}
