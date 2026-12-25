# Selbst bauen

JDK 17 oder 21 und das Android SDK genügen:

```
./gradlew assembleDebug lintDebug testDebugUnitTest -Pci
```

Umgebungsvariablen beim Bauen, auf GitHub als Repository-Variablen (Settings, Secrets and variables, Actions, Variables):

| Variable | Bedeutung |
|---|---|
| `ZAPP_DOWNLOADS` | Leer oder `true`: Downloads sind an. `false`: alle Download-Knöpfe, -Listen und -Einstellungen fehlen. Alles andere bricht den Build ab |
| `ZAPP_CAST` | Leer oder `true`: Übertragen auf Fernseher mit Google Cast. `false`: die App enthält keine Bibliothek von Google, zum Beispiel für F-Droid, und der Knopf fehlt. Alles andere bricht den Build ab |

Alle Variablen auf dieser Seite gibt es auch als Gradle-Eigenschaft mit demselben Namen, zum Beispiel für F-Droid. Ist beides gesetzt, gilt die Umgebungsvariable:

```
./gradlew assembleRelease -PZAPP_CAST=false
```

## Nutzungszahlen

Ohne weitere Angaben zählt und sendet die App nichts. Wer eigene Zahlen möchte, setzt beim Bauen zwei Umgebungsvariablen, auf GitHub wie oben als Repository-Variablen:

| Variable | Bedeutung |
|---|---|
| `ZAPP_ANALYTICS_URL` | Adresse eines [Umami](https://umami.is)-Servers mit `https://` und ohne Schrägstrich am Ende |
| `ZAPP_ANALYTICS_ID` | ID der Website in Umami |

Die App fragt dann beim ersten Start, ob sie zählen darf, und sendet erst nach der Zustimmung. Titel, Sender, Suchtexte und Kennungen sind nie dabei.
