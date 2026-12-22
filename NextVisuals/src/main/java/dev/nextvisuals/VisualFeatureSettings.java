package dev.nextvisuals;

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
    private static final Path CONFIG_DIR = FabricLoader.getInstance().getConfigDir();
    private static final Path CONFIG_PATH = CONFIG_DIR.resolve("nextvisuals.properties");
    private static final Path LEGACY_CONFIG_PATH = CONFIG_DIR.resolve("nextvisuals.properties");
    private static final String[] EXTRA_FEATURES = {
            "Entity ESP", "Block Highlight", "Auto Trade", "Hit Sound", "World Fog",
            "Magic Circle", "Orbs", "Helix", "Kill Effect", "Retarget On Hit", "Watermark Background",
            "Effects HUD", "Armor HUD", "Inventory HUD", "Inventory Hotbar Row", "FreeLook", "FreeLook Smooth Return", "Perf Debug"
    };
    private static final Map<String, Boolean> EXTRA = new LinkedHashMap<>();

    private VisualFeatureSettings() {}

    public static boolean particles, trails, ambience, jumpCircles, chinHat, cape, targeting, watermark = true;
    // HUD anchors are stored in scaled GUI pixels; -1 keeps the default layout.
    public static int watermarkPositionX = -1, watermarkPositionY = -1;
    public static int targetPanelPositionX = -1, targetPanelPositionY = -1;
    public static int particlesStyle, trailsStyle, ambienceStyle, jumpCirclesStyle, chinHatStyle, targetingStyle;
    public static int ambienceOpacity = 35;
    public static int worldFogStyle = 4;
    public static int worldFogStrength = 55;
    public static boolean fullbright;
    public static int fullbrightStrength = 100;
    public static boolean customHand;
    public static int customHandStyle = 0;
    public static int customHandScale = 100;

    public static int targetEspDurationSeconds = 10;
    public static int targetEspColor;
    public static boolean targetEspShowBox = true;
    public static boolean targetEspShowDistance = true;

    public static int hitParticleCount = 32;
    public static int criticalParticleCount = 44;
    public static double hitParticleSpeed = 1.0;
    public static double criticalParticleSpeed = 1.25;
    public static int hitParticleColor = 0;
    public static double particleScale = 1.20;
    public static double criticalParticleScale = 1.45;
    public static double particleLifetimeScale = 1.0;
    public static double criticalParticleLifetimeScale = 1.15;
    public static double hitParticleSpread = 1.10;
    public static double criticalParticleSpread = 1.40;
    public static int criticalParticleStyle = 9;
    public static int criticalParticleColor = 1;
    public static boolean targetAuraEnabled = true;
    public static int targetAuraDensity = 14;
    public static double targetAuraScale = 1.0;
    public static double chinHatScale = 1.0;
    public static int trailLifetimeMillis = 2250;
    public static double trailWidth = 0.74;
    public static int trailOpacity = 82;
    public static int trailGlow = 70;
    public static double jumpCircleScale = 1.0;
    public static int jumpCircleDurationMillis = 1800;
    public static int jumpCircleStarCount = 20;
    public static boolean jumpCircleStars = true;
    public static int jumpCirclePattern = 0;
    public static int jumpCircleGlow = 88;
    public static double jumpCircleThickness = 1.0;
    public static boolean jumpCircleInnerRing = true;
    public static double jumpCircleStarSpread = 1.35;
    public static double jumpCircleStarSize = 1.0;
    public static int hitSoundStyle = 0;
    public static int blockHighlightColor = 1;
    public static boolean blockHighlightFill = true;
    public static boolean blockHighlightInnerGlow = true;
    public static int blockHighlightOpacity = 19;
    public static int blockHighlightOutlineWidth = 2;
    public static int entityEspRange = 48;
    public static int entityEspColor = 0;
    public static int entityEspOpacity = 4;
    public static int entityEspOutlineWidth = 2;
    public static int performancePreset = 0;
    public static int performanceTargetFps = 60;
    public static int optimizationParticleBudget = 60;
    public static boolean optimizationReduceHitParticles = false;
    public static boolean autoChatEnabled = false;
    public static int autoChatMinSeconds = 30, autoChatMaxSeconds = 40;
    public static String[] autoChatMessages = {"", "", "", "", ""};

    public static void load() {
        Properties p = new Properties();
        Path source = Files.exists(CONFIG_PATH) ? CONFIG_PATH : LEGACY_CONFIG_PATH;
        if (Files.exists(source)) {
            try (InputStream in = Files.newInputStream(source)) {
                p.load(in);
                if (source.equals(LEGACY_CONFIG_PATH)) NextVisualsClient.LOGGER.info("Imported existing settings into NextVisuals.");
            } catch (IOException | IllegalArgumentException e) {
                NextVisualsClient.LOGGER.warn("Could not load NextVisuals config.", e);
            }
        }
        particles = bool(p, "particles");
        trails = bool(p, "trails");
        ambience = bool(p, "ambience");
        jumpCircles = bool(p, "jumpCircles");
        chinHat = bool(p, "chinHat");
        cape = false;
        targeting = bool(p, "targeting");
        watermark = bool(p, "watermark", true);
        watermarkPositionX = position(p, "watermarkPositionX");
        watermarkPositionY = position(p, "watermarkPositionY");
        targetPanelPositionX = position(p, "targetPanelPositionX");
        targetPanelPositionY = position(p, "targetPanelPositionY");
        particlesStyle = style(p, "particlesStyle", 10);
        trailsStyle = style(p, "trailsStyle", 6);
        ambienceStyle = style(p, "ambienceStyle", 4);
        ambienceOpacity = integer(p, "ambienceOpacity", 35, 0, 80);
        worldFogStyle = style(p, "worldFogStyle", 4);
        worldFogStrength = integer(p, "worldFogStrength", 55, 0, 100);
        fullbright = bool(p, "fullbright");
        fullbrightStrength = integer(p, "fullbrightStrength", 100, 0, 100);
        customHand = bool(p, "customHand");
        customHandStyle = style(p, "customHandStyle", 4);
        customHandScale = integer(p, "customHandScale", 100, 75, 125);
        jumpCirclesStyle = style(p, "jumpCirclesStyle", 5);
        chinHatStyle = style(p, "chinHatStyle", 4);
        targetingStyle = style(p, "targetingStyle", 3);

        targetEspDurationSeconds = integer(p, "targetEspDurationSeconds", 10, 1, 30);
        targetEspColor = style(p, "targetEspColor", 4);
        targetEspShowBox = bool(p, "targetEspShowBox", true);
        targetEspShowDistance = bool(p, "targetEspShowDistance", true);
        hitParticleCount = integer(p, "hitParticleCount", 32, 8, 60);
        criticalParticleCount = integer(p, "criticalParticleCount", 44, 8, 60);
        hitParticleSpeed = decimal(p, "hitParticleSpeed", 1.0, 0.25, 3.0);
        criticalParticleSpeed = decimal(p, "criticalParticleSpeed", 1.25, 0.25, 3.0);
        hitParticleColor = style(p, "hitParticleColor", 8);
        particleScale = decimal(p, "particleScale", 1.20, 0.5, 2.5);
        criticalParticleScale = decimal(p, "criticalParticleScale", 1.45, 0.5, 2.5);
        particleLifetimeScale = decimal(p, "particleLifetimeScale", 1.0, 0.5, 2.5);
        criticalParticleLifetimeScale = decimal(p, "criticalParticleLifetimeScale", 1.15, 0.5, 2.5);
        hitParticleSpread = decimal(p, "hitParticleSpread", 1.10, 0.25, 3.0);
        criticalParticleSpread = decimal(p, "criticalParticleSpread", 1.40, 0.25, 3.0);
        criticalParticleStyle = style(p, "criticalParticleStyle", 10);
        criticalParticleColor = style(p, "criticalParticleColor", 8);
        if (!p.containsKey("criticalParticleColor")) criticalParticleColor = 1;
        targetAuraEnabled = bool(p, "targetAuraEnabled", true);
        targetAuraDensity = integer(p, "targetAuraDensity", 14, 6, 32);
        targetAuraScale = decimal(p, "targetAuraScale", 1.0, 0.5, 2.0);
        chinHatScale = decimal(p, "chinHatScale", 1.0, 0.65, 1.5);
        trailLifetimeMillis = integer(p, "trailLifetimeMillis", 2250, 600, 5000);
        trailWidth = decimal(p, "trailWidth", 0.74, 0.15, 1.6);
        trailOpacity = integer(p, "trailOpacity", 82, 20, 100);
        trailGlow = integer(p, "trailGlow", 70, 0, 100);
        jumpCircleScale = decimal(p, "jumpCircleScale", 1.0, 0.5, 2.0);
        jumpCircleDurationMillis = integer(p, "jumpCircleDurationMillis", 1800, 300, 1800);
        jumpCircleStarCount = integer(p, "jumpCircleStarCount", 20, 4, 24);
        jumpCircleStars = bool(p, "jumpCircleStars", true);
        jumpCirclePattern = style(p, "jumpCirclePattern", 5);
        jumpCircleGlow = integer(p, "jumpCircleGlow", 88, 0, 100);
        jumpCircleThickness = decimal(p, "jumpCircleThickness", 1.0, 0.5, 2.5);
        jumpCircleInnerRing = bool(p, "jumpCircleInnerRing", true);
        jumpCircleStarSpread = decimal(p, "jumpCircleStarSpread", 1.35, 0.5, 2.5);
        jumpCircleStarSize = decimal(p, "jumpCircleStarSize", 1.0, 0.5, 2.0);
        hitSoundStyle = style(p, "hitSoundStyle", 4);
        blockHighlightColor = style(p, "blockHighlightColor", 4);
        if (!p.containsKey("blockHighlightColor")) blockHighlightColor = 1;
        blockHighlightFill = bool(p, "blockHighlightFill", true);
        blockHighlightInnerGlow = bool(p, "blockHighlightInnerGlow", true);
        blockHighlightOpacity = integer(p, "blockHighlightOpacity", 19, 5, 40);
        blockHighlightOutlineWidth = integer(p, "blockHighlightOutlineWidth", 2, 1, 4);
        entityEspRange = integer(p, "entityEspRange", 48, 8, 64);
        entityEspColor = style(p, "entityEspColor", 4);
        entityEspOpacity = integer(p, "entityEspOpacity", 4, 0, 20);
        entityEspOutlineWidth = integer(p, "entityEspOutlineWidth", 2, 1, 4);
        performancePreset = integer(p, "performancePreset", 0, 0, 4);
        int target = integer(p, "performanceTargetFps", 60, 60, 144);
        performanceTargetFps = target == 60 || target == 90 || target == 120 || target == 144 ? target : 60;
        optimizationParticleBudget = integer(p, "optimizationParticleBudget", 60, 20, 60);
        if (optimizationParticleBudget != 20 && optimizationParticleBudget != 40 && optimizationParticleBudget != 60) optimizationParticleBudget = 60;
        optimizationReduceHitParticles = bool(p, "optimizationReduceHitParticles", false);
        autoChatEnabled = bool(p, "autoChatEnabled", false);
        autoChatMinSeconds = integer(p, "autoChatMinSeconds", 30, 10, 300);
        autoChatMaxSeconds = integer(p, "autoChatMaxSeconds", 40, 10, 300);
        if (autoChatMaxSeconds < autoChatMinSeconds) autoChatMaxSeconds = autoChatMinSeconds;
        for (int i = 0; i < autoChatMessages.length; i++) autoChatMessages[i] = p.getProperty("autoChatMessage" + (i + 1), "");

        EXTRA.clear();
        for (String feature : EXTRA_FEATURES) {
            String legacyKey = switch (feature) {
                case "Entity ESP" -> "feature.dog";
                case "Block Highlight" -> "feature.blockhighlight";
                case "Hit Sound" -> "feature.hitsound";
                case "Kill Effect" -> "feature.kill_burst";
                default -> featureKey(feature);
            };
            EXTRA.put(feature, Boolean.parseBoolean(
                    p.getProperty(featureKey(feature), p.getProperty(legacyKey,
                            (feature.equals("Retarget On Hit") || feature.equals("Effects HUD") || feature.equals("Armor HUD") || feature.equals("Inventory HUD") || feature.equals("FreeLook Smooth Return")) ? "true" : "false"))));
        }
        HudV4Renderer.HUD_POS.load(p::getProperty);
        if (source.equals(LEGACY_CONFIG_PATH) && !Files.exists(CONFIG_PATH)) save();
    }

    public static boolean enabled(String name) {
        if ("Reduce Hit Particles".equals(name)) return optimizationReduceHitParticles;
        return switch (name) {
            case "China Hat" -> chinHat;
            case "Jump Circles" -> jumpCircles;
            case "Trails" -> trails;
            case "Target ESP", "Target Render" -> targeting;
            case "Watermark" -> watermark;
            case "Hit Effects", "Hit Particles" -> particles;
            case "Ambient Particles", "Color Overlay", "Screen Tint" -> ambience;
            case "Cape" -> cape;
            case "Fullbright" -> fullbright;
            case "Custom Hand" -> customHand;
            default -> EXTRA.getOrDefault(name, false);
        };
    }

    public static void setEnabled(String name, boolean value) {
        if ("Reduce Hit Particles".equals(name)) { optimizationReduceHitParticles = value; return; }
        switch (name) {
            case "China Hat" -> chinHat = value;
            case "Jump Circles" -> jumpCircles = value;
            case "Trails" -> trails = value;
            case "Target ESP", "Target Render" -> targeting = value;
            case "Watermark" -> watermark = value;
            case "Hit Effects", "Hit Particles" -> particles = value;
            case "Ambient Particles", "Color Overlay", "Screen Tint" -> ambience = value;
            case "Cape" -> cape = value;
            case "Fullbright" -> fullbright = value;
            case "Custom Hand" -> customHand = value;
            default -> EXTRA.put(name, value);
        }
    }

    private static boolean bool(Properties p, String key) {
        return Boolean.parseBoolean(p.getProperty(key, "false"));
    }
    private static boolean bool(Properties p, String key, boolean fallback) {
        return Boolean.parseBoolean(p.getProperty(key, Boolean.toString(fallback)));
    }
    private static int position(Properties p, String key) {
        try { return Math.max(-1, Math.min(10000, Integer.parseInt(p.getProperty(key, "-1")))); }
        catch (NumberFormatException ignored) { return -1; }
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
            double value = Double.parseDouble(p.getProperty(key, Double.toString(fallback)));
            return Double.isFinite(value) ? Math.max(min, Math.min(max, value)) : fallback;
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }
    public static int cycleStyle(String feature) {
        return switch (feature) {
            case "Hit Effects", "Hit Particles" -> particlesStyle = (particlesStyle + 1) % 10;
            case "Hit Sound", "HitSound" -> hitSoundStyle = (hitSoundStyle + 1) % 4;
            case "Trails" -> trailsStyle = (trailsStyle + 1) % 6;
            case "Jump Circles" -> jumpCirclesStyle = (jumpCirclesStyle + 1) % 5;
            case "Ambient Particles", "Color Overlay" -> ambienceStyle = (ambienceStyle + 1) % 4;
            case "China Hat" -> chinHatStyle = (chinHatStyle + 1) % 4;
            case "Block Highlight", "BlockHighLight" -> blockHighlightColor = (blockHighlightColor + 1) % 4;
            default -> -1;
        };
    }

    /** Number of selectable styles shown by the right-click cycle toast. */
    public static int styleCount(String feature) {
        return switch (feature) {
            case "Hit Effects", "Hit Particles" -> 10;
            case "Trails" -> 6;
            case "Jump Circles" -> 5;
            case "China Hat", "Ambient Particles", "Color Overlay",
                    "Hit Sound", "HitSound", "Block Highlight", "BlockHighLight" -> 4;
            default -> 0;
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
        p.setProperty("watermark", Boolean.toString(watermark));
        p.setProperty("watermarkPositionX", Integer.toString(watermarkPositionX));
        p.setProperty("watermarkPositionY", Integer.toString(watermarkPositionY));
        p.setProperty("targetPanelPositionX", Integer.toString(targetPanelPositionX));
        p.setProperty("targetPanelPositionY", Integer.toString(targetPanelPositionY));
        p.setProperty("particlesStyle", Integer.toString(particlesStyle));
        p.setProperty("trailsStyle", Integer.toString(trailsStyle));
        p.setProperty("ambienceStyle", Integer.toString(ambienceStyle));
        p.setProperty("ambienceOpacity", Integer.toString(ambienceOpacity));
        p.setProperty("worldFogStyle", Integer.toString(worldFogStyle));
        p.setProperty("worldFogStrength", Integer.toString(worldFogStrength));
        p.setProperty("fullbright", Boolean.toString(fullbright));
        p.setProperty("fullbrightStrength", Integer.toString(fullbrightStrength));
        p.setProperty("customHand", Boolean.toString(customHand));
        p.setProperty("customHandStyle", Integer.toString(customHandStyle));
        p.setProperty("customHandScale", Integer.toString(customHandScale));
        p.setProperty("jumpCirclesStyle", Integer.toString(jumpCirclesStyle));
        p.setProperty("chinHatStyle", Integer.toString(chinHatStyle));
        p.setProperty("targetingStyle", Integer.toString(targetingStyle));
        p.setProperty("targetEspDurationSeconds", Integer.toString(targetEspDurationSeconds));
        p.setProperty("targetEspColor", Integer.toString(targetEspColor));
        p.setProperty("targetEspShowBox", Boolean.toString(targetEspShowBox));
        p.setProperty("targetEspShowDistance", Boolean.toString(targetEspShowDistance));
        p.setProperty("hitParticleCount", Integer.toString(hitParticleCount));
        p.setProperty("criticalParticleCount", Integer.toString(criticalParticleCount));
        p.setProperty("hitParticleSpeed", Double.toString(hitParticleSpeed));
        p.setProperty("criticalParticleSpeed", Double.toString(criticalParticleSpeed));
        p.setProperty("hitParticleColor", Integer.toString(hitParticleColor));
        p.setProperty("particleScale", Double.toString(particleScale));
        p.setProperty("criticalParticleScale", Double.toString(criticalParticleScale));
        p.setProperty("particleLifetimeScale", Double.toString(particleLifetimeScale));
        p.setProperty("criticalParticleLifetimeScale", Double.toString(criticalParticleLifetimeScale));
        p.setProperty("hitParticleSpread", Double.toString(hitParticleSpread));
        p.setProperty("criticalParticleSpread", Double.toString(criticalParticleSpread));
        p.setProperty("criticalParticleStyle", Integer.toString(criticalParticleStyle));
        p.setProperty("criticalParticleColor", Integer.toString(criticalParticleColor));
        p.setProperty("targetAuraEnabled", Boolean.toString(targetAuraEnabled));
        p.setProperty("targetAuraDensity", Integer.toString(targetAuraDensity));
        p.setProperty("targetAuraScale", Double.toString(targetAuraScale));
        p.setProperty("chinHatScale", Double.toString(chinHatScale));
        p.setProperty("trailLifetimeMillis", Integer.toString(trailLifetimeMillis));
        p.setProperty("trailWidth", Double.toString(trailWidth));
        p.setProperty("trailOpacity", Integer.toString(trailOpacity));
        p.setProperty("trailGlow", Integer.toString(trailGlow));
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
        p.setProperty("performancePreset", Integer.toString(performancePreset));
        p.setProperty("performanceTargetFps", Integer.toString(performanceTargetFps));
        p.setProperty("optimizationParticleBudget", Integer.toString(optimizationParticleBudget));
        p.setProperty("optimizationReduceHitParticles", Boolean.toString(optimizationReduceHitParticles));
        p.setProperty("autoChatEnabled", Boolean.toString(autoChatEnabled));
        p.setProperty("autoChatMinSeconds", Integer.toString(autoChatMinSeconds));
        p.setProperty("autoChatMaxSeconds", Integer.toString(autoChatMaxSeconds));
        for (int i = 0; i < autoChatMessages.length; i++) p.setProperty("autoChatMessage" + (i + 1), autoChatMessages[i]);
        for (Map.Entry<String, Boolean> entry : EXTRA.entrySet()) {
            p.setProperty(featureKey(entry.getKey()), Boolean.toString(entry.getValue()));
        }
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            HudV4Renderer.HUD_POS.save(p::setProperty);
        try (OutputStream out = Files.newOutputStream(CONFIG_PATH)) {
                p.store(out, "NextVisuals settings");
            }
        } catch (IOException | SecurityException e) {
            NextVisualsClient.LOGGER.warn("Could not save NextVisuals config.", e);
        }
    }
}