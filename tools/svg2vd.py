"""يحوّل رسوم art/ إلى VectorDrawable. لا مكتبات خارجية.

python3 tools/svg2vd.py          يكتب الملفات
python3 tools/svg2vd.py --check  يفشل إذا كانت الملفات المولّدة قديمة
"""
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

root = Path(__file__).resolve().parents[1]
OUT = root / "app/src/main/res/drawable"
NS = "{http://www.w3.org/2000/svg}"
INHERIT = ("fill", "stroke", "stroke-width", "stroke-linecap", "stroke-linejoin", "fill-opacity", "stroke-opacity")


def n(v):
    return f"{float(v):.2f}".rstrip("0").rstrip(".")


def ellipse(cx, cy, rx, ry):
    return f"M{n(cx - rx)},{n(cy)}a{n(rx)},{n(ry)} 0 1,0 {n(2 * rx)},0a{n(rx)},{n(ry)} 0 1,0 {n(-2 * rx)},0z"


def shape(tag, a):
    f = lambda k, d=0.0: float(a.get(k, d))
    if tag == "path":
        return re.sub(r"\s+", " ", a["d"]).strip()
    if tag == "circle":
        return ellipse(f("cx"), f("cy"), f("r"), f("r"))
    if tag == "ellipse":
        return ellipse(f("cx"), f("cy"), f("rx"), f("ry"))
    if tag == "rect":
        x, y, w, h = f("x"), f("y"), f("width"), f("height")
        r = min(f("rx", a.get("ry", 0)), w / 2, h / 2)
        if not r:
            return f"M{n(x)},{n(y)}h{n(w)}v{n(h)}h{n(-w)}z"
        arc = lambda dx, dy: f"a{n(r)},{n(r)} 0 0,1 {n(dx)},{n(dy)}"
        return (f"M{n(x + r)},{n(y)}h{n(w - 2 * r)}{arc(r, r)}v{n(h - 2 * r)}{arc(-r, r)}"
                f"h{n(2 * r - w)}{arc(-r, -r)}v{n(2 * r - h)}{arc(r, -r)}z")
    raise ValueError(tag)


def color(c):
    assert re.fullmatch("#[0-9A-Fa-f]{6}", c), c
    return c.upper()


def groups(transform):
    """كل تحويل في مجموعة مستقلة من الخارج إلى الداخل."""
    for name, args in re.findall(r"(\w+)\(([^)]*)\)", transform or ""):
        v = [float(x) for x in re.split(r"[\s,]+", args.strip())]
        if name == "translate":
            yield f'android:translateX="{n(v[0])}" android:translateY="{n(v[1] if len(v) > 1 else 0)}"'
        elif name == "rotate":
            pivot = f' android:pivotX="{n(v[1])}" android:pivotY="{n(v[2])}"' if len(v) == 3 else ""
            yield f'android:rotation="{n(v[0])}"{pivot}'
        elif name == "scale":
            yield f'android:scaleX="{n(v[0])}" android:scaleY="{n(v[1] if len(v) > 1 else v[0])}"'
        else:
            raise ValueError(name)


def walk(el, inherited, alpha, out, depth):
    tag = el.tag.replace(NS, "")
    a = {**{k: v for k, v in inherited.items()}, **el.attrib}
    alpha *= float(el.get("opacity", 1))
    opened = list(groups(el.get("transform")))
    for g in opened:
        out.append("  " * depth + f"<group {g}>")
        depth += 1
    if tag == "g":
        keep = {k: a[k] for k in INHERIT if k in a}
        for child in el:
            walk(child, keep, alpha, out, depth)
    else:
        p = [f'android:pathData="{shape(tag, a)}"']
        fill = a.get("fill", "#000000")
        if fill != "none":
            p.append(f'android:fillColor="{color(fill)}"')
            fa = alpha * float(a.get("fill-opacity", 1))
            if fa < 1:
                p.append(f'android:fillAlpha="{n(fa)}"')
        if a.get("stroke", "none") != "none":
            p.append(f'android:strokeColor="{color(a["stroke"])}" android:strokeWidth="{n(a.get("stroke-width", 1))}"')
            sa = alpha * float(a.get("stroke-opacity", 1))
            if sa < 1:
                p.append(f'android:strokeAlpha="{n(sa)}"')
            for k in ("cap", "join"):
                if f"stroke-line{k}" in a:
                    p.append(f'android:strokeLine{k.title()}="{a["stroke-line" + k]}"')
        out.append("  " * depth + "<path " + " ".join(p) + "/>")
    for _ in opened:
        depth -= 1
        out.append("  " * depth + "</group>")


def convert(src):
    svg = ET.parse(src).getroot()
    _, _, w, h = svg.attrib["viewBox"].split()
    # أيقونة الإطلاق 108dp، والبقية لا تزيد على 200dp. الرسم متجه فيبقى حادًا في أي مقاس.
    unit = (108 if src.stem.startswith("ic_launcher") else 200) / max(float(w), float(h))
    out = ["<!-- مولّد من art/ بواسطة tools/svg2vd.py. عدّل ملف SVG لا هذا الملف. -->",
           '<vector xmlns:android="http://schemas.android.com/apk/res/android"',
           f'    android:width="{n(float(w) * unit)}dp" android:height="{n(float(h) * unit)}dp"',
           f'    android:viewportWidth="{w}" android:viewportHeight="{h}">']
    for el in svg:
        if isinstance(el.tag, str):
            walk(el, {}, 1.0, out, 1)
    return "\n".join(out + ["</vector>", ""])


jobs = {OUT / f"pic_{p.stem}.xml": p for p in sorted((root / "art/pictures").glob("*.svg"))}
jobs |= {OUT / f"{p.stem}.xml": p for p in sorted((root / "art/character").glob("*.svg")) if p.stem != "fares"}
stale = []
for dst, src in jobs.items():
    text = convert(src)
    if "--check" in sys.argv:
        if not dst.exists() or dst.read_text(encoding="utf-8") != text:
            stale.append(dst.name)
    else:
        OUT.mkdir(parents=True, exist_ok=True)
        dst.write_text(text, encoding="utf-8")
if stale:
    sys.exit("Regenerate: " + ", ".join(stale))
print(len(jobs), "drawables", "checked" if "--check" in sys.argv else "written")
