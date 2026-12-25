# Installieren

[English](#install)

1. Auf dem Gerät die neueste Datei `Zapp-<Version>.apk` von der [Release-Seite](https://github.com/YONN2222/zapp-next-android/releases/latest) laden.
2. Die Datei öffnen. Android fragt beim ersten Mal, ob der Browser Apps installieren darf: erlauben und zurückgehen.
3. „Installieren“ antippen. Die Erlaubnis für den Browser kannst du danach wieder ausschalten.

**Android TV:** Die APK auf einen USB-Stick kopieren und mit einem Dateimanager öffnen, oder `adb install Zapp-<Version>.apk`.

**Updates:** [Obtainium](https://github.com/ImranR98/Obtainium) installieren, „App hinzufügen“ wählen und `https://github.com/YONN2222/zapp-next-android` eintragen. Obtainium meldet neue Versionen und installiert sie. Ohne Obtainium einfach die neue APK über die alte installieren, deine Daten bleiben erhalten.

**Echtheit prüfen:** Neben jeder APK liegt eine Datei mit der SHA-256-Prüfsumme. Den Fingerabdruck des Zertifikats zeigt `apksigner verify --print-certs Zapp-<Version>.apk`. Er ist bei jeder Version derselbe, sonst lehnt Android das Update ab.

**Entwickler-Verifizierung von Google:** Google führt für zertifizierte Android-Geräte eine Prüfung der Entwickler ein. Seit dem 30. September 2026 gilt sie in Brasilien, Indonesien, Singapur und Thailand für Apps aus teilnehmenden Stores, 2027 soll sie weltweit kommen. Für Apps nicht verifizierter Entwickler gibt es dann einen erweiterten Ablauf. Den aktuellen Stand nennt [Google](https://developer.android.com/developer-verification) (geprüft am 24. Dezember 2026).

## Install

1. Download the latest `Zapp-<version>.apk` from the [release page](https://github.com/YONN2222/zapp-next-android/releases/latest) on your device.
2. Open the file. The first time, Android asks whether the browser may install apps: allow it and go back.
3. Tap "Install". You can take the permission away from the browser afterwards.

**Android TV:** copy the APK to a USB stick and open it with a file manager, or use `adb install Zapp-<version>.apk`.

**Updates:** add `https://github.com/YONN2222/zapp-next-android` to [Obtainium](https://github.com/ImranR98/Obtainium), or install the new APK over the old one. Your data is kept.

**Check the file:** every APK has a file with its SHA-256 checksum next to it. `apksigner verify --print-certs Zapp-<version>.apk` shows the fingerprint of the certificate, which is the same for every version.

**Developer verification by Google:** on certified Android devices Google checks who made an app. It started on 30 September 2026 in Brazil, Indonesia, Singapore and Thailand for apps from participating stores and is planned worldwide for 2027. There will be an advanced way to install apps of developers who are not verified. See [Google](https://developer.android.com/developer-verification) for the current state (checked on 24 December 2026).
