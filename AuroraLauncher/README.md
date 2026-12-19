# Aurora Launcher

Launcher Android bergaya iOS (desain orisinal, bukan aset Apple) untuk Infinix GT 30 Pro dan perangkat Android 10+.
Versi 0.1 (MVP): jam besar, halaman ikon rounded 4x6, dock kaca, App Library, dan penanda halaman.

## Isi proyek

- `app/src/main/java/id/aurora/launcher/MainActivity.kt` — seluruh UI (Jetpack Compose)
- `app/src/main/AndroidManifest.xml` — mendaftarkan app sebagai launcher (kategori HOME)
- `.github/workflows/build.yml` — build APK otomatis di GitHub Actions

## Cara pakai di VS Code

1. Ekstrak zip, buka folder `AuroraLauncher` di VS Code, lalu pasang ekstensi yang disarankan.
2. Inisialisasi git dan dorong ke GitHub:

   ```bash
   git init
   git add .
   git commit -m "Aurora Launcher 0.1"
   git branch -M main
   git remote add origin https://github.com/<username>/AuroraLauncher.git
   git push -u origin main
   ```

3. Buka tab **Actions** di repo; setelah build selesai, unduh APK dari bagian *Artifacts*.

## Rilis dengan link unduhan

```bash
git tag v0.1.0
git push origin v0.1.0
```

APK muncul di tab **Releases** (`AuroraLauncher.apk`) dan bisa dibagikan lewat link GitHub.

## Build lokal (opsional)

Butuh JDK 17, Android SDK, dan Gradle 8.9 (atau Android Studio untuk membuat wrapper):

```bash
gradle :app:assembleDebug
```

## Memasang di GT 30 Pro

1. Unduh APK, izinkan "Pasang dari sumber tidak dikenal", lalu pasang.
2. Tekan tombol Home dan pilih **Aurora Launcher** > *Selalu*.

## Catatan

- APK rilis ditandatangani dengan kunci debug agar mudah dipasang. Untuk Play Store, buat keystore sendiri.
- Roadmap: pusat kontrol, notifikasi bergaya Island, widget, pengaturan warna aksen dan blur (lihat PRD).
