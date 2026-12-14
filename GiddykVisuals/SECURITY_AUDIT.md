# Giddyk Visuals — Security Review

Review scope: all 52 Java source files under `dev.giddyk.visuals`, the Fabric metadata and mixin configuration, and the Gradle dependency declarations at version 1.0.23.

## Findings

- **Outgoing networking:** no mod-owned `Socket`, `URL`, `URLConnection`, `HttpClient`, or `HttpURLConnection` use found.
- **Process / OS access:** no `ProcessBuilder`, `Runtime.exec`, `Desktop`, environment-variable access, or `user.home` lookup found.
- **Dynamic code loading:** no `Class.forName`, `URLClassLoader`, `defineClass`, or runtime class-loading path found.
- **Chat / command handling:** the only calls are the opt-in Auto Chat feature, which sends text the user entered in the local Auto Chat settings. A leading slash is passed to Minecraft's own command sender; other text is sent through Minecraft chat. No server chat, resource-pack content, or world NBT is interpreted as code or fed into this feature.
- **Configuration:** integer and style parsing already falls back to bounded defaults. Malformed Java Properties escapes are now caught and the whole config falls back to defaults. Decimal parsing now rejects NaN and infinity before clamping. `HudPositions.parse` already falls back on malformed and NaN values and clamps finite/infinite values to the normalized range.
- **Mixins:** all six mixin classes now have a short class-level comment stating the exact client-side behavior they modify.
- **Dependencies:** runtime dependencies are Minecraft, official Mojang mappings, Fabric Loader, and Fabric API. ProGuard is added as a build-time Gradle dependency only. No other third-party runtime libraries are declared.

## Conclusion

No mod-owned network client, process execution, operating-system integration, or dynamic class-loading mechanism was found in the reviewed source. The Auto Chat sender is an intentional, locally configured feature and is not a remote execution path.

This is a source-level review, not a mathematical guarantee that the mod can never contain a vulnerability. Review should be repeated when new networking, file, command, or loading features are introduced.
