#!/usr/bin/env python3
"""Lädt die freien Hintergrundbilder aus tools/wallpapers.json von Wikimedia Commons und
macht daraus 1920x1080-JPEGs für den Launcher.

    python3 tools/wallpapers.py                # alle 156 Bilder nach wallpapers/out/
    python3 tools/wallpapers.py --theme weltall
    python3 tools/wallpapers.py --limit 3 --out /tmp/test

Voraussetzung: Python 3, Pillow (pip install pillow) und curl.

Die Bilder stehen unter freien Lizenzen (überwiegend CC BY-SA); Urheber und Lizenz je Bild
stehen auf der verlinkten Commons-Seite und in wallpapers/out/CREDITS.md, die dieses Skript
mitschreibt. Die Bilder selbst gehören nicht in dieses Repository.

Der Dateiname trägt zwei Wörter, die der Launcher auswertet:
  * Tageszeit: morning | day | evening | night  (Option "Bilderwechsel: Nach Tageszeit")
  * Thema:     natur | weltall | tier | auto | kunst  (Option "Bildthema")
Eigene Bilder: einfach mit solchen Wörtern benennen, z. B. night_kunst_mein-bild.jpg.
"""
import argparse
import json
import os
import subprocess
import sys
import time
import urllib.parse

try:
    from PIL import Image
except ImportError:
    sys.exit("Pillow fehlt: pip install pillow")

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
UA = "firetv-home-wallpapers/1.0 (private use; https://github.com/)"
THEMES = ("natur", "weltall", "tier", "auto")


def fetch(title, width=2560, tries=4):
    """Lädt das Bild mit curl (nutzt die Zertifikate des Systems; Pythons eigene fehlen oft auf dem Mac)."""
    url = ("https://commons.wikimedia.org/wiki/Special:FilePath/"
           + urllib.parse.quote(title.replace(" ", "_")) + "?width=%d" % width)
    for attempt in range(tries):
        r = subprocess.run(["curl", "-sSfL", "-A", UA, "--max-time", "180", url],
                           capture_output=True)
        if r.returncode == 0 and len(r.stdout) > 10000:
            return r.stdout
        print("   Versuch %d fehlgeschlagen: %s" % (attempt + 1, r.stderr.decode("utf-8", "replace").strip()))
        time.sleep(3 * (attempt + 1))   # Netz oder Ratenbegrenzung: kurz warten und neu versuchen
    return None


def to_1080p(data, dst):
    tmp = dst + ".part"
    with open(tmp, "wb") as f:
        f.write(data)
    try:
        im = Image.open(tmp).convert("RGB")
    finally:
        os.remove(tmp)
    w, h = im.size
    target = 16 / 9
    if w / h > target:      # zu breit: mittig seitlich beschneiden
        nw = int(h * target)
        left = (w - nw) // 2
        im = im.crop((left, 0, left + nw, h))
    else:                   # zu hoch: mittig oben und unten beschneiden
        nh = int(w / target)
        top = (h - nh) // 2
        im = im.crop((0, top, w, top + nh))
    im.resize((1920, 1080), Image.LANCZOS).save(dst, "JPEG", quality=88, optimize=True)


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--out", default=os.path.join(ROOT, "wallpapers", "out"))
    ap.add_argument("--theme", choices=THEMES, help="nur dieses Thema")
    ap.add_argument("--limit", type=int, default=0, help="nur die ersten N Bilder")
    args = ap.parse_args()

    with open(os.path.join(HERE, "wallpapers.json"), encoding="utf-8") as f:
        items = json.load(f)
    if args.theme:
        items = [i for i in items if ("_%s_" % args.theme) in i["name"]]
    if args.limit:
        items = items[:args.limit]
    os.makedirs(args.out, exist_ok=True)

    done = []
    for n, it in enumerate(items, 1):
        dst = os.path.join(args.out, it["name"])
        print("[%d/%d] %s" % (n, len(items), it["name"]))
        if os.path.isfile(dst) and os.path.getsize(dst) > 10000:
            done.append(it)
            continue
        data = fetch(it["title"])
        if data is None:
            print("   übersprungen")
            continue
        try:
            to_1080p(data, dst)
            done.append(it)
        except Exception as e:
            print("   nicht lesbar:", e)

    with open(os.path.join(args.out, "CREDITS.md"), "w", encoding="utf-8") as f:
        f.write("# Bildnachweise\n\nQuelle: Wikimedia Commons. Lizenz und Urheber stehen auf der jeweiligen Seite.\n\n")
        f.write("| Datei | Motiv | Lizenz | Quelle |\n|---|---|---|---|\n")
        for it in done:
            f.write("| %s | %s | %s | [Commons](%s) |\n" % (it["name"], it["caption"], it["license"], it["page"]))
    with open(os.path.join(args.out, "captions.txt"), "w", encoding="utf-8") as f:
        f.write("# Dateiname=Beschreibung des Motivs\n")
        for it in done:
            f.write("%s=%s\n" % (it["name"], it["caption"]))
    print("Fertig: %d Bilder in %s" % (len(done), args.out))
    print("Beschreibungen: %s" % os.path.join(args.out, "captions.txt"))


if __name__ == "__main__":
    main()
