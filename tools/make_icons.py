#!/usr/bin/env python3
"""Writes the Lucide icons as Android vector drawables (app/src/main/res/drawable), and the app's icon (needs Pillow).

    python3 tools/make_icons.py

The icons come from lucide-react (../omon-omon/node_modules, or the path given); the app's icon from the website's own art
(../omon-omon/assets/img/appicon.png).
"""
import re
import sys
from pathlib import Path

from PIL import Image, ImageFilter

ROOT = Path(__file__).resolve().parent.parent
LUCIDE = Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT.parent / "omon-omon/node_modules/lucide-react"
ART = ROOT.parent / "omon-omon/assets/img/appicon.png"
OUT = ROOT / "app/src/main/res/drawable"
ICONS = ["arrow-left", "chevron-down", "ellipsis-vertical", "flame", "heart", "history", "message-circle", "send-horizontal", "share", "trash-2", "user-round", "wind", "x"]
HEAD = '<?xml version="1.0" encoding="utf-8"?>\n<!-- Made by tools/make_icons.py: do not edit. -->\n'
OPEN = '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n    '


def shape(tag: str, a: dict) -> str:
    n = {k: float(v) for k, v in a.items() if re.fullmatch(r"-?[\d.]+", v)}
    if tag == "path":
        return a["d"]
    if tag == "circle":
        r = n["r"]
        return f"M{n['cx'] - r:g},{n['cy']:g}a{r:g},{r:g} 0 1,0 {2 * r:g},0a{r:g},{r:g} 0 1,0 {-2 * r:g},0"
    if tag == "line":
        return f"M{a['x1']},{a['y1']}L{a['x2']},{a['y2']}"
    if tag == "rect":
        x, y, w, h, r = n.get("x", 0), n.get("y", 0), n["width"], n["height"], n.get("rx", 0)
        arc = f"a{r:g},{r:g} 0 0,1 "
        return (f"M{x + r:g},{y:g}h{w - 2 * r:g}{arc}{r:g},{r:g}v{h - 2 * r:g}{arc}{-r:g},{r:g}h{2 * r - w:g}{arc}{-r:g},{-r:g}v{2 * r - h:g}{arc}{r:g},{-r:g}z")
    raise SystemExit(f"unknown shape: {tag}")


def lucide(name: str) -> str:
    source = (LUCIDE / f"dist/esm/icons/{name}.mjs").read_text()
    alias = re.search(r"export \{ default \} from './([\w-]+)\.mjs'", source)
    if alias:  # an icon that got another name
        source = (LUCIDE / f"dist/esm/icons/{alias[1]}.mjs").read_text()
    shapes = re.findall(r'\[\s*"(\w+)",\s*\{(.*?)\}\s*\]', source, re.S)
    if not shapes:
        raise SystemExit(f"no shapes in {name}")
    paths = ""
    for tag, attrs in shapes:
        d = shape(tag, dict(re.findall(r'(\w+):\s*"([^"]*)"', attrs)))
        paths += f'    <path android:pathData="{d}" android:strokeColor="#FF000000" android:strokeWidth="2" android:strokeLineCap="round" android:strokeLineJoin="round" />\n'
    return (f'{HEAD}<!-- Lucide "{name}" (https://lucide.dev, ISC License) -->\n{OPEN}'
            f'android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24">\n{paths}</vector>\n')


OUT.mkdir(parents=True, exist_ok=True)
for icon in ICONS:
    (OUT / f"ic_{icon.replace('-', '_')}.xml").write_text(lucide(icon))
# a loved whisper's heart, and the play button on a video's picture
for icon in ("heart", "play"):
    (OUT / f"ic_{icon}_filled.xml").write_text(lucide(icon).replace("android:strokeColor", 'android:fillColor="#FF000000" android:strokeColor'))

# The app's icon: 108 units, of which a launcher shows 72 or less. The art is 80 wide, on a blurred copy of itself.
art = Image.open(ART).convert("RGB")
icon = art.resize((432, 432), Image.LANCZOS).filter(ImageFilter.GaussianBlur(24))
icon.paste(art.resize((320, 320), Image.LANCZOS), (56, 56))
(OUT.parent / "drawable-nodpi").mkdir(exist_ok=True)
icon.save(OUT.parent / "drawable-nodpi/launcher.webp", quality=90)
print(f"wrote {len(ICONS) + 2 + 1} drawables")
