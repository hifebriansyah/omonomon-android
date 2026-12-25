#!/usr/bin/env python3
"""Copies what the app shares with the website (../omon-omon, or the path given): the ghosts, their stories, the texts and the pictures.

    python3 tools/sync_data.py

Run it after a change to characters.json, stories.json, app/i18n/ or the art of the website. The pictures come from the website's build/img
(made there by tools/build_all.py).
"""
import json
import re
import shutil
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SITE = Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT.parent / "omon-omon"
OUT = ROOT / "app/src/main/assets"
FONT = ROOT / "app/src/main/res/font/comic_neue.ttf"

OUT.mkdir(parents=True, exist_ok=True)
ghosts = json.loads((SITE / "characters.json").read_text())
(OUT / "characters.json").write_text(json.dumps(ghosts, ensure_ascii=False, indent=1) + "\n")
(OUT / "stories.json").write_text(json.dumps(json.loads((SITE / "stories.json").read_text()), ensure_ascii=False, indent=1) + "\n")
for lang in ("en", "id"):
    source = (SITE / f"app/i18n/{lang}.ts").read_text()
    found = re.search(r"const \w+[^=]*= (\{.*?\n\})", source, re.S)
    if not found:
        raise SystemExit(f"no texts in app/i18n/{lang}.ts")
    (OUT / f"text-{lang}.json").write_text(json.dumps(json.loads(found[1]), ensure_ascii=False, indent=1) + "\n")
for ghost in ghosts["characters"]:
    n = ghost["id"]
    for name, path in (("face", ghost["image"]), ("stage", ghost["stage"]), ("head", ghost["head"])):
        shutil.copyfile(SITE / path, OUT / f"{name}-{n}.webp")
FONT.parent.mkdir(parents=True, exist_ok=True)
shutil.copyfile(SITE / "vercel/fonts/ComicNeue-Bold.ttf", FONT)
shutil.copyfile(SITE / "vercel/fonts/OFL.txt", OUT / "comic-neue-OFL.txt")
print(f"copied {len(ghosts['characters'])} ghosts, the stories and the texts from {SITE}")
