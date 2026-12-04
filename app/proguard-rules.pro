# SmartFleet Vahan Enterprise R8 / ProGuard Hardening Rules

# Keep Retrofit service interfaces and generic signatures
-keepattributes Signature, InnerClasses, EnclosingMethod, *Annotation*
-keep,allowobfuscation,allowshrinking interface retrofit2.Call
-keep,allowobfuscation,allowshrinking class retrofit2.Response
-keep,allowobfuscation,allowshrinking class com.example.data.remote.SmartFleetRestService { *; }

# Keep Moshi DTO models and generated JsonAdapters
-keep @com.squareup.moshi.JsonClass class * { *; }
-keep class com.example.data.remote.**JsonAdapter { *; }
-keepclassmembers class com.example.data.remote.** { *; }

# Keep Room database entities and generated implementations
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }

# Strip debug & verbose logs in release builds (MASVS-CODE)
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
