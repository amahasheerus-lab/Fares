"""لوحة مراجعة المسارات: الأخضر بداية الضربة، الأحمر نهايتها، والسهم الأسود اتجاه القلم.

pip install pillow && python3 tools/stroke_board.py   ← docs/review/strokes.png
"""
import csv
import math
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

root = Path(__file__).resolve().parents[1]
read = lambda n: list(csv.DictReader((root / "content" / n).open(encoding="utf-8")))
D = {r["id"]: {"strokes": r["strokes"].split(" / "), "dots": [x for x in r["dots"].split(" / ") if x]} for r in read("strokes.csv")}
ids = [r["id"] for r in read("letters.csv")]
L = [r["letter"] for r in read("letters.csv")]


def cr(p,n=24):
    q=[(2*p[0][0]-p[1][0],2*p[0][1]-p[1][1])]+p+[(2*p[-1][0]-p[-2][0],2*p[-1][1]-p[-2][1])]
    out=[p[0]]
    def lerp(a,b,ta,tb,t):
        return tuple((a[k]*(tb-t)+b[k]*(t-ta))/(tb-ta) for k in(0,1))
    for i in range(1,len(q)-2):
        P=q[i-1:i+3]; T=[0]
        for a,b in zip(P,P[1:]): T.append(T[-1]+max(1e-6,((a[0]-b[0])**2+(a[1]-b[1])**2)**.25))
        for s in range(1,n+1):
            t=T[1]+(T[2]-T[1])*s/n
            A1=lerp(P[0],P[1],T[0],T[1],t);A2=lerp(P[1],P[2],T[1],T[2],t);A3=lerp(P[2],P[3],T[2],T[3],t)
            B1=lerp(A1,A2,T[0],T[2],t);B2=lerp(A2,A3,T[1],T[3],t); out.append(lerp(B1,B2,T[1],T[2],t))
    return out
def stroke(s):
    pts=[]
    for seg in s.split('|'): pts+=cr([tuple(map(float,a.split(','))) for a in seg.split()])
    return pts
C=300;W=7*C;H=4*C
im=Image.new('RGB',(W*2,H*2),'white');d=ImageDraw.Draw(im)
f=ImageFont.truetype(str(root / "app/src/main/res/font/scheherazade_bold.ttf"), 72)
cols=['#1b8a8f','#d9713c','#7657a8']
for i,k in enumerate(ids):
    ox=(6-i%7)*C*2;oy=(i//7)*C*2;s=C*2/1000
    d.rectangle((ox,oy,ox+2*C,oy+2*C),outline='#bbb')
    for j,st in enumerate(D[k]['strokes']):
        p=[(ox+x*s,oy+y*s) for x,y in stroke(st)]
        r=88*s/2
        for x,y in p: d.ellipse((x-r,y-r,x+r,y+r),fill='#cfe8ea' if j==0 else '#f6dcc9')
    for j,st in enumerate(D[k]['strokes']):
        p=[(ox+x*s,oy+y*s) for x,y in stroke(st)]
        d.line(p,fill=cols[j],width=4); x,y=p[0]; d.ellipse((x-9,y-9,x+9,y+9),fill='green'); x,y=p[-1]; d.rectangle((x-7,y-7,x+7,y+7),fill='red')
        for q in range(20,len(p)-8,40):
            a=math.atan2(p[q+4][1]-p[q][1],p[q+4][0]-p[q][0]);x,y=p[q]
            d.polygon([(x+14*math.cos(a),y+14*math.sin(a)),(x+10*math.cos(a+2.4),y+10*math.sin(a+2.4)),(x+10*math.cos(a-2.4),y+10*math.sin(a-2.4))],fill='black')
    for t in D[k]['dots']:
        x,y=map(float,t.split()[0].split(','));r=52*s;d.ellipse((ox+x*s-r,oy+y*s-r,ox+x*s+r,oy+y*s+r),fill='#d9713c')
    d.text((ox+2*C-50,oy+2*C-40),L[i],font=f,fill='#999',anchor='ms')
im.resize((W,H),Image.LANCZOS).save(root / "docs/review/strokes.png", optimize=True)
