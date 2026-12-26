package dev.nextvisuals.dummy;

/** Client-local fake health, hit cooldown and respawn state for the Human-Bot. */
public final class HumanBotState {
    public static final long DEFAULT_RESPAWN_NANOS = 1_500_000_000L;
    public static final long DEFAULT_HIT_COOLDOWN_NANOS = 150_000_000L;
    public static final class HitOutcome {
        public final boolean applied;
        public final float healthBefore, healthAfter;
        public final boolean killedThisHit;
        HitOutcome(boolean applied, float before, float after, boolean killed) {
            this.applied = applied; this.healthBefore = before; this.healthAfter = after; this.killedThisHit = killed;
        }
    }
    private boolean spawned;
    private double x, y, z;
    private float yaw;
    private float health, maxHealth = 20f;
    private long respawnAtNanos = 0L;
    private long lastHitNanos = Long.MIN_VALUE / 2;
    private long respawnDelayNanos = DEFAULT_RESPAWN_NANOS;
    private long hitCooldownNanos = DEFAULT_HIT_COOLDOWN_NANOS;
    public void setRespawnDelayNanos(long n) { respawnDelayNanos = Math.max(0L, n); }
    public void setHitCooldownNanos(long n) { hitCooldownNanos = Math.max(0L, n); }
    public void spawn(double x, double y, double z, float yaw, float maxHealth) {
        this.x=x; this.y=y; this.z=z; this.yaw=yaw; this.maxHealth=Math.max(1f,maxHealth);
        this.health=this.maxHealth; this.spawned=true; this.respawnAtNanos=0L; this.lastHitNanos=Long.MIN_VALUE/2;
    }
    public void despawn() { spawned=false; respawnAtNanos=0L; }
    public boolean isSpawned() { return spawned; }
    public boolean isAlive() { return spawned && respawnAtNanos==0L; }
    public boolean isRespawning() { return spawned && respawnAtNanos!=0L; }
    public double x() { return x; } public double y() { return y; } public double z() { return z; }
    public float yaw() { return yaw; }
    public float health() { return health; } public float maxHealth() { return maxHealth; }
    public double secondsUntilRespawn(long nowNanos) { return respawnAtNanos==0L?0.0:Math.max(0.0,(respawnAtNanos-nowNanos)/1e9); }
    public boolean tick(long nowNanos) {
        if (spawned && respawnAtNanos!=0L && nowNanos>=respawnAtNanos) { health=maxHealth; respawnAtNanos=0L; return true; }
        return false;
    }
    public HitOutcome hit(float damage,long nowNanos) {
        if (!isAlive() || nowNanos-lastHitNanos<hitCooldownNanos) return new HitOutcome(false,health,health,false);
        lastHitNanos=nowNanos; float before=health; float after=Math.max(0f,health-Math.max(0f,damage)); health=after;
        boolean killed=before>0f && after<=0f; if(killed) respawnAtNanos=nowNanos+respawnDelayNanos;
        return new HitOutcome(true,before,after,killed);
    }
}
