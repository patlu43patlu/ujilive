# ujilive

Dua aplikasi Android dengan LiveKit Android SDK 2.30.0:

- `app` (Ujilive Kamera): menyiarkan video dari HP kamera. Siaran hanya berjalan selama aplikasi tampil di layar.
- `remote` (Ujilive Remote): menonton, ganti kamera depan/belakang, matikan/nyalakan kamera.

## Token

Kedua aplikasi masuk ke room yang sama dengan identity berbeda:

    lk token create --join --room rumah --identity kamera --valid-for 24h
    lk token create --join --room rumah --identity remote --valid-for 24h

Jangan commit token atau API secret.

## Build

    gradle assembleDebug
