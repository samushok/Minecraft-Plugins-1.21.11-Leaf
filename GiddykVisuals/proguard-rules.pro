-dontoptimize
-dontwarn **
-keepattributes RuntimeVisibleAnnotations,RuntimeInvisibleAnnotations,Signature,InnerClasses,EnclosingMethod,SourceFile,LineNumberTable
-keepparameternames

# Fabric entrypoints are named in fabric.mod.json and must not be renamed.
-keep class dev.giddyk.visuals.GiddykVisuals { *; }
-keep class dev.giddyk.visuals.GiddykVisualsClient { *; }

# Mixin class names and members are referenced by the mixin configuration and annotations.
-keep class dev.giddyk.visuals.mixin.** { *; }
-keepclassmembers class dev.giddyk.visuals.mixin.** { *; }

# Preserve any Fabric initializer implementation that may be added as another entrypoint.
-keep class * implements net.fabricmc.api.ClientModInitializer { *; }
-keep class * implements net.fabricmc.api.ModInitializer { *; }

# Mixin injection methods are resolved by Mixin at runtime.
-keepclassmembers class * { @org.spongepowered.asm.mixin.injection.Inject *; }
-keepclassmembers class * { @org.spongepowered.asm.mixin.injection.Redirect *; }
-keepclassmembers class * { @org.spongepowered.asm.mixin.injection.ModifyArgs *; }
-keepclassmembers class * { @org.spongepowered.asm.mixin.injection.ModifyVariable *; }

# HudElement.name() is used to create persistent config keys; keep enum member names stable.
-keepclassmembernames class dev.giddyk.visuals.hud.HudElement { *; }

# Keep line numbers for useful crash reports while replacing source file names.
-renamesourcefileattribute SourceFile
-keepattributes SourceFile,LineNumberTable
