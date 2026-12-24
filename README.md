# ujilive

Dua aplikasi Android dengan LiveKit Android SDK 2.30.0:

- `app` (Ujilive Kamera, HP child): menyiarkan video dan suara. Siaran hanya berjalan selama aplikasi tampil di layar.
- `remote` (Ujilive Remote, HP parent): menonton, mendengar, ganti kamera, senter, mikrofon.

## Server token

Deploy `server/worker.js` sebagai Cloudflare Worker, lalu isi Secrets berikut:

- `LIVEKIT_URL` (wss://...)
- `LIVEKIT_API_KEY`
- `LIVEKIT_API_SECRET`
- `KODE_CHILD` (minimal 16 karakter)
- `KODE_PARENT` (minimal 16 karakter, berbeda dari KODE_CHILD)

Di aplikasi, isi URL Worker dan kode sesuai perannya. Jangan commit nilai secret atau kode.

## Build

    gradle assembleDebug
