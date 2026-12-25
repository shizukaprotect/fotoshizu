# FotoShizu

Galeriye yeni bir fotoğraf düşünce ekranın üstünde küçük bir ada açılır: **Sil** ya da **Tut**.
Android 11 ve üstü içindir.

- Silinen fotoğraf Android'in çöp kutusuna gider, 30 gün içinde geri alınabilir.
- Süre dolarsa fotoğraf kalır. Süre 2-30 saniye ya da süresizdir.
- Her görselde, yalnızca kamera fotoğraflarında ya da seçilen klasörlerde açılır.
- Uygulamanın internet izni yoktur.

## Kurulum

Bu deponun **Releases** sayfasından `FotoShizu.apk` dosyasını indir. APK'yı yalnızca oradan al.

## Derleme

- Her `main` gönderiminde GitHub denemelik bir APK derler: **Actions > APK > son çalışma > Artifacts**.
- Sürüm yayımlamak için **Actions > APK > Run workflow**. İmza anahtarı eklenmemişse yayımlanmaz ([`SECURITY.md`](SECURITY.md)).

## Bilinen sınırlar

- Kilit ekranından çekilen fotoğraf, kilit açılınca sorulur.
- Android 11'de her silmede sistem onayı çıkar; onaysız silme Android 12 ile geldi.
- Videolar sorulmaz.

## Lisans

Kod GPL-3.0 (`LICENSE`). Shizu maskotu ayrı lisanslıdır (`LISANS-maskot.txt`). DM Sans, OFL (`OFL-DMSans.txt`).
