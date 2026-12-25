# Sprachen und Untertitel im Player

Stand: Dezember 2026. Dieses Dokument beschreibt Verhalten, Datenquellen und Regeln so, dass sich die Funktion ohne den Android-Code nachbauen lässt.

## Was der Nutzer sieht
- Der Player hat einen Knopf „Sprache und Untertitel“. Er öffnet ein Fenster mit zwei Listen: **Ton** und **Untertitel**.
- Eine Auswahl wirkt sofort. Die Position im Video bleibt erhalten.
- Womit ein Video beginnt, steht in den Einstellungen unter „Wiedergabe“: deutscher Ton oder Originalfassung, Untertitel automatisch, immer an oder aus.
- „Automatisch“ zeigt Untertitel nur, wenn die Systemeinstellung für Untertitel an ist, der Sender sie als erzwungen kennzeichnet (Übersetzung fremdsprachiger Stellen) oder die geöffnete ARTE-Fassung „mit Untertitel“ heißt.
- Eingeschaltete Untertitel bleiben an, wenn man die Tonfassung wechselt. Beim nächsten Video gelten wieder die Einstellungen.
- Gibt es keine Untertitel, steht das im Fenster.
- Heruntergeladene Videos haben nur eine Tonfassung. Untertitel gibt es, wenn sie im gespeicherten Stream stecken.

## Woher die Sprachen kommen
MediathekView liefert pro Eintrag nur ein Video und höchstens einen Untertitel. Weitere Sprachen findet die App über `url_website` des Eintrags:

| Host von `url_website` | Quelle | Aufbau |
|---|---|---|
| `ardmediathek.de` (auch WDR, NDR, SWR, BR, MDR, HR, RBB, SR, ONE, phoenix, funk, tagesschau24 ...) | ARD-Schnittstelle | eigene Videodateien pro Fassung |
| `arte.tv` | ARTE-Schnittstelle | ein HLS-Stream mit allen Spuren |
| `srf.ch` | MediathekView-Suche, sonst HLS-Hauptstream | eigener Eintrag oder Spuren im Stream |
| alle anderen (ZDF, ZDFneo, ZDFinfo, ZDF-tivi, 3sat, KiKA, ORF, DW ...) | MediathekView-Suche | ein eigener Eintrag pro Fassung |
| Livestreams | HLS-Stream des Senders | Spuren stecken im Stream |

Das Video startet sofort, die Suche läuft nebenher. Schlägt sie fehl, läuft das Video ohne Auswahl weiter. ARD und ARTE dokumentieren ihre Schnittstellen nicht offiziell, sie können sich also jederzeit ändern.

### ARD
`GET https://api.ardmediathek.de/page-gateway/pages/ard/item/{id}?embedded=true&mcV6=true`

`{id}` ist der letzte Pfadteil von `url_website`. Gebraucht wird das erste Widget mit `mediaCollection.embedded` (gekürzt):

```json
{
  "streams": [{
    "kind": "main",
    "media": [{
      "url": "https://.../originalversion_1920x1080-50p-5000kbit.mp4",
      "mimeType": "video/mp4",
      "maxVResolutionPx": 1080,
      "audios": [{ "kind": "standard", "languageCode": "eng" }]
    }]
  }],
  "subtitles": [{
    "kind": "normal",
    "languageCode": "deu",
    "sources": [
      { "kind": "ebutt", "url": "https://..." },
      { "kind": "webvtt", "url": "https://....vtt" }
    ]
  }]
}
```

Regeln:
1. Nur `video/mp4` verwenden.
2. Dateien nach Stream-Art, Ton-Art und Sprache gruppieren. Jede Gruppe ist eine Fassung.
3. Qualitäten zuordnen: hoch = größte Auflösung, mittel = größte bis 720p, niedrig = kleinste ab 360p.
4. Die geöffnete Fassung ist die, in der `url_video` aus MediathekView vorkommt. Für sie gelten weiter die Adressen aus MediathekView.
5. Die Untertitel gelten für alle Fassungen.

| Wert | Anzeige |
|---|---|
| Stream `sign-language` | Gebärdensprache |
| Ton `audio-description` | Audiodeskription |
| Ton `speech-optimized` | Klare Sprache |
| Sprache `ov` | Originalversion |
| Untertitel `closed-captions` | für Hörgeschädigte |

Der Name besteht aus der Sprache und den Zusätzen in Klammern, zum Beispiel „Deutsch (Klare Sprache)“. Die Liste ist alphabetisch sortiert.

### ARTE
`GET https://api.arte.tv/api/player/v2/config/de/{id}`

`{id}` steht in `url_website` nach `/videos/`, zum Beispiel `120086-055-A`. Gebraucht wird `data.attributes.streams[0]`:

```json
{
  "url": "https://manifest-arte.akamaized.net/.../de/XQ+KS+CHEV1/120086-055-A.m3u8",
  "versions": [
    { "code": "VA", "audioLanguage": "de", "subtitleLanguage": "und" },
    { "code": "VOF-STA", "audioLanguage": "fr", "subtitleLanguage": "de" }
  ]
}
```

Regeln:
1. `url` ersetzt das Video aus MediathekView. Der Stream enthält alle Tonspuren und Untertitel mit fertigen Namen.
2. Die geöffnete Fassung ist die, deren `code` als Pfadteil in `url_video` vorkommt (`/VOF-STA/`). Ihre Sprachen sind die Startauswahl.
3. `und` und leere Werte bedeuten „unbekannt“ oder „keine“.

### Andere Sender
MediathekView führt jede Fassung als eigenen Eintrag, zum Beispiel „Magic Mike“, „Magic Mike (Englisch)“ und „Magic Mike (Audiodeskription)“.

Regeln:
1. Titel ohne die letzte Klammer beim selben Sender suchen. Die Suche liefert auch ähnlich benannte Sender (SR und SRF), diese aussortieren.
2. Nur Einträge behalten, die dieselbe `url_website` **oder** exakt dieselbe `duration` haben. KiKA hat für jede Fassung eine eigene Webseite, die Länge ist aber gleich.
3. Der kürzeste Titel, mit dem der geöffnete Titel beginnt, ist die Standardfassung.
4. Dazu gehören alle Einträge mit dem Titel `Standardtitel (...)`. Der Text in der Klammer ist der Name der Fassung, `AD` heißt Audiodeskription.
5. Oft hat nur die Standardfassung Untertitel. Fassungen mit derselben Länge bekommen sie mit.

Schritt 3 und 4 sind nötig, weil auf einer Nachrichtenseite mehrere verschiedene Videos liegen können.

### SRF
Zuerst gelten die Regeln für andere Sender. Gibt es dort nur eine Fassung, enthält eventuell der Hauptstream weitere Sprachen:
1. In `url_video` den letzten Teil `/index-....m3u8` durch `/master.m3u8` ersetzen und die Datei laden.
2. Nur wechseln, wenn sie mindestens zwei verschiedene `LANGUAGE`-Werte bei `TYPE=AUDIO` enthält.

Die Prüfung ist nötig: In der Stichprobe fehlte der Hauptstream bei 45 von 238 Sendungen.

## Bedienelemente ausblenden
Titel, Knöpfe und Fortschrittsbalken verschwinden 3 Sekunden nach der letzten Eingabe. Das gilt beim Abspielen, in der Pause und am Ende des Videos, auf dem Handy und am TV. Der Wert steht in `player/ui/PlayerScreenState.kt`.

## Aufbau auf Android
Alle Pfade liegen unter `app/src/main/java/com/yonn2222/zapp/`.

| Datei | Aufgabe |
|---|---|
| `player/versions/VideoVersionRepository.kt` | findet die Fassungen, enthält alle Regeln von oben |
| `player/versions/api/` | Schnittstellen von ARD und ARTE |
| `player/Player.kt` | lädt die gewählte Fassung, liefert die Listen für das Fenster |
| `player/TrackOption.kt` | liest und wählt Spuren innerhalb eines Streams |
| `player/PlayerLanguages.kt` | verbindet Fassungen und Spuren, merkt die Auswahl für das laufende Video |
| `player/TrackNames.kt` | benennt die Spuren |
| `player/ui/LanguagePanel.kt` | Fenster für Handy und TV |

Die Regeln prüft `VideoVersionRepositoryTest`.

## Bekannte Grenzen
- In der Stichprobe vom Dezember 2026 (165 ARD-Einträge) gab es bei der ARD nur deutsche Untertitel. Mehrere Untertitelsprachen hatte nur ARTE. Liefert die ARD weitere, erscheinen sie automatisch.
- Bei ZDF, 3sat und KiKA findet die App nur, was MediathekView führt. Eine Untertitelsprache außer Deutsch gibt es dort nicht. Die eigene Schnittstelle des ZDF verlangt einen Zugangsschlüssel.
- ORF hatte in der Stichprobe (102 Sendungen) nie eine zweite Tonspur, DW und tagesschau24 hatten weder weitere Fassungen noch Untertitel. Dort zeigt das Fenster nur, was es gibt.
- Die Auswahl wird nicht für das nächste Video gemerkt.
