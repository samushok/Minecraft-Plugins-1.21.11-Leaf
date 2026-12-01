# Reverse-engineering notes

## Supplied archive
- TopkaVisuals Free 1.2 compiled JAR, targeting Minecraft 1.16.5.
- No Java source files are present.
- Its main feature/module package is obfuscated/protected.
- The manifest declares CC0-1.0.

## Original visual reference groups
The 18 files under assets/topkavisuals/images/ are 868x720 gameplay screenshots:
- ambience0..2: red, pink and green full-scene color tint.
- jumpcircles0..2: blue/cyan ring-shaped ground visuals, including rings at several positions.
- chinahat0..2: two wide umbrella-style hats and a red cap worn on the player's head.
- targeting0..2: cyan, pink and blue visual distortion/highlight around a targeted entity.
- trails0..2: orange, aqua and blue light trails following the player.
- particles0..2: colored orbs around an attacked/damaged entity.

These PNGs are screenshots, not raw effect textures.

## Additional render hooks visible in mixin metadata
- HUD, mouse, keyboard and Minecraft client hooks.
- Living entity rendering.
- Cape renderer and player model accessor.
- Elytra renderer.
- Armor renderer.
- Held-item renderer.

The exact feature names and configuration behind the protected modules cannot be decoded reliably from the supplied JAR. The archive text also says the Free version is a reduced build of the paid TopkaVisuals v2.5.

## Current 1.21.11 reconstruction
- Ambience now uses a full-screen tint rather than ambient particles.
- Jump Circles create expanding rings anchored at the takeoff position.
- Chin Hat is rendered as head-attached 3D geometry rather than floating particles.
- Targeting enables an outline and style-colored edge markers around the crosshair entity.
- Trails retain recent player positions to create a motion-following trace.
- Particles are emitted in a colored burst when the local player attacks an entity.
- Cape uses the supplied cape texture with the 1.21.11 animated player cape model.

## Still not exact
- The original post-processing shader / glitch distortion.
- Exact original trail mesh and particle movement curves.
- Exact original hat meshes and animation.
- The obfuscated modules related to armor, elytra and held-item rendering.
- Exact GUI design, fonts and motion transitions.
