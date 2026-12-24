# Keep serialization and SQLDelight classes intact for future release minification
-keepattributes *Annotation*
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <fields>;
}
