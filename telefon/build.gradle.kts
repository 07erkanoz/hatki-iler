plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    // Ekran görüntüsü testleri: ana ekranlar telefon olmadan, bütün durumlarda (kapak/iç ekran, Düz/Mica…) resimlenir.
    id("io.github.takahirom.roborazzi")
}

android {
    namespace = "com.erkan.hat"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.erkan.hat.telefon"
        minSdk = 29
        targetSdk = 35
        // GitHub derlemesinde sürüm kodu her derlemede artar (uygulama içi güncelleme ve Android eski/yeni ayrımı için);
        // yerelde 6 kalır. Derlemenin kimliği (commit kısa SHA) güncelleme denetiminde karşılaştırılır.
        versionCode = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull()?.plus(100) ?: 6
        versionName = "0.3.2"
        buildConfigField("String", "DERLEME", "\"${System.getenv("GITHUB_SHA")?.take(7) ?: "yerel"}\"")
        // Derleme zamanı (ms): yalnız bundan sonra yayımlanmış sürümler güncelleme sayılır (eskisine inilmez).
        buildConfigField("long", "DERLEME_ZAMANI", "${System.getenv("GITHUB_RUN_NUMBER")?.let { System.currentTimeMillis() } ?: 0L}L")
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
        create("benchmark") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true; buildConfig = true }
    testOptions { unitTests { isIncludeAndroidResources = true } }
}

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.18.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.80.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.80.0")
    testImplementation("androidx.test.ext:junit:1.3.0")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    val bom = platform("androidx.compose:compose-bom:2026.06.01")
    implementation(bom)
    testImplementation(bom)
    debugImplementation(bom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.activity:activity-compose:1.12.4")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.window:window:1.4.0")
    implementation("androidx.glance:glance-appwidget:1.1.1")
    // Kartvizit okuma: kamera ekranı ve yazı tanıma Google Play hizmetlerinden gelir (uygulamaya ~0,5 MB ekler, telefonda çalışır).
    implementation("com.google.android.gms:play-services-mlkit-document-scanner:16.0.0")
    implementation("com.google.android.gms:play-services-mlkit-text-recognition:19.0.2")
    "benchmarkImplementation"("androidx.profileinstaller:profileinstaller:1.4.1")
}
