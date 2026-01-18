package com.example.infercore

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MaterialTheme {
                Surface {
                    // We call the C++ function here directly to prove it works
                    Greeting(stringFromJNI())
                }
            }
        }
    }

    // A simple Compose function to show text
    @Composable
    fun Greeting(text: String) {
        Text(text = text)
    }

    /**
     * A native method that is implemented by the 'infercore' native library,
     * which is packaged with this application.
     */
    external fun stringFromJNI(): String

    companion object {
        // Used to load the 'infercore' library on application startup.
        init {
            System.loadLibrary("infercore")
        }
    }
}
