# ujilive

Proyek Android minimal (Kotlin) dengan LiveKit Android SDK 2.30.0.

## Build

Butuh JDK 17, Android SDK 35, dan Gradle 8.9:

    gradle :app:assembleDebug

Gradle wrapper belum disertakan. GitHub Actions membangun APK debug pada setiap push.

Isi `LIVEKIT_URL` dan `LIVEKIT_TOKEN` di `MainActivity.kt` untuk mencoba koneksi (jangan commit token asli).
