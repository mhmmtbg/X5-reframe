# Ad karıştırma yok: hata kayıtları okunabilir kalır, yansıma (enum adları, JSON) güvenli olur.
-dontobfuscate
-keepattributes SourceFile,LineNumberTable,Signature,InnerClasses,EnclosingMethod
-keepclassmembers enum com.mhmmtbg.x5reframe.** { *; }
# ML Kit bileşen kayıtları yansımayla bulunur
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit_** { *; }
-dontwarn com.google.**
