plugins {
  alias(libs.plugins.android.application)
}

android {
  namespace = "com.zhao.artexplore"
  compileSdk = 36

  defaultConfig {
    applicationId = "com.zhao.artexplore"
    minSdk = 24
    targetSdk = 36
    versionCode = 1
    versionName = "1.0"
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }

  buildFeatures {
    viewBinding = true
    aidl = true
  }
}

kotlin {
  jvmToolchain(21)
}

dependencies {
  implementation(libs.androidx.core.ktx)
  // E57：书 12.2.2 的原版 DiskLruCache（jakewharton 剥离自 AOSP）
  implementation("com.jakewharton:disklrucache:2.0.2")
  testImplementation(libs.junit)
}
