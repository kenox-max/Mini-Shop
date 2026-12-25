# Mini Shop R8 / ProGuard keep rules

-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Kotlinx Serialization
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

# Ed25519 Offline License Verification (net.i2p.crypto.eddsa)
-keep class net.i2p.crypto.eddsa.** { *; }
-dontwarn net.i2p.crypto.eddsa.**

# Room Entities & DAOs
-keep class com.example.data.local.** { *; }

# ViewModel reflective instantiation by ViewModelProvider
-keepclassmembers class * extends androidx.lifecycle.AndroidViewModel {
    public <init>(android.app.Application);
}
-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    public <init>();
}
-keep class com.example.ui.MiniShopViewModel { *; }

# Firebase App Distribution In-App Update SDK
-keep class com.google.firebase.appdistribution.** { *; }
-dontwarn com.google.firebase.appdistribution.**

# Firebase App Check & reCAPTCHA provider SDK (ships without consumer proguard.txt)
-keep class com.google.firebase.appcheck.** { *; }
-dontwarn com.google.firebase.appcheck.**
