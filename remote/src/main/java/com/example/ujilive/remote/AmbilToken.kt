package com.example.ujilive.remote

import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class Akses(val url: String, val token: String)

suspend fun ambilToken(server: String, kode: String): Akses = withContext(Dispatchers.IO) {
    require(server.startsWith("https://")) { "URL server harus diawali https://" }
    val koneksi = URL(server).openConnection() as HttpURLConnection
    try {
        koneksi.requestMethod = "POST"
        koneksi.connectTimeout = 10_000
        koneksi.readTimeout = 10_000
        koneksi.setRequestProperty("Authorization", "Bearer $kode")
        check(koneksi.responseCode == 200) { "Server token menjawab ${koneksi.responseCode}" }
        val json = JSONObject(koneksi.inputStream.bufferedReader().use { it.readText() })
        Akses(json.getString("url"), json.getString("token"))
    } finally {
        koneksi.disconnect()
    }
}
