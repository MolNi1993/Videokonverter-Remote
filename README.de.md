<p align="center">
  <img src="docs/icon.png" width="112" alt="App-Symbol von Videokonverter Remote">
</p>

<h1 align="center">Videokonverter Remote</h1>

<p align="center">
  <b>Videos vom Android-Handy aus auf dem PC konvertieren und die fertigen Dateien zurückholen</b><br>
  aus jeder App teilen · Format, Codec und Qualität wählen · Videos in PC-Ordnern · Ergebnisse abspielen und speichern · WLAN und Tailscale · 11 Sprachen · keine Cloud
</p>

<p align="center">
  <a href="LICENSE"><img alt="Lizenz: Apache-2.0" src="https://img.shields.io/badge/License-Apache--2.0-blue"></a>
  <img alt="Android 10+" src="https://img.shields.io/badge/Android-10%2B-3DDC84">
  <a href="../../releases/latest"><img alt="Version 1.0" src="https://img.shields.io/badge/Version-1.0-success"></a>
  <img alt="Internet: nur der eigene PC" src="https://img.shields.io/badge/Internet-your%20own%20PC%20only-lightgrey">
</p>

<p align="center">
  <a href="README.md">English</a> ·
  <a href="README.fr.md">Français</a> ·
  <b>Deutsch</b> ·
  <a href="README.ru.md">Русский</a> ·
  <a href="README.zh.md">中文</a> ·
  <a href="README.hi.md">हिन्दी</a>
</p>

---

Diese App ist die Fernbedienung für [Videokonverter](https://github.com/MolNi1993/Videokonverter/blob/main/README.de.md), den Video- und Audiokonverter für Windows 11. Der PC erledigt die Arbeit mit seiner Grafikkarte oder dem Prozessor; das Handy sendet die Videos, zeigt den Fortschritt und holt die Ergebnisse zurück. Es gibt keine Cloud und kein Konto: Das Handy spricht direkt mit dem eigenen PC.

**Download:** Die APK liegt auf der [Releases-Seite](../../releases/latest). Voraussetzung: Android 10 oder neuer und [Videokonverter 8.0 oder neuer](https://github.com/MolNi1993/Videokonverter/releases/latest) auf einem PC mit Windows 11.

## Screenshots

| Koppeln per QR-Code | Ein Video senden | Format wählen | Aufträge auf dem PC |
|---|---|---|---|
| ![Koppeln per QR-Code](docs/screenshots/de/01-pair.png) | ![Ein Video senden](docs/screenshots/de/02-send.png) | ![Format wählen](docs/screenshots/de/03-format.png) | ![Aufträge auf dem PC](docs/screenshots/de/04-jobs.png) |

| Videos in PC-Ordnern | Fertige Dateien | Vom PC abspielen | Einstellungen |
|---|---|---|---|
| ![Videos in PC-Ordnern](docs/screenshots/de/05-pc-folders.png) | ![Fertige Dateien](docs/screenshots/de/06-results.png) | ![Vom PC abspielen](docs/screenshots/de/07-player.png) | ![Einstellungen](docs/screenshots/de/08-settings.png) |

<sub>Die Videos auf den Bildern sind gezeichnet, die Netzwerkangaben erfunden.</sub>

## Funktionen

- **Senden:** Videos und Audiodateien aus der Galerie oder jeder anderen App teilen oder in der App auswählen. In der App gewählte Dateien werden direkt gelesen, ohne Zwischenkopie auf dem Handy
- **Zielformat je Datei:** Vorlagen des PCs oder eigene Wahl von Dateiformat, Codec, Qualität oder Bitrate, Auflösung, Bildrate, GPU oder CPU und Ton
- **Videos auf dem PC:** freigegebene Ordner mit Vorschaubildern durchsehen und Dateien oder ganze Ordner konvertieren, ohne sie zu verschieben
- **Steuern:** Aufträge starten, pausieren, fortsetzen, abbrechen und umordnen, erneut versuchen oder mit anderen Einstellungen wiederholen; Fortschritt und Restzeit, auch als Benachrichtigung
- **Unterwegs:** Abgebrochene Übertragungen laufen in beide Richtungen an derselben Stelle weiter. Ist der PC nicht erreichbar, wartet die App und sendet später
- **Ergebnisse:** fertige Dateien direkt vom PC abspielen, in `Movies/Videokonverter` oder `Music/Videokonverter` speichern oder teilen
- **Einstellungen des PCs:** Zielformat, Zahl der gleichzeitigen Aufträge, Umgang mit vorhandenen Dateien und was passiert, wenn alles fertig ist
- **11 Sprachen:** Englisch, Deutsch, Mandarin, Hindi, Spanisch, Französisch, Arabisch, Bengali, Portugiesisch, Russisch und Urdu, wählbar beim ersten Start; helles und dunkles Design

## Verbinden

| Weg | Wann | Voraussetzung |
|---|---|---|
| WLAN | Handy und PC im selben Netz | keine |
| Tailscale | unterwegs, ohne Portfreigabe im Router | [Tailscale](https://tailscale.com) auf Handy und PC, gleiches Konto |

1. Am PC in Videokonverter links *Fernzugriff* öffnen, *Fernzugriff einschalten* anhaken und *QR-Code anzeigen* wählen.
2. Blockiert die Windows-Firewall den Zugriff, hilft die Schaltfläche auf derselben Seite.
3. In der App auf *QR-Code scannen* tippen. Das ist nur einmal nötig.

Die App prüft alle bekannten Adressen gleichzeitig, bevorzugt WLAN und wechselt bei Netzänderungen selbst.

## Datenschutz und Sicherheit

- Die App verbindet sich nur mit dem gekoppelten PC. Keine Werbung, keine Analyse, keine Dienste von Dritten.
- Die Verbindung ist verschlüsselt (TLS). Die App akzeptiert nur das Zertifikat, dessen Fingerabdruck im QR-Code stand.
- Der Einmalcode im QR-Code gilt fünf Minuten und für eine Kopplung. Jedes Handy bekommt einen eigenen Zugangsschlüssel, der sich am PC jederzeit entfernen lässt.
- Der PC zeigt dem Handy nur die dort freigegebenen Ordner. Originale werden nie verändert oder gelöscht.
- Der PC löscht empfangene Videos, sobald ihr Auftrag aus der Liste entfernt wird, spätestens einen Tag nach dem Konvertieren oder beim nächsten Start von Videokonverter. Die konvertierten Dateien bleiben.
- Das Aufheben der Kopplung lässt auf dem Handy gespeicherte Dateien unberührt.
- Die Kamera dient nur zum Scannen des QR-Codes; der Code lässt sich auch einfügen.

Technische Details der Schnittstelle: [Fernzugriff](https://github.com/MolNi1993/Videokonverter/blob/main/docs/FERNZUGRIFF.md) im Repository von Videokonverter.

## Aus dem Quellcode bauen

Voraussetzungen: JDK 17 oder neuer und das Android SDK (Plattform 37).

```
./gradlew :app:assembleGithubRelease
./gradlew :app:testGithubDebugUnitTest
```

Ohne die Datei `signing/signing.properties` bleibt die APK unsigniert. Die Skripte in `tests/` bedienen die fertige APK auf einem Gerät oder Emulator gegen das echte Programm und brauchen Node.js 22 oder neuer; `languages_test.js` geht alle 11 Sprachen durch und macht die Bilder oben.

## Aufbau

```
app/src/main/java/app/videokonverterremote/
  data/      gekoppelter PC, Zustand, gespeicherte Einstellungen
  net/       verschlüsselte Verbindung, Wahl des Weges, Übertragungen
  service/   Benachrichtigung während Übertragung und Konvertierung
  ui/        Oberfläche (Jetpack Compose)
app/src/main/res/values*/   Texte in 11 Sprachen
app/src/test/               Unit-Tests
tests/                      Tests der fertigen APK und des installierten Windows-Programms
```

## Lizenz

[Apache License 2.0](LICENSE). Die verwendeten Bibliotheken stehen in [`THIRD_PARTY_LICENSES.md`](THIRD_PARTY_LICENSES.md). Das Windows-Programm [Videokonverter](https://github.com/MolNi1993/Videokonverter/blob/main/README.de.md) ist ein eigenes Projekt unter GPL-3.0-or-later.

## Bekannte Einschränkungen

- Der PC muss eingeschaltet und wach sein, und Videokonverter muss laufen, auf Wunsch im Infobereich. Die App kann den PC nicht aufwecken.
- Ein weiteres VPN auf Handy oder PC kann die Verbindung blockieren. Android erlaubt nur ein aktives VPN gleichzeitig.
- Die App selbst konvertiert nichts. Ob sie eine fertige Datei direkt abspielen kann, hängt von den Codecs des Handys ab; Herunterladen geht immer.
- Unter *Fertig* erscheinen nur Dateien, die bei eingeschaltetem Fernzugriff konvertiert wurden.
