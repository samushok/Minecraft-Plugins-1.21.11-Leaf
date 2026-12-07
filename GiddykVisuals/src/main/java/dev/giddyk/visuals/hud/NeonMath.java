package dev.giddyk.visuals.hud;

/** Colour and animation helpers shared by the HUD pieces. Pure Java, no Minecraft classes. */
public final class NeonMath {
    private NeonMath() {}

    /** Palindrome: the scrolling gradient loops without a seam. */
    public static final int[] NEON = {0xFF6366F1, 0xFFA855F7, 0xFFF0ABFC, 0xFFA855F7, 0xFF6366F1};

    public static int lerpColor(int a, int b, float t) {
        int ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
        int br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        int r = (int) (ar + (br - ar) * t);
        int g = (int) (ag + (bg - ag) * t);
        int bl = (int) (ab + (bb - ab) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    /** u in [0,1) -> colour on the neon gradient. */
    public static int neon(float u) {
        float p = u * (NEON.length - 1);
        int i = Math.min((int) p, NEON.length - 2);
        return lerpColor(NEON[i], NEON[i + 1], p - i);
    }

    /** One full scroll cycle every 2.5 seconds. */
    public static float phase(long nanos) {
        return (nanos % 2_500_000_000L) / 2.5e9f;
    }

    /** Multiply the alpha channel by k (0..1). */
    public static int mulAlpha(int argb, float k) {
        int a = (int) (((argb >>> 24) & 255) * Math.max(0f, Math.min(1f, k)));
        return (a << 24) | (argb & 0xFFFFFF);
    }
}
