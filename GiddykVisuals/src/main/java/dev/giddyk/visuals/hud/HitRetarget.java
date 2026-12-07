package dev.giddyk.visuals.hud;

/** Pure decision logic for "switch the target to whoever hit me". The Minecraft glue only feeds ids in. */
public final class HitRetarget {
    private HitRetarget() {}

    /**
     * @param enabled         the "Retarget On Hit" toggle
     * @param hurtEntityId    id of the entity that took damage
     * @param localPlayerId   id of the local player
     * @param sourceCauseId   id of the real culprit (the shooter for an arrow), negative if none
     * @param sourceDirectId  id of the direct source (the arrow itself), negative if none
     * @return the entity id to target, or -1 for "do nothing"
     */
    public static int pickAttacker(boolean enabled, int hurtEntityId, int localPlayerId,
                                   int sourceCauseId, int sourceDirectId) {
        if (!enabled || hurtEntityId != localPlayerId) return -1;
        int id = sourceCauseId >= 0 ? sourceCauseId : sourceDirectId;
        return (id < 0 || id == localPlayerId) ? -1 : id;
    }
}
