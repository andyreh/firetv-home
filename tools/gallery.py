#!/usr/bin/env python3
"""Macht aus den Bildern in wallpapers/out/ eine Übersichtsseite (index.html) zum Ansehen im Browser.

    python3 tools/gallery.py            # schreibt wallpapers/out/index.html
    open wallpapers/out/index.html      # macOS; unter Linux: xdg-open

Die Seite zeigt jedes Bild mit Motiv, Thema und Tageszeit. Bilder, die nicht gefallen, kannst du
anhaken; unten erscheint dann der fertige Befehl, der sie vom Gerät und vom Rechner löscht:

    scripts/remove-wallpaper.sh -s <ip>:5555 name1.jpg name2.jpg
"""
import html
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
OUT = os.path.join(ROOT, "wallpapers", "out")
THEMES = {"natur": "Natur", "weltall": "Weltall", "tier": "Tiere", "auto": "Motorsport & Autos",
          "stadt": "Städte & Architektur", "kunst": "Kunst"}
TIMES = {"morning": "Morgen", "day": "Tag", "afternoon": "Nachmittag", "evening": "Abend", "night": "Nacht"}


def read_captions():
    caps = {}
    for path in (os.path.join(ROOT, "config", "captions.txt"), os.path.join(OUT, "captions.txt")):
        if os.path.isfile(path):
            for line in open(path, encoding="utf-8"):
                if "=" in line and not line.startswith("#"):
                    k, v = line.rstrip("\n").split("=", 1)
                    caps[k] = v
    return caps


def words(name):
    return [w for w in os.path.splitext(name.lower())[0].replace("-", "_").split("_") if w]


def main():
    if not os.path.isdir(OUT):
        sys.exit("wallpapers/out/ fehlt: erst python3 tools/wallpapers.py ausführen.")
    files = sorted(f for f in os.listdir(OUT) if f.lower().endswith((".jpg", ".jpeg", ".png", ".webp")))
    caps = read_captions()
    cards = []
    for f in files:
        w = words(f)
        theme = next((THEMES[t] for t in THEMES if t in w), "ohne Thema")
        when = next((TIMES[t] for t in TIMES if t in w), "ohne Tageszeit")
        cards.append(
            '<label class="card" data-theme="%s"><input type="checkbox" value="%s">'
            '<img loading="lazy" src="%s" alt="">'
            '<b>%s</b><small>%s · %s</small><code>%s</code></label>'
            % (html.escape(theme), html.escape(f), html.escape(f), html.escape(caps.get(f, f)),
               html.escape(theme), when, html.escape(f)))
    themes = sorted({c.split('data-theme="')[1].split('"')[0] for c in cards})
    page = """<!doctype html><meta charset="utf-8"><title>Hintergrundbilder</title>
<style>
body{font:15px system-ui;margin:24px;background:#111;color:#eee}
h1{font-weight:300}.bar{position:sticky;top:0;background:#111e;padding:10px 0;z-index:2}
select,button{font:inherit;padding:6px 10px;margin-right:8px}
.grid{display:grid;grid-template-columns:repeat(auto-fill,minmax(300px,1fr));gap:16px}
.card{display:block;background:#1c1d21;border-radius:10px;padding:8px;cursor:pointer;position:relative}
.card img{width:100%%;aspect-ratio:16/9;object-fit:cover;border-radius:6px;display:block}
.card b{display:block;margin:8px 2px 0}.card small{color:#9aa;margin:0 2px;display:block}
.card code{color:#789;font-size:12px;margin:2px;display:block;word-break:break-all}
.card input{position:absolute;top:14px;left:14px;width:22px;height:22px}
.card:has(input:checked){outline:3px solid #e5484d}
pre{background:#000;padding:12px;border-radius:8px;white-space:pre-wrap;user-select:all}
</style>
<h1>Hintergrundbilder (%d)</h1>
<div class="bar">Thema: <select id="f"><option value="">alle</option>%s</select>
<button id="go">Befehl für angehakte Bilder zeigen</button><span id="n"></span></div>
<pre id="cmd" hidden></pre>
<div class="grid">%s</div>
<script>
const f=document.getElementById('f'),cmd=document.getElementById('cmd');
f.onchange=()=>document.querySelectorAll('.card').forEach(c=>c.style.display=(!f.value||c.dataset.theme==f.value)?'':'none');
document.getElementById('go').onclick=()=>{
  const names=[...document.querySelectorAll('input:checked')].map(i=>i.value);
  cmd.hidden=false;
  cmd.textContent=names.length?'scripts/remove-wallpaper.sh -s <ip>:5555 '+names.join(' '):'Nichts angehakt.';
};
</script>""" % (len(files), "".join('<option>%s</option>' % html.escape(t) for t in themes), "\n".join(cards))
    out = os.path.join(OUT, "index.html")
    with open(out, "w", encoding="utf-8") as fh:
        fh.write(page)
    print("%d Bilder -> %s" % (len(files), out))


if __name__ == "__main__":
    main()
