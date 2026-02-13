package com.example.infercore.core

import kotlinx.coroutines.CoroutineDispatcher
interface DispatcherProvider {
    val io: CoroutineDispatcher
    val main: CoroutineDispatcher
}
