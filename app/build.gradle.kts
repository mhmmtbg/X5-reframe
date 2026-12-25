plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.mhmmtbg.x5reframe"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.mhmmtbg.x5reframe"
        minSdk = 29
        targetSdk = 34
        versionCode = 49
        versionName = "5.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Sabit imza: her CI derlemesi aynı anahtarla imzalanır, böylece telefonda güncelleme kurulabilir.
    // (Varsayılan debug anahtarı her GitHub Actions makinesinde yeniden üretiliyordu.)
    signingConfigs {
        create("stable") {
            storeFile = rootProject.file("keystore/release.jks")
            storePassword = "x5reframe-ks"
            keyAlias = "x5reframe"
            keyPassword = "x5reframe-ks"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("stable")
        }
        release {
            // R8: kullanılmayan kod ve kaynaklar atılır, açılış hızlanır. Adlar korunur (hata kayıtları okunur kalsın).
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("stable")
        }
    }

    // Mimari başına ayrı APK: telefon / tablet / yeni TV'ler arm64, çoğu TV ve TV çubuğu 32 bit armeabi-v7a.
    // x86 paketleri yalnızca emülatör testleri içindir.
    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a", "x86_64", "x86")
            isUniversalApk = false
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
    }
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.4")
    implementation("androidx.documentfile:documentfile:1.0.1")
    // Cihaz içi (modeli APK'ya gömülü, internetsiz) yüz ve nesne algılama
    implementation("com.google.mlkit:face-detection:16.1.7")
    implementation("com.google.mlkit:object-detection:17.0.2")
    // Kişiyi arka plandan ayırma (selfie segmentasyonu, model APK'da)
    implementation("com.google.mlkit:segmentation-selfie:16.0.0-beta6")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    val composeBom = platform("androidx.compose:compose-bom:2024.06.00")
    implementation(composeBom)
    implementation("androidx.activity:activity-compose:1.9.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test:core:1.6.1")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("junit:junit:4.13.2")
    // Arayüzü gerçekten dokunarak gezen testler
    androidTestImplementation(composeBom)
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
