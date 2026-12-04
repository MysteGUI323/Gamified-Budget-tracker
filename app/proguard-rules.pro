# R8 rules for Student Budget Tracker.
# Most libraries (Room, WorkManager, Glance, Firebase, kotlinx.serialization)
# ship their own consumer rules; these cover the app's own code.

# Keep line numbers so crash stack traces stay readable.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# kotlinx.serialization: keep serializers for the app's @Serializable classes
# (type-safe navigation routes and grounding sources).
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers @kotlinx.serialization.Serializable class com.studentbudget.tracker.** {
    *** Companion;
    *** INSTANCE;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.studentbudget.tracker.**$$serializer { *; }
-keepclassmembers class com.studentbudget.tracker.** {
    *** Companion;
}

# Room entities are read by generated code.
-keep class com.studentbudget.tracker.data.local.** { *; }

# WorkManager creates the worker by class name.
-keep class com.studentbudget.tracker.data.reminder.ReminderWorker { *; }
