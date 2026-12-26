import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.waypointpocket"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.waypointpocket"
        minSdk = 26
        targetSdk = 36
        versionCode = 4
        versionName = "0.2.0"
    }

    // Fixed debug signing identity (docs/decisions.md D8): when
    // keystore.properties exists (local file or CI-written from the
    // KEYSTORE_BASE64 secret) the debug build signs with it, so new APKs
    // install over old ones. Without it, the stock per-machine debug key
    // is used.
    signingConfigs {
        getByName("debug") {
            val propsFile = rootProject.file("keystore.properties")
            if (propsFile.exists()) {
                val props = Properties()
                propsFile.inputStream().use { props.load(it) }
                storeFile = rootProject.file(props.getProperty("storeFile"))
                storePassword = props.getProperty("storePassword")
                keyAlias = props.getProperty("keyAlias")
                keyPassword = props.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            // signingConfig resolved above via the stock "debug" config
        }
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.swiperefreshlayout:swiperefreshlayout:1.1.0")

    testImplementation("junit:junit:4.13.2")
    // Real org.json for unit tests: the mockable android.jar stubs
    // throw "not mocked", and ServerProfiles round-trips through it.
    testImplementation("org.json:json:20240303")
}