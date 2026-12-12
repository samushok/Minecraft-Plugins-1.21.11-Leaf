package dev.giddyk.visuals.overlay;

/** Tracks the targeted block and fades the overlay in for 0.12 seconds after a target change. */
public final class BlockOverlayState {
    private boolean has;
    private int bx, by, bz;
    private long since;

    public void update(boolean hasTarget, int x, int y, int z, long nanos) {
        if (!hasTarget) { has = false; return; }
        if (!has || x != bx || y != by || z != bz) {
            bx = x; by = y; bz = z; has = true; since = nanos;
        }
    }

    public boolean has() { return has; }
    public int x() { return bx; }
    public int y() { return by; }
    public int z() { return bz; }

    public float alpha(long nanos) {
        if (!has) return 0f;
        float t = Math.max(0f, Math.min(1f, (nanos - since) / 1e9f / 0.12f));
        return t * t * (3f - 2f * t);
    }
}
