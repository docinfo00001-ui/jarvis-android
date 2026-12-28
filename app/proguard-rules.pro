# Keep Room entities & DAOs
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }

# Keep OkHttp / JSON models
-dontwarn okhttp3.**
-dontwarn okio.**
-keep class com.asad.jarvis.agents.** { *; }
