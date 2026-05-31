package com.example.infercore.domain.util

fun progressFraction(done: Long, total: Long): Float =
    if (total > 0) (done.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f

fun progressPercent(done: Long, total: Long): Int =
    (progressFraction(done, total) * 100).toInt()
