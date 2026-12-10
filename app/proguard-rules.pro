# LifeOS generated helpers; keep the default rules for Compose and Room.
-keep class com.lifeos.hub.data.local.** { *; }
-keepclassmembers class com.lifeos.hub.data.local.** { *; }
-keep class com.lifeos.hub.sync.backup.** { *; }
-keepattributes *Annotation*
-dontwarn org.jetbrains.annotations.**
