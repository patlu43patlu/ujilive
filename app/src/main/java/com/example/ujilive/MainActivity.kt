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
import io.livekit.android.room.track.video.CameraCapturerUtils
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import livekit.org.webrtc.CameraXHelper
import livekit.org.webrtc.getCameraX

class MainActivity : ComponentActivity() {
    private lateinit var room: Room
    private lateinit var preview: TextureViewRenderer
    private lateinit var status: TextView
    private lateinit var tombol: Button
    private var sesi: Job? = null
    private var senter = false
    private var mikrofon = true
    private var kamera = true

    private val izin =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { hasil ->
            if (hasil.values.all { it }) mulai() else status.text = "Izin kamera atau mikrofon ditolak"
        }

    private val penyediaKamera by lazy { CameraXHelper.createCameraProvider(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        CameraCapturerUtils.registerCameraProvider(penyediaKamera)
        room = LiveKit.create(applicationContext)

        val prefs = getSharedPreferences("koneksi", MODE_PRIVATE)
        val server = EditText(this).apply {
            hint = "URL server token (https://...)"
            setSingleLine()
            setText(prefs.getString("server", ""))
        }
        val kode = EditText(this).apply {
            hint = "Kode child"
            setSingleLine()
            setText(prefs.getString("kode", ""))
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
                .putString("server", server.text.toString().trim())
                .putString("kode", kode.text.toString().trim())
                .apply()
            val perlu = arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
            if (perlu.all { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }) {
                mulai()
            } else {
                izin.launch(perlu)
            }
        }

        val layar = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            fitsSystemWindows = true
            addView(server)
            addView(kode)
            addView(tombol)
            addView(status)
            addView(preview, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        }
        setContentView(layar)
    }

    private fun mulai() {
        val prefs = getSharedPreferences("koneksi", MODE_PRIVATE)
        val server = prefs.getString("server", "").orEmpty()
        val kode = prefs.getString("kode", "").orEmpty()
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
                val akses = ambilToken(server, kode)
                room.connect(akses.url, akses.token)
                room.localParticipant.setCameraEnabled(true)
                room.localParticipant.setMicrophoneEnabled(true)
                trackKamera()?.addRenderer(preview)
                senter = false
                mikrofon = true
                kamera = true
                tampilkanStatus()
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
                senter = false
            }
            "mati" -> {
                room.localParticipant.setCameraEnabled(false)
                kamera = false
                senter = false
                tampilkanStatus()
            }
            "nyala" -> {
                room.localParticipant.setCameraEnabled(true)
                kamera = true
                tampilkanStatus()
            }
            "senter" -> aturSenter()
            "mikrofon" -> {
                mikrofon = !mikrofon
                room.localParticipant.setMicrophoneEnabled(mikrofon)
                tampilkanStatus()
                kabari(if (mikrofon) "Mikrofon menyala" else "Mikrofon mati")
            }
        }
    }

    private suspend fun aturSenter() {
        val perangkat = trackKamera()?.capturer?.getCameraX()?.value
        if (!kamera || perangkat == null || !perangkat.cameraInfo.hasFlashUnit()) {
            kabari("Senter tidak tersedia (pakai kamera belakang)")
            return
        }
        senter = !senter
        perangkat.cameraControl.enableTorch(senter)
        kabari(if (senter) "Senter menyala" else "Senter mati")
    }

    private suspend fun kabari(pesan: String) {
        room.localParticipant.publishData(pesan.encodeToByteArray(), topic = "status")
    }

    private fun tampilkanStatus() {
        val video = if (kamera) "video menyala" else "video mati"
        val suara = if (mikrofon) "mikrofon menyala" else "mikrofon mati"
        status.text = "SEDANG SIARAN: $video, $suara"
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
        CameraCapturerUtils.unregisterCameraProvider(penyediaKamera)
        super.onDestroy()
    }
}
