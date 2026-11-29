package dev.giddyk.visuals;

import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class GiddykVisualsClient implements ClientModInitializer {
    public static final String MOD_ID = "giddyk_visuals";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitializeClient() {
        LOGGER.info("Giddyk Visuals initialized.");
    }
}
