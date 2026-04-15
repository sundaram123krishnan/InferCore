package com.example.infercore.nativebridge.status

import com.example.infercore.domain.inference.InferenceError
import com.example.infercore.domain.inference.InferenceResult

fun NativeStatus.toInferenceError(): InferenceError = InferenceError(code, message)

fun NativeStatus.toInferenceResult(): InferenceResult<Unit> = when (this) {
    NativeStatus.OK -> InferenceResult.Success(Unit)
    else -> InferenceResult.Failure(toInferenceError())
}
