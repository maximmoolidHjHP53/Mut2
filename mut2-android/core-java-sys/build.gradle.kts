plugins {
    id("com.android.library")
}

android {
    namespace = "com.mut2.core.sys"
    compileSdk = 35

    defaultConfig {
        minSdk = 26
    }

    // The C++ filter engine lives in core-native-cpp. Building it from here
    // packages libmut2_native.so inside this library, so the app gets it automatically.
    externalNativeBuild {
        cmake {
            path = file("../core-native-cpp/CMakeLists.txt")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
