# R8 rules for the release build (D43).

# ML Kit barcode scanning crashed in the R8 release build on a Galaxy S22 (Android 16):
#   NullPointerException in BarcodeScanning.getClient (play-services-mlkit-barcode-scanning 18.3.1)
# ML Kit wires its components by reflection; R8 full mode inlined/renamed internals it needs.
# Keeping ML Kit's own packages fixes it (cost: a few hundred KB).
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_barcode.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_barcode_bundled.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_common.** { *; }
-keep class com.google.android.gms.internal.mlkit_common.** { *; }

# K4.1 SQLCipher: native code calls back into these classes by name (JNI); R8 must not rename or drop them.
-keep class net.zetetic.database.** { *; }
-keep class net.zetetic.database.sqlcipher.** { *; }
