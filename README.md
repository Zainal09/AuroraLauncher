# Aurora Launcher

Launcher Android bergaya iOS (desain orisinal, bukan aset Apple) untuk Infinix GT 30 Pro dan Android 10+.

## Fitur versi 0.10.1

- Jam besar, halaman ikon 4x6 yang adaptif (ukuran ikon menyesuaikan tinggi layar), dock kaca, App Library
- Pusat Kontrol: ketuk atau geser turun dari pojok kanan atas. Wi-Fi, Bluetooth, senter, mode pesawat, kamera, slider volume
- Pencarian aplikasi (urutan: nama sama, awalan, awalan kata, mengandung)
- Pengaturan: tema terang/gelap/otomatis, 6 warna aksen, intensitas kaca, nama ikon. Buka dengan tekan lama pada jam
- Tekan lama ikon: Info aplikasi, Copot pemasangan
- Baru di 0.10.1: perbaikan bumi berkedip hijau (cincin danau seperti Laut Kaspia dibalik arahnya, dan penyambungan potongan di cakrawala diperbaiki).
- Di 0.10: desain "Bumi 24 Jam Indonesia" menggantikan bumi buatan sendiri. Daratan nyata (126 poligon dari data peta dunia), grafis 10 derajat, sisi malam dari posisi matahari asli (UTC), lampu kota, bintang, atmosfer. Dipakai di wallpaper live dan sebagai latar beranda (Pengaturan > Latar > Bumi 24 Jam). Bisa berputar (12 derajat per detik) atau diam menghadap Indonesia, dan jam beranda bisa dipilih WIB/WITA/WIT.
- Versi 0.9.1 (sudah diganti oleh 0.10): bumi di tengah layar, kini dengan benua yang mirip peta dunia (termasuk Indonesia), berputar sekali tiap 24 jam mengikuti jam dan zona waktu HP, sumbu bumi miring sesuai musim, awan, lampu kota di sisi malam, matahari dan bintang.
- Di 0.9: wallpaper hidup "Aurora: Bumi dan Matahari". Bumi di bawah, matahari bergerak mengikuti jam asli HP: terbit dari kiri di pagi hari, di puncak saat siang, turun ke kanan saat sore, tenggelam di balik bumi saat malam (bintang dan lampu kota muncul). Pasang lewat Pengaturan > Wallpaper Bumi dan Matahari > Pasang. Bumi digambar prosedural (bukan peta dunia asli), dengan garis pantai alami, dangkalan, awan, atmosfer bercahaya, bulan, Bima Sakti, dan lampu kota berpendar.
- Di 0.8: tampilan beranda didesain ulang: latar Aurora bergerak pelan, jam dengan titik dua beraksen yang berkedip dan baris ringkas (sapaan, baterai, jumlah notifikasi), kaca bergradasi dengan tepi bercahaya, ikon bersudut lebih bulat dengan bayangan dan efek membal saat ditekan, indikator halaman memanjang, dock mengambang. Semua fitur lama tetap.
- Di 0.7: ikon bertema (Pengaturan > Gaya ikon > Tema mewarnai semua ikon home dengan warna aksen), dan tata letak home yang bisa diatur: tekan-tahan ikon untuk Geser ke depan/belakang, Buat folder, atau Masukkan ke folder. Ketuk folder untuk membuka, ganti nama, dan mengeluarkan aplikasi.
- Di 0.6: slider kecerahan di Pusat Kontrol (perlu izin Ubah setelan sistem sekali) dan gestur geser di halaman home (turun = Cari, naik = App Library; bisa dimatikan di Pengaturan).
- Di 0.5: tombol Wi-Fi, Bluetooth, mode pesawat, dan senter di Pusat Kontrol menunjukkan status asli (menyala bila aktif). Pengaturan punya baris Pembaruan: tombol Cek membaca rilis terbaru di GitHub dan tombol Unduh membuka APK-nya.
- Di 0.4: halaman Widget di paling kiri (widget Android apa pun, tombol Ubah untuk menghapus), badge jumlah notifikasi di ikon (perlu izin Akses notifikasi sekali, lewat Pengaturan > Badge notifikasi > Izinkan), dan ukuran grid 4x5 / 4x6 / 5x6.
- Di 0.3: latar ikut buram saat panel terbuka (Android 12+), ikon vektor di Pusat Kontrol, animasi zoom saat membuka aplikasi, transisi antarhalaman, opsi latar "Wallpaper sistem" (Pengaturan > Latar)

## Struktur

| Lokasi | Isi |
| --- | --- |
| `app/src/main/java/id/aurora/launcher/logic/Logic.kt` | Logika murni Kotlin (paging, pencarian, dock, pengaturan, metrik grid), tanpa Android |
| `app/src/main/java/id/aurora/launcher/AuroraHome.kt`, `Overlays.kt` | UI Jetpack Compose |
| `app/src/test/.../LogicTest.kt` | 87 unit test untuk logika |
| `preview/index.html` | Pratinjau layout di browser (lihat di bawah) |
| `.github/workflows/build.yml` | CI: unit test, lalu build APK |

## Tes

Lokal (VS Code, butuh JDK 17 dan Android SDK): `./gradlew :app:testDebugUnitTest`

Di GitHub: setiap push menjalankan tes. Ringkasannya muncul di halaman run (tab Actions), dan laporan lengkap ada di artifact `test-report`.

Pratinjau visual: buka `preview/index.html` di browser. Parameter contoh:
`index.html?state=control&w=412&h=915&theme=light` (state: home, library, control, search, settings, menu).
Ini mock-up layout, bukan aplikasi Android sungguhan. Data halaman, dock, pencarian, dan ukuran ikon dihasilkan oleh `Logic.kt`.

## Push ke GitHub dan unduh APK

```bash
git add .
git commit -m "Aurora Launcher 0.2"
git push
```

Tab **Actions** > pilih run terbaru > bagian *Artifacts* > `AuroraLauncher-apk`.
Link rilis permanen: `git tag v0.2.0 && git push origin v0.2.0`, lalu APK ada di tab **Releases**.

## Update tanpa uninstall

Setiap build harus memakai kunci tanda tangan yang sama, kalau tidak Android menolak menimpa versi lama.

1. Isi 3 GitHub Secrets sekali saja: `AURORA_KEYSTORE_B64`, `AURORA_KEYSTORE_PASSWORD`, `AURORA_KEY_ALIAS` (repo > Settings > Secrets and variables > Actions). Jangan commit file keystore.
2. Setiap `git push` ke `main` otomatis membuat Release baru (`build-N`) berisi `AuroraLauncher.apk`, dengan versionCode yang naik.
3. Di HP, pasang [Obtainium](https://github.com/ImranR98/Obtainium), tambahkan `https://github.com/Zainal09/AuroraLauncher`, lalu pembaruan terdeteksi dan dipasang tanpa unduh manual.

Cepat saat mengembangkan (PC dengan Android SDK): aktifkan *Wireless debugging* di HP, `adb pair` lalu `adb connect`, kemudian `./gradlew installDebug`.

## Memasang di GT 30 Pro

1. Unduh APK, izinkan "Pasang dari sumber tidak dikenal", lalu pasang.
2. Tekan Home dan pilih **Aurora Launcher** > *Selalu*.

## Batasan yang diketahui

- Blur latar hanya di Android 12 ke atas. Di bawah itu panel dibuat lebih pekat. Dock dan search pill masih semi-transparan, belum blur.
- Mode Wallpaper sistem: keterbacaan teks bergantung wallpaper (ada lapisan gelap tipis).
- Slider kecerahan belum ada. Kecerahan sistem butuh izin khusus.
- Belum ada widget, folder, mode edit/pindah ikon, dan banner gaya Island.
- APK rilis ditandatangani kunci debug. Untuk Play Store buat keystore sendiri.
