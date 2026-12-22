
import java.net.URI

plugins {
    alias(libs.plugins.android.application)
}

val emulator = providers.gradleProperty("chatappEmulator")
    .orElse("false").get().toBooleanStrict()

if (!emulator && file("google-services.json").isFile) {
    apply(plugin = "com.google.gms.google-services")
}

// TV5 - Agora configuration
val agoraAppId = providers.gradleProperty("chatappAgoraAppId")
    .orElse("").get()

// Only a team-controlled HTTPS endpoint may receive Firebase ID tokens outside the emulator.
val rtcTokenUrl = providers.gradleProperty("chatappRtcTokenUrl").orElse("").get().trim()
if (rtcTokenUrl.isNotEmpty()) {
    val endpoint = runCatching { URI(rtcTokenUrl) }.getOrNull()
    require(endpoint != null && endpoint.scheme == "https" && !endpoint.host.isNullOrEmpty()
        && endpoint.rawUserInfo == null && endpoint.rawQuery == null && endpoint.rawFragment == null
        && endpoint.rawPath == "/rtc/token" && endpoint.port in -1..65535 && endpoint.port != 0
        && endpoint.rawAuthority == endpoint.host + if (endpoint.port == -1) "" else ":${endpoint.port}"
    ) { "chatappRtcTokenUrl must be https://<trusted-host>[:port]/rtc/token without credentials or query" }
}

// Android Studio Run may use a private, project-local list of fictional dev numbers.
val localTestPhones = providers.fileContents(
    rootProject.layout.projectDirectory.file("chatapp-test-phones.local")
).asText.map { it.trim() }
val cloudTestPhones = providers.gradleProperty("chatappTestPhones")
    .orElse(localTestPhones).orElse("").get()
    .split(',').map(String::trim).filter(String::isNotEmpty)

require(cloudTestPhones.all { it.matches(Regex("""\+[1-9][0-9]{7,14}""")) }) {
    "chatappTestPhones must contain comma-separated fictional E.164 numbers configured in Firebase."
}

android {
    namespace = "vn.edu.hcmute.group2.chatapp"

    compileSdk {
        version = release(37)
    }

    defaultConfig {
        buildConfigField("String", "RTC_TOKEN_URL", "\"$rtcTokenUrl\"")
        applicationId = "vn.edu.hcmute.group2.chatapp"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField(
            "boolean",
            "USE_LOCAL_EMULATORS",
            "false"
        )

        buildConfigField("String", "CLOUD_TEST_PHONES", "\"\"")

        buildConfigField(
            "String",
            "AGORA_APP_ID",
            "\"$agoraAppId\""
        )
    }

    buildTypes {
        debug {
            if (!emulator) {
                buildConfigField("String", "CLOUD_TEST_PHONES", "\"${cloudTestPhones.joinToString(",")}\"")
            }
            if (rtcTokenUrl.isEmpty()) {
                buildConfigField("String", "RTC_TOKEN_URL", "\"http://10.0.2.2:3000/rtc/token\"")
            }
            // Keep the test database, outbox and auth session
            // separate from the team's dev app.
            if (emulator) applicationIdSuffix = ".local"

            manifestPlaceholders["debugLabel"] =
                if (emulator) "ChatApp Local"
                else "@string/app_name"

            buildConfigField(
                "boolean",
                "USE_LOCAL_EMULATORS",
                emulator.toString()
            )
        }

        release {
            optimization {
                enable = true
                packageScope = setOf(
                    "androidx.**",
                    "kotlin.**",
                    "kotlinx.**"
                )
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true
    }
}

dependencies {
    // TV5 - Agora Voice and Video Calls
    implementation("io.agora.rtc:full-sdk:4.7.0")

    implementation(libs.activity.ktx)
    implementation(libs.appcompat)
    implementation(libs.exifinterface)
    implementation(libs.constraintlayout)
    implementation(libs.material)

    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation("com.google.firebase:firebase-messaging")
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")
    implementation("com.google.zxing:core:3.5.3")

    implementation(libs.navigation.fragment)
    implementation(libs.navigation.ui)

    implementation(libs.lifecycle.viewmodel.savedstate)
    implementation(libs.lifecycle.livedata)

    implementation(libs.recyclerview)

    implementation(libs.room.runtime)
    annotationProcessor(libs.room.compiler)

    testImplementation(libs.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)
}
