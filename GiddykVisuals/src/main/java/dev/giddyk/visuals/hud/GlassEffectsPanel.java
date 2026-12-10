package dev.giddyk.visuals.hud;

import java.util.List;

/** Glass card with one row per active effect: icon, name, time left, thin neon bar. */
public final class GlassEffectsPanel {
    private GlassEffectsPanel() {}

    public static final int ROW_PITCH = 17, PAD = 6, LOW_TICKS = 300;

    public static final class Row {
        public final String name;
        public final int color;
        public final int ticksLeft;
        public final int maxTicks;
        public Row(String name, int color, int ticksLeft, int maxTicks) {
            this.name = name; this.color = color; this.ticksLeft = ticksLeft; this.maxTicks = maxTicks;
        }
    }

    public static HudBox measure(HudCanvas c, List<Row> rows) {
        if (rows.isEmpty()) return new HudBox(0, 0);
        int cw = 0;
        for (Row r : rows) {
            int rw = 8 + 4 + c.textWidth(r.name) + 10 + c.textWidth(NeonMath.formatTicks(r.ticksLeft));
            cw = Math.max(cw, rw);
        }
        return new HudBox(Math.max(96, cw) + 2 * PAD, rows.size() * ROW_PITCH + 6);
    }

    public static void render(HudCanvas c, List<Row> rows, int x, int y, long nanos, float alpha) {
        if (rows.isEmpty()) return;
        HudBox b = measure(c, rows);
        HudDraw.glassCard(c, x, y, b.w, b.h, alpha);
        for (int i = 0; i < rows.size(); i++) {
            Row r = rows.get(i);
            int ry = y + 5 + i * ROW_PITCH, ix = x + PAD;
            boolean low = r.ticksLeft >= 0 && r.ticksLeft <= LOW_TICKS;
            HudDraw.diamond(c, ix, ry + 1, NeonMath.mulAlpha(r.color, alpha));
            HudDraw.glowText(c, r.name, ix + 12, ry, 0xFFF5F3FF, alpha);
            String t = NeonMath.formatTicks(r.ticksLeft);
            int tx = x + b.w - PAD - c.textWidth(t);
            float ta = (low && !HudDraw.blinkOn(nanos)) ? 0.35f : 1f;
            HudDraw.glowText(c, t, tx, ry, low ? 0xFFF0ABFC : 0xFFE9D5FF, alpha * ta);
            float frac = r.ticksLeft < 0 ? 1f : (r.maxTicks > 0 ? Math.min(1f, (float) r.ticksLeft / r.maxTicks) : 1f);
            HudDraw.bar(c, ix, ry + 11, b.w - 2 * PAD, frac, low, nanos, alpha);
        }
    }
}
