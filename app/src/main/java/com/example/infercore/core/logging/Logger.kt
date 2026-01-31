package com.example.infercore.core.logging

interface Logger {
    fun i(message: String)
    fun e(message: String, throwable: Throwable? = null)
}
