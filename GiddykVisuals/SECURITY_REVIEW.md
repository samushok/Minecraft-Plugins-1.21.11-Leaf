# Giddyk Visuals — security review

Review date: 2026-12-14
Scope: project build configuration, Fabric metadata, the two entrypoints, all six registered mixin classes, settings persistence, HUD position persistence, and source-level searches for risky API families.

## Findings

- **Network access:** no outgoing networking API was found in the reviewed entrypoints, settings code, or six registered mixins. Minecraft/Fabric's own connection APIs are used only to interact with the active game connection. Auto Chat sends only messages/commands explicitly configured by the local user; it does not turn received server/chat text into commands.
- **Process / OS access:** no process execution, environment-variable access, desktop integration, or home-directory probing was found in the reviewed code.
- **Dynamic code loading:** no reflective class loading, URLClassLoader, or runtime JAR/class loading was found in the reviewed code.
- **Configuration parsing:** integer/style/position parsing already falls back on malformed numbers. Decimal parsing now rejects NaN and infinities. Properties loading now also catches malformed escape sequences instead of allowing a corrupted config to crash initialization. HUD position parsing already catches malformed floats and falls back to each element's defaults.
- **Chat/command handling:** Auto Chat's command support is driven by the local user's saved message fields. No reviewed path executes strings received from server chat, resource packs, or world NBT.
- **Mixins:** each registered mixin now has a one-line comment naming the vanilla/client behavior it changes.
- **Dependencies:** runtime dependencies declared by the project are Minecraft, Fabric Loader, and Fabric API; mappings are a build-time Loom input. ProGuard Gradle (Guardsquare 7.10.0) is an additional build-time tool only and is not packaged into the mod.

## Scope limitation

This is a static source review, not a formal security proof. It does not establish that the mod can "never" contain a vulnerability. No in-game behavior or penetration test is implied by a successful build. Review future changes to networking, file access, process execution, reflection, and command dispatch before release.
