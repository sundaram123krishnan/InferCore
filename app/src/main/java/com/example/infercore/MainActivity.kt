package com.example.infercore

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.infercore.inference.InferenceEngine


class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val engine = InferenceEngine()
        // TODO: Cleanup, just for testing the compilation of backends
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    // State to hold the result text
                    var statusText by remember { mutableStateOf("Select an Engine") }

                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(text = statusText, modifier = Modifier.padding(16.dp))

                        Spacer(modifier = Modifier.height(20.dp))

                        // Button 1: Test Llama
                        Button(onClick = {
                            // Call C++
                            statusText = engine.testLlamaNative()
                        }) {
                            Text("Test Llama Backend")
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Button 2: Test SD
                        Button(onClick = {
                            // Call C++
                            statusText = engine.testSdNative()
                        }) {
                            Text("Test Image Backend")
                        }
                    }
                }
            }
        }
    }
}