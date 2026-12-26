# Mojib Voice R8 / ProGuard keep rules

# Keep entry points
-keep class com.example.MojibVoiceApp { *; }
-keep class com.example.MainActivity { *; }
-keep class com.example.service.FloatingVoiceService { *; }

# Keep Room database, entities, and generated implementations
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class com.example.data.local.** { *; }
-keepclassmembers class com.example.data.local.** { *; }
-dontwarn androidx.room.paging.**

# Keep DataStore preferences protobuf/reflection safe
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}

# OkHttp & optional platform warnings
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn javax.annotation.**

# Coil
-dontwarn coil.**

# Coroutines
-dontwarn kotlinx.coroutines.debug.**
