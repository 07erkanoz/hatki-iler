plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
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
}

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

dependencies {
    testImplementation("junit:junit:4.13.2")
    val bom = platform("androidx.compose:compose-bom:2026.06.01")
    implementation(bom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.activity:activity-compose:1.12.4")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.window:window:1.4.0")
    implementation("androidx.glance:glance-appwidget:1.1.1")
    "benchmarkImplementation"("androidx.profileinstaller:profileinstaller:1.4.1")
}
