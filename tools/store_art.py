"""يركّب أيقونة المتجر 512 والرسم الترويجي 1024×500 من ملفات art/ نفسها.

pip install cairosvg && python3 tools/store_art.py
"""
import io
import re
from pathlib import Path

import cairosvg

root = Path(__file__).resolve().parents[1]
out = root / "docs/store"


def inner(name):
    s = (root / "art" / name).read_text(encoding="utf-8")
    return re.sub(r"<\?xml.*?\?>|</?svg[^>]*>", "", s)


def save(svg, name, w):
    cairosvg.svg2png(bytestring=svg.encode(), write_to=str(out / name), output_width=w)


# الجزء المرئي من الأيقونة التكيفية هو 288 من 432 في الوسط.
save(f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="60 60 312 312"><rect width="432" height="432" fill="#FBE0A0"/>{inner("character/ic_launcher_foreground.svg")}</svg>',
     "icon-512.png", 512)

ink = "M 838 330 838 420 805 520 690 585 520 620 350 615 220 560 180 460 215 360"
save(f'''<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1024 500">
<rect width="1024" height="500" fill="#CFE8E4"/>
<g transform="scale(0.8533)" opacity="0.55">{inner("character/studio.svg")}</g>
<g transform="translate(20 70) scale(1.02)">{inner("character/fares.svg")}</g>
<g transform="translate(470 -95) scale(0.55)" fill="none" stroke-linecap="round" stroke-linejoin="round">
<g stroke="#1F7A8C" stroke-width="96"><path id="p" d="M800 330 C838 380 845 440 805 520 C760 580 640 610 520 620 C420 625 300 610 220 560 C165 510 175 430 215 360"/></g>
<path stroke="#3FA7A3" stroke-width="78" d="M800 330 C838 380 845 440 805 520 C760 580 640 610 520 620 C420 625 300 610 220 560 C165 510 175 430 215 360"/>
<path stroke="#CFE8E4" stroke-width="9" stroke-dasharray="44 90" d="M800 330 C838 380 845 440 805 520 C760 580 640 610 520 620 C420 625 300 610 220 560 C165 510 175 430 215 360"/>
<circle cx="500" cy="800" r="56" fill="#E8705A"/></g>
<g transform="translate(640 75) scale(0.42)">{inner("pictures/ba.svg")}</g>
</svg>''', "feature-1024x500.png", 1024)
