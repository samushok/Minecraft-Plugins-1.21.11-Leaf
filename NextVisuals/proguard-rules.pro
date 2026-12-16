-dontoptimize
-dontwarn **
-keepattributes RuntimeVisibleAnnotations,RuntimeInvisibleAnnotations,AnnotationDefault,Signature,InnerClasses,EnclosingMethod,MethodParameters
-keepparameternames

# Keep config loading bytecode untouched. ProGuard 7.10 rewrote the multi-catch
# handler in this class into invalid stack types (VerifyError on client startup).
-keep class dev.nextvisuals.VisualFeatureSettings { *; }

# Fabric entrypoints are named in fabric.mod.json.
-keep class dev.nextvisuals.NextVisuals { *; }
-keep class dev.nextvisuals.NextVisualsClient { *; }

# Mixin classes are named in the mixin config and target vanilla members by string.
-keep class dev.nextvisuals.mixin.** { *; }
-keepclassmembers class dev.nextvisuals.mixin.** { *; }

# Preserve other Fabric entrypoints if one is added later.
-keep class * implements net.fabricmc.api.ClientModInitializer { *; }
-keep class * implements net.fabricmc.api.ModInitializer { *; }

# Keep injection handler methods and their annotations.
-keepclassmembers class * { @org.spongepowered.asm.mixin.injection.Inject *; }
-keepclassmembers class * { @org.spongepowered.asm.mixin.injection.Redirect *; }
-keepclassmembers class * { @org.spongepowered.asm.mixin.injection.ModifyArg *; }
-keepclassmembers class * { @org.spongepowered.asm.mixin.injection.ModifyArgs *; }
-keepclassmembers class * { @org.spongepowered.asm.mixin.injection.ModifyVariable *; }

# HudPositions.key() derives persisted config keys from HudElement.name().
-keepclassmembernames enum dev.nextvisuals.hud.HudElement { *; }

# Retain useful crash-report line information while hiding original source filenames.
-renamesourcefileattribute SourceFile
-keepattributes SourceFile,LineNumberTable

# Preserve resource paths and metadata files packaged alongside the classes.
-keepdirectories
