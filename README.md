<p align="center">
  <img src="docs/icon.png" width="112" alt="Videokonverter Remote app icon">
</p>

<h1 align="center">Videokonverter Remote</h1>

<p align="center">
  <b>Convert videos on your PC from your Android phone and get the finished files back</b><br>
  share from any app · choose format, codec and quality · videos in PC folders · play and save results · Wi-Fi and Tailscale · 11 languages · no cloud
</p>

<p align="center">
  <a href="LICENSE"><img alt="License: Apache-2.0" src="https://img.shields.io/badge/License-Apache--2.0-blue"></a>
  <img alt="Android 10+" src="https://img.shields.io/badge/Android-10%2B-3DDC84">
  <a href="../../releases/latest"><img alt="Version 1.0" src="https://img.shields.io/badge/Version-1.0-success"></a>
  <img alt="Internet: your own PC only" src="https://img.shields.io/badge/Internet-your%20own%20PC%20only-lightgrey">
</p>

<p align="center">
  <b>English</b> ·
  <a href="README.fr.md">Français</a> ·
  <a href="README.de.md">Deutsch</a> ·
  <a href="README.ru.md">Русский</a> ·
  <a href="README.zh.md">中文</a> ·
  <a href="README.hi.md">हिन्दी</a>
</p>

---

This app is the remote control for [Videokonverter](https://github.com/MolNi1993/Videokonverter), the video and audio converter for Windows 11. The PC does the work with its graphics card or processor; the phone sends the videos, shows the progress and brings the results back. There is no cloud and no account: the phone talks to your PC directly.

**Download:** the APK is on the [Releases page](../../releases/latest). Requires Android 10 or later and [Videokonverter 8.0 or later](https://github.com/MolNi1993/Videokonverter/releases/latest) on a Windows 11 PC.

## Screenshots

| Pairing by QR code | Sending a video | Choosing the format | Jobs on the PC |
|---|---|---|---|
| ![Pairing by QR code](docs/screenshots/en/01-pair.png) | ![Sending a video](docs/screenshots/en/02-send.png) | ![Choosing the format](docs/screenshots/en/03-format.png) | ![Jobs on the PC](docs/screenshots/en/04-jobs.png) |

| Videos in PC folders | Finished files | Playing from the PC | Settings |
|---|---|---|---|
| ![Videos in PC folders](docs/screenshots/en/05-pc-folders.png) | ![Finished files](docs/screenshots/en/06-results.png) | ![Playing from the PC](docs/screenshots/en/07-player.png) | ![Settings](docs/screenshots/en/08-settings.png) |

<sub>The videos in the pictures are drawn and the network details are invented.</sub>

## Features

- **Send:** share videos and audio files from the gallery or any other app, or pick them in the app. Files picked in the app are read directly, without a temporary copy on the phone
- **Target format for each file:** presets of the PC or your own choice of file format, codec, quality or bit rate, resolution, frame rate, GPU or CPU, and audio
- **Videos on the PC:** browse the folders you shared, with thumbnails, and convert files or whole folders without moving them
- **Control:** start, pause, resume, cancel and reorder jobs, try again or convert again with other settings; progress and remaining time, also as a notification
- **On the go:** interrupted transfers continue where they stopped, in both directions. If the PC cannot be reached, the app waits and sends later
- **Results:** play finished files straight from the PC, save them to `Movies/Videokonverter` or `Music/Videokonverter`, or share them
- **Settings of the PC:** target format, number of simultaneous jobs, existing files, and what happens when everything is finished
- **11 languages:** English, German, Mandarin Chinese, Hindi, Spanish, French, Arabic, Bengali, Portuguese, Russian and Urdu, chosen on first start; light and dark theme

## Connecting

| Route | When | Requirement |
|---|---|---|
| Wi-Fi | phone and PC in the same network | none |
| Tailscale | on the go, without opening a port in the router | [Tailscale](https://tailscale.com) on phone and PC, same account |

1. On the PC in Videokonverter, open *Remote access* on the left, tick *Turn on remote access* and choose *Show QR code*.
2. If Windows Firewall blocks access, use the button on the same page.
3. In the app, tap *Scan QR code*. This is needed only once.

The app checks all known addresses at the same time, prefers Wi-Fi and switches by itself when the network changes.

## Privacy and security

- The app contacts only the PC you paired. No advertising, no analytics, no third-party services.
- The connection is encrypted (TLS). The app accepts only the certificate whose fingerprint was in the QR code.
- The one-time code in the QR code is valid for five minutes and one pairing. Each phone gets its own access key, which can be removed on the PC at any time.
- The PC shows the phone only the folders you share there. Originals are never changed or deleted.
- The PC deletes received videos when you remove their job from the list, at the latest one day after the conversion or the next time Videokonverter starts. The converted files stay.
- Removing the pairing does not touch files saved on the phone.
- The camera is used only for scanning the QR code; pasting the code works too.

Technical details of the interface: [Remote access](https://github.com/MolNi1993/Videokonverter/blob/main/docs/REMOTE-ACCESS.md) in the Videokonverter repository.

## Building from source

Requires JDK 17 or later and the Android SDK (platform 37).

```
./gradlew :app:assembleGithubRelease
./gradlew :app:testGithubDebugUnitTest
```

Without a `signing/signing.properties` file the APK stays unsigned. The scripts in `tests/` operate the finished APK on a device or emulator against the real program and need Node.js 22 or later; `languages_test.js` goes through all 11 languages and takes the pictures above.

## Project structure

```
app/src/main/java/app/videokonverterremote/
  data/      paired PC, state, saved settings
  net/       encrypted connection, choice of route, transfers
  service/   notification during transfers and conversions
  ui/        user interface (Jetpack Compose)
app/src/main/res/values*/   texts in 11 languages
app/src/test/               unit tests
tests/                      tests of the finished APK and of the installed Windows program
```

## License

[Apache License 2.0](LICENSE). The libraries used are listed in [`THIRD_PARTY_LICENSES.md`](THIRD_PARTY_LICENSES.md). The Windows program [Videokonverter](https://github.com/MolNi1993/Videokonverter) is a separate project under GPL-3.0-or-later.

## Known limitations

- The PC has to be switched on and awake, and Videokonverter has to be running, in the notification area if you like. The app cannot wake up the PC.
- Another VPN on phone or PC can block the connection. Android allows only one active VPN at a time.
- The app itself does not convert anything. Whether it can play a finished file directly depends on the codecs of the phone; downloading always works.
- Only files converted while remote access was on appear under *Finished*.
