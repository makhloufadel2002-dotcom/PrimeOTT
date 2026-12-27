# ==============================================================================
# REYZO (PrimeOTT) R8 / ProGuard Release Rules
# Zero-feature-loss code & resource shrinking with strict runtime safety
# ==============================================================================

-dontwarn javax.annotation.**
-dontwarn org.codehaus.mojo.animal_sniffer.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
-dontwarn org.bouncycastle.**
-dontwarn org.tukaani.**
-dontwarn com.github.luben.**
-dontwarn org.brotli.**
-dontwarn org.apache.commons.compress.**

# Preserve annotations, line numbers, signatures, and Kotlin metadata
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,SourceFile,LineNumberTable
-keep class kotlin.Metadata { *; }

# 1. Explicit Class.forName targets & Activities/Services/Receivers
-keep class com.primeott.app.MainActivity { *; }
-keep class com.primeott.app.PrimeOttApp { *; }
-keep class com.primeott.app.presentation.onboarding.OnboardingActivity { *; }
-keep class com.primeott.app.presentation.onboarding.WelcomeMagicActivity { *; }
-keep class com.primeott.app.presentation.downloads.DownloadsActivity { *; }
-keep class com.primeott.app.presentation.player.MovieDownloadService { *; }

# 2. Native JNI Delta Patch Engine (libreyzopatch.so)
-keep class com.primeott.app.presentation.common.DeltaPatchEngine { *; }
-keepclasseswithmembernames class * {
    native <methods>;
}

# 3. LibVLC Native IPTV Engine (JNI callbacks & VideoLayout inflated from XML)
-keep class org.videolan.libvlc.** { *; }

# 4. WebView @JavascriptInterface callbacks (VOD & WatchRoom stream sniffers)
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keepclassmembers class com.primeott.app.presentation.detail.ContentDetailActivity$** {
    @android.webkit.JavascriptInterface <methods>;
}
-keepclassmembers class com.primeott.app.presentation.watch.WatchRoomStreamSniffer$** {
    @android.webkit.JavascriptInterface <methods>;
}

# 5. Parcelable / @Parcelize Domain Models & WatchRoom Models
-keep class com.primeott.app.domain.model.** { *; }
-keep class com.primeott.app.presentation.watch.WatchRoomModel { *; }
-keep class com.primeott.app.presentation.watch.ParticipantModel { *; }
-keep class com.primeott.app.presentation.watch.ChatMessageModel { *; }
-keepclassmembers class * implements android.os.Parcelable {
    public static final ** CREATOR;
}

# 6. WorkManager CoroutineWorker (external notifications outside app)
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class com.primeott.app.presentation.common.ReyzoNotificationCenter$** { *; }

# 7. Media3 ExoPlayer (HLS / DASH / OkHttp / Database / UI)
-keep class androidx.media3.** { *; }

# 8. Glide Image Loader
-keep public class * implements com.bumptech.glide.module.GlideModule
-keep class * extends com.bumptech.glide.module.AppGlideModule {
    <init>(...);
}
-keep public enum com.bumptech.glide.load.ImageHeaderParser$** {
    **[] $VALUES;
    public *;
}

# 9. Android Credential Manager & Google Sign-In
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# 10. Apache Commons Compress BZip2 fallback (only BZip2 is needed)
-keep class org.apache.commons.compress.compressors.bzip2.** { *; }

# 11. ViewBinding classes
-keep class com.primeott.app.databinding.** { *; }
