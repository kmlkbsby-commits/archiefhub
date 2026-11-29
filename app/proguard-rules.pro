# ArchiefHub R8 / ProGuard keep rules

# Preserve @Keep annotated classes and members (Firestore DTOs, Firebase AI, etc.)
-keep class androidx.annotation.Keep
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep *;
}

# Preserve Firestore / Room data models and no-arg constructors
-keepclassmembers class com.example.data.model.** {
    public <init>(...);
    <fields>;
}
-keep class com.example.data.local.*Entity { *; }

# Firebase Firestore & AI Logic runtime reflection safety
-keepclassmembers class * {
    @com.google.firebase.firestore.DocumentId *;
    @com.google.firebase.firestore.ServerTimestamp *;
    @com.google.firebase.firestore.PropertyName *;
}
-keepattributes Signature,InnerClasses,EnclosingMethod

# Silence harmless optional OkHttp / Conscrypt R8 warnings
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
-dontwarn org.bouncycastle.**
