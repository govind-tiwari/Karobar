# Add project specific ProGuard rules here.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Room entities, DAOs & database
-keep class com.example.data.local.** { *; }
-keep class * extends androidx.room.RoomDatabase { *; }

# Domain & export models
-keep class com.example.domain.** { *; }

# Kotlin Coroutines & Flow
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-dontwarn kotlinx.coroutines.flow.**

# Firebase Auth & Firestore
-keepattributes Signature
-keepattributes *Annotation*
-keep class com.google.firebase.** { *; }
-dontwarn com.google.firebase.**

# Jetpack Credential Manager & Google Identity
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# ML Kit & CameraX & ZXing
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**
-keep class com.google.zxing.** { *; }

# WorkManager & OkHttp & PDF helpers
-keep class com.example.notifications.** { *; }
-keep class com.example.pdf.** { *; }
-keep class com.example.ocr.** { *; }
-keep class com.example.auth.** { *; }
-keepattributes EnclosingMethod,InnerClasses
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn javax.annotation.**
# Cashfree PG Android SDK
-keep class com.cashfree.** { *; }
-dontwarn com.cashfree.**
-keepclassmembers class com.cashfree.pg.** { *; }

-dontwarn java.lang.invoke.**
