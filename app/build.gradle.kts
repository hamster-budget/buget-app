plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.google.services)
}

val ndk = "28.2.13676358"

android {
    namespace = "app.salaryledger"
    compileSdk {
        version = release(37)
    }
    ndkVersion = ndk

    defaultConfig {
        applicationId = "app.salaryledger"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        ndk {
            abiFilters += listOf("arm64-v8a", "x86_64")
        }
    }

    buildTypes {
        release {
            isDebuggable = false
            // 코드 줄이기, 난독화, 리소스 줄이기를 함께 켠다. 범위를 정하지 않으면 앱 코드까지 포함한다.
            optimization {
                enable = true
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
}

// Rust 코어를 안드로이드용 .so로 빌드하고 Kotlin 바인딩을 만든다.
// 안드로이드 스튜디오는 셸의 PATH를 물려받지 않으므로 cargo를 전체 경로로 부른다.
val coreDir = rootProject.layout.projectDirectory.dir("core")
val cargo = "${System.getProperty("user.home")}/.cargo/bin/cargo"
val jniLibsDir = layout.projectDirectory.dir("src/main/jniLibs")
val ndkHome = androidComponents.sdkComponents.sdkDirectory.map { it.dir("ndk/$ndk").asFile.path }

val buildRustLibs = tasks.register<Exec>("buildRustLibs") {
    workingDir = coreDir.asFile
    inputs.dir(coreDir.dir("src"))
    inputs.dir(coreDir.dir("data"))
    inputs.files(coreDir.file("Cargo.toml"), coreDir.file("Cargo.lock"))
    outputs.dir(jniLibsDir)
    environment("ANDROID_NDK_HOME", ndkHome.get())
    commandLine(
        cargo, "ndk", "-t", "arm64-v8a", "-t", "x86_64",
        "-o", jniLibsDir.asFile.path, "build", "--release",
    )
}

abstract class UniffiBindgen : Exec() {
    @get:OutputDirectory
    abstract val outDir: DirectoryProperty
}

val buildRustCore = tasks.register<UniffiBindgen>("buildRustCore") {
    dependsOn(buildRustLibs)
    workingDir = coreDir.asFile
    inputs.dir(jniLibsDir)
    outDir.set(layout.buildDirectory.dir("generated/uniffi/kotlin"))
    commandLine(
        cargo, "run", "--quiet", "--bin", "uniffi-bindgen", "--", "generate",
        "target/aarch64-linux-android/release/libledger_core.so",
        "--language", "kotlin", "--no-format",
    )
    argumentProviders.add(CommandLineArgumentProvider { listOf("--out-dir", outDir.get().asFile.path) })
}

androidComponents.onVariants { variant ->
    variant.sources.kotlin?.addGeneratedSourceDirectory(buildRustCore, UniffiBindgen::outDir)
}

// .so는 소스 폴더(jniLibs)에 생기므로 빌드 전에 만들어 둔다.
tasks.named("preBuild") {
    dependsOn(buildRustCore)
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.googleid)
    // UniFFI 바인딩이 쓴다. 기기에서는 aar(네이티브 포함), JVM 테스트에서는 jar가 필요하다.
    implementation(variantOf(libs.jna) { artifactType("aar") })
    testImplementation(libs.jna)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
