package dev.giddyk.visuals.hud;

import java.util.List;

/** Compact armor HUD showing the actual equipped item icons and durability bars. */
public final class GlassArmorPanel {
    private GlassArmorPanel() {}
    public static final int PAD = 4, SLOT = 20, LOW_PERCENT = 20;

    public static final class Row {
        public final int slot;
        public final int percent;
        public final boolean unbreakable;
        public final boolean equipped;
        public Row(int slot, int percent, boolean unbreakable) {
            this(slot, percent, unbreakable, true);
        }
        public Row(int slot, int percent, boolean unbreakable, boolean equipped) {
            this.slot = slot;
            this.percent = percent;
            this.unbreakable = unbreakable;
            this.equipped = equipped;
        }
    }

    public static int percent(int maxDamage, int damage) {
        if (maxDamage <= 0) return 100;
        return Math.max(0, Math.min(100, Math.round(100f * (maxDamage - damage) / maxDamage)));
    }

    public static HudBox measure(HudCanvas c, List<Row> rows) {
        return rows.isEmpty() ? new HudBox(0, 0) : new HudBox(4 * SLOT + 2 * PAD, 30);
    }

    public static void render(HudItemCanvas c, List<Row> rows, int x, int y, long nanos, float alpha) {
        if (rows.isEmpty()) return;
        HudBox b = measure(c, rows);
        HudDraw.glassCard(c, x, y, b.w, b.h, alpha);
        for (int i = 0; i < 4; i++) {
            Row r = rows.get(i);
            int sx = x + PAD + i * SLOT, sy = y + 3;
            int border = NeonMath.mulAlpha(r.equipped ? 0x66A78BFA : 0x248B78B8, alpha);
            c.fill(sx, sy, sx + 18, sy + 1, border);
            c.fill(sx, sy + 17, sx + 18, sy + 18, border);
            c.fill(sx, sy + 1, sx + 1, sy + 17, border);
            c.fill(sx + 17, sy + 1, sx + 18, sy + 17, border);
            if (r.equipped) {
                c.armorItem(r.slot, sx + 1, sy + 1);
                if (!r.unbreakable) {
                    boolean low = r.percent < LOW_PERCENT;
                    int fill = Math.round(16 * r.percent / 100f);
                    int color = NeonMath.mulAlpha(low ? 0xFFF0ABFC : 0xFFB9A1FF, alpha);
                    c.fill(sx + 1, sy + 21, sx + 17, sy + 23, NeonMath.mulAlpha(0x553B3158, alpha));
                    if (fill > 0) c.fill(sx + 1, sy + 21, sx + 1 + fill, sy + 23, color);
                } else {
                    c.fill(sx + 1, sy + 21, sx + 17, sy + 23, NeonMath.mulAlpha(0xFFB9A1FF, alpha));
                }
            }
        }
    }
}
