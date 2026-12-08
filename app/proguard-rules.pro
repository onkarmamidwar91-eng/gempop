# Keep Room & Billing & AdMob classes intact for R8 release builds
-keepclassmembers class * extends androidx.room.RoomDatabase {
    void clearAllTables();
}
-keepattributes *Annotation*
-keep class com.gempop.game.data.** { *; }
-keep class com.gempop.game.engine.** { *; }
