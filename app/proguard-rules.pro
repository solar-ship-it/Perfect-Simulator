# Keep domain models for Moshi JSON serialization and Room persistence
-keep class com.example.domain.model.** { *; }
-keep class com.example.data.db.** { *; }
-keepattributes Signature,InnerClasses,EnclosingMethod
-keepclassmembers class * {
    @com.squareup.moshi.Json *;
}
