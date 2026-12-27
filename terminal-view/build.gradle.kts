plugins { alias(libs.plugins.android.library) }

android {
  namespace = "com.termux.view"
  compileSdk { version = release(37) { minorApiLevel = 0 } }
  defaultConfig { minSdk = 24 }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
}

dependencies {
  api(project(":terminal-emulator"))
  implementation("androidx.annotation:annotation:1.9.0")
}
