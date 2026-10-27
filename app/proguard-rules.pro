# SQLCipher: native code roept Java-klassen aan via JNI.
-keep class net.zetetic.database.** { *; }
# MapLibre: native code en JNI.
-keep class org.maplibre.** { *; }
-dontwarn org.maplibre.**
# Tink: optionele afhankelijkheden die we niet gebruiken.
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
-dontwarn com.google.api.client.**
-dontwarn org.joda.time.**
# Eigen serializeerbare types (events, berichten) behouden voor kotlinx.serialization.
-keep,includedescriptorclasses class org.disasterrelieveassistant.**$$serializer { *; }
-keepclassmembers class org.disasterrelieveassistant.** { *** Companion; }
-keepclasseswithmembers class org.disasterrelieveassistant.** { kotlinx.serialization.KSerializer serializer(...); }
-keep @kotlinx.serialization.Serializable class org.disasterrelieveassistant.** { *; }
