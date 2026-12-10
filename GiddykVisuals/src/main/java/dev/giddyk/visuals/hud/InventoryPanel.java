package dev.giddyk.visuals.hud;

/** Glass card with a 9x3 inventory grid and optional hotbar row. */
public final class InventoryPanel {
    private InventoryPanel() {}
    public static final int SLOT = 18, PAD = 6;
    public static HudBox measure(boolean includeHotbar) {
        int h = 22 + 3 * SLOT + 6 + (includeHotbar ? SLOT + 4 : 0);
        return new HudBox(9 * SLOT + 2 * PAD, h);
    }
    public static int slotIndex(int row, int col) { return 9 + row * 9 + col; }
    public static void render(HudItemCanvas c, boolean[] occupied, boolean includeHotbar,
                              int x, int y, long nanos, float alpha) {
        HudBox b = measure(includeHotbar);
        HudDraw.glassCard(c, x, y, b.w, b.h, alpha);
        int total = includeHotbar ? 36 : 27, used = 0;
        for (int i = includeHotbar ? 0 : 9; i < 36; i++) if (occupied[i]) used++;
        boolean nearFull = used * 10 >= total * 9, full = used == total;
        HudDraw.glowText(c, "INVENTORY", x + PAD, y + 5, 0xFFF5F3FF, alpha);
        String cnt = used + "/" + total;
        float ta = (full && !HudDraw.blinkOn(nanos)) ? 0.35f : 1f;
        HudDraw.glowText(c, cnt, x + b.w - PAD - c.textWidth(cnt), y + 5, nearFull ? 0xFFF0ABFC : 0xFFE9D5FF, alpha * ta);
        HudDraw.bar(c, x + PAD, y + 16, b.w - 2 * PAD, used / (float) total, nearFull, nanos, alpha);
        int gx = x + PAD, gy = y + 22;
        for (int r = 0; r < 3; r++) for (int col = 0; col < 9; col++) {
            int inv = slotIndex(r, col);
            slot(c, occupied[inv], inv, gx + col * SLOT, gy + r * SLOT, alpha);
        }
        if (includeHotbar) {
            int hy = gy + 3 * SLOT + 4;
            for (int col = 0; col < 9; col++) slot(c, occupied[col], col, gx + col * SLOT, hy, alpha);
        }
    }
    private static void slot(HudItemCanvas c, boolean occ, int inv, int sx, int sy, float alpha) {
        c.fill(sx + 1, sy + 1, sx + 17, sy + 17, NeonMath.mulAlpha(occ ? 0x66241848 : 0x330A0514, alpha));
        int border = NeonMath.mulAlpha(occ ? 0x55A78BFA : 0x1FA78BFA, alpha);
        c.fill(sx, sy, sx + 18, sy + 1, border); c.fill(sx, sy + 17, sx + 18, sy + 18, border);
        c.fill(sx, sy + 1, sx + 1, sy + 17, border); c.fill(sx + 17, sy + 1, sx + 18, sy + 17, border);
        if (occ) c.item(inv, sx + 1, sy + 1);
    }
}
