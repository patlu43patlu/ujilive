package com.example.ujilive

import android.os.Bundle
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import io.livekit.android.LiveKit
import io.livekit.android.room.Room
import kotlinx.coroutines.launch

private const val LIVEKIT_URL = ""
private const val LIVEKIT_TOKEN = ""

class MainActivity : ComponentActivity() {
    private lateinit var room: Room

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val status = TextView(this)
        status.text = "LiveKit siap"
        setContentView(status)

        room = LiveKit.create(applicationContext)

        if (LIVEKIT_URL.isNotEmpty() && LIVEKIT_TOKEN.isNotEmpty()) {
            lifecycleScope.launch {
                status.text = try {
                    room.connect(LIVEKIT_URL, LIVEKIT_TOKEN)
                    "Terhubung"
                } catch (e: Exception) {
                    "Gagal terhubung: ${e.message}"
                }
            }
        }
    }

    override fun onDestroy() {
        room.disconnect()
        room.release()
        super.onDestroy()
    }
}
