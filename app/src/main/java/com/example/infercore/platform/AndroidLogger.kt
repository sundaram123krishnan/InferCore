package com.example.infercore.platform

import android.util.Log
import com.example.infercore.core.logging.Logger

class AndroidLogger(private val tag: String) : Logger {
    override fun i(message: String) {
        Log.i(tag, message)
    }

    override fun e(message: String, throwable: Throwable?) {
        if (throwable == null) {
            Log.e(tag, message)
        } else {
            Log.e(tag, message, throwable)
        }
    }
}
