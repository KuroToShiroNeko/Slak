plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "in.slak.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "in.slak.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 7
        versionName = "1.3.3"
    }

    flavorDimensions += "distribution"
    productFlavors {
        create("direct") {
            dimension = "distribution"
            buildConfigField("Boolean", "HAS_UPI_LISTENER", "false")
        }
        create("play") {
            dimension = "distribution"
            buildConfigField("Boolean", "HAS_UPI_LISTENER", "true")
        }
    }

    val keystoreFile = System.getenv("SLAK_KEYSTORE_PATH")
        ?.takeIf { it.isNotBlank() }
        ?.let { file(it) }
        ?.takeIf { it.exists() }

    signingConfigs {
        if (keystoreFile != null) {
            create("release") {
                storeFile = keystoreFile
                storePassword = System.getenv("SLAK_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("SLAK_KEY_ALIAS")
                keyPassword = System.getenv("SLAK_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            if (keystoreFile != null) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation(project(":core:ledger"))
    implementation(project(":core:split-graph"))
    implementation(project(":core:budget-engine"))
    implementation(project(":feature:capture"))
    implementation(project(":feature:trips"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.kotlinx.coroutines.core)

    testImplementation(libs.junit)
}
