# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Kotlin metadata & reflection for Moshi KotlinJsonAdapterFactory
-keep class kotlin.Metadata { *; }
-keepclassmembers class * {
    @com.squareup.moshi.Json <fields>;
}
-keepclassmembers class com.example.alter.data.** { *; }
-keepclassmembers class com.example.alter.engine.** { *; }
-keep class com.example.alter.data.SnapshotPayloadDto { *; }
-keep class com.example.alter.data.ExperimentPayloadDto { *; }
-keep class com.example.alter.data.remote.** { *; }
-keep class com.example.alter.engine.world.** { *; }
-keep class com.example.alter.engine.physics.** { *; }
-keep class * extends com.squareup.moshi.JsonAdapter { *; }

# Room database & generated DAO/Impl classes
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keepclassmembers class * extends androidx.room.RoomDatabase {
    public <methods>;
}
-dontwarn androidx.room.**

# OkHttp, Okio & Retrofit
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-keepattributes Signature,InnerClasses,EnclosingMethod
-keepclassmembers,allowshrinking,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}
-keep,allowobfuscation,allowshrinking class retrofit2.Response

# Google Filament PBR engine JNI
-keep class com.google.android.filament.** { *; }
-dontwarn com.google.android.filament.**

# Firebase Auth, Firestore models & Credential Manager
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers @androidx.annotation.Keep class * { *; }
-keep @com.google.firebase.firestore.IgnoreExtraProperties class * { *; }
-keepclassmembers class * {
    @com.google.firebase.firestore.DocumentId <fields>;
    @com.google.firebase.firestore.ServerTimestamp <fields>;
    @com.google.firebase.firestore.PropertyName <fields>;
    @com.google.firebase.firestore.PropertyName <methods>;
}
-keep class androidx.credentials.** { *; }
-dontwarn androidx.credentials.**
-keep class com.google.android.libraries.identity.googleid.** { *; }

# Google Play Billing
-keep class com.android.billingclient.api.** { *; }
-dontwarn com.android.billingclient.**

# Haze & Vico Compose libraries
-dontwarn dev.chrisbanes.haze.**
-dontwarn com.patrykandpatrick.vico.**
