# ProGuard / R8 rules for Stayar (com.workshop.ledger)

# Preserve line numbers and source file names for crash diagnostics
-keepattributes SourceFile,LineNumberTable
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Keep MainActivity entry point
-keep public class com.workshop.ledger.MainActivity {
    public <init>();
}

# Room Database, DAOs, and Entities
-keep class * extends androidx.room.RoomDatabase {
    <init>();
}
-keep class com.workshop.ledger.data.StayarDatabase** { *; }
-keep class com.workshop.ledger.data.StayarDao** { *; }
-keep class com.workshop.ledger.data.**Entity { *; }
-keepclassmembers @androidx.room.Entity class com.workshop.ledger.data.** { *; }

# WorkManager Worker reflective construction
-keep class com.workshop.ledger.data.StayarAutoBackupWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# kotlinx.serialization runtime & generated serializers
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}
-if @kotlinx.serialization.Serializable class ** {
    static **$* *;
}
-keepclassmembers class <2>$<3> {
    kotlinx.serialization.KSerializer serializer(...);
}
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    public static ** INSTANCE;
}
-if @kotlinx.serialization.Serializable class **
-keep class <1>$$serializer { *; }
-keep @kotlinx.serialization.Serializable class com.workshop.ledger.** { *; }
-keepclassmembers class com.workshop.ledger.** {
    *** Companion;
}

# Keep any @androidx.annotation.Keep classes/members
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep *;
}

# Keep Parcelize / Enum values
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
