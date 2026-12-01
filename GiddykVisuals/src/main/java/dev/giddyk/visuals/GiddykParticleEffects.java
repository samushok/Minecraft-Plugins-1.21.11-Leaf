package dev.giddyk.visuals;

import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;

public final class GiddykParticleEffects {
    private static final String[] PALETTES = {"cyan", "pink", "blue", "rainbow", "orange", "red", "violet", "white"};
    private static final SimpleParticleType[][] TYPES =
            new SimpleParticleType[PALETTES.length][Shape.values().length];

    private GiddykParticleEffects() {}

    public enum Shape {
        SHARD("shard", 0.155f, 16, 0.010f, 0.91f, 0.20f),
        STAR("star", 0.180f, 18, 0.004f, 0.93f, 0.24f),
        SPARK("spark", 0.165f, 13, 0.001f, 0.88f, 0.30f),
        RING("ring", 0.245f, 16, 0.000f, 0.91f, 0.07f),
        GLYPH("glyph", 0.145f, 19, 0.006f, 0.94f, 0.17f),
        DIAMOND("diamond", 0.205f, 17, 0.003f, 0.92f, 0.16f),
        CROSS("cross", 0.195f, 15, 0.002f, 0.90f, 0.26f),
        PIXEL("pixel", 0.165f, 14, 0.008f, 0.86f, 0.12f),
        PRISM("prism", 0.225f, 21, 0.012f, 0.93f, 0.22f),
        FLARE("flare", 0.215f, 15, 0.000f, 0.89f, 0.34f);

        private final String id;
        private final float size;
        private final int lifetime;
        private final float gravity;
        private final float friction;
        private final float spin;

        Shape(String id, float size, int lifetime, float gravity, float friction, float spin) {
            this.id = id;
            this.size = size;
            this.lifetime = lifetime;
            this.gravity = gravity;
            this.friction = friction;
            this.spin = spin;
        }
    }

    /** Runs from the main entrypoint, before registry freeze. */
    public static void registerTypes() {
        for (int palette = 0; palette < PALETTES.length; palette++) {
            for (Shape shape : Shape.values()) {
                if (TYPES[palette][shape.ordinal()] != null) continue;
                String particleId = "giddyk_" + shape.id + "_" + PALETTES[palette];
                TYPES[palette][shape.ordinal()] = Registry.register(
                        BuiltInRegistries.PARTICLE_TYPE,
                        Identifier.fromNamespaceAndPath(GiddykVisualsClient.MOD_ID, particleId),
                        FabricParticleTypes.simple()
                );
            }
        }
    }

    /** Client-only factories use the particle atlas sprites supplied by resource packs. */
    public static void registerFactories() {
        ParticleFactoryRegistry registry = ParticleFactoryRegistry.getInstance();
        for (int palette = 0; palette < PALETTES.length; palette++) {
            for (Shape shape : Shape.values()) {
                final int paletteIndex = palette;
                final Shape particleShape = shape;
                SimpleParticleType type = TYPES[palette][shape.ordinal()];
                registry.register(type, sprites ->
                        (options, level, x, y, z, vx, vy, vz, random) ->
                                new GiddykParticle(level, x, y, z, vx, vy, vz,
                                        sprites.get(random), particleShape, paletteIndex, random));
            }
        }
        GiddykVisualsClient.LOGGER.info("Registered {} custom Giddyk sprite particles.",
                PALETTES.length * Shape.values().length);
    }

    public static void spawn(ClientLevel level, Shape shape, int palette,
                             double x, double y, double z,
                             double vx, double vy, double vz) {
        if (level == null) return;
        SimpleParticleType type = TYPES[Math.floorMod(palette, PALETTES.length)][shape.ordinal()];
        if (type != null) level.addParticle(type, x, y, z, vx, vy, vz);
    }

    private static final class GiddykParticle extends SingleQuadParticle {
        private final float baseSize;
        private final float baseAlpha;
        private final float spinSpeed;
        private final boolean anchored;

        private GiddykParticle(ClientLevel level,
                               double x, double y, double z,
                               double vx, double vy, double vz,
                               TextureAtlasSprite sprite,
                               Shape shape, int palette, RandomSource random) {
            super(level, x, y, z, vx, vy, vz, sprite);

            this.anchored = Math.abs(vx) + Math.abs(vy) + Math.abs(vz) < 0.0015;
            this.gravity = this.anchored ? 0.0f : shape.gravity;
            this.friction = this.anchored ? 1.0f : shape.friction;
            this.hasPhysics = false;
            int rawLifetime = this.anchored ? 7 + random.nextInt(3) : shape.lifetime + random.nextInt(6);
            this.lifetime = Math.max(4, Math.round(rawLifetime * (float) VisualFeatureSettings.particleLifetimeScale));

            this.baseSize = shape.size * (0.82f + random.nextFloat() * 0.42f)
                    * (float) VisualFeatureSettings.particleScale;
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

            this.roll += this.spinSpeed;
            float pulse = 0.88f + 0.12f * (float) Math.sin(progress * Math.PI);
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
