-dontoptimize
-dontwarn android.**
-dontwarn org.bouncycastle.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**

# Keep Coil3 ServiceLoader targets (OkHttpNetworkFetcherServiceLoaderTarget, etc.)
-keep class * implements coil3.util.FetcherServiceLoaderTarget { *; }
-keep class * implements coil3.util.DecoderServiceLoaderTarget { *; }
