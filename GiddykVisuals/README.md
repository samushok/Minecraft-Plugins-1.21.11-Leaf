# Giddyk Visuals

Client-side Fabric visual mod for **Minecraft Java 1.21.11**.

## Current implementation

The current port is a clean reimplementation based on the feature groups and resources present in the supplied compiled Topka Visuals archive. The original archive targets Minecraft 1.16.5 and does not contain source code, so this project does not claim byte-for-byte or exact visual parity.

Implemented in this branch:
- **Particles** — rotating particle accent around the player.
- **Trails** — movement particles behind the player.
- **Ambience** — sparse ambient sparkles.
- **Jump Circles** — particle ring when jumping.
- **Chin Hat** — particle ring above the player's head.
- **Targeting HUD** — target name and distance when looking at an entity.
- **Cape Trail (Elytra)** — particle trail while fall-flying; this is not a custom 3D cape.

Press **Right Ctrl** to open the feature menu. Settings are saved to `config/giddyk-visuals.properties`.

## Requirements

- Minecraft Java 1.21.11
- Fabric Loader 0.18.1 or newer
- Fabric API 0.141.1+1.21.11
- Java 21

## Build

From this directory, run:

```bash
gradle build
```

The remapped mod JAR is produced in `build/libs/`.

## Not yet reproduced

- A custom animated 3D cape renderer.
- Any exact reproduction of the original resource-sheet animations and shaders.
- Exact appearance parity with the obfuscated 1.16.5 binary.

The archive's Discord RPC and native Windows DLL are intentionally excluded.
