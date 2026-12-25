# Keine Umbenennung. MediaServiceCore arbeitet mit Reflexion, Stacktraces bleiben lesbar.
-dontobfuscate
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*,SourceFile,LineNumberTable

# Submodule (MediaServiceCore, SharedModules): Retrofit-Schnittstellen, Gson- und JsonPath-Modelle
# werden per Reflexion gelesen, J2V8 ruft per JNI zurück. Ohne eigene Regeln, also ganz behalten.
-keep class com.liskovsoft.** { *; }
-keep class com.eclipsesource.v8.** { *; }

# Retrofit 2.5 und Gson 2.8 bringen noch keine eigenen Regeln mit
-keepclassmembers,allowshrinking,allowobfuscation interface * { @retrofit2.http.* <methods>; }
# R8-Vollmodus entfernt sonst die generische Signatur, Retrofit findet dann keinen CallAdapter
-keep,allowobfuscation,allowshrinking interface retrofit2.Call
-keep,allowobfuscation,allowshrinking class retrofit2.Response
-keep,allowobfuscation,allowshrinking class io.reactivex.Observable
-keep,allowobfuscation,allowshrinking class io.reactivex.Single
-keep,allowobfuscation,allowshrinking class io.reactivex.Flowable
-keep class com.google.gson.reflect.TypeToken { *; }
-keep class * extends com.google.gson.reflect.TypeToken
-keep class * extends com.google.gson.TypeAdapter
-keep class * implements com.google.gson.TypeAdapterFactory
-keepclassmembers,allowobfuscation class * { @com.google.gson.annotations.SerializedName <fields>; }

# JsonPath lädt Provider und Funktionen über Klassennamen
-keep class com.jayway.jsonpath.** { *; }
-keep class net.minidev.json.** { *; }

# RxJava 2: Felder für Queue/Atomics werden per Unsafe/Reflexion angesprochen
-keepclassmembers class io.reactivex.internal.** { volatile <fields>; }

# Referenzen auf JVM- und optionale Bibliotheken, die es auf Android nicht gibt
-dontwarn sun.net.spi.nameservice.**
-dontwarn org.codehaus.mojo.animal_sniffer.IgnoreJRERequirement
-dontwarn com.jayway.jsonpath.**
-dontwarn retrofit2.**
-dontwarn org.slf4j.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**



