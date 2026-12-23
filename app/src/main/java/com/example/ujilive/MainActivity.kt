package com.example.ujilive

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import io.livekit.android.LiveKit
import io.livekit.android.events.RoomEvent
import io.livekit.android.events.collect
import io.livekit.android.renderer.TextureViewRenderer
import io.livekit.android.room.Room
import io.livekit.android.room.track.CameraPosition
import io.livekit.android.room.track.LocalVideoTrack
import io.livekit.android.room.track.Track
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private lateinit var room: Room
    private lateinit var preview: TextureViewRenderer
    private lateinit var status: TextView
    private lateinit var tombol: Button
    private var sesi: Job? = null

    private val izinKamera =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { diizinkan ->
            if (diizinkan) mulai() else status.text = "Izin kamera ditolak"
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        room = LiveKit.create(applicationContext)

        val prefs = getSharedPreferences("koneksi", MODE_PRIVATE)
        val url = EditText(this).apply {
            hint = "URL LiveKit (wss://...)"
            setSingleLine()
            setText(prefs.getString("url", ""))
        }
        val token = EditText(this).apply {
            hint = "Token kamera"
            setSingleLine()
            setText(prefs.getString("token", ""))
        }
        status = TextView(this).apply { text = "Belum siaran" }
        tombol = Button(this).apply { text = "Mulai siaran" }
        preview = TextureViewRenderer(this)
        room.initVideoRenderer(preview)

        tombol.setOnClickListener {
            if (sesi != null) {
                berhenti("Belum siaran")
                return@setOnClickListener
            }
            prefs.edit()
                .putString("url", url.text.toString().trim())
                .putString("token", token.text.toString().trim())
                .apply()
            if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                mulai()
            } else {
                izinKamera.launch(Manifest.permission.CAMERA)
            }
        }

        val layar = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            fitsSystemWindows = true
            addView(url)
            addView(token)
            addView(tombol)
            addView(status)
            addView(preview, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        }
        setContentView(layar)
    }

    private fun mulai() {
        val prefs = getSharedPreferences("koneksi", MODE_PRIVATE)
        val url = prefs.getString("url", "").orEmpty()
        val token = prefs.getString("token", "").orEmpty()
        tombol.text = "Berhenti"
        status.text = "Menghubungkan..."

        sesi = lifecycleScope.launch {
            launch {
                room.events.collect { event ->
                    when (event) {
                        is RoomEvent.DataReceived ->
                            if (event.topic == "kendali") jalankan(event.data.decodeToString())
                        is RoomEvent.Disconnected -> berhenti("Terputus")
                        else -> {}
                    }
                }
            }
            try {
                room.connect(url, token)
                room.localParticipant.setCameraEnabled(true)
                trackKamera()?.addRenderer(preview)
                status.text = "SEDANG SIARAN"
            } catch (e: Exception) {
                berhenti("Gagal: ${e.message}")
            }
        }
    }

    private fun trackKamera() =
        room.localParticipant.getTrackPublication(Track.Source.CAMERA)?.track as? LocalVideoTrack

    private suspend fun jalankan(perintah: String) {
        when (perintah) {
            "ganti" -> trackKamera()?.let {
                val tujuan = if (it.options.position == CameraPosition.BACK) {
                    CameraPosition.FRONT
                } else {
                    CameraPosition.BACK
                }
                it.switchCamera(position = tujuan)
            }
            "mati" -> {
                room.localParticipant.setCameraEnabled(false)
                status.text = "Kamera dimatikan dari remote (masih terhubung)"
            }
            "nyala" -> {
                room.localParticipant.setCameraEnabled(true)
                status.text = "SEDANG SIARAN"
            }
        }
    }

    private fun berhenti(pesan: String) {
        val aktif = sesi ?: return
        sesi = null
        aktif.cancel()
        trackKamera()?.removeRenderer(preview)
        room.disconnect()
        tombol.text = "Mulai siaran"
        status.text = pesan
    }

    override fun onStop() {
        berhenti("Siaran berhenti karena aplikasi ditutup")
        super.onStop()
    }

    override fun onDestroy() {
        preview.release()
        room.release()
        super.onDestroy()
    }
}
