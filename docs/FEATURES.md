# Funktionen und Einstellungen

Alle Einstellungen stehen in einer Textdatei `home.conf` (`schlüssel=wert`). Am TV änderst du sie unter
**Optionen**. Auf Fire OS 8 kommt `adb` nicht an den eigenen Ordner der App; deshalb liest der Launcher
zusätzlich `/sdcard/Android/media/<APP_ID>/home.conf` und übernimmt sie **einmal** (spätere Änderungen am
TV bleiben erhalten).

## Bedienung

| Taste | Wirkung |
|---|---|
| OK | App öffnen |
| OK lange / Menü | Kachel: nach vorn, nach hinten, umbenennen, von der Startseite entfernen, App-Info |
| Hoch (aus der ersten Reihe) | Kopfzeile: Wechsel-Knopf (Kreispfeil), Alle Apps, Schnellmenü, Optionen, Einstellungen |
| Home-Taste lange | Amazons Schnellmenü (unverändert) |

**Alle Apps:** Raster mit allen Apps. OK öffnet, OK lange gedrückt fügt eine App der Startseite hinzu oder
entfernt sie (★ = auf der Startseite). Es passen höchstens 12 Apps auf die Startseite.

## Einstellungen (home.conf)

| Schlüssel | Werte | Bedeutung |
|---|---|---|
| `home.apps` | Paketnamen, durch Komma getrennt, max. 12 | Die Apps der Startseite in dieser Reihenfolge (Reihe 1 = erste 6) |
| `background` | `black`, `graphite`, `midnight`, `image`, `adaptive`, `adaptive-tint` | Hintergrund; `image` nutzt die Bilder im Ordner `wallpapers/` |
| `dim` | `0` `20` `40` `60` `80` | Abdunkelung des Bildes in Prozent (mit Verlauf nach unten) |
| `rotate` | `off`, `visit`, `hourly`, `daily`, `daytime` | Wann das Bild wechselt; `daytime` wählt nach Tageszeit (6–13 Uhr `morning`/`day`, 13–20 Uhr `afternoon`/`evening`, sonst `night`) |
| `theme` | `all`, `natur`, `weltall`, `tier`, `auto`, `kunst` | Nur Bilder mit diesem Wort im Dateinamen; gilt auch für den Ruhebildschirm |
| `drift` | `on`, `off` | Sehr langsamer Zoom mit leichter Fahrt (35 s hin, dann zurück). Aus bei abgeschalteten Systemanimationen |
| `tile_style` | `original`, `afterglow` | Aussehen der Kacheln |
| `labels` | `focus`, `always`, `never` | App-Namen unter den Kacheln (die große Namenszeile oben zeigt den Namen ohnehin) |
| `inputs` | `on`, `off` | Reihe mit TV-Eingängen (auf einem Stick sinnlos, daher `off`) |
| `ambient` | `off`, `1`, `3`, `5`, `10` | Ruhebildschirm nach so vielen Minuten ohne Taste |
| `accent` | `white` … `violet` oder `#RRGGBB` | Akzentfarbe (Fokus der Kopfzeilenknöpfe) |
| `clock` | `auto`, `24h`, `12h` | Uhrzeitformat |
| `lock` | `off`, `on` | Kindersicherung: blendet Optionen und Menüs aus (Menütaste 3 s halten bringt sie zurück) |
| `name.<paket>` | Text | Eigener Name für eine App |

## Hintergrundbilder

Pfad auf dem Gerät: `/sdcard/Android/media/<APP_ID>/wallpapers/`. Der Dateiname trägt zwei Wörter, die
der Launcher als ganze Wörter auswertet:

- **Tageszeit:** `morning`, `day`, `afternoon`, `evening`, `night`
- **Thema:** `natur`, `weltall`, `tier`, `auto`, `kunst`

Beispiel: `night_weltall_andromeda.jpg`. Das Format ist 1920×1080 (JPEG, PNG oder WebP); größere Bilder
werden beim Laden verkleinert. Die **Motivbeschreibung** unten rechts steht in `captions.txt` im selben
Ordner wie `home.conf` (`dateiname.jpg=Beschreibung`).

Der **Wechsel-Knopf** (Kreispfeil, erster Knopf der Kopfzeile) zeigt das nächste Bild des gewählten Themas.

## Ruhebildschirm

Läuft, solange die Startseite vorne ist. Die Bilder des gewählten Themas blenden im Wechsel über
(Haltezeit 15 s) und driften leicht; unten links stehen Uhr und Datum, unten rechts die Beschreibung.
Jede Taste beendet ihn, ohne etwas auszulösen. Im Schnellmenü startet „Ruhebildschirm“ ihn sofort.
Amazons eigener Bildschirmschoner startet unabhängig davon nach der Systemzeit.

## Schnellmenü

Zeigt Netzwerk (WLAN/LAN), freien Arbeitsspeicher, freien Speicherplatz und die Laufzeit.
**Speicher freigeben** beendet die Hintergrundprozesse der installierten Apps (`killBackgroundProcesses`);
Android beendet nur, was es entbehren kann, und meldet danach, wie viel frei wurde.

## VPN-Anzeige

Neben dem Datum erscheint „● VPN aktiv“, solange ein VPN verbunden ist (Android meldet nur, **ob**, nicht wohin).

## Einstellungen sichern

Optionen → „Einstellungen sichern“ schreibt alle Einstellungen nach
`/sdcard/Android/media/<APP_ID>/home-backup.conf`. „Einstellungen wiederherstellen“ liest sie zurück.
Per `adb pull` lässt sich die Datei auf den Rechner holen.

## Berechtigungen

| Berechtigung | Wofür |
|---|---|
| Bedienungshilfe-Dienst („Guard“) | Bemerkt, wenn Amazons Startseite erscheint, und legt diesen Launcher darüber. Er liest **keine** Bildschirminhalte (`canRetrieveWindowContent=false`), nur Fensterwechsel. |
| `ACCESS_NETWORK_STATE` | Netzwerk- und VPN-Anzeige |
| `KILL_BACKGROUND_PROCESSES` | „Speicher freigeben“ |
| (Fire OS 6) `PACKAGE_USAGE_STATS`, `REORDER_TASKS`, `RECEIVE_BOOT_COMPLETED` | Nur bis Android 8.1; auf Fire OS 7 und 8 unwirksam |
| **Keine** `INTERNET`-Berechtigung | Der Launcher kann keine Verbindung öffnen |
