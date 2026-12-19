plugins { id("com.android.library") }

android {
    namespace = "com.gemini.joyride.accessibility"
    compileSdk = 37
    defaultConfig { minSdk = 33 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(project(":core"))
    implementation(project(":gemini"))
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
}
