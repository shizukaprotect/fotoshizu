# Güvenlik

Açığı herkese açık bir issue olarak yazma. Depodaki **Security > Report a vulnerability** düğmesini kullan.

## Nasıl korunuyor?

- Uygulamanın internet izni yoktur, fotoğraflar telefondan çıkmaz.
- Silinen fotoğraf Android'in çöp kutusuna gider. Kalıcı silme yalnızca ana sayfadaki çöp kutusu listesinden, onay alınarak yapılır.
- Yayımlanan APK geliştiricinin gizli anahtarıyla imzalanır. Anahtar depoda durmaz. Sertifikanın SHA-256 parmak izi: `f894e5c9c10108899df6b7b1fb841b76aa638b9bdabef0cbbe6c78bf4d730b3d`. APK'yı yalnızca bu deponun Releases sayfasından indir ve `SHA256SUMS` ile karşılaştır.

## İmza anahtarı

Bir kez, kendi bilgisayarında ya da telefonda Termux ile (önce `pkg install openjdk-17`):

```
keytool -genkeypair -v -keystore fotoshizu.keystore -alias fotoshizu -keyalg RSA -keysize 4096 -validity 10000
base64 -w0 fotoshizu.keystore
```

Depoda **Settings > Secrets and variables > Actions** altına iki gizli değer ekle: `KEYSTORE_BASE64` (ikinci komutun çıktısı) ve `KEYSTORE_PASSWORD`.
Anahtar dosyasını ve parolayı yedekle, depoya koyma. Kaybedersen eski kurulumlar güncellenemez.
