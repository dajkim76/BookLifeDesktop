-dontoptimize
-dontwarn android.**
-dontwarn org.bouncycastle.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
-dontwarn org.graalvm.**
-dontwarn com.oracle.svm.**
-dontwarn org.slf4j.**

# Keep sqlite-jdbc JNI classes and native bridge
-keep class org.sqlite.** { *; }

# Keep kotlinx.serialization serializers & models
-keepattributes *Annotation*,InnerClasses
-keepclassmembers class com.mdiwebma.** {
    *** Companion;
}
-keepclasseswithmembers class com.mdiwebma.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep Coil3 ServiceLoader targets (OkHttpNetworkFetcherServiceLoaderTarget, etc.)
-keep class * implements coil3.util.FetcherServiceLoaderTarget { *; }
-keep class * implements coil3.util.DecoderServiceLoaderTarget { *; }
