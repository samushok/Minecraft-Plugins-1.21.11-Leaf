package dev.nextvisuals;

import net.fabricmc.api.ModInitializer;

public final class NextVisuals implements ModInitializer {
    @Override
    public void onInitialize() {
        NextVisualsParticleEffects.registerTypes();
    }
}
