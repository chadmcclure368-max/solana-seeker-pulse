plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.seekerpulse.solana"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.seekerpulse.solana"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"

        // Backend CoinGecko proxy URL (zero API keys bundled in APK!)
        val proxyUrl = project.findProperty("PROXY_BASE_URL") as String? ?: "http://10.0.2.2:8787"
        buildConfigField("String", "PROXY_BASE_URL", "\"$proxyUrl\"")
        buildConfigField("String", "SOLANA_RPC_URL", "\"https://solana-rpc.publicnode.com\"")
    }

    signingConfigs {
        create("release") {
            val ksPath = System.getenv("RELEASE_KEYSTORE_PATH")
            if (!ksPath.isNullOrBlank()) {
                storeFile = file(ksPath)
                storePassword = System.getenv("RELEASE_STORE_PASSWORD") ?: "seekerpulse123"
                keyAlias = System.getenv("RELEASE_KEY_ALIAS") ?: "seekerpulse"
                keyPassword = System.getenv("RELEASE_KEY_PASSWORD") ?: "seekerpulse123"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            val ksPath = System.getenv("RELEASE_KEYSTORE_PATH")
            signingConfig = if (!ksPath.isNullOrBlank()) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.6")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    // Official Solana Mobile Wallet Adapter (MWA 2.0) Kotlin Client Library
    implementation("com.solanamobile:mobile-wallet-adapter-clientlib-ktx:2.0.8")

    testImplementation("junit:junit:4.13.2")
}
