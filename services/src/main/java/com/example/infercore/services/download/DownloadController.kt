package com.example.infercore.services.download


interface DownloadController {
    fun cancelOne(id: String)
    fun cancelAll()
}
