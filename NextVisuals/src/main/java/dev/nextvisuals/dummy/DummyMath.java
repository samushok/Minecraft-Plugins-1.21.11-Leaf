package dev.nextvisuals.dummy;

/** Pure geometry for the Human-Bot: where it spawns, and whether an attack ray hits it. No Minecraft classes. */
public final class DummyMath {
    private DummyMath() {}
    public static final double WIDTH = 0.6, HEIGHT = 1.8;
    public static double[] forward(float yawDegrees) {
        double yaw = Math.toRadians(yawDegrees);
        return new double[]{-Math.sin(yaw), Math.cos(yaw)};
    }
    public static double[] spawnPosition(double playerX, double playerY, double playerZ, float playerYawDeg, double distance) {
        double[] f = forward(playerYawDeg);
        return new double[]{playerX + f[0] * distance, playerY, playerZ + f[1] * distance};
    }
    public static float facingBack(float spawnerYawDeg) {
        float f = spawnerYawDeg + 180f;
        f %= 360f;
        if (f < 0) f += 360f;
        if (f >= 180f) f -= 360f;
        return f;
    }
    public static double rayHitsDummy(double ox, double oy, double oz, double dx, double dy, double dz,
                                      double fx, double fy, double fz, double maxDistanceInDirUnits) {
        double minX = fx - WIDTH / 2, maxX = fx + WIDTH / 2;
        double minY = fy, maxY = fy + HEIGHT;
        double minZ = fz - WIDTH / 2, maxZ = fz + WIDTH / 2;
        double tMin = 0, tMax = maxDistanceInDirUnits;
        double[] o = {ox, oy, oz}, d = {dx, dy, dz};
        double[] lo = {minX, minY, minZ}, hi = {maxX, maxY, maxZ};
        for (int i = 0; i < 3; i++) {
            if (Math.abs(d[i]) < 1e-12) {
                if (o[i] < lo[i] || o[i] > hi[i]) return -1;
                continue;
            }
            double t1 = (lo[i] - o[i]) / d[i], t2 = (hi[i] - o[i]) / d[i];
            if (t1 > t2) { double tmp = t1; t1 = t2; t2 = tmp; }
            tMin = Math.max(tMin, t1);
            tMax = Math.min(tMax, t2);
            if (tMin > tMax) return -1;
        }
        return tMin;
    }
}
