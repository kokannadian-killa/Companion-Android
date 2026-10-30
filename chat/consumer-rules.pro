# JNI: native code calls back into these by name.
-keep class com.kokannadian.companion.chat.llm.LlamaNative$TokenCallback { *; }
-keepclasseswithmembernames class com.kokannadian.companion.chat.llm.LlamaNative { native <methods>; }
