import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinSerialization)
}

kotlin {
    listOf(
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "Shared"
            isStatic = true
            // MapKit: NosMapCanvas.ios; SafariServices: DeviceWebUi SFSafariViewController.
            linkerOpts("-framework", "MapKit", "-framework", "SafariServices")
        }
    }
    
    jvm()

    // Web off (B5): cupertino 0.1.0-alpha04 + CMP 1.12 → IrLinkageError on JS/Wasm.
    // js {
    //     browser()
    // }
    // @OptIn(ExperimentalWasmDsl::class)
    // wasmJs {
    //     browser()
    // }
    
    android {
       namespace = "online.lds.nos.shared"
       compileSdk = libs.versions.android.compileSdk.get().toInt()
       minSdk = libs.versions.android.minSdk.get().toInt()
    
       compilerOptions {
           jvmTarget = JvmTarget.JVM_21
       }
       androidResources {
           enable = true
       }
       withHostTest {
           isIncludeAndroidResources = true
       }
       withDeviceTestBuilder {
           sourceSetTreeName = "test"
       }.configure {
           instrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
       }
    }
    
    sourceSets {
        androidMain.dependencies {
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.compose.uiTooling)
            implementation(libs.osmdroid.android)
            // Custom Tabs for marker «Веб» → http://{deviceIp}/
            implementation(libs.androidx.browser)
            // No JS artifact — not in commonMain (see CmpToast.kt expect/actual).
            implementation(libs.cmptoast)
            api(project(":kmp:db"))
        }
        jvmMain.dependencies {
            api(project(":kmp:db"))
            implementation(libs.cmptoast)
        }
        iosMain.dependencies {
            api(project(":kmp:db"))
            implementation(libs.cmptoast)
        }
        // wasmJsMain.dependencies {
        //     implementation(libs.cmptoast)
        // }
        commonMain.dependencies {
            api(project(":core"))
            api(project(":kmp:udf"))
            api(project(":kmp:ui"))
            api(project(":kmp:auth-ui"))
            api(project(":kmp:network"))
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.ui)
            // Only for ScaffoldDefaults.contentWindowInsets (cupertino Desktop systemBars crash).
            // Same as ldsonline: libs.compose.material3 @ 1.9.0 (≠ composeMultiplatform 1.12.0).
            implementation(libs.compose.material3)
            implementation(libs.navigationevent.compose)
            implementation(libs.compose.components.resources)
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.androidx.lifecycle.viewmodelCompose)
            implementation(libs.androidx.lifecycle.runtimeCompose)
            implementation(libs.kotlinx.serialization.core)
            implementation(libs.cupertino)
            implementation(libs.cupertino.iconsExtended)
            api(libs.multiplatform.settings)
            implementation(libs.coil.compose)
            implementation(libs.coil.network.ktor3)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
        // jsMain.dependencies {
        //     implementation(libs.wrappers.browser)
        // }
    }
}

dependencies {
    androidRuntimeClasspath(libs.compose.uiTooling)
}