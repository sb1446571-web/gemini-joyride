plugins { id("com.android.library") }

android {
    namespace = "com.gemini.joyride.testing"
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
    implementation(project(":storage"))
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20250517")
}
