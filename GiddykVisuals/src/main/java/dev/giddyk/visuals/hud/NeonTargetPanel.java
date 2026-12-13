package dev.giddyk.visuals.hud;

import java.util.Locale;

/** Target panel "Neon Line": transparent, glowing name, HP, scrolling bar with a lagging damage trail. */
public final class NeonTargetPanel {

    /** Plain data, filled by the Minecraft glue code. */
    public static final class Info {
        public int id;
        public String name = "";
        public float health, maxHealth, absorption;
        public int armor;
        public float distance;
        public boolean showDistance;
    }

    private float fill = -1f, trail = -1f;
    private long holdUntil = 0L, lastNanos = 0L;
    private int lastId = Integer.MIN_VALUE;

    /** Size of the panel (without the 2 px glow). Same width rule as render(). */
    public static HudBox measure(HudCanvas c, info t) {
        String name = t.name.toUpperCase(Locale.ROOT);
        int absorb = Math.round(t.absorption);
        String hpNum = Integer.toString(Math.round(Math.max(0f, t.health)));
        String absStr = absorb > 0 ? "+" + absorb : "";
        int hpW = c.textWidth(hpNum) + c.textWidth(absStr) + c.textWidth(" HP");
        return new HudBox(Math.max(130, Math.min(200, c.textWidth(name) + hpW + 20)), 28);
    }

    /** Call when the panel is hidden (no target) so the next target snaps without animation. */
    public void reset() {
        fill = -1f;
        trail = -1f;
        holdUntil = 0L;
        lastNanos = 0L;
        lastId = Integer.MIN_VALUE;
    }

    /**
     * @param cx    horizontal centre of the panel (GUI px)
     * @param y     top of the panel (GUI px)
     * @param alpha 0..1 multiplier for the whole panel (1 = fully visible)
     */
    public void render(HudCanvas c, Info t, int cx, int y, long nanos, float alpha) {
        float maxHp = Math.max(1f, t.maxHealth);
        float hp = Math.max(0f, t.health);
        float ratio = Math.min(1f, hp / maxHp);
        float dt = lastNanos == 0L ? 0f : Math.min(0.1f, (nanos - lastNanos) / 1e9f);
        lastNanos = nanos;
        if (lastId != t.id || fill < 0f) {
            lastId = t.id;
            fill = ratio;
            trail = ratio;
            holdUntil = 0L;
        }
        fill += (ratio - fill) * Math.min(1f, dt * 20f);
        if (ratio >= trail) {
            trail = ratio;
            holdUntil = 0L;
        } else {
            if (holdUntil == 0L) holdUntil = nanos + 700_000_000L;
            if (nanos >= holdUntil) trail += (ratio - trail) * Math.min(1f, dt * 6f);
        }

        String name = t.name.toUpperCase(Locale.ROOT);
        int absorb = Math.round(t.absorption);
        String hpNum = Integer.toString(Math.round(hp));
        String absStr = absorb > 0 ? "+" + absorb : "";
        String suffix = " HP";
        int hpW = c.textWidth(hpNum) + c.textWidth(absStr) + c.textWidth(suffix);
        int w = Math.max(130, Math.min(200, c.textWidth(name) + hpW + 20));
        int x0 = cx - w / 2;
        int xr = x0 + w - hpW;

        // row 1: glow, then text
        int glow = NeonMath.mulAlpha(0x40A855F7, alpha);
        int[][] offs = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
        for (int[] o : offs) c.text(name, x0 + o[0], y + o[1], glow, false);
        c.text(name, x0, y, NeonMath.mulAlpha(0xFFF5F3FF, alpha), true);
        c.text(hpNum, xr, y, NeonMath.mulAlpha(0xFFF5F3FF, alpha), true);
        c.text(absStr, xr + c.textWidth(hpNum), y, NeonMath.mulAlpha(0xFFE9D5FF, alpha), true);
        c.text(suffix, xr + c.textWidth(hpNum) + c.textWidth(absStr), y, NeonMath.mulAlpha(0xFFC4B5FD, alpha), true);

        // row 2: neon bar, 3 px high, 12 px below the top of the panel
        int by = y + 12;
        c.fill(x0 - 2, by - 2, x0 + w + 2, by + 5, NeonMath.mulAlpha(0x18A855F7, alpha));
        c.fill(x0 - 1, by - 1, x0 + w + 1, by + 4, NeonMath.mulAlpha(0x30A855F7, alpha));
        c.fill(x0, by, x0 + w, by + 3, NeonMath.mulAlpha(0x2EC4B5FD, alpha));
        c.fill(x0, by, x0 + Math.round(w * trail), by + 3, NeonMath.mulAlpha(0x73F0ABFC, alpha));
        int fw = Math.round(w * fill);
        float phase = NeonMath.phase(nanos);
        int st = Math.max(1, HudDraw.gradientStep);
        for (int x = 0; x < fw; x += st) {
            int e = Math.min(fw, x + st);
            float u = ((x + (st - 1) / 2f) / (float) Math.max(1, fw) + phase) % 1f;
            c.fill(x0 + x, by, x0 + e, by + 3, NeonMath.mulAlpha(NeonMath.neon(u), alpha));
        }

        // row 3: armor and distance
        String info = "ARM " + t.armor;
        if (t.showDistance) info += " \u00B7 " + String.format(Locale.ROOT, "%.1f", t.distance) + " M";
        c.text(info, x0, by + 7, NeonMath.mulAlpha(0xFFA78BFA, alpha), false);
    }
}
