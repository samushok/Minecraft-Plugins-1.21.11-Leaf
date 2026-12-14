# Giddyk Visuals — security review

Review date: 2026-12-14
Scope: all Java source under `src/main/java/dev/giddyk/visuals/**`, the complete project Gradle configuration, Fabric metadata, registered mixin configuration, and packaged resources. Static searches were run across the complete Java source tree.

## Findings

- **Outgoing network calls:** no mod-owned `Socket`, `URL`, `URLConnection`, `HttpClient`, `HttpURLConnection`, or datagram socket APIs were found. The mod uses the active Minecraft connection only for normal game interaction and the locally configured Auto Chat feature.
- **Process / OS access:** no `ProcessBuilder`, `Runtime.exec`, `Desktop.getDesktop`, `System.getenv`, or `user.home` access was found.
- **Dynamic code loading:** no `Class.forName`, `URLClassLoader`, `defineClass`, or runtime JAR/class loading was found.
- **Configuration parsing:** integer, style, position, and decimal config helpers fall back on malformed values; decimal parsing now also rejects NaN and infinities. `Properties.load` now catches malformed escape sequences as well as I/O errors. `HudPositions.load` uses guarded float parsing and per-element defaults. Auto Chat's editable interval parser catches invalid user input.
- **Other bundled-resource parsing:** OBJ/MTL numeric parsing is performed only on the mod's packaged resources and is enclosed by exception handling that logs the issue and falls back to empty/default model data.
- **Chat/command handling:** the only `sendCommand` / `sendChat` calls are in Auto Chat. They send strings saved in the user's own local configuration. No path was found that executes strings received from server chat, resource packs, or world NBT.
- **Mixins:** all six mixins named by `giddyk_visuals.client.mixins.json` now have a one-line comment identifying the client behavior they modify.
- **Dependencies:** runtime dependencies are Minecraft, Fabric Loader, and Fabric API. Official Mojang mappings are a build-time Loom input. Guardsquare ProGuard Gradle 7.10.0 is an additional build-time tool and is not packaged into the mod. No other external library is declared by this project.

## Conclusion and limits

No indicators of a mod-owned network backdoor, process execution, dynamic code loading, or remote-chat-to-command execution were found in this static source review. This is not a formal security proof and cannot guarantee that software can never contain a vulnerability. The obfuscated JAR passed CI build and structural checks; a real interactive Minecraft play-test has not been performed in this environment. Review future changes to networking, file access, process execution, reflection, and command dispatch before release.
