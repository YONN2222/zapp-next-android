# Datenschutz

[English](#privacy)

Es gibt kein Konto und keine Werbung. Verlauf, Merkliste, Profile und Statistik bleiben auf dem Gerät, außer du richtest den [Abgleich](#abgleich) mit deiner eigenen Cloud ein. Beim Benutzen sehen folgende Server wie bei jeder Internetseite deine IP-Adresse:

- Die Mediatheken und Live-Streams der Sender, die du eingeschaltet hast, und [MediathekViewWeb](https://mediathekviewweb.de/) für die klassische Suche. Hat ein Video beim Sender keine Datei zum Herunterladen, sucht die App seinen Titel bei anderen Sendern und bei MediathekViewWeb.
- ARTE, höchstens einmal pro Stunde und auch, wenn du ARTE ausgeschaltet hast: Eine Antwort von dort nennt das Land deiner IP-Adresse, damit die App im Ausland gesperrte Folgen überspringen kann. Mit dem Programm von ARTE hat das nichts zu tun.
- **Google, nur wenn du überträgst.** Der Knopf ist nur da, wenn auf dem Gerät die Google-Play-Dienste laufen. Erst wenn du ihn antippst, startet die Bibliothek von Google Cast. Sie sendet dann an Google, dass nach Geräten gesucht und eine Verbindung auf- oder abgebaut wurde, dazu Angaben zum Smartphone, zur App und zur Version der Bibliothek. Google wertet das nach eigenen Angaben nur zusammengefasst aus, abschalten lässt es sich nicht ([Angaben von Google](https://developers.google.com/cast/docs/android_sender/data_disclosure)). Der Fernseher bekommt Titel, Adresse und Untertitel des Videos und lädt es selbst beim Sender.

Wenn du die Sicherung von Android eingeschaltet hast, legt sie die Einstellungen in deinem Google-Konto ab, dazu gehören auch die Namen der Profile, verfolgte Serien und Erinnerungen. Verlauf, Merkliste und Statistik sind nie dabei. Ziehst du direkt von Gerät zu Gerät um, kommen sie ab Android 9 mit. Die PIN des Kinderprofils wird nie kopiert. Für alles andere gibt es in den Einstellungen die Sicherung: eine Datei, die du selbst speicherst und die auch Zapp Next auf dem iPhone liest.

Nutzungszahlen zählt die App nur, wenn sie [so gebaut wurde](bauen.md#nutzungszahlen) und du zugestimmt hast.

### Abgleich

In den Einstellungen unter „Sicherung und Abgleich“ kannst du die App mit deiner Nextcloud oder einem anderen WebDAV-Server verbinden. Dann liegt dort die Datei `Zapp Next/zapp-next-sync.json` mit Profilen, Merkliste, Sammlungen, Fortschritt, Verlauf, verfolgten Serien und eigenen Reihen, und alle verbundenen Geräte zeigen dasselbe. Einen Server von uns gibt es dafür nicht. Die Datei ist nicht verschlüsselt: Wer deine Cloud lesen kann, kann auch deinen Verlauf lesen. Gelöschtes bleibt dauerhaft als gelöscht in der Datei vermerkt, damit es auf keinem Gerät zurückkommt. Die App verbindet sich nur mit gültigem Zertifikat, und das App-Passwort liegt verschlüsselt auf dem Gerät.

## Privacy

There is no account and there are no ads. History, watchlist, profiles and statistics stay on the device, unless you set up the [sync](#sync) with your own cloud. While you use the app, these servers see your IP address, as with every website:

- The Mediatheken and live streams of the broadcasters you have switched on, and [MediathekViewWeb](https://mediathekviewweb.de/) for the classic search. If a broadcaster has no file of a video to download, the app looks for its title at other broadcasters and at MediathekViewWeb.
- ARTE, at most once per hour and also if you have switched ARTE off: one of its answers names the country of your IP address, so the app can skip episodes that are blocked abroad. This has nothing to do with the programme of ARTE.
- **Google, only if you cast.** The button is only there if the device has Google Play services. The library of Google Cast does not start before you tap it. Then it tells Google that devices were searched and connections opened or closed, together with details of the phone, the app and the version of the library. Google says it only uses this in aggregate form, and it can not be switched off ([details by Google](https://developers.google.com/cast/docs/android_sender/data_disclosure)). The TV gets the title, address and subtitles of the video and loads it from the broadcaster itself.

If you have switched on the backup of Android, it keeps the settings in your Google account, including the names of the profiles, followed series and reminders. History, watchlist and statistics are never part of it. If you move directly from device to device, they come along from Android 9 on. The PIN of the kids profile is never copied. For everything else there is the backup in the settings: a file you save yourself, Zapp Next on the iPhone reads it too.

The app only counts its usage if it was [built that way](bauen.md#nutzungszahlen) and you have agreed.

### Sync

In the settings under "Backup and sync" you can connect the app to your Nextcloud or another WebDAV server. Then the file `Zapp Next/zapp-next-sync.json` is kept there with profiles, watchlist, collections, progress, history, followed series and own rows, and all connected devices show the same. There is no server of ours. The file is not encrypted: whoever can read your cloud can also read your history. What you delete stays marked as deleted in the file for good, so it does not come back on any device. The app only connects with a valid certificate, and the app password is stored encrypted on the device.
