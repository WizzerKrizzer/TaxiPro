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

# Uncomment this to preserve the line number information for
# debugging stack traces.
#-keepattributes SourceFile,LineNumberTable

# Keep generic signatures for Gson / Retrofit deserialization
-keepattributes Signature,InnerClasses,EnclosingMethod

# Keep Geoapify API and cache Gson models
-keep class com.taxipro.data.network.** { *; }

# Keep BackupManager and Room database models serialized with Gson
-keep class com.taxipro.data.export.** { *; }
-keep class com.taxipro.data.db.** { *; }
