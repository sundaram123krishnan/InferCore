package com.example.infercore.domain.util

private val QUANT_REGEX = Regex("(IQ|Q)[0-9]+(_[A-Z0-9]+)*|BF16|F(16|32)", RegexOption.IGNORE_CASE)

fun parseQuantization(fileName: String): String? =
    QUANT_REGEX.find(fileName)?.value?.uppercase()
