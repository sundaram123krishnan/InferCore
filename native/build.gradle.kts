plugins {
    id("com.android.library")
}

val armArch = "armv9.2-a+dotprod+fp16+i8mm+sve+sve2+sme"

android {
    namespace = "com.example.infercore.nativebridge"
    compileSdk = 36

    defaultConfig {
        minSdk = 27

        externalNativeBuild {
            cmake {
                val compileFlags = listOf(
                    "-O3",
                    "-march=$armArch",
                    "-ffast-math",
                    "-fno-finite-math-only",
                    "-fomit-frame-pointer",
                    "-DNDEBUG"
                ).toTypedArray()

                cFlags(*compileFlags)
                cppFlags(*compileFlags)

                arguments(
                    "-DANDROID_STL=c++_shared",
                    "-DANDROID_PLATFORM=android-29",
                    "-DCMAKE_BUILD_TYPE=RELEASE",
                    "-DCMAKE_INTERPROCEDURAL_OPTIMIZATION=OFF",
                    "-DGGML_VULKAN=OFF",
                    "-DGGML_OPENCL=ON",
                    "-DGGML_OPENCL_USE_ADRENO_KERNELS=OFF",
                    "-DGGML_NATIVE=OFF",
                    "-DGGML_CPU_ARM_ARCH=$armArch",
                    "-DGGML_CPU_REPACK=ON",
                    "-DGGML_CPU_KLEIDIAI=ON",
                    "-DGGML_OPENMP=OFF",
                    "-DGGML_LLAMAFILE=OFF",
                    "-DGGML_LTO=OFF",
                    "-DGGML_BUILD_TESTS=OFF",
                    "-DGGML_BUILD_EXAMPLES=OFF",
                    "-DLLAMA_BUILD_TESTS=OFF",
                    "-DLLAMA_BUILD_EXAMPLES=OFF",
                    "-DLLAMA_BUILD_SERVER=OFF"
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
