plugins {
    id("com.android.application") version "8.13.2"
    id("org.jetbrains.kotlin.android") version "2.3.0"
    id("org.jetbrains.kotlin.plugin.compose") version "2.3.0"
}
// The public checkout runs in guest mode. Account configuration is optional.
val clientFile = file("src/main/assets/client.json")
val client = if (clientFile.exists()) groovy.json.JsonSlurper().parse(clientFile) as Map<*, *>
    else mapOf("url" to "", "publishable" to "")
android {
    namespace = "com.honeypotato.pitchperfect"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.honeypotato.pitchperfect"
        minSdk = 26
        buildConfigField("String", "SUPABASE_URL", "\""+client["url"]+"\"")
        buildConfigField("String", "SUPABASE_PUBLISHABLE_KEY", "\""+client["publishable"]+"\"")
        targetSdk = 36
        versionCode = 24
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        versionName = "1.1.0"
        ndk { abiFilters += listOf("arm64-v8a","x86_64") }
    }
    buildTypes {
        create("preview") {
            initWith(getByName("release"))
            applicationIdSuffix = ".preview110"
            versionNameSuffix = "-preview"
            manifestPlaceholders["appLabel"] = "PitchPerfect 1.1 Preview"
        }
    }
    defaultConfig.manifestPlaceholders["appLabel"] = "PitchPerfect"
    buildFeatures { compose = true; buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    androidResources { noCompress += "zip" }
}
dependencies {
    implementation("com.google.ai.edge.litertlm:litertlm-android:0.20.1")
    implementation("com.google.mlkit:genai-prompt:1.0.0")
    implementation(platform("androidx.compose:compose-bom:2025.10.01"))
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    for (part in listOf("camera-camera2","camera-lifecycle","camera-view"))
        implementation("androidx.camera:$part:1.5.1")
    implementation("com.google.mlkit:pose-detection:18.0.0-beta5")
    implementation("com.alphacephei:vosk-android:0.3.75")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
}
