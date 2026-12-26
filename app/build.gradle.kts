import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.roborazzi)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
}

android {
  namespace = "com.example"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "com.visioncutai.editor"
    minSdk = 24
    targetSdk = 36
    versionCode = 3
    versionName = "2.1.0"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  val releaseKeystorePath = providers.environmentVariable("KEYSTORE_PATH").orNull?.trim().orEmpty()
  val releaseStorePassword = listOf("KEYSTORE_PASSWORD", "STORE_PASSWORD", "RELEASE_STORE_PASSWORD")
    .firstNotNullOfOrNull { name -> providers.environmentVariable(name).orNull?.takeIf { it.isNotBlank() } }
  val releaseKeyAlias = listOf("KEY_ALIAS", "RELEASE_KEY_ALIAS")
    .firstNotNullOfOrNull { name -> providers.environmentVariable(name).orNull?.takeIf { it.isNotBlank() } }
  val releaseKeyPassword = listOf("KEY_PASSWORD", "RELEASE_KEY_PASSWORD")
    .firstNotNullOfOrNull { name -> providers.environmentVariable(name).orNull?.takeIf { it.isNotBlank() } }

  val releaseKeystoreFile = releaseKeystorePath.takeIf { it.isNotEmpty() }?.let { file(it) }
  val debugKeystoreCanonical = runCatching { file("${rootDir}/debug.keystore").canonicalFile }.getOrNull()
  val releaseKeystoreCanonical = releaseKeystoreFile?.let { runCatching { it.canonicalFile }.getOrNull() }
  val isDebugKeystoreTarget = releaseKeystoreFile?.let { candidate ->
    candidate.name.equals("debug.keystore", ignoreCase = true) ||
      (debugKeystoreCanonical != null && releaseKeystoreCanonical == debugKeystoreCanonical)
  } ?: false
  val isDebugKeyAlias = releaseKeyAlias?.equals("androiddebugkey", ignoreCase = true) == true
  val isReleaseKeystoreValid = releaseKeystoreFile != null &&
    releaseKeystoreFile.isFile &&
    !isDebugKeystoreTarget

  val missingReleaseSigningItems = buildList {
    when {
      releaseKeystorePath.isEmpty() -> add("KEYSTORE_PATH")
      isDebugKeystoreTarget -> add("KEYSTORE_PATH (must not reference debug.keystore)")
      !releaseKeystoreFile!!.isFile -> add("KEYSTORE_PATH (file not found)")
    }
    if (releaseStorePassword == null) {
      add("KEYSTORE_PASSWORD / STORE_PASSWORD / RELEASE_STORE_PASSWORD")
    }
    when {
      releaseKeyAlias == null -> add("KEY_ALIAS / RELEASE_KEY_ALIAS")
      isDebugKeyAlias -> add("KEY_ALIAS (must not use androiddebugkey)")
    }
    if (releaseKeyPassword == null) {
      add("KEY_PASSWORD / RELEASE_KEY_PASSWORD")
    }
  }

  signingConfigs {
    create("release") {
      if (isReleaseKeystoreValid &&
        releaseStorePassword != null &&
        releaseKeyAlias != null &&
        !isDebugKeyAlias &&
        releaseKeyPassword != null
      ) {
        storeFile = releaseKeystoreFile
        storePassword = releaseStorePassword
        keyAlias = releaseKeyAlias
        keyPassword = releaseKeyPassword
      }
    }
  }

  val appProjectPath = project.path
  val releaseSigningTaskNames = setOf(
    "validateSigningRelease",
    "packageRelease",
    "packageReleaseBundle",
    "signReleaseBundle",
    "assembleRelease",
    "bundleRelease"
  )
  gradle.taskGraph.whenReady {
    val requiresReleaseSigning = allTasks.any { task ->
      task.project.path == appProjectPath && task.name in releaseSigningTaskNames
    }
    if (requiresReleaseSigning && missingReleaseSigningItems.isNotEmpty()) {
      throw GradleException(
        "Release signing is not configured. Missing or invalid: " +
          missingReleaseSigningItems.joinToString(", ") +
          ". Provide explicit release keystore credentials via environment variables. " +
          "Fallback to debug.keystore is disabled."
      )
    }
  }

  buildTypes {
    release {
      signingConfig = signingConfigs.getByName("release")
      isMinifyEnabled = false
      isShrinkResources = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    }
    debug {
      signingConfig = signingConfigs.getByName("debug")
    }
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  testOptions { unitTests { isIncludeAndroidResources = true } }
}

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
}

googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN }

ksp {
  arg("room.schemaLocation", "$projectDir/schemas")
}

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(platform(libs.firebase.bom))
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  // implementation(libs.androidx.camera.camera2)
  // implementation(libs.androidx.camera.core)
  // implementation(libs.androidx.camera.lifecycle)
  // implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  // implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  implementation(libs.coil.compose)
  implementation(libs.converter.moshi)
  implementation(libs.firebase.ai)
  // Uncomment to use Firestore:
  // implementation(libs.firebase.firestore)

  // Uncomment ALL FOUR of the following dependencies together to use Firebase Auth and Google
  // Sign-In via Credential Manager:
  // implementation(libs.firebase.auth)
  // implementation(libs.androidx.credentials)
  // implementation(libs.androidx.credentials.play.services)
  // implementation(libs.googleid)
  implementation(libs.firebase.appcheck.recaptcha)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.kotlinx.serialization.json)
  implementation(libs.logging.interceptor)
  implementation(libs.moshi.kotlin)
  implementation(libs.okhttp)
  // implementation(libs.play.services.location)
  implementation(libs.retrofit)
  implementation(libs.mlkit.segmentation.selfie)
  implementation(libs.androidx.media3.exoplayer)
  implementation(libs.androidx.media3.ui)
  implementation(libs.androidx.media3.transformer)
  implementation(libs.androidx.media3.effect)
  implementation(libs.androidx.work.runtime.ktx)
  implementation(libs.gson)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  testImplementation(libs.roborazzi)
  testImplementation(libs.roborazzi.compose)
  testImplementation(libs.roborazzi.junit.rule)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  "ksp"(libs.androidx.room.compiler)
  "ksp"(libs.moshi.kotlin.codegen)
}
