package dev.nextvisuals.perf;

/**
 * Spreads periodic work across ticks so unrelated jobs do not repeatedly collide
 * on the same frame. Pure Java: no Minecraft dependencies.
 */
public final class FrameBudget {
    private FrameBudget() {}

    /** True on ticks assigned to this interval and phase. */
    public static boolean due(long tick, int interval, int phase) {
        if (interval <= 1) return true;
        return Math.floorMod(tick - phase, interval) == 0;
    }

    /** Evenly assigns a phase to a task among peers that share an interval. */
    public static int phaseFor(int indexAmongPeers, int peerCount, int interval) {
        if (peerCount <= 1) return 0;
        return (int) ((long) indexAmongPeers * interval / peerCount) % Math.max(1, interval);
    }

    /** Processes at most maxItems from a larger indexed backlog on each call. */
    public static final class Ticket {
        private int cursor;

        public int[] next(int size, int maxItems) {
            if (size <= 0 || maxItems <= 0) return new int[]{0, 0};
            if (cursor >= size) cursor = 0;
            int end = Math.min(size, cursor + maxItems);
            int[] range = {cursor, end};
            cursor = end >= size ? 0 : end;
            return range;
        }

        public void reset() {
            cursor = 0;
        }
    }
}
