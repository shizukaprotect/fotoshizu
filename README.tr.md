<div align="center">

<img src="docs/assets/readme/hero-tr.jpg" width="100%" alt="FotoShizu: yeni fotoğraf düşünce Sil ve Tut düğmeli bir ada açılır">

[English](README.md) · **Türkçe**

**Android 11+**  ·  **Java**  ·  **Ek kütüphane yok**  ·  **İnternet izni yok**  ·  **GPL-3.0**

[Ekranlar](#ekranlar) · [Öne çıkanlar](#one-cikanlar) · [Kurulum](#kurulum) · [Gizlilik](#gizlilik) · [Geliştirme](#gelistirme) · [Sürümler](https://github.com/shizukaprotect/fotoshizu/releases)

<a href="https://github.com/shizukaprotect/fotoshizu/releases/latest"><img src="docs/assets/readme/indir-tr.png" width="380" alt="APK'yı indir"></a>

</div>

Bazen çekilen gereksiz fotoğraflar ve galerinin çöplüğe dönmesi canınızı sıkabilir. **FotoShizu**, tam olarak bu duruma
çözüm olarak üretilmiş bir uygulamadır.

Galeriye yeni bir fotoğraf düştüğünde ekranın üstünde **küçük bir ada** açılır: **Sil** ya da **Tut**. Galeriye girmeden
karar verirsiniz. Bir şeye dokunmazsanız fotoğraf kalır.

> **Erken sürüm.** Uygulama farklı telefonlarda düzenli olarak denenmedi. Arayüz Türkçe ve İngilizce; telefonun
> diline uyar, Android 13 ve üstünde uygulama ayarlarından ayrıca seçilebilir.

<a id="ekranlar"></a>

<img src="docs/assets/readme/h-01-tr.png" width="100%" alt="01 Ekranlar">

<table>
  <tr>
    <td align="center" width="33%"><img src="docs/assets/readme/app-ada.png" alt="Kamera ekranının üstünde Sil ve Tut düğmeli ada"><br><b>Ada</b><br><sub>Sil ya da tut</sub></td>
    <td align="center" width="33%"><img src="docs/assets/readme/app-ana.png" alt="Ana sayfa, Shizu nöbette ve çöp kutusundaki fotoğraflar"><br><b>Ana sayfa</b><br><sub>Aç, kapat, geri al</sub></td>
    <td align="center" width="33%"><img src="docs/assets/readme/app-ayarlar.png" alt="Ayarlar ekranı, bekleme süresi ve görsel seçimi"><br><b>Ayarlar</b><br><sub>Süre, görseller, yer</sub></td>
  </tr>
</table>

<sub>Ekranlar örnek içerikle çizilmiştir. Telefonunda küçük farklar olabilir.</sub>

<a id="one-cikanlar"></a>

<img src="docs/assets/readme/h-02-tr.png" width="100%" alt="02 Öne çıkanlar">

<img src="docs/assets/readme/highlights-tr.jpg" width="100%" alt="Sil ya da tut. Geri al. 2-30 saniye. Hangi görseller.">

**Ada**

- **Her kamerayla çalışır.** Uygulama kamerayı değil galeriyi izler. Fotoğrafı hangi uygulama kaydederse kaydetsin ada açılır.
- **Yanlışlıkla silmezsin.** Süre dolarsa fotoğraf kalır. Silinen fotoğraf Android'in çöp kutusuna gider ve 30 gün içinde geri alınabilir.
- **Arka arkaya çekim.** Birkaç fotoğraf tek adada toplanır: *Hepsini sil*, *Hepsini tut* ya da *Tek tek bak*. Beşten fazlaysa *Hepsini sil* ikinci dokunuş ister.

**Eski fotoğraflar**

- **Tek tek ayıkla.** Galeride birikenler karışık, önce eskiler ya da önce büyükler sırasıyla sorulur. Sağa kaydırınca kalır, sola kaydırınca ayrılır. Ayırdıkların, sen *çöpe taşı*'ya dokunana kadar galeride durur.
- **Benzerleri bul.** Aynı karenin kopyalarını ve arka arkaya çekilmiş benzer fotoğrafları yan yana gösterir, hangisinin kalacağını sorar. Hiçbiri baştan silinecek diye işaretli gelmez. Hesap telefonda yapılır; favorilere ve ekran görüntülerine bakılmaz.
- **Tuttukların bir daha sorulmaz,** favorilerin hiç sorulmaz.

**Paylaşma**

- **Temiz paylaş.** Fotoğrafı konum, telefon bilgisi ve tarih olmadan paylaşır. Hareketli fotoğrafın videosu gibi dosyaya eklenenler de düşer. Ana sayfadan ya da başka uygulamaların *Paylaş* menüsünden açılır. Aslına dokunulmaz.
- JPEG, PNG, WebP ve GIF'te resim yeniden sıkıştırılmaz. HEIC gibi biçimler yeniden kaydedilir, çok büyükleri 24 megapiksele küçülür. HDR parlaklığı kopyada kaybolur.

**Ayarlar**

- **Bekleme süresi:** 2-30 saniye ya da sen seçene kadar.
- **Görseller:** galeriye düşen her görsel, yalnızca kamerayla çekilenler ya da seçtiğin klasörler.
- **Yer:** ön kameran neredeyse ada orada açılır: sol, orta ya da sağ.

**Shizu**

- Uygulama açıkken nöbet tutar, kapatınca uyur.

<details>
<summary><b>Bilinen sınırlar</b></summary>

- Kilit ekranından çekilen fotoğraf, kilit açılınca sorulur.
- Android 11'de her silmede sistem onayı çıkar. Onaysız silme Android 12 ve üstünde, *Medya yönetimi* izniyle çalışır.
- Videolarda ada açılmaz.
- Dosya tarihi bir günden eski olan fotoğraflar sorulmaz. Hafıza kartı takınca ya da eski fotoğrafları kopyalayınca ada açılmasın diye.
- Galeriye kaydedilmeyen fotoğraflar görülmez, örneğin bir uygulamanın yalnızca kendi içinde tuttukları.

</details>

<a id="kurulum"></a>

<img src="docs/assets/readme/h-03-tr.png" width="100%" alt="03 Kurulum">

1. [Sürümler](https://github.com/shizukaprotect/fotoshizu/releases) sayfasından **`FotoShizu.apk`** dosyasını indir.
2. Dosyayı aç. Android, mağaza dışı uygulamalar için uyarır ve tarayıcına ya da dosya yöneticine kurulum izni ister. Kurduktan sonra bu izni kapatabilirsin.
3. FotoShizu'yu aç, izinleri ver ve **Nöbeti başlat**'a dokun.

| İzin | Neden |
|---|---|
| **Fotoğrafları okuma** | Yeni düşen fotoğrafı görmek için. *Tümüne izin ver*'i seç |
| **Üstte gösterme** | Adayı diğer uygulamaların üstünde açmak için |
| **Medya yönetimi** | Her silmede onay sormamak için (Android 12+) |
| **Bildirim** | Nöbette olduğunu göstermek için (Android 13+) |
| **Pil kısıtlaması** | Arka planda kapanmamak için |

APK'yı yalnızca bu deponun Sürümler sayfasından indir. İmza parmak izi [`SECURITY.md`](SECURITY.md) dosyasındadır.

### Güncelleme

FotoShizu yeni sürüm olup olmadığına kendisi bakmaz. Ücretsiz ve açık kaynaklı [Obtainium](https://github.com/ImranR98/Obtainium) bunu senin için yapabilir:

1. Obtainium'da **Uygulama ekle**'yi aç ve şu adresi yapıştır: `https://github.com/shizukaprotect/fotoshizu`
2. **Ekle**'ye dokun.

Obtainium APK'yı aynı Sürümler sayfasından alır ve yenisi çıkınca haber verir. Android, güncellemeyi yalnızca aynı anahtarla
imzalanmışsa uygulamanın üstüne kurar. Verilerin yerinde kalır.

<details>
<summary><b>Sorun olursa</b></summary>

- **İzin düğmesi gri:** Telefonun ayarlarında FotoShizu'nun uygulama sayfasını aç, sağ üstteki üç noktaya dokun ve *Kısıtlanmış ayarlara izin ver*'i seç.
- **Ada bir süre sonra açılmıyor:** Pil kısıtlamasını kapat. Xiaomi, Redmi ve POCO telefonlarda uygulama ayarlarından *Otomatik başlatma*'yı da aç.
- **Yeni fotoğraf görülmüyor:** Fotoğraf izninde *Seçilen fotoğraflar* yerine *Tümüne izin ver* seçili olmalı.

</details>

<a id="gizlilik"></a>

<img src="docs/assets/readme/h-04-tr.png" width="100%" alt="04 Gizlilik">

- **İnternet izni yok.** Uygulama fotoğraflarını hiçbir yere gönderemez.
- **Hesap, reklam ve izleme yok.**
- **Sormadan kalıcı silmez.** Ada fotoğrafı yalnızca çöp kutusuna taşır. Çöp kutusunu Android 30 gün sonra boşaltır; beklemek istemezsen ana sayfadan tek tek silebilir ya da hepsini boşaltabilirsin.

<a id="gelistirme"></a>

<img src="docs/assets/readme/h-05-tr.png" width="100%" alt="05 Geliştirme">

JDK 17, Android SDK 34 ve Gradle 8.7 ile:

```sh
gradle testDebugUnitTest   # testler, telefon gerekmez
gradle assembleRelease
```

| Dosya | Görevi |
|---|---|
| `WatchService` | Galeriyi izler, adayı açar |
| `Island` | Ada ve geri sayım |
| `TrashActivity` | Çöp kutusuna taşır, geri alır |
| `MainActivity` | Ana sayfa, çöp kutusu, ayarlar ve izinler |
| `CleanActivity`, `Sieve` | Eski fotoğrafları ayıklama |
| `SimilarActivity`, `Twins`, `Look` | Benzer fotoğrafları bulma ve sorma |
| `ShareActivity`, `Strip`, `Copies` | Gizli bilgileri silip kopyayı paylaşma |
| `Gallery` | Galeri sorguları |

`main` dalına her gönderimde GitHub bir APK derler. Sürüm, **Actions › APK › Run workflow** ile elle ve yalnızca
depoda gizli imza anahtarı varsa yayımlanır ([`SECURITY.md`](SECURITY.md)). Pull request'lerde APK gizli anahtar
olmadan derlenir ve yayımlanmaz; yalnızca derlenip derlenmediğine bakılır.

<a id="belgeler"></a>

<img src="docs/assets/readme/h-06-tr.png" width="100%" alt="06 Belgeler">

- [`SECURITY.md`](SECURITY.md): korumalar, imza anahtarı, açık bildirme
- [`LISANS-maskot.txt`](LISANS-maskot.txt): Shizu'yu kullanma
- [`OFL-DMSans.txt`](OFL-DMSans.txt): yazı tipi lisansı

<a id="lisans"></a>

<img src="docs/assets/readme/h-07-tr.png" width="100%" alt="07 Lisans">

**Kod.** **GPL-3.0** (© 2026 shizukaprotect), bkz. [`LICENSE`](LICENSE): kullanabilir, değiştirebilir ve paylaşabilirsin,
ama paylaşan herkes kaynak kodunu da aynı lisansla sunmalıdır.

**Maskot ve adlar.** Shizu karakteri, görselleri, "Shizu" ve "FotoShizu" adları © 2026 shizukaprotect, tüm hakları
saklıdır. Değiştirilmiş sürümler kendi adını ve maskotunu kullanır, bkz. [`LISANS-maskot.txt`](LISANS-maskot.txt).

**Yazı tipi.** DM Sans, **SIL Open Font License** altındadır.
