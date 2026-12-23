"""Line motifs once used as stand-ins for Hǎo Shield's manuscript art.

The shipped pieces are now hatched ink PNGs in drawable-xxhdpi. This script remains as
the old generator; do not write its output back into res/ unless those placeholders
are needed again.

Paths use absolute M, L, C, Q and Z only, so the previews can be drawn without an SVG library.

Usage: python3 tools/art/motifs.py app/src/main/res/drawable
"""
import math, os, sys
from PIL import Image, ImageDraw

K = 0.5522847498

def circle(cx, cy, r):
    return (f"M{cx+r:.1f},{cy:.1f} C{cx+r:.1f},{cy+K*r:.1f} {cx+K*r:.1f},{cy+r:.1f} {cx:.1f},{cy+r:.1f} "
            f"C{cx-K*r:.1f},{cy+r:.1f} {cx-r:.1f},{cy+K*r:.1f} {cx-r:.1f},{cy:.1f} "
            f"C{cx-r:.1f},{cy-K*r:.1f} {cx-K*r:.1f},{cy-r:.1f} {cx:.1f},{cy-r:.1f} "
            f"C{cx+K*r:.1f},{cy-r:.1f} {cx+r:.1f},{cy-K*r:.1f} {cx+r:.1f},{cy:.1f} Z")

def arc(cx, cy, rx, ry, a0, a1, move=True):
    """Elliptical arc from a0 to a1 degrees (screen coords, y down), as cubics."""
    n = max(1, int(math.ceil(abs(a1 - a0) / 90)))
    out = []
    step = (a1 - a0) / n
    for i in range(n):
        t0 = math.radians(a0 + i * step); t1 = math.radians(a0 + (i + 1) * step)
        k = 4 / 3 * math.tan((t1 - t0) / 4)
        p0 = (cx + rx * math.cos(t0), cy + ry * math.sin(t0))
        p3 = (cx + rx * math.cos(t1), cy + ry * math.sin(t1))
        p1 = (p0[0] - k * rx * math.sin(t0), p0[1] + k * ry * math.cos(t0))
        p2 = (p3[0] + k * rx * math.sin(t1), p3[1] - k * ry * math.cos(t1))
        if i == 0 and move:
            out.append(f"M{p0[0]:.1f},{p0[1]:.1f}")
        out.append(f"C{p1[0]:.1f},{p1[1]:.1f} {p2[0]:.1f},{p2[1]:.1f} {p3[0]:.1f},{p3[1]:.1f}")
    return " ".join(out)

def fan(cx, cy, length, a0, a1, n, gap=1.5):
    """Pine needles: short strokes radiating from a point between angles a0..a1 (math degrees, y up)."""
    parts = []
    for i in range(n):
        a = math.radians(a0 + (a1 - a0) * i / (n - 1))
        l = length * (0.82 + 0.18 * math.sin(math.pi * i / (n - 1)))
        x0, y0 = cx + gap * math.cos(a), cy - gap * math.sin(a)
        x1, y1 = cx + l * math.cos(a), cy - l * math.sin(a)
        parts.append(f"M{x0:.1f},{y0:.1f} L{x1:.1f},{y1:.1f}")
    return " ".join(parts)

def poly(*pts):
    return "M" + " L".join(f"{x},{y}" for x, y in pts)

# Each motif: (viewport w, h, [(path, weight)]); weight 1 = the line, 0.7 = a detail.
MOTIFS = {}

# Gong page: a temple bell on one cord that comes down from the top edge. Outline only.
MOTIFS["line_gong_bell"] = (120, 196, [
    ("M60,0 L60,85", 1),
    (circle(60, 92, 7), 1),
    ("M44,104 C50,100 70,100 76,104 C84,109 86,122 86,138 C86,156 92,170 104,180 "
     "C88,186 32,186 16,180 C28,170 34,156 34,138 C34,122 36,109 44,104 Z", 1),
    ("M35,126 C50,129 70,129 85,126", 0.7),
    ("M25,171 C44,175 76,175 95,171", 0.7),
])

# Read: a plum branch coming in from the top-right corner, angular as plum wood grows, its
# blossoms set on the wood: five petals each, a few closed buds at the tips.
def blossom(cx, cy, r=2.4):
    return " ".join(circle(cx + 2.9 * math.cos(math.radians(90 + 72 * k)),
                           cy - 2.9 * math.sin(math.radians(90 + 72 * k)), r) for k in range(5))
MOTIFS["line_branch_plum"] = (260, 112, [
    (poly((262, 12), (214, 26), (176, 22), (138, 40), (104, 44), (74, 62), (50, 66)), 1),
    (poly((214, 26), (222, 50), (236, 62)), 0.8),
    (poly((176, 22), (166, 8)), 0.8),
    (poly((138, 40), (146, 70), (140, 92)), 0.8),
    (poly((104, 44), (92, 24)), 0.8),
    (poly((74, 62), (68, 84)), 0.8),
] + [(blossom(x, y), 0.55) for x, y in [(195, 23), (222, 50), (142, 56), (122, 42), (98, 34), (62, 64), (159, 32)]]
  + [(circle(x, y, 2.0), 0.6) for x, y in [(236, 62), (140, 92), (92, 24), (68, 84), (166, 8)]])

# Practise: a pine bough from the top-right corner, its needles in tight fans along the wood.
def tuft(cx, cy, length, mid, spread=70, n=9):
    return fan(cx, cy, length, mid - spread / 2, mid + spread / 2, n) + " " + \
        fan(cx, cy, length * 0.72, mid - spread / 2 + 8, mid + spread / 2 - 8, n - 2)
MOTIFS["line_branch_pine"] = (260, 112, [
    ("M262,8 C222,14 192,30 160,34 C132,38 110,52 82,58", 1),
    ("M198,24 C194,36 190,44 184,54", 0.8),
    ("M130,43 C127,33 122,26 118,22", 0.8),
    (tuft(82, 58, 18, 150), 0.5),
    (tuft(118, 22, 16, 105), 0.5),
    (tuft(184, 54, 16, 255), 0.5),
    (tuft(150, 36, 14, 80), 0.5),
    (tuft(100, 52, 14, 250), 0.5),
    (tuft(226, 14, 14, 250), 0.5),
])

# Intro, The Nature of Hǎo: far ridges and a sun, the world as it is.
MOTIFS["line_intro_nature"] = (360, 132, [
    ("M0,108 Q40,94 70,98 Q100,70 128,82 Q150,58 176,70 Q206,88 236,78 Q268,50 300,72 Q330,92 360,86", 1),
    ("M0,126 Q60,110 120,120 Q170,128 214,116", 0.7),
    ("M262,128 Q300,118 360,122", 0.7),
    (circle(268, 34, 12), 0.9),
])

# Intro, What Pulls Us Away: a current carrying one leaf off, under a thin moon.
def crescent(cx, cy, r):
    return arc(cx, cy, r, r, 60, 300) + " " + arc(cx + r * 0.45, cy - r * 0.12, r * 0.86, r * 0.86, 245, 115, move=False)
MOTIFS["line_intro_pulled"] = (360, 132, [
    (crescent(70, 34, 13), 0.9),
    ("M30,80 C80,76 130,84 190,80", 0.8),
    ("M0,104 C60,100 120,108 200,102 C250,98 300,106 360,102", 1),
    ("M76,122 C126,118 166,126 226,122", 0.8),
    ("M256,84 C286,82 316,88 346,84", 0.8),
    ("M222,96 Q236,84 254,90 Q238,100 222,96 Z", 0.8),
    ("M226,95 Q238,92 252,90", 0.6),
])

# Intro, The Need for Space: a moon gate in a wall, open onto far hills.
MOTIFS["line_intro_space"] = (360, 132, [
    ("M0,24 L360,24", 0.8),
    ("M0,30 L360,30", 1),
    (circle(180, 76, 40), 1),
    ("M0,116 L360,116", 1),
    ("M166,116 L150,132", 0.7),
    ("M194,116 L210,132", 0.7),
    ("M150,96 Q166,82 180,90 Q192,82 210,96", 0.7),
])

# Intro, What Hǎo Shield Offers: a pavilion, roofline and two posts, in mist.
MOTIFS["line_intro_offers"] = (360, 132, [
    ("M180,34 C160,50 140,60 104,60 C98,60 94,57 90,52", 1),
    ("M180,34 C200,50 220,60 256,60 C262,60 266,57 270,52", 1),
    ("M180,34 L180,27", 0.8),
    (circle(180, 24, 2.4), 0.8),
    ("M108,68 L252,68", 0.8),
    ("M122,68 L122,108", 1),
    ("M238,68 L238,108", 1),
    ("M98,108 L262,108", 1),
    ("M0,120 C60,116 100,122 150,120", 0.7),
    ("M222,126 C282,122 316,128 360,124", 0.7),
])

# Intro, How It Works: a stone set down on still water, and the rings it sends.
MOTIFS["line_intro_works"] = (360, 132, [
    ("M168,88 C170,80 190,80 192,88 C192,94 168,94 168,88 Z", 1),
    (arc(180, 90, 32, 8, 200, 340), 0.8),
    (arc(180, 90, 32, 8, 20, 160), 0.8),
    (arc(180, 90, 62, 14, 196, 300), 0.7),
    (arc(180, 90, 62, 14, 330, 380), 0.7),
    (arc(180, 90, 62, 14, 30, 150), 0.7),
    (arc(180, 90, 100, 21, 204, 260), 0.6),
    (arc(180, 90, 100, 21, 290, 336), 0.6),
    (arc(180, 90, 100, 21, 40, 140), 0.6),
    ("M0,90 L60,90", 0.6),
    ("M300,90 L360,90", 0.6),
])

STROKE = 1.5

def vector_xml(name, w, h, paths):
    out = ['<?xml version="1.0" encoding="utf-8"?>',
           f'<!-- {name}: line art drawn in code; tinted at runtime. Generated by tools/art/motifs.py. -->',
           '<vector xmlns:android="http://schemas.android.com/apk/res/android"',
           f'    android:width="{w}dp"', f'    android:height="{h}dp"',
           f'    android:viewportWidth="{w}"', f'    android:viewportHeight="{h}">']
    for d, weight in paths:
        out.append(f'    <path android:pathData="{d}"\n'
                   f'        android:strokeColor="#FFFFFFFF" android:strokeWidth="{STROKE*weight:.2f}"\n'
                   f'        android:strokeLineCap="round" android:strokeLineJoin="round"\n'
                   f'        android:fillColor="#00000000" />')
    out.append('</vector>')
    return "\n".join(out) + "\n"

# ---- preview renderer ----
import re
def tokens(d):
    return re.findall(r"[MLCQZ]|-?\d+\.?\d*", d)

def polylines(d):
    t = tokens(d); i = 0; cur = None; start = None; lines = []; pts = []
    def num():
        nonlocal i; v = float(t[i]); i += 1; return v
    cmd = None
    while i < len(t):
        if t[i] in "MLCQZ":
            cmd = t[i]; i += 1
            if cmd == "Z":
                if pts and start: pts.append(start)
                continue
        if cmd == "M":
            if len(pts) > 1: lines.append(pts)
            cur = (num(), num()); start = cur; pts = [cur]; cmd = "L"
        elif cmd == "L":
            cur = (num(), num()); pts.append(cur)
        elif cmd == "C":
            p1 = (num(), num()); p2 = (num(), num()); p3 = (num(), num())
            for s in range(1, 25):
                u = s / 24
                x = (1-u)**3*cur[0]+3*(1-u)**2*u*p1[0]+3*(1-u)*u**2*p2[0]+u**3*p3[0]
                y = (1-u)**3*cur[1]+3*(1-u)**2*u*p1[1]+3*(1-u)*u**2*p2[1]+u**3*p3[1]
                pts.append((x, y))
            cur = p3
        elif cmd == "Q":
            p1 = (num(), num()); p2 = (num(), num())
            for s in range(1, 25):
                u = s / 24
                pts.append(((1-u)**2*cur[0]+2*(1-u)*u*p1[0]+u**2*p2[0], (1-u)**2*cur[1]+2*(1-u)*u*p1[1]+u**2*p2[1]))
            cur = p2
    if len(pts) > 1: lines.append(pts)
    return lines

def render(w, h, paths, scale, ink, paper):
    ss = 4; S = scale * ss
    im = Image.new("RGB", (int(w*S), int(h*S)), paper)
    d = ImageDraw.Draw(im)
    for path, weight in paths:
        lw = max(1, int(round(STROKE * weight * S)))
        for pl in polylines(path):
            d.line([(x*S, y*S) for x, y in pl], fill=ink, width=lw, joint="curve")
            for x, y in (pl[0], pl[-1]):
                r = lw / 2; d.ellipse([x*S-r, y*S-r, x*S+r, y*S+r], fill=ink)
    return im.resize((int(w*scale), int(h*scale)), Image.LANCZOS)

if __name__ == "__main__":
    resdir = sys.argv[1] if len(sys.argv) > 1 else None
    if resdir:
        for name, (w, h, paths) in MOTIFS.items():
            open(os.path.join(resdir, name + ".xml"), "w").write(vector_xml(name, w, h, paths))
    preview = os.path.join(os.environ.get("TMPDIR", "/tmp"), "haoshield-motifs")
    os.makedirs(preview, exist_ok=True)
    for name, (w, h, paths) in MOTIFS.items():
        render(w, h, paths, 3, (124, 138, 121), (31, 35, 30)).save(os.path.join(preview, f"{name}.png"))
    print("previews in", preview)
    print("ok")
