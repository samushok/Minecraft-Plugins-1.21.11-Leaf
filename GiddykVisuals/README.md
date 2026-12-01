# Giddyk Visuals

Client-side Fabric visual mod for Minecraft Java 1.21.11.

This revision replaces the placeholder particle effects from the first draft with reconstructed visual behavior based on the supplied TopkaVisuals Free 1.2 archive and its in-game preview screenshots.

## Reconstructed visual features

- **Ambience** — full-screen color tint, with red, pink and lime variants.
- **Jump Circles** — a flat, expanding ground ring triggered on landing. It stays on the floor plane and fades without floating particles.
- **Chin Hat** — an actual head-attached 3D model rendered only on the local player. The umbrella silhouette uses a stepped canopy mesh; the red cap is a separate shape.
- **Dog Target ESP** — this is a universal Entity ESP, not a dog-only effect: it draws animated crystal-shard corners, spark connectors and rune glints around nearby players, mobs, animals, dropped items and projectiles. Its settings include range, palette, frame width and interior glint density. Invisible players are not scanned; only a directly attacked invisible player can be retained briefly, with no name revealed. **Target Render** is a separate target-only highlight/HUD.
- **BlockHighLight** — the selected non-air block receives custom crystal corners, animated spark edges and optional rune glints, in cyan, pink, blue or rainbow. The outline follows the selected block's shape bounds.
- **Trails** — a wide, smoothed ribbon behind the local player, with soft glow, a tapered tail and timed fade. It clears on teleport, disconnect and world change.
- **Particles** — nine custom sprite patterns for normal hits. Critical hits use a separate violet crystal/rune burst with brighter spark accents.
- **Cape** — a custom animated player cape model using the cape texture supplied in the original archive. It now respects the player's cape visibility setting and is rendered only on the local player.

Press Right Ctrl to open the settings. All visual toggles and style selections are client-side and saved in `config/giddyk-visuals.properties`. Features can be toggled independently. Features with original color/style variants have a three-style selector. Settings are saved to the config directory as giddyk-visuals.properties.

## What was recovered from the archive

The archive contains a compiled and obfuscated Minecraft 1.16.5 JAR, not original Java source. The six feature PNG groups (ambience, jumpcircles, chinahat, targeting, trails, particles) are whole-screen gameplay screenshots, not texture atlases. The cape PNG is an actual texture and is reused by the new renderer.

The old mixin manifest also hooks HUD, keyboard/mouse, living-entity rendering, cape rendering, armor, elytra and held items. Some of those internal feature classes and their exact settings are protected/obfuscated, so their original names and algorithms cannot be reconstructed reliably from the supplied binary alone.

## Fidelity limitations

This is now a source-informed rebuild rather than the previous set of generic effects. The local-player cosmetic rules and world-transition cleanup have also been tightened, but it is not an exact byte-for-byte port. The old custom shaders, exact targeting distortion, exact particle/trail geometry, exact hat geometry and any protected armor/elytra/held-item features still need un-obfuscated source or clear in-game reference footage to reproduce exactly. The cape uses the actual supplied texture and the 1.21.11 player cape model.

The original archive's manifest declares CC0-1.0. Discord RPC and the Windows native DLL are not included.

## Requirements

- Minecraft Java 1.21.11
- Fabric Loader 0.18.1 or newer
- Fabric API 0.141.1+1.21.11
- Java 21

## Build

Run gradle build from this directory. The remapped mod JAR is produced in build/libs/.


## PvP hit particle presets

Normal hit feedback offers nine selectable custom-sprite presets: neon crystals, shard fan, enchanted orbit, electric streaks, ring pop, arc burst, rune sparkles, star spiral and heavy impact. Predicted critical hits use a separate violet palette and a denser rising shard/spark burst. The crit prediction reads local falling state only; it does not change attacks or packets.

## Reconstructed five-column GUI

The main screen follows the supplied preview layout with five translucent columns: **Visual**, **World**, **Particles**, **Utils**, and **Client**. Left-click a row to toggle it. Right-click **Dog**, **Target Render**, **Hit Particles** or **BlockHighLight** to open its additional settings panel. Feature names remain in English to match the reference.

## Target Render and Hit Particles controls

- Target Render duration is configurable from 1–30 seconds (10 seconds by default). Dog Target ESP has a separate 8–64 block range control.
- Entity ESP boxes can be disabled and the outline/fill color can cycle through cyan, pink, blue, and rainbow.
- The target HUD can show or hide distance. A visible player's name is shown only while that player is visible to the client.
- An invisible player is only retained after the local player directly attacks that player. During that short confirmation window, the ESP uses the generic label **Target** and never displays the invisible player's name. The mod does not scan for invisible players or inspect hidden-player lists.
- Hit Particles has nine presets plus adjustable particle count (8–64), speed (0.25x–3.00x), and color mode (default, cyan, pink, rainbow).

## Current implementation scope

The five-column interface includes the recovered feature names as configuration entries. Not every entry has its original visual implementation yet: several names currently persist as menu toggles while their effect backend is still to be rebuilt. The working effects in this revision are the local-player ambience tint, custom-sprite jump shockwaves, chin hat, custom-sprite movement trails, cape layer, nine custom hit-particle presets, Hit Color, HitSound, universal custom-sprite Dog Target ESP, Target Render, and custom-sprite BlockHighLight. This distinction is intentional so the menu does not imply that an unfinished feature is already functional.


## Additional style controls

Right-click **Trails**, **Jump Circles**, **Ambient Particles**, or **China Hat** in the main menu to cycle its three saved visual styles. Right-click **Hit Color** or **HitSound** to cycle four saved variants. Right-click **Dog**, **Target Render**, **Hit Particles**, or **BlockHighLight** to open their detailed settings panels. Left-click continues to enable or disable a feature.

## Hit feedback

- **Hit Color** draws a short colored particle pulse around the entity struck by the local player. Four styles are available: red, cyan, pink, and rainbow.
- **HitSound** plays one of four local hit-confirmation sounds when the local player attacks an entity. Its sound style is saved independently.
- These feedback effects are separate from the hit-particle burst and can be enabled independently.

## Target Render limitation

Short hit fragments use Giddyk's texture-backed particle types. The landing ring and motion trail use Fabric's supported world-render event with camera-relative ribbon geometry; the ring remains at the player's landing height, while the trail is smoothed and time-faded. All effects remain client-side and do not require server installation.


## BlockHighLight

When enabled, aiming at a non-air block draws custom crystal-shard corners, spark midpoints and optional rune glints based on the selected block's shape bounds. Right-click the menu entry to configure its palette, shimmer density, outline style and inner glow.
