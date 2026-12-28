<div align="center">

<img src="docs/assets/readme/hero.jpg" width="100%" alt="FotoShizu: when a new photo arrives, a small island opens with Delete and Keep">

**English** · [Türkçe](README.tr.md)

**Android 11+**  ·  **Java**  ·  **No extra libraries**  ·  **No internet access**  ·  **GPL-3.0**

[Screens](#screens) · [Highlights](#highlights) · [Install](#install) · [Privacy](#privacy) · [Development](#development) · [Releases](https://github.com/shizukaprotect/fotoshizu/releases)

<a href="https://github.com/shizukaprotect/fotoshizu/releases/latest"><img src="docs/assets/readme/indir.png" width="380" alt="Download the APK"></a>

</div>

Unwanted photos and a gallery that turns into a dump can get on your nerves. **FotoShizu** was made to solve exactly that.

When a new photo lands in your gallery, **a small island** opens at the top of the screen: **Delete** or **Keep**. You decide without opening the gallery. If you do nothing, the photo stays.

> **Early version.** The app has not been tested systematically on different phones. The interface is in Turkish and English. It follows the phone's language, and Android 13 and later can set it separately in the app settings. The screenshots show the Turkish version.

<a id="screens"></a>

<img src="docs/assets/readme/h-01.png" width="100%" alt="01 Screens">

<table>
  <tr>
    <td align="center" width="33%"><img src="docs/assets/readme/app-ada.png" alt="Island with delete and keep buttons above the camera"><br><b>Island</b><br><sub>Delete or keep</sub></td>
    <td align="center" width="33%"><img src="docs/assets/readme/app-ana.png" alt="Home screen with Shizu on watch and photos in the trash"><br><b>Home</b><br><sub>Turn on, turn off, undo</sub></td>
    <td align="center" width="33%"><img src="docs/assets/readme/app-ayarlar.png" alt="Settings with waiting time and image choice"><br><b>Settings</b><br><sub>Time, images, position</sub></td>
  </tr>
</table>

<sub>Screens are drawn with sample content. They may look slightly different on your phone.</sub>

<a id="highlights"></a>

<img src="docs/assets/readme/h-02.png" width="100%" alt="02 Highlights">

<img src="docs/assets/readme/highlights.jpg" width="100%" alt="Delete or keep. Undo. 2-30 seconds. Which images.">

**Island**

- **Works with any camera.** The app watches the gallery, not the camera, so it does not matter which app saves the photo.
- **Hard to delete by mistake.** When time runs out the photo stays. Deleted photos go to the Android trash and can be restored for 30 days.
- **Several photos at once.** They share one island: delete all, keep all or go through them one by one. With more than five, *Delete all* needs a second tap.

**Old photos**

- **Sort them out one by one.** What has piled up in the gallery is asked in mixed order, oldest first or largest first. Swipe right to keep, left to set aside. Photos you set aside stay in the gallery until you tap *Move to trash*.
- **Find similar photos.** Shows copies of a picture and near-identical shots side by side and asks which one stays. None comes marked for deletion. Worked out on your phone; favourites and screenshots are left out.
- **Kept photos are not asked about again,** and favourites are never asked about.

**Sharing**

- **Share clean.** Shares a photo without its location, phone details and date. Anything attached to the file, such as the video of a motion photo, goes too. Opens from the home page or from the *Share* menu of other apps. The original is untouched.
- JPEG, PNG, WebP and GIF pictures are not compressed again. Formats such as HEIC are saved again, very large ones shrunk to 24 megapixels. The copy loses its HDR brightness.

**Settings**

- **Waiting time:** 2-30 seconds, or until you choose.
- **Images:** everything that lands in the gallery, only camera photos, or the folders you pick.
- **Position:** left, centre or right, wherever your front camera is.

**Shizu**

- Keeps watch while the app is on and sleeps when you turn it off.

<details>
<summary><b>Known limits</b></summary>

- Photos taken from the lock screen are asked about after you unlock.
- On Android 11 the system confirms every deletion. Android 12 and later can skip it with the *Media management* permission.
- The island does not open for videos.
- Photos whose file is more than a day old are not asked about, so inserting a memory card or copying old photos does not open the island.
- Photos that are never saved to the gallery cannot be seen, such as those an app keeps to itself.

</details>

<a id="install"></a>

<img src="docs/assets/readme/h-03.png" width="100%" alt="03 Install">

1. Download **`FotoShizu.apk`** from [Releases](https://github.com/shizukaprotect/fotoshizu/releases).
2. Open the file. Android warns about apps from outside the store and asks you to let your browser or file manager install it. You can turn that off afterwards.
3. Open FotoShizu, grant the permissions and tap **Start watching**.

| Permission | Why |
|---|---|
| **Read photos** | To see new photos. Choose *Allow all* |
| **Display over other apps** | To show the island |
| **Media management** | To delete without a confirmation each time (Android 12+) |
| **Notifications** | To show that it is watching (Android 13+) |
| **Battery restriction** | To stay running in the background |

Download the APK only from this repository's Releases page. The signing fingerprint is in [`SECURITY.md`](SECURITY.md).

### Updates

FotoShizu does not look for new versions itself. The free, open-source app [Obtainium](https://github.com/ImranR98/Obtainium) can do that for you:

1. In Obtainium open **Add app** and paste this address: `https://github.com/shizukaprotect/fotoshizu`
2. Tap **Add**.

Obtainium takes the APK from the same Releases page and tells you when there is a new one. Android installs an update over
your app only if it is signed with the same key, and your data stays.

<details>
<summary><b>If something goes wrong</b></summary>

- **A permission button is greyed out:** open FotoShizu's page in the phone settings, tap the three dots at the top right and choose *Allow restricted settings*.
- **The island stops appearing after a while:** turn off the battery restriction. On Xiaomi, Redmi and POCO phones also turn on *Autostart*.
- **New photos are not noticed:** photo access must be *Allow all*, not *Selected photos*.

</details>

<a id="privacy"></a>

<img src="docs/assets/readme/h-04.png" width="100%" alt="04 Privacy">

- **No internet permission.** The app cannot send your photos anywhere.
- **No account, ads or tracking.**
- **Never deletes permanently without asking.** The island only moves photos to the trash, which Android empties after 30 days. If you don't want to wait, delete them one by one or empty the trash from the home screen.

<a id="development"></a>

<img src="docs/assets/readme/h-05.png" width="100%" alt="05 Development">

With JDK 17, Android SDK 34 and Gradle 8.7:

```sh
gradle testDebugUnitTest   # tests, no phone needed
gradle assembleRelease
```

| File | Role |
|---|---|
| `WatchService` | Watches the gallery, opens the island |
| `Island` | The island and its countdown |
| `TrashActivity` | Moves to the trash, restores |
| `MainActivity` | Home, trash, settings and permissions |
| `CleanActivity`, `Sieve` | Sorting out old photos |
| `SimilarActivity`, `Twins`, `Look` | Finding similar photos and asking about them |
| `ShareActivity`, `Strip`, `Copies` | Removing hidden details and sharing the copy |
| `Gallery` | Gallery queries |

GitHub builds an APK on every push to `main`. A release is published by hand with **Actions › APK › Run workflow**, and
only if the repository has the private signing key ([`SECURITY.md`](SECURITY.md)). Pull requests are built without the
private key and nothing is published; this only checks that the app compiles.

<a id="documents"></a>

<img src="docs/assets/readme/h-06.png" width="100%" alt="06 Documents">

- [`SECURITY.md`](SECURITY.md): protections, signing key, reporting (Turkish)
- [`LISANS-maskot.txt`](LISANS-maskot.txt): using Shizu
- [`OFL-DMSans.txt`](OFL-DMSans.txt): font licence

<a id="license"></a>

<img src="docs/assets/readme/h-07.png" width="100%" alt="07 License">

**Code.** **GPL-3.0** (© 2026 shizukaprotect), see [`LICENSE`](LICENSE): you may use, change and share it, but anyone who
shares it must offer the source under the same licence.

**Mascot and names.** The Shizu character, its artwork and the names "Shizu" and "FotoShizu" are © 2026 shizukaprotect,
all rights reserved. Modified versions must use their own name and mascot, see [`LISANS-maskot.txt`](LISANS-maskot.txt).

**Font.** DM Sans is under the **SIL Open Font License**.
