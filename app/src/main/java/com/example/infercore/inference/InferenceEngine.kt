package com.example.infercore.inference
// TODO: Think more on this, just to get things working
class InferenceEngine {
    companion object {
        init {
            System.loadLibrary("infercore");
        }
    }

    external fun testLlamaNative(): String
    external fun testSdNative(): String
}