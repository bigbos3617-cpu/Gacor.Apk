# KendaliRepo (Android)

Aplikasi Android native (Kotlin + Jetpack Compose + Material 3) untuk menelusuri, mengedit, meninjau diff, dan mengirim perubahan kode langsung ke repositori GitHub Anda.

## Fitur Utama

- **Koneksi GitHub Aman**: Mendukung Personal Access Token (PAT) dengan enkripsi **Android Keystore (AES-256-GCM)** di perangkat, serta opsional **GitHub OAuth Device Flow** (cukup atur `GITHUB_CLIENT_ID` di panel Secrets AI Studio — tanpa menyimpan `GITHUB_CLIENT_SECRET` di APK).
- **Penjelajah File & Branch**: Pilih repositori, pindah atau buat branch baru, cari file secara instan, lihat status perubahan (`A`, `M`, `D`), dan buka file langsung di pohon direktori.
- **Editor Kode & Diff Viewer**: Editor teks monospace (`JetBrains Mono`) dengan nomor baris, fitur cari & ganti di dalam file, ganti teks massal lintas file yang telah dimuat, hapus/pulihkan file, serta peninjau diff baris demi baris berbasis algoritma LCS (`+N / -M`).
- **Commit Atomik & Pull Request**: Kirim beberapa perubahan (tambah, ubah, hapus) dalam satu commit atomik langsung melalui GitHub Git Data API, ke branch aktif maupun branch baru dengan opsi pembuatan Pull Request otomatis.
- **Riwayat Commit & Daftar Repositori**: Tinjau daftar commit terbaru lengkap dengan SHA dan tautan ke GitHub, serta filter repositori berdasarkan visibilitas (`Semua`, `Publik`, `Privat`) dan kata kunci pencarian.
- **Tema Terang & Gelap**: Mendukung mode terang dan gelap dengan palet Slate developer studio dan tipografi lokal `Plus Jakarta Sans` + `JetBrains Mono`.
