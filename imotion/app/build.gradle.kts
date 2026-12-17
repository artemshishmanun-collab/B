plugins {
    id("com.android.application")
}

android {
    namespace = "app.imotion"
    compileSdk = 37

    defaultConfig {
        applicationId = "app.imotion"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        resources {
            merges += "META-INF/xposed/*"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }
}

dependencies {
    compileOnly("io.github.libxposed:api:102.0.0")
}
