# Original archive inspection

The supplied archive is `topkavisualfree-1_2_fabric.zip`.

## Verified contents

- `TopkaVisuals-Free-1.2-Fabric-1.16.5.jar`
- `READE!!!!.txt`

The included JAR metadata identifies the original as TopkaVisuals version 2.5, with Minecraft dependency `1.16.x`, Fabric entrypoint `dev.sxmurxy.topkavisuals.TopkaVisuals`, and a Mixin configuration.

The JAR contains visual resource groups for:
- particles
- trails
- ambience
- jump circles
- targeting
- chin hat
- cape

It also contains Mixin classes affecting HUD, keyboard, mouse, player/living-entity rendering, armor, cape, elytra, held items, and the Minecraft client.

The archive includes Discord RPC classes and a Windows DLL. These are not part of the visual feature set and will not be included in Giddyk Visuals.

## Porting constraints

This is a compiled 1.16.5 JAR, not source code. Many classes are obfuscated, so a literal source-level port is not available. Giddyk Visuals will be implemented as a clean Fabric 1.21.11 client mod, using the supplied archive to identify feature categories and visual assets where licensing permits. Each feature must be reimplemented and tested against the 1.21.11 client APIs.

No feature should be marked complete until it has working in-game behavior.
