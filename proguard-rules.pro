# Mini Chrome v2.3 - regras do R8 (build.sh)
-keepattributes JavascriptInterface,Signature,InnerClasses,EnclosingMethod
# Componentes declarados no AndroidManifest.xml
-keep,allowoptimization class com.thedarkone.minichrome.StartActivity { <init>(); }
-keep,allowoptimization class com.thedarkone.minichrome.OverlayService { <init>(); }
-keep,allowoptimization class com.thedarkone.minichrome.KeyAccessibilityService { <init>(); }
-keep,allowoptimization class com.thedarkone.minichrome.FileChooserActivity { <init>(); }
-keep,allowoptimization class com.thedarkone.minichrome.PermissionActivity { <init>(); }
-keep,allowoptimization class com.thedarkone.minichrome.MiniFilesProvider { <init>(); }
# Ponte JavaScript (window.MC.loginSubmit) chamada pelo WebView
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-dontwarn org.chromium.**
-dontwarn android.webkit.**
