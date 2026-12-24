# Keep Room entities & DAOs
-keep class com.example.data.local.** { *; }
-keep class com.example.domain.model.** { *; }

# Keep Firebase / Firestore / Credential Manager classes accessed reflectively
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*
-keepclassmembers class com.google.firebase.** { *; }
-dontwarn com.google.errorprone.annotations.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Keep OkHttp optional platform integrations quiet
-dontwarn okhttp3.**
-dontwarn okio.**
