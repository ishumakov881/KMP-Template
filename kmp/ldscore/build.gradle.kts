import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
}

kotlin {
    iosArm64()
    iosSimulatorArm64()
    jvm()
    // js { browser() } // web off B5
    // @OptIn(ExperimentalWasmDsl::class)
    // wasmJs { browser() }

    android {
        namespace = "net.lds.online.ldscore"
        compileSdk = libs.versions.android.compileSdk.get().toInt()
        minSdk = libs.versions.android.minSdk.get().toInt()
        compilerOptions { jvmTarget = JvmTarget.JVM_21 }
    }

    sourceSets {
        commonMain.dependencies {
            // NotificationModel (NotificationType / Anchor) — lean port from ldsonline
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
    }
}
