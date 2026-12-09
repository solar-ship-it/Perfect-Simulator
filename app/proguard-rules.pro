# Keep domain models, Kotlin metadata, Moshi reflection/codegen, and Room persistence
-keep class kotlin.Metadata { *; }
-keep class com.example.domain.model.** { *; }
-keep class com.example.domain.reference.** { *; }
-keep class com.example.data.db.** { *; }
-keepattributes Signature,InnerClasses,EnclosingMethod,RuntimeVisibleAnnotations
-keepclassmembers class * {
    @com.squareup.moshi.Json *;
    @com.squareup.moshi.JsonClass *;
}
-keepclassmembers class * extends androidx.room.RoomDatabase {
    <init>();
}

# Strip verbose debug/verbose logging in release builds
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}
