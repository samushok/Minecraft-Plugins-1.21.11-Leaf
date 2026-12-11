package dev.giddyk.visuals.hud;

/** Compact inventory grid without a title, count, or progress header. */
public final class InventoryPanel {
    private InventoryPanel() {}
    public static final int SLOT = 18, PAD = 3;
    public static HudBox measure(boolean includeHotbar) {
        int h = 3 * SLOT + 2 * PAD + (includeHotbar ? SLOT + 4 : 0);
        return new HudBox(9 * SLOT + 2 * PAD, h);
    }
    public static int slotIndex(int row, int col) { return 9 + row * 9 + col; }
    public static void render(HudItemCanvas c, boolean[] occupied, boolean includeHotbar,
                              int x, int y, long nanos, float alpha) {
        HudBox b = measure(includeHotbar);
        HudDraw.glassCard(c, x, y, b.w, b.h, alpha);
        int gx = x + PAD, gy = y + PAD;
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
