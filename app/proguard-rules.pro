# What R8 must leave alone when it shrinks the release build.

# Names stay as they are, so an "Aura report" from a phone says where something failed. R8 numbers the lines anew:
# mapping.txt, kept with every version, turns them back.
-dontobfuscate
-keepattributes SourceFile,LineNumberTable

# Everything saved is read back by these names: settings, mixtapes, listening, lyrics, the Spotify login.
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault
-if @kotlinx.serialization.Serializable class com.aura.foldmusic.**
-keepclassmembers class <1> {
    static <1>$Companion Companion;
    public static ** INSTANCE;
    *** serializer(...);
}

# The phone starts these by the names in the manifest.
-keep class com.aura.foldmusic.AuraApplication
-keep class com.aura.foldmusic.MainActivity
-keep class com.aura.foldmusic.services.AuraMediaListenerService
-keep class com.aura.foldmusic.services.OwnMusicService
-keep class com.aura.foldmusic.overlay.AuraOverlayService
-keep class com.aura.foldmusic.widget.RecordWidget
-keep class com.aura.foldmusic.widget.NanoWidget
-keep class com.aura.foldmusic.widget.TapeWidget

# Spotify's kit fills its messages in by field name, with Gson. The kit can also use Jackson, which Aura doesn't have.
-keep class com.spotify.protocol.types.** { *; }
-keep class com.spotify.protocol.mappers.gson.** { *; }
-keepattributes Signature
-dontwarn com.fasterxml.jackson.**
-dontwarn com.spotify.base.annotations.**
-dontwarn javax.annotation.**
