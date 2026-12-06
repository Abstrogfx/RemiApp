# Add project specific ProGuard rules here.
# Keep Room database entities and DAOs
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-dontwarn androidx.room.paging.**

# Keep Kotlinx Serialization generated serializers & DTOs
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.remi.app.**$$serializer { *; }
-keep @kotlinx.serialization.Serializable class com.remi.app.** { *; }
-keepclassmembers class com.remi.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.remi.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}
