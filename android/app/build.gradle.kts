plugins {
    id("com.android.application") version "8.13.2"
    id("org.jetbrains.kotlin.android") version "2.3.0"
    id("org.jetbrains.kotlin.plugin.compose") version "2.3.0"
}
// A release may only be built with a public Supabase client. The settings
// file is build input, never an Android asset. Debug builds may run offline.
val clientFile = providers.environmentVariable("PITCHPERFECT_CLIENT_FILE")
    .map { file(it) }.getOrElse(rootProject.file("client.local.json"))
check(!file("src/main/assets/client.json").exists()) {
    "Move assets/client.json to android/client.local.json before building."
}
val client = if (clientFile.isFile) groovy.json.JsonSlurper().parse(clientFile) as Map<*, *>
    else emptyMap<String, String>()
val serviceUrl = (client["url"] as? String).orEmpty().trimEnd('/')
val publishable = (client["publishable"] as? String).orEmpty()
val configured = serviceUrl.matches(Regex("https://[a-z0-9]+[.]supabase[.]co")) &&
    publishable.matches(Regex("sb_publishable_[A-Za-z0-9_-]+")) &&
    client.keys == setOf("url","publishable")
check(!clientFile.exists() || configured) { "Expected only a Supabase URL and a publishable key." }
val checkReleaseClient = tasks.register("checkReleaseClient") {
    doLast { check(configured) { "Android releases require a configured Supabase client." } }
}
tasks.matching { it.name == "preReleaseBuild" }.configureEach { dependsOn(checkReleaseClient) }
android {
    namespace = "com.honeypotato.pitchperfect"
    compileSdk = 36
    defaultConfig {
        applicationId = "app.pitchperfect.coach"
        minSdk = 26
        buildConfigField("String", "SUPABASE_URL", "\""+serviceUrl+"\"")
        buildConfigField("String", "SUPABASE_PUBLISHABLE_KEY", "\""+publishable+"\"")
        targetSdk = 36
        versionCode = 25
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        versionName = "1.2.0"
        ndk { abiFilters += listOf("arm64-v8a","x86_64") }
    }
    buildTypes {
        getByName("debug") { applicationIdSuffix = ".debug" }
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
