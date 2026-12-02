# Keep Gson & Skill reflection/models intact
-keepattributes Signature
-keepattributes *Annotation*
-keep class com.personal.jarvis.core.skills.** { *; }
-keep class com.personal.jarvis.core.ai.** { *; }
