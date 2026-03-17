plugins {
    id("com.android.library")
}

android {
    namespace = "com.example.infercore.nativebridge"
    compileSdk = 36

    defaultConfig {
        minSdk = 27

        externalNativeBuild {
            cmake {
                val armArch = "armv9.2-a+dotprod+fp16"
                cFlags("-O3", "-march=$armArch", "-ffast-math", "-fno-finite-math-only", "-DNDEBUG", "-flto")
                cppFlags("-O3", "-march=$armArch", "-ffast-math", "-fno-finite-math-only", "-DNDEBUG", "-flto")
                arguments(
                    "-DANDROID_STL=c++_shared",
                    "-DGGML_VULKAN=ON",
                    "-DGGML_NATIVE=OFF",
                    "-DGGML_CPU_ARM_ARCH=$armArch",
                    "-DGGML_OPENMP=OFF",
                    "-DGGML_LLAMAFILE=OFF",
                    "-DGGML_BUILD_TESTS=OFF",
                    "-DGGML_BUILD_EXAMPLES=OFF",
                    "-DANDROID_PLATFORM=android-29",
                    "-DCMAKE_BUILD_TYPE=RELEASE",
                    "-DGGML_LTO=ON",
                    "-DGGML_BUILD_SERVER=OFF"
                )
            }
        }
        ndk {
            abiFilters.add("arm64-v8a")
        }
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(project(":core"))
    implementation(project(":domain"))
    implementation(libs.kotlinx.coroutines.core)
}
