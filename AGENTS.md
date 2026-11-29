# AGENTS.md

Panduan umum (berlaku untuk semua repo) ada di root repo `plan`: https://github.com/chucklebytes482/plan, berkas `panduan.json`.

Baca cabang berikut dari `panduan.json`, dalam urutan ini:
- `p00` Prinsip Kerja
- `p01` Penamaan (untuk keystore dan nama berkas)
- `p02` Struktur Proyek
- `p03` Build dan Kualitas
- `p04` UI dan Tema
- `p06` Rahasia dan Rilis (untuk keystore rilis)
- `p08` Checklist App Baru

Cabang `p05` Cadangan dan Sinkronisasi tidak berlaku kecuali repo ini menambah sinkron data lokal. Cabang `p07` Format VXENC tidak berlaku untuk repo ini.

## Pengecualian untuk repo ini

Keputusan pemilik repo. Mengalahkan panduan di atas:

- **Online, bukan luring.** Fitur Google Drive dan GitHub tetap dipakai, jadi aplikasi memakai `INTERNET` dan `ACCESS_NETWORK_STATE`. Akses Drive lewat Google Sign-In (`GoogleAuthManager`, `DriveApiClient`). Akses GitHub lewat PAT (`GithubApiClient`). OkHttp dipakai untuk panggilan HTTP ini.
- **Tanpa tab Panduan.** Beranda hanya punya tab Google Drive dan GitHub. Kartu "Cadangan Perangkat" tidak dibuat.
- **Kartu web panduan** hanya tampil di tab Google Drive, di atas daftar akun (`ui/screens/GuideWebCard.kt`). Kartu ini membuka `https://chucklebytes482.github.io/lotura/` di browser luar, bukan di WebView.
- **Tanpa update APK.** Tidak ada pengecekan atau unduhan APK di dalam aplikasi.
- **Paket.** `namespace` tetap `com.example`. `applicationId` tetap `com.aistudio.lotura`. Tidak diganti, dan tidak perlu OAuth client baru. Aturan paket di `p01` (`com.ostegun.<nama>`) tidak dipakai untuk repo ini, karena `applicationId` sudah berjalan dengan `com.aistudio.lotura`; `namespace` adalah penyimpangan yang disengaja.
- **Logo dan ikon launcher tidak diubah.** Ikon sudah memakai busur empat warna Google. Huruf di tengah belum ada, itu perubahan terpisah.
- **Panduan pengguna** ada di `docs/index.html` (GitHub Pages). Tidak ada tautan ke repo privat dari sana.
