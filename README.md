# Lotura

Aplikasi Android untuk menjelajahi dan mengelola berkas di Google Drive dan repositori GitHub.

## Keputusan

- Pilih banyak dengan tekan lama hanya di GitHub. Google Drive tidak berubah.
- Salin URL hanya di GitHub: tombol per item dan tombol untuk folder yang sedang dibuka. URL memakai cabang default: `tree/` untuk folder, `blob/` untuk berkas.
- Unduh GitHub hanya lewat ikon ZIP di tiap repo: seluruh cabang bawaan jadi `/storage/emulated/0/github/<owner>_<repo>.zip`, isi langsung di root zip tanpa folder pembungkus. Unduhan berikutnya menimpa zip dengan nama sama. Tidak ada unduh per item atau per folder di GitHub.
- Unggah GitHub lewat **Unggah ZIP** hanya di root repo: pilih satu berkas .zip, Lotura mengekstraknya dan mengunggah isinya dengan struktur asli termasuk file tersembunyi, sehingga zip unduhan bisa diunggah kembali. Batasan: bit executable dan symlink tidak dipertahankan, file di atas 45 MiB tidak bisa diunggah. Unggah folder hanya untuk Drive.
- Unduh Drive tetap per item, folder menjadi direktori di `/storage/emulated/0/google drive/<email>/`. Unduhan Drive tidak menimpa file setempat.
- Pindah, ganti nama, dan hapus di GitHub: satu commit per aksi bulk.
- Format pesan commit:
  - `Lotura: Pindah N item`
  - `Lotura: Ganti nama X ke Y`
  - `Lotura: Ubah <file>`
  - `Lotura: Hapus N item`
  Untuk satu item, hapus dan pindah memakai pola yang sama.
- Editor `.md` di GitHub: perubahan dikumpulkan di draft. Commit hanya dibuat saat "Selesai". "Batal" atau kembali dengan perubahan membuang draft setelah konfirmasi.
- File `.json` di GitHub dibuka di layar yang sama dengan editor `.md`. Jika isinya mindmap (`t` judul, `c` anak, `src` penanda; atau dokumen dengan kunci `map`), tampil sebagai pohon yang bisa dibuka-tutup. Ikon ubah (pensil) membuka mode edit per simpul: judul, tambah anak, dan hapus cabang. JSON lain tampil sebagai teks. Simpan dan commit memakai alur `.md` (Selesai/Batal).
- Tujuan pindah dipilih lewat dialog pemilih folder di repositori yang sama. Root repositori bisa dipilih.

## Build dan tes

Build dan tes hanya dijalankan di CI (`.github/workflows/release.yml`). Jangan jalankan Gradle lokal.
