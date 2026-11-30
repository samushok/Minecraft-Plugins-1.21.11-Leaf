package dev.giddyk.visuals;

import net.fabricmc.loader.api.FabricLoader;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;

public final class VisualFeatureSettings {
    private static final Path CONFIG_PATH = FabricLoader.getInstance().getConfigDir()
            .resolve("giddyk-visuals.properties");
    private static final String[] EXTRA_FEATURES = {
            "Blink", "Chams", "Custom Crystals", "Dog", "Ghost Nimb", "Hands",
            "Hit Bubbles", "Hit Color", "HitBox", "Bad Trip", "BlockHighLight",
            "Bright", "CrystalColor", "Custom Fog", "Custom Weather", "Item Physics",
            "Sky Color", "WaveEffect", "World Time", "Arrows Particle", "Block Particle",
            "Damage Particle", "Jump Particles", "Kill Effect", "Particle Trail",
            "Pearl Particle", "Roll Particle", "Totem Pop Particles", "Kill Sound", "Shield Indicator",
            "Swing Animation", "Totem Animation", "ViewModel", "RPC", "NotRender", "AM Talisman", "Armor Durability",
            "Arrows", "AspectRatio", "Cursor Trail", "Dynamic Island", "FT Talisman",
            "Fake Player", "HitSound", "Config Manager", "Custom Loading Screen",
            "Friends Manager", "Globals", "GuiSounds", "Interface", "Language",
            "LiquidGlass", "NameProtect", "NoRender"
    };
    private static final Map<String, Boolean> EXTRA = new LinkedHashMap<>();

    private VisualFeatureSettings() {}

    public static boolean particles, trails, ambience, jumpCircles, chinHat, cape, targeting;
    public static int particlesStyle, trailsStyle, ambienceStyle, jumpCirclesStyle, chinHatStyle, targetingStyle;

    public static int targetEspDurationSeconds = 10;
    public static int targetEspColor;
    public static boolean targetEspShowBox = true;
    public static boolean targetEspShowDistance = true;

    public static int hitParticleCount = 36;
    public static double hitParticleSpeed = 1.0;
    public static int hitParticleColor = 0;
    public static double particleScale = 1.0;
    public static double particleLifetimeScale = 1.0;
    public static double hitParticleSpread = 1.0;
    public static int criticalParticleColor = 0;
    public static boolean targetAuraEnabled = true;
    public static int targetAuraDensity = 14;
    public static double targetAuraScale = 1.0;
    public static double chinHatScale = 1.0;
    public static int trailLifetimeMillis = 2250;
    public static double trailWidth = 0.74;
    public static int trailOpacity = 82;
    public static double jumpCircleScale = 1.0;
    public static int jumpCircleDurationMillis = 820;
    public static int jumpCircleStarCount = 14;
    public static boolean jumpCircleStars = true;
    public static int jumpCirclePattern = 0;
    public static int jumpCircleGlow = 88;
    public static double jumpCircleThickness = 1.0;
    public static boolean jumpCircleInnerRing = true;
    public static double jumpCircleStarSpread = 1.35;
    public static double jumpCircleStarSize = 1.0;
    public static int hitColorStyle = 0;
    public static int hitSoundStyle = 0;
    public static int blockHighlightColor = 0;
    public static boolean blockHighlightFill = true;
    public static boolean blockHighlightInnerGlow = true;
    public static int blockHighlightOpacity = 19;
    public static int blockHighlightOutlineWidth = 2;
    public static int entityEspRange = 48;
    public static int entityEspColor = 0;
    public static int entityEspOpacity = 4;
    public static int entityEspOutlineWidth = 2;

    public static void load() {
        Properties p = new Properties();
        if (Files.exists(CONFIG_PATH)) {
            try (InputStream in = Files.newInputStream(CONFIG_PATH)) {
                p.load(in);
            } catch (IOException e) {
                GiddykVisualsClient.LOGGER.warn("Could not load Giddyk Visuals config.", e);
            }
        }
        particles = bool(p, "particles");
        trails = bool(p, "trails");
        ambience = bool(p, "ambience");
        jumpCircles = bool(p, "jumpCircles");
        chinHat = bool(p, "chinHat");
        cape = bool(p, "cape");
        targeting = bool(p, "targeting");
        particlesStyle = style(p, "particlesStyle", 12);
        trailsStyle = style(p, "trailsStyle", 6);
        ambienceStyle = style(p, "ambienceStyle", 3);
        jumpCirclesStyle = style(p, "jumpCirclesStyle", 4);
        chinHatStyle = style(p, "chinHatStyle", 3);
        targetingStyle = style(p, "targetingStyle", 3);

        targetEspDurationSeconds = integer(p, "targetEspDurationSeconds", 10, 1, 30);
        targetEspColor = style(p, "targetEspColor", 4);
        targetEspShowBox = bool(p, "targetEspShowBox", true);
        targetEspShowDistance = bool(p, "targetEspShowDistance", true);
        hitParticleCount = integer(p, "hitParticleCount", 36, 8, 96);
        hitParticleSpeed = decimal(p, "hitParticleSpeed", 1.0, 0.25, 3.0);
        hitParticleColor = style(p, "hitParticleColor", 4);
        particleScale = decimal(p, "particleScale", 1.0, 0.5, 2.5);
        particleLifetimeScale = decimal(p, "particleLifetimeScale", 1.0, 0.5, 2.5);
        hitParticleSpread = decimal(p, "hitParticleSpread", 1.0, 0.25, 3.0);
        criticalParticleColor = style(p, "criticalParticleColor", 4);
        targetAuraEnabled = bool(p, "targetAuraEnabled", true);
        targetAuraDensity = integer(p, "targetAuraDensity", 14, 6, 32);
        targetAuraScale = decimal(p, "targetAuraScale", 1.0, 0.5, 2.0);
        chinHatScale = decimal(p, "chinHatScale", 1.0, 0.65, 1.5);
        trailLifetimeMillis = integer(p, "trailLifetimeMillis", 2250, 600, 5000);
        trailWidth = decimal(p, "trailWidth", 0.74, 0.15, 1.6);
        trailOpacity = integer(p, "trailOpacity", 82, 20, 100);
        jumpCircleScale = decimal(p, "jumpCircleScale", 1.0, 0.5, 2.0);
        jumpCircleDurationMillis = integer(p, "jumpCircleDurationMillis", 820, 300, 1800);
        jumpCircleStarCount = integer(p, "jumpCircleStarCount", 14, 4, 24);
        jumpCircleStars = bool(p, "jumpCircleStars", true);
        jumpCirclePattern = style(p, "jumpCirclePattern", 5);
        jumpCircleGlow = integer(p, "jumpCircleGlow", 88, 0, 100);
        jumpCircleThickness = decimal(p, "jumpCircleThickness", 1.0, 0.5, 2.5);
        jumpCircleInnerRing = bool(p, "jumpCircleInnerRing", true);
        jumpCircleStarSpread = decimal(p, "jumpCircleStarSpread", 1.35, 0.5, 2.5);
        jumpCircleStarSize = decimal(p, "jumpCircleStarSize", 1.0, 0.5, 2.0);
        hitColorStyle = style(p, "hitColorStyle", 4);
        hitSoundStyle = style(p, "hitSoundStyle", 4);
        blockHighlightColor = style(p, "blockHighlightColor", 4);
        blockHighlightFill = bool(p, "blockHighlightFill", true);
        blockHighlightInnerGlow = bool(p, "blockHighlightInnerGlow", true);
        blockHighlightOpacity = integer(p, "blockHighlightOpacity", 19, 5, 40);
        blockHighlightOutlineWidth = integer(p, "blockHighlightOutlineWidth", 2, 1, 4);
        entityEspRange = integer(p, "entityEspRange", 48, 8, 64);
        entityEspColor = style(p, "entityEspColor", 4);
        entityEspOpacity = integer(p, "entityEspOpacity", 4, 0, 20);
        entityEspOutlineWidth = integer(p, "entityEspOutlineWidth", 2, 1, 4);

        EXTRA.clear();
        for (String feature : EXTRA_FEATURES) {
            EXTRA.put(feature, Boolean.parseBoolean(p.getProperty(featureKey(feature), "false")));
        }
    }

    public static boolean enabled(String name) {
        return switch (name) {
            case "China Hat" -> chinHat;
            case "Jump Circles" -> jumpCircles;
            case "Trails" -> trails;
            case "Target Render" -> targeting;
            case "Hit Particles" -> particles;
            case "Ambient Particles" -> ambience;
            case "Cape" -> cape;
            default -> EXTRA.getOrDefault(name, false);
        };
    }

    public static void setEnabled(String name, boolean value) {
        switch (name) {
            case "China Hat" -> chinHat = value;
            case "Jump Circles" -> jumpCircles = value;
            case "Trails" -> trails = value;
            case "Target Render" -> targeting = value;
            case "Hit Particles" -> particles = value;
            case "Ambient Particles" -> ambience = value;
            case "Cape" -> cape = value;
            default -> EXTRA.put(name, value);
        }
    }

    private static boolean bool(Properties p, String key) {
        return Boolean.parseBoolean(p.getProperty(key, "false"));
    }
    private static boolean bool(Properties p, String key, boolean fallback) {
        return Boolean.parseBoolean(p.getProperty(key, Boolean.toString(fallback)));
    }
    private static int style(Properties p, String key, int variants) {
        try {
            return Math.floorMod(Integer.parseInt(p.getProperty(key, "0")), variants);
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }
    private static int integer(Properties p, String key, int fallback, int min, int max) {
        try {
            return Math.max(min, Math.min(max, Integer.parseInt(p.getProperty(key, Integer.toString(fallback)))));
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }
    private static double decimal(Properties p, String key, double fallback, double min, double max) {
        try {
            return Math.max(min, Math.min(max, Double.parseDouble(p.getProperty(key, Double.toString(fallback)))));
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }
    public static int cycleStyle(String feature) {
        return switch (feature) {
            case "Hit Particles" -> particlesStyle = (particlesStyle + 1) % 12;
            case "Hit Color" -> hitColorStyle = (hitColorStyle + 1) % 4;
            case "HitSound" -> hitSoundStyle = (hitSoundStyle + 1) % 4;
            case "Trails" -> trailsStyle = (trailsStyle + 1) % 6;
            case "Jump Circles" -> jumpCirclesStyle = (jumpCirclesStyle + 1) % 4;
            case "Ambient Particles" -> ambienceStyle = (ambienceStyle + 1) % 3;
            case "China Hat" -> chinHatStyle = (chinHatStyle + 1) % 3;
            case "BlockHighLight" -> blockHighlightColor = (blockHighlightColor + 1) % 4;
            default -> -1;
        };
    }

    private static String featureKey(String name) {
        return "feature." + name.toLowerCase().replace(' ', '_');
    }

    public static void save() {
        Properties p = new Properties();
        p.setProperty("particles", Boolean.toString(particles));
        p.setProperty("trails", Boolean.toString(trails));
        p.setProperty("ambience", Boolean.toString(ambience));
        p.setProperty("jumpCircles", Boolean.toString(jumpCircles));
        p.setProperty("chinHat", Boolean.toString(chinHat));
        p.setProperty("cape", Boolean.toString(cape));
        p.setProperty("targeting", Boolean.toString(targeting));
        p.setProperty("particlesStyle", Integer.toString(particlesStyle));
        p.setProperty("trailsStyle", Integer.toString(trailsStyle));
        p.setProperty("ambienceStyle", Integer.toString(ambienceStyle));
        p.setProperty("jumpCirclesStyle", Integer.toString(jumpCirclesStyle));
        p.setProperty("chinHatStyle", Integer.toString(chinHatStyle));
        p.setProperty("targetingStyle", Integer.toString(targetingStyle));
        p.setProperty("targetEspDurationSeconds", Integer.toString(targetEspDurationSeconds));
        p.setProperty("targetEspColor", Integer.toString(targetEspColor));
        p.setProperty("targetEspShowBox", Boolean.toString(targetEspShowBox));
        p.setProperty("targetEspShowDistance", Boolean.toString(targetEspShowDistance));
        p.setProperty("hitParticleCount", Integer.toString(hitParticleCount));
        p.setProperty("hitParticleSpeed", Double.toString(hitParticleSpeed));
        p.setProperty("hitParticleColor", Integer.toString(hitParticleColor));
        p.setProperty("particleScale", Double.toString(particleScale));
        p.setProperty("particleLifetimeScale", Double.toString(particleLifetimeScale));
        p.setProperty("hitParticleSpread", Double.toString(hitParticleSpread));
        p.setProperty("criticalParticleColor", Integer.toString(criticalParticleColor));
        p.setProperty("targetAuraEnabled", Boolean.toString(targetAuraEnabled));
        p.setProperty("targetAuraDensity", Integer.toString(targetAuraDensity));
        p.setProperty("targetAuraScale", Double.toString(targetAuraScale));
        p.setProperty("chinHatScale", Double.toString(chinHatScale));
        p.setProperty("trailLifetimeMillis", Integer.toString(trailLifetimeMillis));
        p.setProperty("trailWidth", Double.toString(trailWidth));
        p.setProperty("trailOpacity", Integer.toString(trailOpacity));
        p.setProperty("jumpCircleScale", Double.toString(jumpCircleScale));
        p.setProperty("jumpCircleDurationMillis", Integer.toString(jumpCircleDurationMillis));
        p.setProperty("jumpCircleStarCount", Integer.toString(jumpCircleStarCount));
        p.setProperty("jumpCircleStars", Boolean.toString(jumpCircleStars));
        p.setProperty("jumpCirclePattern", Integer.toString(jumpCirclePattern));
        p.setProperty("jumpCircleGlow", Integer.toString(jumpCircleGlow));
        p.setProperty("jumpCircleThickness", Double.toString(jumpCircleThickness));
        p.setProperty("jumpCircleInnerRing", Boolean.toString(jumpCircleInnerRing));
        p.setProperty("jumpCircleStarSpread", Double.toString(jumpCircleStarSpread));
        p.setProperty("jumpCircleStarSize", Double.toString(jumpCircleStarSize));
        p.setProperty("hitColorStyle", Integer.toString(hitColorStyle));
        p.setProperty("hitSoundStyle", Integer.toString(hitSoundStyle));
        p.setProperty("blockHighlightColor", Integer.toString(blockHighlightColor));
        p.setProperty("blockHighlightFill", Boolean.toString(blockHighlightFill));
        p.setProperty("blockHighlightInnerGlow", Boolean.toString(blockHighlightInnerGlow));
        p.setProperty("blockHighlightOpacity", Integer.toString(blockHighlightOpacity));
        p.setProperty("blockHighlightOutlineWidth", Integer.toString(blockHighlightOutlineWidth));
        p.setProperty("entityEspRange", Integer.toString(entityEspRange));
        p.setProperty("entityEspColor", Integer.toString(entityEspColor));
        p.setProperty("entityEspOpacity", Integer.toString(entityEspOpacity));
        p.setProperty("entityEspOutlineWidth", Integer.toString(entityEspOutlineWidth));
        for (Map.Entry<String, Boolean> entry : EXTRA.entrySet()) {
            p.setProperty(featureKey(entry.getKey()), Boolean.toString(entry.getValue()));
        }
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            try (OutputStream out = Files.newOutputStream(CONFIG_PATH)) {
                p.store(out, "Giddyk Visuals settings");
            }
        } catch (IOException e) {
            GiddykVisualsClient.LOGGER.warn("Could not save Giddyk Visuals config.", e);
        }
    }
}