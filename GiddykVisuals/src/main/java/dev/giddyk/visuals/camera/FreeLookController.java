package dev.giddyk.visuals.camera;

/** Toggle-based free-look controller. Update once per client tick. */
public final class FreeLookController {
    public enum Mode { HOLD, TOGGLE }
    public enum Event { NONE, BEGIN, END }
    public static final int FIRST_PERSON = 0, THIRD_BACK = 1, THIRD_FRONT = 2;

    private final FreeLook look = new FreeLook();
    private boolean wasDown, smoothReturn = true;
    private int savedPerspective = FIRST_PERSON, wantedPerspective = THIRD_BACK;

    public FreeLook look() { return look; }
    public void setSmoothReturn(boolean value) { smoothReturn = value; }
    public int perspectiveToApply() { return wantedPerspective; }
    public int perspectiveToRestore() { return savedPerspective; }

    public Event update(boolean featureOn, Mode mode, boolean keyDown, boolean allowed,
                        float playerYaw, float playerPitch, int currentPerspective, int wanted) {
        boolean edge = keyDown && !wasDown;
        wasDown = keyDown;
        boolean want;
        if (!featureOn || !allowed) want = false;
        else if (mode == Mode.HOLD) want = keyDown;
        else want = edge ? !look.isActive() : look.isActive();

        if (want && !look.isActive()) {
            look.begin(playerYaw, playerPitch);
            savedPerspective = currentPerspective;
            wantedPerspective = wanted;
            return Event.BEGIN;
        }
        if (!want && look.isActive()) {
            look.end(playerYaw, playerPitch, smoothReturn);
            return Event.END;
        }
        return Event.NONE;
    }
}