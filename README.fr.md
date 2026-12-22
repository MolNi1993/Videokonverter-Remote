<p align="center">
  <img src="docs/icon.png" width="112" alt="Icône de l’application Videokonverter Remote">
</p>

<h1 align="center">Videokonverter Remote</h1>

<p align="center">
  <b>Convertir des vidéos sur le PC depuis un téléphone Android et récupérer les fichiers terminés</b><br>
  partage depuis toute application · choix du format, du codec et de la qualité · vidéos des dossiers du PC · lecture et enregistrement des résultats · Wi-Fi et Tailscale · 11 langues · sans cloud
</p>

<p align="center">
  <a href="LICENSE"><img alt="Licence : Apache-2.0" src="https://img.shields.io/badge/License-Apache--2.0-blue"></a>
  <img alt="Android 10+" src="https://img.shields.io/badge/Android-10%2B-3DDC84">
  <a href="../../releases/latest"><img alt="Version 1.0" src="https://img.shields.io/badge/Version-1.0-success"></a>
  <img alt="Internet : uniquement votre PC" src="https://img.shields.io/badge/Internet-your%20own%20PC%20only-lightgrey">
</p>

<p align="center">
  <a href="README.md">English</a> ·
  <b>Français</b> ·
  <a href="README.de.md">Deutsch</a> ·
  <a href="README.ru.md">Русский</a> ·
  <a href="README.zh.md">中文</a> ·
  <a href="README.hi.md">हिन्दी</a>
</p>

---

Cette application est la télécommande de [Videokonverter](https://github.com/MolNi1993/Videokonverter/blob/main/README.fr.md), le convertisseur vidéo et audio pour Windows 11. Le PC fait le travail avec sa carte graphique ou son processeur ; le téléphone envoie les vidéos, montre l’avancement et récupère les résultats. Il n’y a ni cloud ni compte : le téléphone communique directement avec votre PC.

**Téléchargement :** l’APK se trouve sur la [page des versions](../../releases/latest). Nécessite Android 10 ou plus récent et [Videokonverter 8.0 ou plus récent](https://github.com/MolNi1993/Videokonverter/releases/latest) sur un PC Windows 11.

## Captures d’écran

| Association par code QR | Envoyer une vidéo | Choisir le format | Tâches sur le PC |
|---|---|---|---|
| ![Association par code QR](docs/screenshots/fr/01-pair.png) | ![Envoyer une vidéo](docs/screenshots/fr/02-send.png) | ![Choisir le format](docs/screenshots/fr/03-format.png) | ![Tâches sur le PC](docs/screenshots/fr/04-jobs.png) |

| Vidéos des dossiers du PC | Fichiers terminés | Lecture depuis le PC | Paramètres |
|---|---|---|---|
| ![Vidéos des dossiers du PC](docs/screenshots/fr/05-pc-folders.png) | ![Fichiers terminés](docs/screenshots/fr/06-results.png) | ![Lecture depuis le PC](docs/screenshots/fr/07-player.png) | ![Paramètres](docs/screenshots/fr/08-settings.png) |

<sub>Les vidéos des captures sont dessinées et les données réseau sont fictives.</sub>

## Fonctionnalités

- **Envoyer :** partager des vidéos et fichiers audio depuis la galerie ou toute autre application, ou les choisir dans l’application. Les fichiers choisis dans l’application sont lus directement, sans copie temporaire sur le téléphone
- **Format cible pour chaque fichier :** préréglages du PC ou choix personnel du format de fichier, du codec, de la qualité ou du débit, de la résolution, de la fréquence d’images, du GPU ou du CPU et de l’audio
- **Vidéos sur le PC :** parcourir les dossiers partagés avec des vignettes et convertir des fichiers ou des dossiers entiers sans les déplacer
- **Piloter :** démarrer, mettre en pause, reprendre, annuler et réordonner les tâches, réessayer ou convertir de nouveau avec d’autres réglages ; avancement et temps restant, aussi en notification
- **En déplacement :** les transferts interrompus reprennent là où ils se sont arrêtés, dans les deux sens. Si le PC est injoignable, l’application attend et envoie plus tard
- **Résultats :** lire les fichiers terminés directement depuis le PC, les enregistrer dans `Movies/Videokonverter` ou `Music/Videokonverter`, ou les partager
- **Paramètres du PC :** format cible, nombre de tâches simultanées, fichiers existants et action une fois tout terminé
- **11 langues :** anglais, allemand, mandarin, hindi, espagnol, français, arabe, bengali, portugais, russe et ourdou, à choisir au premier démarrage ; thème clair et sombre

## Connexion

| Voie | Quand | Prérequis |
|---|---|---|
| Wi-Fi | téléphone et PC sur le même réseau | aucun |
| Tailscale | en déplacement, sans ouvrir de port sur le routeur | [Tailscale](https://tailscale.com) sur le téléphone et le PC, même compte |

1. Sur le PC, dans Videokonverter, ouvrir *Accès à distance* à gauche, cocher *Activer l’accès à distance* et choisir *Afficher le code QR*.
2. Si le pare-feu Windows bloque l’accès, utiliser le bouton de la même page.
3. Dans l’application, toucher *Scanner le code QR*. Une seule fois suffit.

L’application vérifie toutes les adresses connues en même temps, préfère le Wi-Fi et change de voie d’elle-même quand le réseau change.

## Confidentialité et sécurité

- L’application ne contacte que le PC associé. Pas de publicité, pas d’analyse, pas de services tiers.
- La connexion est chiffrée (TLS). L’application n’accepte que le certificat dont l’empreinte figurait dans le code QR.
- Le code à usage unique du code QR est valable cinq minutes et pour une seule association. Chaque téléphone reçoit sa propre clé d’accès, que l’on peut supprimer à tout moment sur le PC.
- Le PC ne montre au téléphone que les dossiers que vous y partagez. Les originaux ne sont jamais modifiés ni supprimés.
- Le PC supprime les vidéos reçues dès que leur tâche est retirée de la liste, au plus tard un jour après la conversion ou au prochain démarrage de Videokonverter. Les fichiers convertis sont conservés.
- Supprimer l’association ne touche pas aux fichiers enregistrés sur le téléphone.
- L’appareil photo sert uniquement à scanner le code QR ; on peut aussi coller le code.

Détails techniques de l’interface (en anglais) : [Remote access](https://github.com/MolNi1993/Videokonverter/blob/main/docs/REMOTE-ACCESS.md) dans le dépôt de Videokonverter.

## Compiler depuis les sources

Prérequis : JDK 17 ou plus récent et le SDK Android (plateforme 37).

```
./gradlew :app:assembleGithubRelease
./gradlew :app:testGithubDebugUnitTest
```

Sans fichier `signing/signing.properties`, l’APK reste non signé. Les scripts de `tests/` pilotent l’APK terminé sur un appareil ou un émulateur face au vrai programme et nécessitent Node.js 22 ou plus récent ; `languages_test.js` parcourt les 11 langues et réalise les captures ci-dessus.

## Structure du projet

```
app/src/main/java/app/videokonverterremote/
  data/      PC associé, état, réglages enregistrés
  net/       connexion chiffrée, choix de la voie, transferts
  service/   notification pendant les transferts et conversions
  ui/        interface (Jetpack Compose)
app/src/main/res/values*/   textes en 11 langues
app/src/test/               tests unitaires
tests/                      tests de l’APK terminé et du programme Windows installé
```

## Licence

[Apache License 2.0](LICENSE). Les bibliothèques utilisées sont listées dans [`THIRD_PARTY_LICENSES.md`](THIRD_PARTY_LICENSES.md). Le programme Windows [Videokonverter](https://github.com/MolNi1993/Videokonverter/blob/main/README.fr.md) est un projet distinct sous GPL-3.0-or-later.

## Limitations connues

- Le PC doit être allumé et actif, et Videokonverter doit être lancé, au besoin dans la zone de notification. L’application ne peut pas réveiller le PC.
- Un autre VPN sur le téléphone ou le PC peut bloquer la connexion. Android n’autorise qu’un seul VPN actif à la fois.
- L’application ne convertit rien elle-même. La lecture directe d’un fichier terminé dépend des codecs du téléphone ; le téléchargement fonctionne toujours.
- Seuls les fichiers convertis pendant que l’accès à distance était activé apparaissent sous *Terminé*.
