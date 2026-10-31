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

## Einstellungen

Am TV unter **Optionen**; in `home.conf` stehen sie als `schlüssel=wert`.

| Schlüssel | Werte | Bedeutung |
|---|---|---|
| `home.apps` | Paketnamen, durch Komma getrennt, max. 12 | Die Apps der Startseite in dieser Reihenfolge (Reihe 1 = erste 6). Am TV: Kachel lange drücken oder „Alle Apps“ |
| `accent` | `white`, `blue`, `cyan`, `green`, `amber`, `red`, `pink`, `violet` oder `#RRGGBB` | Farbe des Fokus bei den Knöpfen der Kopfzeile |
| `dim` | `0` `20` `40` `60` `80` | Abdunkelung des Bildes in Prozent (mit Verlauf nach unten) |
| `rotate` | `off`, `visit`, `hourly`, `daily`, `daytime` | Wann das Bild wechselt; `daytime` wählt nach Tageszeit (6–13 Uhr `morning`/`day`, 13–20 Uhr `afternoon`/`evening`, sonst `night`) |
| `theme` | `all`, `natur`, `weltall`, `tier`, `auto`, `stadt`, `kunst` | Nur Bilder mit diesem Wort im Dateinamen |
| `drift` | `on`, `off` | Sehr langsamer Zoom mit leichter Fahrt (35 s hin, dann zurück). Aus bei abgeschalteten Systemanimationen |
| `name.<paket>` | Text | Eigener Name für eine App |

Nicht mehr einstellbar, weil das Design sie festlegt: Kachelgröße (sechs Kacheln füllen eine Reihe),
Reihen- oder Rasteransicht, App-Reihenfolge nach Nutzung, Namen unter den Kacheln (die große Namenszeile oben
zeigt den Namen), Uhrformat (folgt dem System), Eingänge-Reihe, Hintergrundart (immer Bild), Kindersicherung und
Kachelstil. Alte Schlüssel dazu in einer `home.conf` werden ignoriert.

## Hintergrundbilder

Pfad auf dem Gerät: `/sdcard/Android/media/<APP_ID>/wallpapers/`. Der Dateiname trägt zwei Wörter, die
der Launcher als ganze Wörter auswertet:

- **Tageszeit:** `morning`, `day`, `afternoon`, `evening`, `night`
- **Thema:** `natur`, `weltall`, `tier`, `auto`, `stadt`, `kunst`

Beispiel: `night_weltall_andromeda.jpg`. Das Format ist 1920×1080 (JPEG, PNG oder WebP); größere Bilder
werden beim Laden verkleinert. Die **Motivbeschreibung** unten rechts steht in `captions.txt` im selben
Ordner wie `home.conf` (`dateiname.jpg=Beschreibung`).

Der **Wechsel-Knopf** (Kreispfeil, erster Knopf der Kopfzeile) zeigt das nächste Bild des gewählten Themas.

### Alle Bilder ansehen und einzelne löschen

- **Am TV:** Optionen → „Hintergrundbilder ansehen und löschen“. Ein Raster zeigt jedes Bild mit seiner
  Beschreibung. **OK** auf einem Bild fragt „Bild löschen?“. Gelöscht wird die Datei im Ordner `wallpapers/`
  des Geräts. Ist das auf dem Gerät nicht erlaubt, nennt die Meldung den `adb`-Befehl dafür.
- **Am Rechner:** `python3 tools/gallery.py` schreibt `wallpapers/out/index.html`. Die Seite zeigt alle Bilder mit
  Motiv, Thema und Tageszeit, lässt sich nach Thema filtern und erzeugt für angehakte Bilder den Befehl
  `scripts/remove-wallpaper.sh -s <ip>:5555 name.jpg ...`, der sie vom Gerät und vom Rechner löscht.
- **Wieder laden:** Ein gelöschtes Bild holt `python3 tools/wallpapers.py` zurück (bereits vorhandene Dateien
  werden übersprungen); auf das Gerät kommt es mit `scripts/install.sh --no-build --no-switch`.

## Ruhebildschirm

Hat dieser Launcher nicht: Nach der Leerlaufzeit des Fire TV übernimmt Amazons eigener Bildschirmschoner
(`com.amazon.ftv.screensaver`, mit Videos) von selbst, auch über diesen Launcher. Er bleibt deshalb aktiviert.
Die Zeit stellst du in den Fire-TV-Einstellungen unter Display und Ton → Bildschirmschoner ein
(Menünamen je nach Version).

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
