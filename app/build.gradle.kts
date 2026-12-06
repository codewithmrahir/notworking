plugins {
    alias(libs.plugins.android.application)
    // alias(libs.plugins.google.services) // Unused after custom User ID/Password REST auth
}

android {
    namespace = "com.mtv.minitv"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.mtv.minitv"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("debugConfig") {
            storeFile = file("${rootDir}/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debugConfig")
        }
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}
dependencies {
    implementation("androidx.core:core-ktx:1.19.0")
    implementation("androidx.appcompat:appcompat:1.8.0")
    implementation("com.google.android.material:material:1.14.0")
    implementation("androidx.activity:activity-ktx:1.14.0-alpha01")
    implementation("androidx.constraintlayout:constraintlayout:2.2.2")
    implementation("androidx.cardview:cardview:1.0.0")
    implementation("androidx.recyclerview:recyclerview:1.4.0")
    implementation("androidx.swiperefreshlayout:swiperefreshlayout:1.1.0")
    implementation(libs.androidx.lifecycle.runtime.ktx)
    // implementation(libs.kotlinx.coroutines.play.services)

    // Unused Firebase/Google Sign-In deps commented out per APK size optimization
    // implementation(platform(libs.firebase.bom))
    // implementation(libs.firebase.firestore)
    // implementation(libs.firebase.auth)
    // implementation(libs.androidx.credentials)
    // implementation(libs.androidx.credentials.play.services)
    // implementation(libs.googleid)

    // Media3 ExoPlayer
    implementation("androidx.media3:media3-exoplayer:1.11.0")
    implementation("androidx.media3:media3-exoplayer-hls:1.11.0")
    implementation("androidx.media3:media3-exoplayer-dash:1.11.0")
    implementation("androidx.media3:media3-ui:1.11.0")
    implementation("androidx.media3:media3-exoplayer-smoothstreaming:1.11.0")

    // Image Loader (Channel Logo ke liye)
    implementation("com.github.bumptech.glide:glide:5.0.9")
    // LibVLC removed per user request
    // implementation("org.videolan.android:libvlc-all:3.6.0-eap13")
    // implementation("org.videolan.android:libvlc-all:3.6.0")
    implementation("com.android.volley:volley:1.2.1")
    }
