---
nama: RuneeSync
ringkas: Sinkron folder perangkat dengan GitHub dan Google Drive.
ikon: ../app/src/main/res/mipmap-xxxhdpi/ic_launcher.png
urutan: 1
---

## Pasang

1. Unduh APK dengan tombol unduh di halaman ini.
2. Cocokkan SHA-256 APK dengan `CHECKSUMS.txt` dan sertifikat dengan `CERT_FINGERPRINT.txt` dari halaman rilis.
3. Buka APK di perangkat Android 8 ke atas. Izinkan pemasangan dari sumber ini bila diminta.

## Pakai

1. Tambahkan akun GitHub. Buat fine-grained PAT dengan akses Contents ke repositori yang ingin dipakai. Akses tulis diperlukan untuk mengubah berkas.
2. Atau sambungkan Google Drive.
3. Pilih folder di perangkat, lalu sinkron ke repositori atau Drive. Gunakan "Sinkron sekarang" untuk sekali jalan.
4. Aktifkan jadwal per folder bila ingin sinkron otomatis.
5. Gunakan "Mirror" untuk menyamakan folder Drive dengan perangkat. Item yang tidak ada di perangkat dipindahkan ke Sampah Drive.

## Izin

- Internet: untuk menghubungi GitHub dan Google Drive.
- Akses semua berkas: untuk membaca dan menulis folder yang kamu pilih di perangkat. Aplikasi hanya memakai folder yang kamu tambahkan.

## Masalah umum

- Tidak ada koneksi: periksa internet. Daftar tersimpan tetap bisa dibaca.
- PAT tidak valid: buat PAT baru, lalu tambahkan akun lagi.
- Folder tidak bisa dibaca: berikan akses semua berkas di Pengaturan Android, lalu pilih ulang folder.
- Hapus berkas di GitHub: berkas dihapus lewat commit di cabang itu. Riwayat tetap ada di Git.
