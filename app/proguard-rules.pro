# ProGuard / R8 rules for Bihar Registry Manager (Sashi & Company)

# Preserve Room entities, DAOs, and generated database classes
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**

# Preserve Google ML Kit Text Recognition classes
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**

# Preserve ZXing QR Code generator for TOTP 2FA
-keep class com.google.zxing.** { *; }

# Preserve data models and branding config
-keep class com.example.data.model.** { *; }
-keep class com.example.core.branding.** { *; }

# Preserve stack trace line numbers for diagnostics
-keepattributes SourceFile,LineNumberTable
