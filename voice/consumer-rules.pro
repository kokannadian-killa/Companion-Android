# sherpa-onnx's JNI code reads Kotlin config fields and calls methods by name; keep them if the app enables R8.
-keep class com.k2fsa.sherpa.onnx.** { *; }
