-keep class com.workshop.ledger.data.**Entity { *; }
-keep class com.workshop.ledger.data.StayarDatabase** { *; }
-keep class com.workshop.ledger.data.StayarDao** { *; }
-keepclassmembers class * extends androidx.room.RoomDatabase { *; }
-keep class com.workshop.ledger.data.StayarAutoBackupWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-if @kotlinx.serialization.Serializable class com.workshop.ledger.data.**
-keep class <1> { *; }
-if @kotlinx.serialization.Serializable class com.workshop.ledger.data.**
-keep class <1>$$serializer { *; }
