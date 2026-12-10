package dev.giddyk.visuals.camera;

/** Free-look camera state. Pure Java, independent from Minecraft classes. */
public final class FreeLook {
    public static final float SENS = 0.15f;
    private float yaw, pitch, targetYaw, targetPitch;
    private boolean active, returning;

    public static float wrapDegrees(float v) {
        float f = v % 360f;
        if (f >= 180f) f -= 360f;
        if (f < -180f) f += 360f;
        return f;
    }

    public void begin(float playerYaw, float playerPitch) {
        yaw = playerYaw; pitch = playerPitch; active = true; returning = false;
    }

    public void turn(double dx, double dy) {
        if (!active) return;
        yaw += (float) dx * SENS;
        pitch = Math.max(-90f, Math.min(90f, pitch + (float) dy * SENS));
    }

    public void end(float playerYaw, float playerPitch, boolean smooth) {
        active = false;
        if (smooth) { returning = true; targetYaw = playerYaw; targetPitch = playerPitch; }
        else returning = false;
    }

    public boolean tick(float dt, float playerYaw, float playerPitch) {
        if (!returning) return false;
        targetYaw = playerYaw; targetPitch = playerPitch;
        float k = Math.min(1f, dt * 14f);
        yaw += wrapDegrees(targetYaw - yaw) * k;
        pitch += (targetPitch - pitch) * k;
        if (Math.abs(wrapDegrees(targetYaw - yaw)) < 0.05f && Math.abs(targetPitch - pitch) < 0.05f) returning = false;
        return returning;
    }

    public boolean isActive() { return active; }
    public boolean isReturning() { return returning; }
    public boolean overridesCamera() { return active || returning; }
    public float yaw() { return yaw; }
    public float pitch() { return pitch; }
}