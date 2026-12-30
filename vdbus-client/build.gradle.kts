plugins {
    id("com.android.library")
}

android {
    namespace = "com.desaysv.ivi.vdbclient"
    compileSdk = 36

    defaultConfig {
        minSdk = 16
        consumerProguardFiles("consumer-rules.pro")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }

    lint {
        abortOnError = false
    }
}
