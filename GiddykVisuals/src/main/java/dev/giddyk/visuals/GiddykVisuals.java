package dev.giddyk.visuals;

import net.fabricmc.api.ModInitializer;

public final class GiddykVisuals implements ModInitializer {
    @Override
    public void onInitialize() {
        GiddykParticleEffects.registerTypes();
    }
}
