plugins {
    // AGP 9 компилирует Kotlin сам — отдельный плагин kotlin.android не нужен
    id("com.android.application") version "9.5.3" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.5.0" apply false
    id("org.jetbrains.kotlin.plugin.serialization") version "2.5.0" apply false
}
