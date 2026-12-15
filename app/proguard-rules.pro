# ==============================================================================
# LG Digital — Production R8 / ProGuard Rules
# ==============================================================================

-dontwarn javax.annotation.**
-dontwarn org.bouncycastle.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
-dontwarn java.lang.invoke.**
-dontwarn com.google.errorprone.annotations.**

# Keep source file & line numbers for readable stack traces / Crashlytics
-keepattributes SourceFile,LineNumberTable,*Annotation*,Signature,InnerClasses,EnclosingMethod

# ------------------------------------------------------------------------------
# Kotlin & Kotlinx Serialization (Type-safe Navigation routes & models)
# ------------------------------------------------------------------------------
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.example.**$$serializer { *; }
-keepclassmembers class com.example.** {
    *** Companion;
}
-keepclasseswithmembers class com.example.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep @kotlinx.serialization.Serializable class com.example.** { *; }

# ------------------------------------------------------------------------------
# Room Database Entities, DAOs & Generated Implementations
# ------------------------------------------------------------------------------
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class com.example.data.local.** { *; }
-keep @androidx.room.Dao interface com.example.data.local.** { *; }
-keep class com.example.data.local.**_Impl { *; }

# ------------------------------------------------------------------------------
# Firebase Firestore Models, Auth, App Check & AI Logic
# ------------------------------------------------------------------------------
-keep class com.example.data.remote.Cloud** { *; }
-keepclassmembers class com.example.data.remote.Cloud** {
    <fields>;
    <init>(...);
    public *;
}
-keepclassmembers class com.google.firebase.** { *; }
-keep class com.google.firebase.ai.** { *; }
-keep class com.google.firebase.appcheck.** { *; }
-keep class com.google.android.recaptcha.** { *; }
-keep class com.google.android.gms.recaptchabase.** { *; }
-keep class com.google.android.play.core.integrity.** { *; }

# ------------------------------------------------------------------------------
# Jetpack Credential Manager & Google Identity
# ------------------------------------------------------------------------------
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# ------------------------------------------------------------------------------
# Services, BroadcastReceivers & Home Screen App Widgets
# ------------------------------------------------------------------------------
-keep class com.example.core.AutopilotForegroundService { *; }
-keep class com.example.core.LgMarketAlertJobService { *; }
-keep class com.example.widget.** { *; }

# ------------------------------------------------------------------------------
# CameraX & ML Kit On-Device Barcode / QR Scanner
# ------------------------------------------------------------------------------
-keep class com.google.mlkit.** { *; }
-keep class androidx.camera.** { *; }

# ------------------------------------------------------------------------------
# OkHttp / Okio
# ------------------------------------------------------------------------------
-dontwarn okhttp3.**
-dontwarn okio.**
-keepnames class okhttp3.internal.publicsuffix.PublicSuffixDatabase

# ------------------------------------------------------------------------------
# Google Play Billing Library 8.x & Play In-App Review
# ------------------------------------------------------------------------------
-keep class com.android.vending.billing.** { *; }
-keep class com.android.billingclient.** { *; }
-dontwarn com.android.billingclient.**
-keep class com.google.android.play.core.review.** { *; }
-dontwarn com.google.android.play.core.review.**

