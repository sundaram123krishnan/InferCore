package com.example.infercore.nativebridge.status

enum class NativeEngineState(val code: Int) {
    UNINITIALIZED(0),
    LOADING(1),
    PREFILLING(2),
    READY(3),
    ERROR(4);

    companion object {
        fun fromCode(code: Int): NativeEngineState {
            return entries.find { it.code == code } ?: ERROR
        }
    }
}
