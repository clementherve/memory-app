# WorkManager instantiates its Room database by reflection; R8 full mode strips the constructor.
-keep class * extends androidx.room.RoomDatabase { <init>(); }
