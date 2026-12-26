"""لوحة معاينة للرسوم بحجمين. يتطلب cairosvg وPillow. الاستخدام: python3 tools/art_sheet.py OUT.png [ids...]"""
import io
import sys
from pathlib import Path

import cairosvg
from PIL import Image

root = Path(__file__).resolve().parents[1] / "art/pictures"
out, *ids = sys.argv[1:]
files = [root / f"{i}.svg" for i in ids] or sorted(root.glob("*.svg"))
cols, cell = 7, 280
rows = -(-len(files) // cols)
sheet = Image.new("RGB", (cols * cell, rows * (cell + 80)), "#FBF3E4")
for n, f in enumerate(files):
    for size, dx, dy in ((260, 10, 5), (72, 104, 270)):
        im = Image.open(io.BytesIO(cairosvg.svg2png(url=str(f), output_width=size)))
        sheet.paste(im, (n % cols * cell + dx, n // cols * (cell + 80) + dy), im)
sheet.save(out)
