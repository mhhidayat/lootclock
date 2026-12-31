# Loot Clock

Mod Fabric client-side untuk Minecraft 26.4 yang menampilkan sisa waktu sebelum item di tanah hilang (despawn).

- Timer muncul di atas item saat sisa waktunya 60 detik, lalu item berkedip di 15 detik terakhir.
- Satu label per blok (item yang paling cepat hilang), jadi tumpukan barang saat mati tetap terbaca.
- Label tidak tembus dinding.
- Tombol **J** mengganti mode: hampir hilang → selalu tampil → mati.

## Akurasi

| Situasi | Timer |
|---|---|
| Singleplayer / host LAN | Akurat, umur item dibaca langsung dari server internal |
| Server orang lain | Perkiraan, ditandai `~` |

Server tidak pernah mengirim umur item ke client. Di server, mod menghitung sejak item pertama terlihat dan
mengingatnya saat kamu pergi lalu kembali. Perkiraan bisa **lebih lama dari aslinya** kalau item sudah ada di tanah
sebelum kamu melihatnya, kalau pemain lain menjaga area itu tetap aktif, atau kalau server mengubah waktu despawn.

## Pengaturan

`config/lootclock.json`, dibaca saat game dimulai:

| Kunci | Default | Arti |
|---|---|---|
| `mode` | `WARNING` | `WARNING`, `ALWAYS`, atau `OFF` |
| `warnSeconds` | `60` | Batas timer mulai muncul di mode `WARNING` |
| `blinkSeconds` | `15` | Batas item mulai berkedip, `0` untuk mematikan |
| `maxDistance` | `24` | Jarak maksimal label, dalam blok |

## Development

```sh
./gradlew runClient           # main dengan mod terpasang
./gradlew test                # unit test
./gradlew runClientGameTest   # tes di dalam game (membuka jendela Minecraft)
./gradlew build               # hasil: build/libs/lootclock-<versi>.jar
```

Gradle berjalan dengan JDK 26, diatur di `gradle/gradle-daemon-jvm.properties`.

| File | Isi |
|---|---|
| `DespawnTimer` | Hitungan waktu, format, warna, dan kedip |
| `ItemAgeTracker` | Mencari umur item yang benar dan memilih item yang diberi label |
| `LootClockConfig` | Baca/tulis pengaturan |
| `LootClockClient` | Titik masuk mod dan tombol |
| `mixin/ItemEntityRendererMixin` | Menempelkan timer ke tampilan item |

## Lisensi

Copyright (c) 2026 mhhidayat. Dirilis di bawah [LGPL-3.0](LICENSE) (`LGPL-3.0-only`), yang melengkapi [GPL-3.0](LICENSE.GPL).
