package dev.giddyk.visuals;

import net.fabricmc.loader.api.FabricLoader;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class VisualFeatureSettings {
    private static final Path CONFIG_PATH = FabricLoader.getInstance().getConfigDir()
            .resolve("giddyk-visuals.properties");
    private VisualFeatureSettings() {}

    public static boolean particles, trails, ambience, jumpCircles, chinHat, cape, targeting;
    public static int particlesStyle, trailsStyle, ambienceStyle, jumpCirclesStyle, chinHatStyle, targetingStyle;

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
        particlesStyle = style(p, "particlesStyle");
        trailsStyle = style(p, "trailsStyle");
        ambienceStyle = style(p, "ambienceStyle");
        jumpCirclesStyle = style(p, "jumpCirclesStyle");
        chinHatStyle = style(p, "chinHatStyle");
        targetingStyle = style(p, "targetingStyle");
    }

    private static boolean bool(Properties p, String key) {
        return Boolean.parseBoolean(p.getProperty(key, "false"));
    }
    private static int style(Properties p, String key) {
        try {
            return Math.floorMod(Integer.parseInt(p.getProperty(key, "0")), key.equals("particlesStyle") ? 9 : 3);
        } catch (NumberFormatException ignored) {
            return 0;
        }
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
