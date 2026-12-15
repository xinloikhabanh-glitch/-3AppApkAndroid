# Shizuku AIDL stubs must survive minification if minify is ever turned on.
-keep class com.touchopt.app.IUserService { *; }
-keep class com.touchopt.app.IUserService$* { *; }
-keep class rikka.shizuku.** { *; }
