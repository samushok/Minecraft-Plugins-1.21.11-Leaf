package dev.nextvisuals;

import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.fabricmc.fabric.api.client.particle.v1.FabricSpriteProvider;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import java.util.Random;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicBoolean;

public final class NextVisualsParticleEffects {
    private static final String[] PALETTES = {"cyan", "pink", "blue", "rainbow", "orange", "red", "violet", "white"};
    private static final ThreadLocal<SpawnData> SPAWN_CONTEXT = new ThreadLocal<>();
    private static final AtomicInteger ACTIVE_PARTICLES = new AtomicInteger();
    private static final AtomicInteger PARTICLE_GENERATION = new AtomicInteger();
    private static final AtomicBoolean FAILURE_LOGGED = new AtomicBoolean();
    private static final int DEFAULT_MAX_ACTIVE_SOFT_STARS = 60;
    private static volatile boolean particleFactoryFailed;
    private static SimpleParticleType HIT_EFFECT;

    private NextVisualsParticleEffects() {}

    public enum Shape {
        SHARD(0.155f, 16, 0.010f, 0.91f, 0.20f),
        STAR(0.180f, 18, 0.004f, 0.93f, 0.24f),
        SPARK(0.165f, 13, 0.001f, 0.88f, 0.30f),
        RING(0.285f, 24, 0.000f, 0.91f, 0.00f),
        GLYPH(0.145f, 19, 0.006f, 0.94f, 0.17f),
        DIAMOND(0.205f, 17, 0.003f, 0.92f, 0.16f),
        CROSS(0.195f, 15, 0.002f, 0.90f, 0.26f),
        PIXEL(0.165f, 14, 0.008f, 0.86f, 0.12f),
        PRISM(0.225f, 21, 0.012f, 0.93f, 0.22f),
        FLARE(0.215f, 15, 0.000f, 0.89f, 0.34f);

        private final float size;
        private final int lifetime;
        private final float gravity;
        private final float friction;
        private final float spin;

        Shape(float size, int lifetime, float gravity, float friction, float spin) {
            this.size = size;
            this.lifetime = lifetime;
            this.gravity = gravity;
            this.friction = friction;
            this.spin = spin;
        }
    }

    public static int activeParticleCount() {
        return ACTIVE_PARTICLES.get();
    }

    public static void resetActiveParticles() {
        PARTICLE_GENERATION.incrementAndGet();
        ACTIVE_PARTICLES.set(0);
    }

    private static void disableAfterFailure(Throwable failure) {
        particleFactoryFailed = true;
        if (FAILURE_LOGGED.compareAndSet(false, true)) {
            NextVisualsClient.LOGGER.error(
                    "NextVisuals hit particles were disabled for this client session after an internal particle error. Gameplay will continue without this visual effect.",
                    failure);
        }
    }

    /** Runs from the main entrypoint, before registry freeze. */
    public static void registerTypes() {
        if (HIT_EFFECT != null || particleFactoryFailed) return;
        try {
            HIT_EFFECT = Registry.register(BuiltInRegistries.PARTICLE_TYPE,
                    Identifier.fromNamespaceAndPath(NextVisualsClient.MOD_ID, "nextvisuals_hit_effect"),
                    FabricParticleTypes.simple());
            if (HIT_EFFECT == null) throw new IllegalStateException("Particle type registration returned null");
        } catch (RuntimeException | LinkageError failure) {
            disableAfterFailure(failure);
        }
    }

    /** One atlas-backed factory; each spawn supplies its own motion preset and RGB palette. */
    public static void registerFactories() {
        if (particleFactoryFailed) return;
        if (HIT_EFFECT == null) {
            disableAfterFailure(new IllegalStateException("Hit particle type was not registered before its factory"));
            return;
        }
        try {
            ParticleFactoryRegistry.getInstance().register(HIT_EFFECT, (FabricSpriteProvider sprites) ->
                    (options, level, x, y, z, vx, vy, vz, random) -> {
                        SpawnData data = SPAWN_CONTEXT.get();
                        Shape shape = data == null || data.shape() == null ? Shape.STAR : data.shape();
                        int palette = data == null ? PALETTES.length - 1 : data.palette();

                        // Resolve the exact texture from the live particle atlas. Do not use
                        // SpriteProvider.get(index, count): its internal animation-frame list can
                        // be null while Minecraft is rebuilding particle providers during F3+T.
                        // The atlas is the authoritative, already-stitched source for these sprites.
                        Identifier textureId = Identifier.fromNamespaceAndPath(
                                NextVisualsClient.MOD_ID,
                                "hit/" + shape.name().toLowerCase(Locale.ROOT));
                        TextureAtlasSprite sprite = sprites.getAtlas().getSprite(textureId);
                        if (sprite == null) {
                            throw new IllegalStateException("Missing hit particle atlas sprite: " + textureId);
                        }
                        return new NextVisualsParticle(level, x, y, z, vx, vy, vz,
                                sprite, shape, palette, random);
                    });
            NextVisualsClient.LOGGER.info("Registered NextVisuals hit-effect atlas: ten distinct sprite variants.");
        } catch (RuntimeException | LinkageError failure) {
            disableAfterFailure(failure);
        }
    }

    public static void spawn(ClientLevel level, Shape shape, int palette,
                             double x, double y, double z,
                             double vx, double vy, double vz) {
        if (level == null || HIT_EFFECT == null) return;
        spawnConfigured(level, shape, palette, x, y, z, vx, vy, vz, 1.0f, 1.0f);
    }

    private static void spawnConfigured(ClientLevel level, Shape shape, int palette,
                                        double x, double y, double z,
                                        double vx, double vy, double vz,
                                        float sizeScale, float lifetimeScale) {
        if (level == null || HIT_EFFECT == null || particleFactoryFailed) return;
        Shape safeShape = shape == null ? Shape.STAR : shape;
        SpawnData previous = SPAWN_CONTEXT.get();
        try {
            SPAWN_CONTEXT.set(new SpawnData(safeShape, Math.floorMod(palette, PALETTES.length),
                    sizeScale, lifetimeScale));
            // ClientLevel creates the particle synchronously, so its factory reads this
            // per-spawn context before it is restored. Never let a broken visual particle
            // factory propagate into Minecraft's input/render thread.
            level.addParticle(HIT_EFFECT, x, y, z, vx, vy, vz);
        } catch (RuntimeException | LinkageError failure) {
            disableAfterFailure(failure);
        } finally {
            if (previous == null) SPAWN_CONTEXT.remove();
            else SPAWN_CONTEXT.set(previous);
        }
    }

    /** Independent new-particle profiles for normal hits and critical hits. */
    public static void spawnHitBurst(ClientLevel level, Entity target, boolean critical) {
        if (level == null || target == null || particleFactoryFailed) return;
        int requestedAmount = critical
                ? VisualFeatureSettings.criticalParticleCount
                : VisualFeatureSettings.hitParticleCount;
        int style = critical
                ? VisualFeatureSettings.criticalParticleStyle
                : VisualFeatureSettings.particlesStyle;
        int palette = paletteIndex(critical
                ? VisualFeatureSettings.criticalParticleColor
                : VisualFeatureSettings.hitParticleColor);
        Shape burstShape = switch (Math.floorMod(style, 10)) {
            case 1 -> Shape.PRISM;
            case 2 -> Shape.GLYPH;
            case 3 -> Shape.SHARD;
            case 4 -> Shape.SPARK;
            case 5 -> Shape.RING;
            case 6 -> Shape.DIAMOND;
            case 7 -> Shape.CROSS;
            case 8 -> Shape.PIXEL;
            case 9 -> Shape.FLARE;
            default -> Shape.STAR;
        };
        // Rings are expanding impact graphics, not clouds of tiny rings.
        int amount = burstShape == Shape.RING
                ? Math.max(1, Math.min(3, requestedAmount / 16))
                : requestedAmount;
        if (VisualFeatureSettings.optimizationReduceHitParticles) amount = Math.max(1, amount / 2);
        double centerX = target.getX();
        double centerY = target.getY() + target.getBbHeight() * 0.52;
        double centerZ = target.getZ();
        double spread = critical
                ? VisualFeatureSettings.criticalParticleSpread
                : VisualFeatureSettings.hitParticleSpread;
        double speedScale = critical
                ? VisualFeatureSettings.criticalParticleSpeed
                : VisualFeatureSettings.hitParticleSpeed;
        float sizeScale = (float) (critical
                ? VisualFeatureSettings.criticalParticleScale
                : VisualFeatureSettings.particleScale);
        float lifetimeScale = (float) (critical
                ? VisualFeatureSettings.criticalParticleLifetimeScale
                : VisualFeatureSettings.particleLifetimeScale);
        Random random = new Random(System.nanoTime() ^ ((long) target.getId() << 32));
        for (int i = 0; i < amount && !particleFactoryFailed; i++) {
            double angle = (Math.PI * 2.0 * i / Math.max(1, amount))
                    + random.nextDouble() * 0.22;
            double vertical = random.nextDouble() * 2.0 - 1.0;
            double azimuth = random.nextDouble() * Math.PI * 2.0;
            double horizontal = Math.sqrt(Math.max(0.0, 1.0 - vertical * vertical));
            double speed = (0.060 + random.nextDouble() * 0.075) * spread * speedScale;
            float particleSizeScale = sizeScale;
            double vx, vy, vz;
            double x = centerX, y = centerY, z = centerZ;

            switch (burstShape) {
                case RING -> {
                    vx = 0.0; vy = 0.0; vz = 0.0;
                    particleSizeScale *= 0.82f + i * 0.24f;
                }
                case GLYPH -> {
                    double radius = 0.10 + random.nextDouble() * 0.10;
                    x += Math.cos(angle) * radius;
                    z += Math.sin(angle) * radius;
                    vx = -Math.sin(angle) * speed * 0.38;
                    vz = Math.cos(angle) * speed * 0.38;
                    vy = 0.018 + random.nextDouble() * 0.025;
                }
                case SPARK -> {
                    double sparkSpeed = speed * (1.65 + random.nextDouble() * 0.65);
                    vx = Math.cos(angle) * sparkSpeed;
                    vz = Math.sin(angle) * sparkSpeed;
                    vy = (random.nextDouble() - 0.5) * sparkSpeed * 0.55;
                }
                case SHARD, PRISM -> {
                    double crystalSpeed = speed * (1.35 + random.nextDouble() * 0.55);
                    vx = Math.cos(angle) * crystalSpeed;
                    vz = Math.sin(angle) * crystalSpeed;
                    vy = (random.nextDouble() * 0.9 + 0.12) * crystalSpeed;
                }
                case PIXEL -> {
                    double snapped = Math.rint(angle / (Math.PI / 4.0)) * (Math.PI / 4.0);
                    double pixelSpeed = speed * 1.25;
                    vx = Math.cos(snapped) * pixelSpeed;
                    vz = Math.sin(snapped) * pixelSpeed;
                    vy = (random.nextDouble() - 0.5) * pixelSpeed * 0.45;
                }
                case FLARE -> {
                    double flareSpeed = speed * 1.5;
                    vx = Math.cos(azimuth) * horizontal * flareSpeed;
                    vy = vertical * flareSpeed * 0.55;
                    vz = Math.sin(azimuth) * horizontal * flareSpeed;
                }
                default -> {
                    vx = Math.cos(azimuth) * horizontal * speed;
                    vy = vertical * speed + (critical ? 0.035 : 0.018);
                    vz = Math.sin(azimuth) * horizontal * speed;
                }
            }
            if (burstShape != Shape.RING && burstShape != Shape.GLYPH) {
                x += Math.cos(angle) * 0.055;
                y += (random.nextDouble() - 0.5) * 0.07;
                z += Math.sin(angle) * 0.055;
            }
            spawnConfigured(level, burstShape, palette, x, y, z, vx, vy, vz,
                    particleSizeScale, lifetimeScale);
        }
    }

    private static int paletteIndex(int color) {
        return switch (Math.floorMod(color, 8)) {
            case 1 -> 0; // Cyan
            case 2 -> 1; // Pink
            case 3 -> 3; // Rainbow
            case 4 -> 2; // Blue
            case 5 -> 4; // Orange
            case 6 -> 5; // Red
            case 7 -> 7; // White
            default -> 6; // Violet
        };
    }

    private record SpawnData(Shape shape, int palette, float sizeScale, float lifetimeScale) {}

    private static final class NextVisualsParticle extends SingleQuadParticle {
        private final float baseSize;
        private final float baseAlpha;
        private final float spinSpeed;
        private final Shape shape;
        private final boolean anchored;
        private final int generation;
        private boolean counted;

        private NextVisualsParticle(ClientLevel level,
                               double x, double y, double z,
                               double vx, double vy, double vz,
                               TextureAtlasSprite sprite,
                               Shape shape, int palette, RandomSource random) {
            super(level, x, y, z, vx, vy, vz, sprite);

            this.generation = PARTICLE_GENERATION.get();
            this.shape = shape;
            SpawnData spawnData = SPAWN_CONTEXT.get();
            float profileSizeScale = spawnData == null ? 1.0f : spawnData.sizeScale();
            float profileLifetimeScale = spawnData == null ? 1.0f : spawnData.lifetimeScale();
            if (ACTIVE_PARTICLES.incrementAndGet() > Math.min(DEFAULT_MAX_ACTIVE_SOFT_STARS, VisualFeatureSettings.optimizationParticleBudget)) {
                ACTIVE_PARTICLES.decrementAndGet();
                this.remove();
            } else {
                this.counted = true;
            }
            this.anchored = shape == Shape.RING
                    || Math.abs(vx) + Math.abs(vy) + Math.abs(vz) < 0.0015;
            this.gravity = this.anchored || shape == Shape.GLYPH ? 0.0f : shape.gravity;
            this.friction = this.anchored ? 1.0f : shape.friction;
            this.hasPhysics = false;
            int rawLifetime = shape == Shape.RING ? 22 + random.nextInt(5)
                    : this.anchored ? 7 + random.nextInt(3) : shape.lifetime + random.nextInt(6);
            this.lifetime = Math.max(4, Math.round(rawLifetime * profileLifetimeScale));

            this.baseSize = shape.size * (0.82f + random.nextFloat() * 0.42f)
                    * profileSizeScale;
            this.quadSize = this.baseSize;
            this.baseAlpha = this.anchored ? 0.96f : 0.94f;
            this.spinSpeed = shape.spin * (random.nextBoolean() ? 1.0f : -1.0f);
            this.roll = random.nextFloat() * (float) (Math.PI * 2.0);
            this.oRoll = this.roll;

            float[] tint = paletteColor(palette, random);
            this.setColor(tint[0], tint[1], tint[2]);
            this.setAlpha(this.baseAlpha);
        }

        @Override
        public void remove() {
            super.remove();
            if (this.counted) {
                this.counted = false;
                if (this.generation == PARTICLE_GENERATION.get()) ACTIVE_PARTICLES.decrementAndGet();
            }
        }

        @Override
        protected Layer getLayer() {
            return Layer.TRANSLUCENT;
        }

        @Override
        public void tick() {
            this.oRoll = this.roll;
            super.tick();
            if (this.removed) return;

            float progress = Math.min(1.0f, this.age / (float) Math.max(1, this.lifetime));
            float fadeIn = Math.min(1.0f, progress * 5.0f);
            float fadeOut = Math.min(1.0f, (1.0f - progress) * 4.2f);
            this.setAlpha(this.baseAlpha * Math.min(fadeIn, fadeOut));

            this.roll += this.shape == Shape.RING ? 0.0f : this.spinSpeed;
            float pulse = switch (this.shape) {
                case RING -> 0.30f + 1.20f * progress;
                case FLARE -> 0.72f + 0.55f * (float) Math.sin(progress * Math.PI);
                case STAR, SPARK -> 0.72f + 0.28f * (float) Math.sin(progress * Math.PI);
                default -> 0.92f - 0.18f * progress;
            };
            this.quadSize = this.baseSize * pulse;
            if (this.anchored) {
                this.xd = 0.0;
                this.yd = 0.0;
                this.zd = 0.0;
            }
        }

        private static float[] paletteColor(int palette, RandomSource random) {
            return switch (palette) {
                case 0 -> new float[]{0.42f, 0.96f, 1.00f};
                case 1 -> new float[]{1.00f, 0.40f, 0.84f};
                case 2 -> new float[]{0.48f, 0.64f, 1.00f};
                case 3 -> {
                    float h = random.nextFloat() * 6.0f;
                    int sector = (int) h;
                    float f = h - sector;
                    float q = 1.0f - f;
                    float red, green, blue;
                    switch (sector % 6) {
                        case 0 -> { red = 1.0f; green = f; blue = 0.0f; }
                        case 1 -> { red = q; green = 1.0f; blue = 0.0f; }
                        case 2 -> { red = 0.0f; green = 1.0f; blue = f; }
                        case 3 -> { red = 0.0f; green = q; blue = 1.0f; }
                        case 4 -> { red = f; green = 0.0f; blue = 1.0f; }
                        default -> { red = 1.0f; green = 0.0f; blue = q; }
                    }
                    yield new float[]{red, green, blue};
                }
                case 4 -> new float[]{1.00f, 0.62f, 0.27f};
                case 5 -> new float[]{1.00f, 0.28f, 0.36f};
                case 6 -> new float[]{0.76f, 0.43f, 1.00f};
                default -> new float[]{1.00f, 1.00f, 1.00f};
            };
        }
    }
}
