# X5 Reframe

Insta360 X5 ile çekilmiş 360° videoları ve normal videoları telefon, tablet ve Android TV'de kadrajlayıp hızlıca düz (ya da 360°) video olarak dışa aktaran kişisel Android uygulaması. Tamamen cihazda ve internetsiz çalışır.

## Neden hızlı
Resmi uygulama önce tam 360° görüntüyü üretip sonra kadrajlar. X5 Reframe iki fisheye izini GPU'da (OpenGL ES 3) **doğrudan** çıktı kadrajına çevirir ve telefonun donanım kodlayıcısıyla (MediaCodec) yazar. Ses değişmediği sürece yeniden kodlanmadan kopyalanır.

## Arayüz
Tek uygulama, ekrana göre düzen: telefonda alt gezinme ve yatay araç çubuğu; tablet, yatay telefon ve TV'de sol gezinme şeridi, dikey araç şeridi ve yan panel.
- **Ana sayfa:** kaldığın proje, yeni proje, dosyalar, kamera, proje ızgarası
- **360° Albüm:** kamera klasörü (SD kart / USB) ve dışa aktarılanlar; "Seç" ya da uzun basma ile çoklu seçim → Birleştir / Oto Düzenle
- **Oynatıcı:** tam ekran 360°; dışa aktarılan videolar da uygulama içinde oynar
- **Düzenleyici:** kayan zaman şeridi, parça şeridi, araç panelleri
- **Android TV:** başlatıcı girişi, her öğede odak halkası, kumandayla kadraj (Tamam: taşı → yakınlaştır/döndür), kanal tuşlarıyla yakınlaştırma, medya tuşları, USB destekli dosya gezgini
- **Klavye:** Boşluk oynat, Ctrl+Z / Ctrl+Y geri al / yinele, yön tuşları, +/−
- **360 fotoğraf (.insp):** serbest bakış, Küçük gezegen / Tünel / 360°, oran, filtre, tam çözünürlükte kaydetme

## Özellikler
- **Dinamik dikiş:** dikiş çemberi bölgelere ayrılır, her bölgede iki lens arasındaki paralaks GPU'da blok eşleştirmeyle bulunur ve lensler bölgesel kaydırılır; lens renkleri eşitlenir (önizleme 48 bölge, dışa aktarım 192 × 5)
- **Anahtar kare eğrileri:** Doğrusal, Yumuşak giriş/çıkış, Yumuşak giriş, Gecikmeli geçiş, Yumuşak çıkış, Hızlı giriş/çıkış, Sert kesme; hareket şablonları (Küçük gezegen, Kahraman, Tavşan deliği, Yakınlaş)
- **Derin takip:** önerilen hedefler ya da elle çizilen kutu, şablon eşleştirme + ML Kit ile yeniden bulma, duraklat/devam, takip aralıkları zaman çizelgesinde
- **Renk:** 9 filtre (şiddet ayarlı) ve 9 ayar; GPU'da, önizleme = çıktı
- **Kadraj:** sürükle / iki parmakla yakınlaştır, anahtar kareler, önceki/sonraki kareye atlama
- **Görünüm (dewarp):** Doğrusal, Geniş (stereografik), Süper geniş (Pannini), Fisheye, 360° (Google Spherical bilgisiyle); Küçük gezegen, Tavşan deliği hazırları
- **Sabitleme:** 1 kHz jiroskop + ivmeölçer; Akıcı, Ufuk kilidi, Yön kilidi; şiddet ayarı
- **Çoklu açı:** Yan yana, Üst-alt, Resim içinde, Üçlü, Dörtlü; her bölmeye ayrı kadraj
- **Zaman çizelgesi:** birden çok klip, böl, çoğalt, sırala, hız (0,5×–4×), siyaha geçiş
- **Katmanlar:** metin (4 stil) ve görsel/logo; boyut, saydamlık, zaman aralığı, sıra
- **Ses:** müzik ekleme, seviyeler, döngü, yükselme/azalma; gerekirse 48 kHz AAC karışım
- **Otomatik düzenleme:** akıllı kadraj (kişileri takip), ortadakini takip et, öne çıkan anlardan kurgu (ML Kit, cihaz içi)
- **Dışa aktarım:** 16:9, 9:16, 1:1, 4:5, 2:1; 1080p / 2.7K / 4K; 24/25/30 fps; H.264 / H.265; bit hızı; boyut tahmini; arka planda ve kuyrukta, bildirimden takip
- **Projeler:** otomatik kayıt, son projeler, SD kart klasöründen medya listesi, hızlı önizleme için LRV

## Kurulum
Her `main` push'unda GitHub Actions APK'ları derler (`builds` dalı):
- `x5-reframe.apk`: telefon, tablet ve 64 bit TV'ler (arm64)
- `x5-reframe-tv.apk`: 32 bit TV ve TV çubukları (armeabi-v7a)

Sonraki sürümler Ayarlar › Güncellemeleri denetle ile kurulur. `dev` dalı ayrı dallara (`builds-dev`, `ci-test-dev`) yayımlanır.

## Mimari
| Klasör | İçerik |
|---|---|
| `insv/` | Trailer ve protobuf okuyucu, `offset_v3` lens modeli (Mei + Brown), IMU kaydı |
| `gl/` | EGL, kadraj shader'ı (izdüşümler, dikiş, çoklu bölme), katman çizici |
| `media/` | Çift HEVC / LRV kaynakları, önizleme oynatıcı ve sesi, dışa aktarıcı, ses karıştırıcı, 360° bilgisi |
| `stab/` | Dördey matematiği, yönelim entegrasyonu ve sabitleme modları |
| `auto/` | Otomatik düzenleme (tarama, akıllı kadraj, öne çıkanlar, derin takip) |
| `album/` | Kamera klasörü tarama, küçük resim önbelleği |
| `photo/` | .insp 360 fotoğraf, tam çözünürlüklü tek kare çizici |
| `export/` | Dışa aktarım kuyruğu ve ön plan hizmeti |
| `project/` | Proje ve parça modeli, JSON kaydı |
| `pick/` | Dosya seçimi, TV için dosya gezgini |
| `update/` | Uygulama içi güncelleme |
| `ui/kit/` | Ortak düğme, kaydırıcı, odak halkası, kumanda alanları |
| `ui/` | Compose arayüzü, zaman çizelgesi, parça şeridi |

## Doğrulama
- `tools/imu_calibrate.py`: jiroskop eksenlerini görüntü hareketinden ölçer (X5: 95 kare çiftinde medyan 0,19°)
- `app/src/androidTest`: örnek klip emülatörde dışa aktarılır; ses, 360° bilgisi, çoklu açı, sekans, karışım, katman, otomatik düzenleme ve ufuk kilidi test edilir; önizleme kare zamanlaması (PlaybackTest), dikiş hizalaması (StitchTest) ve ekran görüntüleri (ScreenshotTest)
- `tools/seam_*.py`: dikiş çözümlemesi (paralaks modeli doğrulaması)

## Teşekkür
Insta360 dosya yapısı ve lens modeli için [telemetry-parser](https://github.com/AdrianEddy/telemetry-parser) (MIT/Apache-2.0) belgelerinden yararlanıldı. Simgeler Material Icons (Apache-2.0).
