# QrMaker
An app use to create QR code from text,  put logo, share or save the QR Code locally. Best for business or personal use.

![QrMaker face](docs/qrmaker-face.jpg)

*The whole face: text, style, logo, generate — with Save and Share waiting at the bottom. Nothing else, because nothing else is needed.*

![QrMaker at work](docs/qrmaker-working.jpg)

*At work: this repo's own address as the text, the maker's mark in the center — and the code still scans, because the logo lives inside the error-correction budget, not over the data.*

---

One file. That is the whole app — a single `MainActivity.java` of about
300 lines that turns text into a QR code, lets you put your logo in its
center, and shares it or saves it to the phone. Written in **plain Java**,
built **without Gradle**, and small enough to read in one sitting — which
is exactly what it is for.

It answers a working need: a business or a person who wants their own QR
code — for a shop, a payment, a link, a name — without uploading their
text to a stranger's website to get it. Everything happens on the phone.
The app holds **no permissions at all**; check the manifest and see.

## What it does

- **Type text, get a QR code** — any text: a link, a name, a number, a
  message. Pick the size, tap, and the code is drawn.
- **Put a logo in the center** — choose an image and it is composited
  into the middle of the code, inside a clean frame.
- **Share it** — send the code to any app through the standard share sheet.
- **Save it locally** — the code is written to the phone's pictures
  through MediaStore, where your gallery and file manager can find it.

## Why the logo does not break the code

A QR code carries **error correction**: part of the pattern is spare
capacity, spent on surviving damage. QrMaker generates at a high error
correction level, so the center of the code can be covered by a logo and
scanners still read it. That trade — a measured piece of the pattern for
your mark in the middle — is the one real idea in the app, and it is
worth studying: **the logo is not pasted over the code's data; it is
placed inside the budget the error correction provides.** Cover too
much, or drop the correction level, and the code stops scanning. The
limit is physical, and the app respects it.

## The one dependency, stated plainly

QR encoding itself comes from **ZXing** (`libs/zxing-core.jar`), the
standard open-source barcode library, Apache License 2.0 — the same
engine inside countless scanners and makers. QrMaker's own code is the
face, the logo compositing, and the share/save roads around that engine.
The jar is included in this repository so the build works offline, the
same way it was built here.

## How it works, block by block

One file, read top to bottom — its sections in order:

| Section of `MainActivity.java` | Job |
|---|---|
| The face | text field, size picker, logo picker, the code on screen |
| Generation | text → `QRCodeWriter` → a `BitMatrix` of black and white modules |
| Drawing | the matrix becomes pixels: module by module into a `Bitmap` |
| The logo | your image scaled, framed, and composited at the center |
| Share & save | the bitmap out — through the share sheet, or into MediaStore |

## Build it

You need JDK 17+ and the Android SDK (platform android-34, build-tools).
No Gradle, no Android Studio.

```bash
bash build.sh
```

The APK lands in `build/QrMaker.apk`, signed with your debug key — fine
for study and testing. In Termux the same script works if you point
`ANDROID_HOME` (or the individual tool variables) at your SDK. The build
puts `libs/zxing-core.jar` on the compile classpath and into the dex
automatically.

For a **release** signed with your own key:

```bash
KEYSTORE_FILE=my.keystore KEYSTORE_PASS=... KEY_ALIAS=... KEY_PASS=... \
  bash build.sh
```

The version lives in `AndroidManifest.xml` (`versionCode` / `versionName`).
Android grades updates by `versionCode`: same package, same key, higher
code — or the update will not install over the old one.

### GitHub Actions (optional)

- **Build APK** runs on every push and offers the APK as an artifact.
- **Release APK** runs when you push a tag like `v1.1` and publishes a
  release whose asset carries its tag: `QrMaker-v1.1.apk`.
- Add a `KEYSTORE_B64` secret (base64 of your keystore) plus `KEYSTORE_PASS`,
  `KEY_ALIAS`, `KEY_PASS` and releases sign with your key. Without them,
  a temporary debug key is used — fine for study, but it cannot update an
  earlier install.

## Study it

Read the manifest first — no permissions, one screen: that is the app's
whole promise. Then the single file, top to bottom. Then try, one at a
time:

1. Follow one character: type a letter and trace it from the text field
   to a black module in the corner of the finished code.
2. Find the error correction level where the code is generated, lower
   it, and test with your largest logo: at what point does the code stop
   scanning? You have found the budget, by spending it.
3. Find where the logo's frame is drawn, and why the code needs that
   clean border around the picture to stay readable.
4. Find the save road: which system collection the bitmap enters, and
   why no storage permission was needed to put it there.

Every statement must be understood. That is the exercise.

## License

QrMaker's own code: GNU GPL v2 — see `LICENSE`.
The ZXing core library in `libs/` is Apache License 2.0, © The ZXing
Project.

Developed by Bain Amigo. Built on a phone, with Termux and the Android
SDK command-line tools — no desktop, no IDE.
