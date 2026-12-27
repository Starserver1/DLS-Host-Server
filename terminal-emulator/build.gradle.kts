// موتور ترمینال Termux (github.com/termux/termux-app @ e61a5be) — به TERMUX-LICENSE.md مراجعه شود
plugins { alias(libs.plugins.android.library) }

android {
  namespace = "com.termux.emulator"
  compileSdk { version = release(37) { minorApiLevel = 0 } }

  defaultConfig {
    minSdk = 24
    externalNativeBuild { ndkBuild { cFlags("-std=c11", "-Os", "-fno-stack-protector") } }
    ndk { abiFilters += listOf("x86", "x86_64", "armeabi-v7a", "arm64-v8a") }
  }
  externalNativeBuild { ndkBuild { path = file("src/main/jni/Android.mk") } }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
}

dependencies { implementation("androidx.annotation:annotation:1.9.0") }
