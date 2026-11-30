# DroidDM ProGuard / R8 rules (Phase 1 baseline).
# Keep the Application and entry points; everything else is shrunk by R8.
-keep public class com.mrpythonist.droiddm.DroidDMApplication
-keep public class com.mrpythonist.droiddm.MainActivity
# DataStore serializer and preferences are accessed reflectively by the library.
-keepclassmembers class androidx.datastore.preferences.** { *; }
# Keep line numbers for crash reports; no obfuscation mapping is published.
-keepattributes SourceFile,LineNumberTable
