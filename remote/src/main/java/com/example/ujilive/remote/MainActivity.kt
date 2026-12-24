package com.example.ujilive.remote

import android.os.Bundle
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import io.livekit.android.LiveKit
import io.livekit.android.events.RoomEvent
import io.livekit.android.events.collect
import io.livekit.android.renderer.TextureViewRenderer
import io.livekit.android.room.Room
import io.livekit.android.room.track.Track
import io.livekit.android.room.track.VideoTrack
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private lateinit var room: Room
    private lateinit var video: TextureViewRenderer
    private lateinit var status: TextView
    private lateinit var tombol: Button
    private var sesi: Job? = null
    private var trackAktif: VideoTrack? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        room = LiveKit.create(applicationContext)

        val prefs = getSharedPreferences("koneksi", MODE_PRIVATE)
        val server = EditText(this).apply {
            hint = "URL server token (https://...)"
            setSingleLine()
            setText(prefs.getString("server", ""))
        }
        val kode = EditText(this).apply {
            hint = "Kode parent"
            setSingleLine()
            setText(prefs.getString("kode", ""))
        }
        status = TextView(this).apply { text = "Belum terhubung" }
        tombol = Button(this).apply { text = "Hubungkan" }
        video = TextureViewRenderer(this)
        room.initVideoRenderer(video)

        tombol.setOnClickListener {
            if (sesi != null) {
                putus("Belum terhubung")
            } else {
                val alamat = server.text.toString().trim()
                val kunci = kode.text.toString().trim()
                prefs.edit().putString("server", alamat).putString("kode", kunci).apply()
                hubungkan(alamat, kunci)
            }
        }

        val layar = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            fitsSystemWindows = true
            addView(server)
            addView(kode)
            addView(tombol)
            addView(status)
            addView(video, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
            addView(barisTombol("Ganti" to "ganti", "Matikan" to "mati", "Nyalakan" to "nyala"))
            addView(barisTombol("Senter" to "senter", "Mikrofon" to "mikrofon"))
        }
        setContentView(layar)
    }

    private fun barisTombol(vararg daftar: Pair<String, String>) = LinearLayout(this).apply {
        daftar.forEach { (label, perintah) ->
            addView(
                Button(this@MainActivity).apply {
                    text = label
                    setOnClickListener { kirim(perintah) }
                },
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
            )
        }
    }

    private fun hubungkan(server: String, kode: String) {
        tombol.text = "Putuskan"
        status.text = "Menghubungkan..."
        sesi = lifecycleScope.launch {
            launch {
                room.events.collect { event ->
                    when (event) {
                        is RoomEvent.TrackSubscribed -> (event.track as? VideoTrack)?.let { tampilkan(it) }
                        is RoomEvent.TrackUnsubscribed -> if (event.track == trackAktif) {
                            lepas()
                            status.text = "Menunggu kamera..."
                        }
                        is RoomEvent.TrackMuted ->
                            if (event.publication.source == Track.Source.CAMERA) status.text = "Kamera mati"
                        is RoomEvent.TrackUnmuted ->
                            if (event.publication.source == Track.Source.CAMERA) status.text = "Menonton kamera"
                        is RoomEvent.DataReceived ->
                            if (event.topic == "status") status.text = event.data.decodeToString()
                        is RoomEvent.Disconnected -> putus("Terputus")
                        else -> {}
                    }
                }
            }
            try {
                val akses = ambilToken(server, kode)
                room.connect(akses.url, akses.token)
                if (trackAktif == null) status.text = "Menunggu kamera..."
            } catch (e: Exception) {
                putus("Gagal: ${e.message}")
            }
        }
    }

    private fun tampilkan(track: VideoTrack) {
        lepas()
        track.addRenderer(video)
        trackAktif = track
        status.text = "Menonton kamera"
    }

    private fun lepas() {
        trackAktif?.removeRenderer(video)
        trackAktif = null
    }

    private fun kirim(perintah: String) {
        if (sesi == null) return
        lifecycleScope.launch {
            val hasil = room.localParticipant.publishData(perintah.encodeToByteArray(), topic = "kendali")
            if (hasil.isFailure) status.text = "Perintah gagal dikirim"
        }
    }

    private fun putus(pesan: String) {
        val aktif = sesi ?: return
        sesi = null
        aktif.cancel()
        lepas()
        room.disconnect()
        tombol.text = "Hubungkan"
        status.text = pesan
    }

    override fun onStop() {
        putus("Belum terhubung")
        super.onStop()
    }

    override fun onDestroy() {
        video.release()
        room.release()
        super.onDestroy()
    }
}
