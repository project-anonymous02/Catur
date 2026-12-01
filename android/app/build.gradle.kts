plugins {
    id("com.android.application")
}

android {
    namespace = "com.catur.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.catur.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    sourceSets {
        getByName("main") {
            manifest.srcFile("src/main/AndroidManifest.xml")
            java.srcDirs(
                "src/main/java",
                "../integration/src/main/java",
                "../../chess-core/src/main/java",
                "../../engine/uci/src/main/java",
                "../../engine/engine-manager/src/main/java",
                "../../integration/position-provider/src/main/java",
                "../../integration/position-normalizer/src/main/java",
                "../../integration/analysis-controller/src/main/java"
            )
            res.srcDirs("src/main/res")
        }
    }
}
