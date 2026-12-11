# Фикс IllegalAccessError для kotlin.collections и androidx.lifecycle при работе R8
-keep class kotlin.collections.** { *; }
-keep class kotlin.Metadata { *; }
-keepattributes Signature, InnerClasses, EnclosingMethod
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations
-keepclassmembers class **$WhenMappings { <fields>; }
-dontwarn kotlin.**

# Защита инициализаторов AndroidX Startup и Lifecycle
-keep class * extends androidx.startup.Initializer { <init>(); }
-keep class androidx.startup.** { *; }
-keep class androidx.lifecycle.** { *; }

# mwiede/jsch и JZlib
-keep class com.jcraft.jsch.** { *; }
-keep class com.jcraft.jzlib.** { *; }
-dontwarn com.jcraft.jsch.**
-dontwarn com.jcraft.jzlib.**
-dontwarn org.bouncycastle.**
-dontwarn org.ietf.jgss.**

# jBCrypt
-keep class org.mindrot.jbcrypt.** { *; }

# Room & SQLite
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**