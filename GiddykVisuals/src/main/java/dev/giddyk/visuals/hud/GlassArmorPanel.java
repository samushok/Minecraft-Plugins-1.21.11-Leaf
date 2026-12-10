package dev.giddyk.visuals.hud;

import java.util.List;

/** Glass card with one row per worn armor piece: icon, name, durability percent, thin neon bar. */
public final class GlassArmorPanel {
    private GlassArmorPanel() {}

    public static final int ROW_PITCH = 17, PAD = 6, LOW_PERCENT = 20;
    public static final String[] NAMES = {"Helmet", "Chestplate", "Leggings", "Boots"};
    private static final String[][] MASKS = {
        {"..####..", ".######.", "########", "########", "##....##", "##....##", "........", "........"},
        {"##.##.##", "########", ".######.", ".######.", ".######.", ".######.", ".######.", "........"},
        {"########", "########", "###..###", "###..###", "###..###", "##....##", "##....##", "........"},
        {"........", ".##..##.", ".##..##.", ".##..##.", ".##..##.", "###..###", "###..###", "........"}};

    public static final class Row {
        public final int slot;
        public final int percent;
        public final boolean unbreakable;
        public Row(int slot, int percent, boolean unbreakable) {
            this.slot = slot; this.percent = percent; this.unbreakable = unbreakable;
        }
    }

    public static int percent(int maxDamage, int damage) {
        if (maxDamage <= 0) return 100;
        return Math.max(0, Math.min(100, Math.round(100f * (maxDamage - damage) / maxDamage)));
    }

    private static String text(Row r) { return r.unbreakable ? "--" : r.percent + "%"; }

    public static HudBox measure(HudCanvas c, List<Row> rows) {
        if (rows.isEmpty()) return new HudBox(0, 0);
        int cw = 0;
        for (Row r : rows) {
            int rw = 8 + 4 + c.textWidth(NAMES[r.slot]) + 10 + c.textWidth(text(r));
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
            boolean low = !r.unbreakable && r.percent < LOW_PERCENT;
            HudDraw.mask(c, ix, ry + 1, MASKS[r.slot], NeonMath.mulAlpha(low ? 0xFFF0ABFC : 0xFFD8B4FE, alpha));
            HudDraw.glowText(c, NAMES[r.slot], ix + 12, ry, 0xFFF5F3FF, alpha);
            String t = text(r);
            int tx = x + b.w - PAD - c.textWidth(t);
            float ta = (low && !HudDraw.blinkOn(nanos)) ? 0.35f : 1f;
            HudDraw.glowText(c, t, tx, ry, low ? 0xFFF0ABFC : 0xFFE9D5FF, alpha * ta);
            HudDraw.bar(c, ix, ry + 11, b.w - 2 * PAD, r.unbreakable ? 1f : r.percent / 100f, low, nanos, alpha);
        }
    }
}
