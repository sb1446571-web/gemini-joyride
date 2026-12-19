// Versions verified against the upstream joyride v0.1.25 build on 2026-12-19.
buildscript {
    repositories { google(); mavenCentral() }
    dependencies {
        classpath("com.android.tools.build:gradle:9.4.1")
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.3.10")
        classpath("org.jetbrains.kotlin:compose-compiler-gradle-plugin:2.3.10")
    }
}
