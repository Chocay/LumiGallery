# 高德 SDK：内部有反射/JNI 回调，整包保留（官方也建议这么写）。
# 少这一条会在真机上崩在 MapView 初始化，而编译器只会给警告。
-keep class com.amap.api.** { *; }
-keep class com.autonavi.** { *; }
-keep class com.loc.** { *; }
-dontwarn com.amap.api.**
-dontwarn com.autonavi.**

# 高德要求的 Servlet/网络层提示
-dontwarn org.apache.**
-keep class org.apache.** { *; }

# Kotlin 协程/反射兜底
-dontwarn org.jetbrains.annotations.**
-dontwarn kotlinx.coroutines.**
