# Entwicklung

## Bauen

```sh
launcher/build.sh                 # ergibt launcher/build/tv.dumbtv.custom.apk
APP_ID=meine.id launcher/build.sh # eigene Paket-ID (Klassen bleiben in tv.dumbtv.home)
```

Kein Gradle, keine Bibliotheken: `aapt2` → `javac --release 8 -Xlint:all -Werror` → `d8` → `zipalign` →
`apksigner`. Kompiliert wird gegen Plattform 25, damit `javac` jede Android-API ablehnt, die Fire OS 6
(Android 7.1) nicht hat. Das Skript legt beim ersten Lauf `launcher/release.keystore` an. **Nicht
einchecken** und aufbewahren: Updates müssen mit demselben Schlüssel signiert sein.

`-Werror` heißt: keine Warnungen, auch keine zu unsauberen Generics, Fallthroughs oder veralteten Aufrufen.

## Klassenübersicht (`launcher/src/tv/dumbtv/home/`)

| Datei | Aufgabe |
|---|---|
| `Home` | Die Startseite: Kopfzeile (Uhr, Datum, VPN, Knöpfe), Namenszeile, zwei App-Reihen, Hintergrund, Zoom |
| `Tile` | Eine Kachel: Banner oder Icon, Fokus mit Skalierung und Schatten |
| `AllApps` | Raster aller Apps, Langdruck für „Startseite“ |
| `Quick` | Daten für das Schnellmenü und „Speicher freigeben“ |
| `RefreshButton` | Der Kreispfeil-Knopf der Kopfzeile |
| `Gallery` | Bilderverwaltung: Raster aller Hintergrundbilder, OK löscht nach Rückfrage |
| `Options` | Die Einstellungsseite (jede Einstellung eine Zeile) |
| `Config` | Alle Einstellungen, Bilderliste mit Tageszeit und Thema, Beschreibungen, Sichern |
| `Catalog`, `Item`, `Recent` | Installierte Apps und ihre Reihenfolge |
| `Guard`, `Keeper`, `BootReceiver` | Die Home-Taste (Guard auf Fire OS 7/8, Keeper auf Fire OS 6) |
| `Input`, `Grid`, `Meter`, `FocusColor`, `BrandColors`, `AfterglowTile`, `Ui` | Hilfsklassen |

## Regeln, die der Launcher sich selbst auferlegt

- **Keine `INTERNET`-Berechtigung.** Was Netz braucht (Wetter, Online-Bilder), gehört nicht in diese App.
- **Keine Bibliotheken**, keine AndroidX, kein Kotlin.
- **Alles Sichtbare auf Deutsch** (Oberfläche, Meldungen, Dialoge).
- **Speicher sparen:** Bilder werden beim Laden auf Bildschirmgröße verkleinert; der Stick hat 1,75 GB.
- **Fokusführung:** Die Seite scrollt reihenweise (`Home.rowTarget`); die Kopfzeile liegt außerhalb des
  Scrollbereichs, der Scrollbereich hat oben ein Padding in Höhe der Kopfzeile.

## Testen

Auf dem Gerät: `scripts/install.sh -s <ip>:5555`, danach Screenshots mit `adb exec-out screencap -p > bild.png`
und Absturzliste mit `adb logcat -d -b crash`. Beim Testen per `adb input keyevent` nicht gleichzeitig mit der
Fernbedienung bedienen, die Tasten vermischen sich.

Eine automatische Testsuite gibt es nicht. Die kleinen Tests des ursprünglichen dumbtv-Projekts (`FocusColorTest`,
`MeterTest`, `RecentTest`) sind hier nicht enthalten.

## Neue Einstellung hinzufügen

1. In `Config` ein `Choice` anlegen und in `CHOICES` eintragen: Sie erscheint von selbst in den Optionen.
2. Wert im Code mit `cfg.get(Config.MEINE)` lesen.
3. In `docs/FEATURES.md` dokumentieren.

## Abgeschalteter Code

Aus dem ursprünglichen dumbtv home stammen noch Teile, die dieser Launcher nicht mehr anbietet, die aber im
Quelltext stehen: die Rasteransicht (`Grid`), die Eingänge-Reihe samt `Input`, der Kachelstil „Afterglow“
(`AfterglowTile`, `BrandColors`), die Speicheranzeige (`Meter`) und die Kindersicherung. `Home` schaltet sie fest
ab (z. B. `false` statt `cfg.get(Config.LAYOUT)`), und `Config.CHOICES` listet nur noch die Einstellungen, die
in den Optionen erscheinen. Wer sie ganz entfernen will: die Verweise in `Home`, `Tile` und `Options` löschen,
dann die Klassen. Danach neu bauen und auf dem Gerät prüfen.

## Stand

Zuletzt auf einem Fire TV Stick 4K Max (Fire OS 8.1.8.5) geprüft: Home-Taste, zwei Reihen mit je 6 Apps,
„Alle Apps“, Wechsel-Knopf, Schnellmenü, VPN-Anzeige und der langsame Zoom. Amazons Bildschirmschoner greift nach
5 Minuten Leerlauf auch über diesen Launcher. Nicht auf dem Gerät ausprobiert: Bilder am TV löschen und
„Einstellungen wiederherstellen“.
