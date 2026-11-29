package dev.giddyk.visuals;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class VisualFeatureSettings {
    private static final Path CONFIG_PATH = FabricLoader.getInstance()
            .getConfigDir()
            .resolve("giddyk-visuals.properties");

    private VisualFeatureSettings() {
    }

    public static boolean particles;
    public static boolean trails;
    public static boolean ambience;
    public static boolean jumpCircles;
    public static boolean chinHat;
    public static boolean capeTrail;
    public static boolean targeting;

    public static void load() {
        Properties properties = new Properties();
        if (Files.exists(CONFIG_PATH)) {
            try (InputStream input = Files.newInputStream(CONFIG_PATH)) {
                properties.load(input);
            } catch (IOException exception) {
                GiddykVisualsClient.LOGGER.warn("Could not load Giddyk Visuals config.", exception);
            }
        }

        particles = Boolean.parseBoolean(properties.getProperty("particles", "false"));
        trails = Boolean.parseBoolean(properties.getProperty("trails", "false"));
        ambience = Boolean.parseBoolean(properties.getProperty("ambience", "false"));
        jumpCircles = Boolean.parseBoolean(properties.getProperty("jumpCircles", "false"));
        chinHat = Boolean.parseBoolean(properties.getProperty("chinHat", "false"));
        capeTrail = Boolean.parseBoolean(properties.getProperty("capeTrail", "false"));
        targeting = Boolean.parseBoolean(properties.getProperty("targeting", "false"));
    }

    public static void save() {
        Properties properties = new Properties();
        properties.setProperty("particles", Boolean.toString(particles));
        properties.setProperty("trails", Boolean.toString(trails));
        properties.setProperty("ambience", Boolean.toString(ambience));
        properties.setProperty("jumpCircles", Boolean.toString(jumpCircles));
        properties.setProperty("chinHat", Boolean.toString(chinHat));
        properties.setProperty("capeTrail", Boolean.toString(capeTrail));
        properties.setProperty("targeting", Boolean.toString(targeting));

        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            try (OutputStream output = Files.newOutputStream(CONFIG_PATH)) {
                properties.store(output, "Giddyk Visuals settings");
            }
        } catch (IOException exception) {
            GiddykVisualsClient.LOGGER.warn("Could not save Giddyk Visuals config.", exception);
        }
    }
}
