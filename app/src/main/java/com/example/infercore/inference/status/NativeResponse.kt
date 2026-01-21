package com.example.infercore.inference.status

interface NativeResponse {
    val code: Int
    val message: String

    // success if returns 0
    fun isSuccess(): Boolean = (code == 0)
}