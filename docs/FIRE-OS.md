# Fire OS: Besonderheiten, Grenzen und was auf dem Testgerät gemacht wurde

Getestet auf einem **Fire TV Stick 4K Max (2. Gen., AFTKRT)**, Fire OS 8.1.8.5 (Android 11, Build RS8185.3891N),
1,75 GB Arbeitsspeicher. Alles Folgende gilt für dieses Gerät; andere Geräte können abweichen.

## Wie der Launcher die Home-Taste bekommt

Fire OS ignoriert „Standard-Startbildschirm ändern“ (`cmd package set-home-activity` meldet Erfolg und
ändert nichts), und Amazons Launcher `com.amazon.tv.launcher` ist geschützt. Deshalb:

1. Ein **Bedienungshilfe-Dienst** („Guard“, `tv.dumbtv.home.Guard`) reagiert nur auf Fensterwechsel. Erscheint
   Amazons Startseite, legt er ein Deckfenster darüber und startet den eigenen Launcher.
2. `alarm_manager_constants` bekommt `min_futurity=0`. Android hält Aktivitätsstarts sonst nach HOME 5 s
   zurück, und Amazons Startseite blitzt kurz auf. Der Start läuft über einen Alarm, der davon ausgenommen ist.
3. Der Launcher steht auf der Akku-Ausnahmeliste (`dumpsys deviceidle whitelist`).

`scripts/switch-launcher.sh custom` setzt das, `amazon` nimmt den Guard wieder heraus. Amazons Launcher
bleibt die ganze Zeit installiert und aktiv.

Bekannt: Wird der Dienst sehr schnell hintereinander aus- und eingeschaltet, kann der Launcher-Prozess mit einer
`BadTokenException` in `Guard.onServiceConnected` einmal neu starten. Im normalen Betrieb tritt das nicht auf.

## Fire OS 8: der eigene Ordner der App ist für adb gesperrt

Auf Android 11 sind `/sdcard/Android/data/<app>` für `adb` weder lesbar noch beschreibbar. Der Medienordner
`/sdcard/Android/media/<app>` schon. Der Launcher liest deshalb `home.conf`, `captions.txt` und die Bilder
von dort.

## Zeitzone

Das Testgerät hatte keine Zeitzone gesetzt (`persist.sys.timezone = GMT`, automatische Erkennung aus) und zeigte
Weltzeit. Behoben mit `adb shell cmd alarm set-timezone Europe/Berlin`. Zurück: `... set-timezone GMT`.

## Was nicht geht

- **„Weiterschauen“ mit Serienbild:** Die Standard-Schnittstelle „Watch Next“ (`content://android.media.tv/watch_next_program`)
  ist auf dem Gerät leer, Netflix, Prime und Co. melden dort auf Fire OS nichts. Amazons eigene Anbindung
  (`com.amazon.mediabrowse`, `com.amazon.tv.subscription`) ist für Apps nicht erreichbar, und deren
  `READ_EPG_DATA`-Berechtigung ist signaturgeschützt. Wer „Weiterschauen“ will, nutzt Amazons Startseite als
  Fallback (und lässt `com.amazon.media.recommendations` aktiviert).
- **TV-Eingänge umschalten:** Der Stick hat keine HDMI-Eingänge, nur einen HDMI-Ausgang (CEC an). Er kann den
  Eingang des Fernsehers nicht wechseln. Mit Netzwerksteuerung mancher TV-Hersteller wäre das theoretisch möglich,
  bräuchte aber eine Internet- bzw. Netzwerkberechtigung, die der Launcher bewusst nicht hat.
- **Werbung in Amazons Startseite entfernen:** Die gesponserten Reihen und Banner kommen aus dem Launcher selbst.
  Dafür gibt es kein abschaltbares Paket; dieser Launcher ersetzt sie.
- **Werbung in Apps entfernen** (z. B. Netflix mit Werbe-Abo): nicht möglich, die Werbung ist Teil des Streams.

## Deaktivierte Amazon-Pakete

Nur mit `pm disable-user --user 0`, nie deinstalliert, in Runden zu höchstens fünf Paketen, nach jeder Runde
Test am TV (Home-Taste, Streaming-App, Fernbedienung), danach Neustart-Test. Die 28 Pakete stehen mit Zweck in
[`data/packages-disable.txt`](../data/packages-disable.txt). `scripts/debloat.sh` führt das aus,
`scripts/restore-packages.sh` kehrt es um.

**Bewusst nicht angefasst:** alles in [`data/never-disable.txt`](../data/never-disable.txt) (Launcher,
Einstellungen, Eingaben, Fernbedienung, Appstore, WebView, Konten, Bluetooth ...), die von Amazon
geschützten Pakete (`com.amazon.device.metrics`, `crashmanager`, `ftvads.deeplinking`, `tv.csapp`,
`software.ota`, `software.ota.override`), die Update-Hilfen (`forcedotaupdater.v2`, `easyupgrade`), Alexa und
alle Apps. `com.amazon.media.recommendations` blieb aktiv, weil ohne es „Weiterschauen“ auf Amazons Startseite fehlt.

Zwei deaktivierte Pakete (`neo.minerva.logcat`, `device_remote_config_sync_service`) laufen als Prozess
trotzdem weiter, weil Amazon sie am Leben hält. Ohne App-Ops und Netzwerksperren (bewusst nicht benutzt) lassen
sie sich nicht stilllegen.

## Eingesparter Speicher

Direkt nach dem Start meldete das Gerät vor den Änderungen etwa 36 bis 366 MB frei, danach rund 525 MB von 1,75 GB.
Das sind Momentaufnahmen und keine Messreihe.
