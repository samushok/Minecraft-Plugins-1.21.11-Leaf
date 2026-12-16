package dev.nextvisuals.hud;

/** Watermark "Neon Bar": glowing text row, scrolling neon bar, 12-segment FPS meter. Top centre, transparent. */
public final class NeonWatermark {
    private NeonWatermark() {}

    private static void row(HudCanvas c, int x, int y, String a, String s, String b, String d,
                            int ca, int cs, int cb, boolean shadow) {
        c.text(a, x, y, ca, shadow);
        x += c.textWidth(a);
        c.text(s, x, y, cs, shadow);
        x += c.textWidth(s);
        c.text(b, x, y, cb, shadow);
        x += c.textWidth(b);
        c.text(s, x, y, cs, shadow);
        x += c.textWidth(s);
        c.text(d, x, y, cb, shadow);
    }

    /** Size of the element (without the 2 px glow): the neon bar is the widest part. */
    public static HudBox measure(HudCanvas c, int fps, int ping) {
        String a = "NEXTVISUALS", s = " \u00B7 ", b = fps + " FPS", d = ping + " ms";
        int textW = c.textWidth(a) + c.textWidth(s) + c.textWidth(b) + c.textWidth(s) + c.textWidth(d);
        return new HudBox(textW + 24, 21);
    }

    /** Default position: top centre. */
    public static void render(HudCanvas c, int fps, int ping, long nanos) {
        render(c, fps, ping, nanos, c.guiWidth() / 2, 5);
    }

    /** @param cx horizontal centre of the element, @param y top of the text row */
    public static void render(HudCanvas c, int fps, int ping, long nanos, int cx, int y) {
        String a = "NEXTVISUALS", s = " \u00B7 ", b = fps + " FPS", d = ping + " ms";
        int textW = c.textWidth(a) + c.textWidth(s) + c.textWidth(b) + c.textWidth(s) + c.textWidth(d);
        int x0 = cx - textW / 2;

        // 1) glow, then the real text
        int glow = 0x40A855F7;
        int[][] offs = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
        for (int[] o : offs) row(c, x0 + o[0], y + o[1], a, s, b, d, glow, glow, glow, false);
        row(c, x0, y, a, s, b, d, 0xFFF5F3FF, 0xFFA78BFA, 0xFFF5F3FF, true);

        // 2) neon bar: 3 px below the 9 px text, 2 px high
        int barW = textW + 24, bx = cx - barW / 2, by = y + 12;
        float phase = NeonMath.phase(nanos);
        c.fill(bx - 2, by - 2, bx + barW + 2, by + 4, 0x18A855F7);
        c.fill(bx - 1, by - 1, bx + barW + 1, by + 3, 0x30A855F7);
        int st = Math.max(1, HudDraw.gradientStep);
        for (int x = 0; x < barW; x += st) {
            int e = Math.min(barW, x + st);
            float u = ((x + (st - 1) / 2f) / (float) barW + phase) % 1f;
            c.fill(bx + x, by, bx + e, by + 2, NeonMath.neon(u));
        }

        // 3) FPS meter: 12 segments, 2 px high, 2 px gap, 5 px below the bar
        int segs = 12, segW = Math.max(1, (barW - 22) / segs);
        int total = segs * segW + (segs - 1) * 2, mx = cx - total / 2, my = by + 7;
        int lit = Math.round(Math.min(fps, 160) / 160f * segs);
        for (int i = 0; i < segs; i++) {
            int sx = mx + i * (segW + 2);
            if (i < lit) {
                c.fill(sx - 1, my - 1, sx + segW + 1, my + 3, 0x30C4B5FD);
                c.fill(sx, my, sx + segW, my + 2, 0xFFC4B5FD);
            } else {
                c.fill(sx, my, sx + segW, my + 2, 0x38C4B5FD);
            }
        }
    }
}
