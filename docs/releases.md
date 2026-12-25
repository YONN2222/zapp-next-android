# Eigene Releases

Der Workflow [`release.yml`](../.github/workflows/release.yml) läuft nur für ein Tag wie `v2.0.0`, das zur `versionName` passt. Er testet, baut, signiert, prüft die Signatur und legt einen Entwurf auf der Release-Seite an. Der Text dazu kommt aus `fastlane/metadata/android/<Sprache>/changelogs/<versionCode>.txt`. Veröffentlicht wird er von Hand.

Dafür braucht das Repository vier Secrets:

| Secret | Inhalt |
|---|---|
| `ANDROID_KEYSTORE_BASE64` | Keystore-Datei als Base64 |
| `ANDROID_KEYSTORE_PASSWORD` | Passwort des Keystores |
| `ANDROID_KEY_ALIAS` | Name des Schlüssels |
| `ANDROID_KEY_PASSWORD` | Passwort des Schlüssels |

Den Keystore einmal anlegen und gut sichern. Geht er verloren, können vorhandene Installationen nicht mehr aktualisiert werden:

```
keytool -genkeypair -v -keystore zapp.keystore -alias zapp -keyalg RSA -keysize 4096 -validity 10000
base64 -w0 zapp.keystore
```

Ohne diese Secrets baut `./gradlew assembleRelease` weiterhin, die APK ist dann nicht signiert.
