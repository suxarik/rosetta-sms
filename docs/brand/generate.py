#!/usr/bin/env python3
"""Generates every Rosetta SMS brand asset (SVG sources + PNG renders).

    python3 docs/brand/generate.py        # needs rsvg-convert (brew install librsvg)

Edit the palette / copy below, re-run, commit the result.
"""
import pathlib, subprocess

OUT = pathlib.Path(__file__).parent
PNG = OUT / "png"
PNG.mkdir(exist_ok=True)

DEEP, TEAL, LIGHT, ACCENT = "#0B2F40", "#1B5E7B", "#3AA6C4", "#FFC857"
FONT = "Helvetica Neue, Helvetica, Arial, sans-serif"

BUBBLE = "M4,3h16a2,2 0,0 1,2 2v11a2,2 0,0 1,-2 2h-9l-5,4v-4H4a2,2 0,0 1,-2 -2V5a2,2 0,0 1,2 -2z"
ARROWS = "M6,8h9.2l-1.6,-1.6L14.6,5.4 18,8.8l-3.4,3.4 -1,-1L15.2,9.6H6zM18,13.4H8.8l1.6,1.6 -1,1L6,12.6l3.4,-3.4 1,1L8.8,11.8H18z"

def defs(w, h):
    return f"""<defs>
  <linearGradient id="bg" x1="0" y1="0" x2="1" y2="1">
    <stop offset="0" stop-color="{DEEP}"/><stop offset="0.55" stop-color="{TEAL}"/><stop offset="1" stop-color="{LIGHT}"/>
  </linearGradient>
  <linearGradient id="ic" x1="0" y1="0" x2="1" y2="1">
    <stop offset="0" stop-color="{TEAL}"/><stop offset="1" stop-color="{LIGHT}"/>
  </linearGradient>
</defs>"""

def background(w, h):
    r = max(w, h)
    return f"""<rect width="{w}" height="{h}" fill="url(#bg)"/>
<circle cx="{w*0.92}" cy="{h*0.05}" r="{r*0.28}" fill="#fff" opacity="0.05"/>
<circle cx="{w*0.62}" cy="{h*1.05}" r="{r*0.22}" fill="#fff" opacity="0.05"/>"""

def icon(x, y, size, rounded=True):
    """App icon: gradient squircle, white chat bubble with a translate-arrows cut-out."""
    s = size / 24 * 0.62
    off = size * (1 - 0.62) / 2
    rect = f'<rect x="{x}" y="{y}" width="{size}" height="{size}" rx="{size*0.22}" fill="url(#ic)"/>' if rounded else ""
    return f"""{rect}
<g transform="translate({x+off},{y+off}) scale({s})"><path fill="#fff" fill-rule="evenodd" d="{BUBBLE}{ARROWS}"/></g>"""

def bubble(x, y, w, h, text, label, solid, tail):
    fill, tfill, op = ("#fff", DEEP, 1) if solid else ("#fff", "#fff", 0.16)
    tx = x + 28
    tail_pts = (f"{x+26},{y+h-2} {x+26},{y+h+26} {x+62},{y+h-2}" if tail == "left"
                else f"{x+w-26},{y+h-2} {x+w-26},{y+h+26} {x+w-62},{y+h-2}")
    fs = h * 0.30
    return f"""<g>
  <rect x="{x}" y="{y}" width="{w}" height="{h}" rx="{h*0.32}" fill="{fill}" opacity="{op}"/>
  <polygon points="{tail_pts}" fill="{fill}" opacity="{op}"/>
  <text x="{tx}" y="{y+h*0.40}" font-family="{FONT}" font-size="{fs*0.62}" font-weight="700" letter-spacing="2" fill="{ACCENT if solid is False else TEAL}">{label}</text>
  <text x="{tx}" y="{y+h*0.74}" font-family="{FONT}" font-size="{fs}" fill="{tfill}">{text}</text>
</g>"""

def chat(x, y, scale=1.0):
    """The signature motif: foreign message -> translated message."""
    g = f'<g transform="translate({x},{y}) scale({scale})">'
    g += bubble(0, 0, 470, 120, "¿Nos vemos a las ocho?", "ES", False, "left")
    g += f'<circle cx="250" cy="178" r="26" fill="{ACCENT}"/><g transform="translate(232,160) scale(1.5)"><path fill="{DEEP}" fill-rule="evenodd" d="M12,4v10.2l-3.6,-3.6L7,12l6,6 6,-6 -1.4,-1.4 -3.6,3.6V4z" transform="translate(-1,-1) scale(1)"/></g>'
    g += bubble(90, 230, 470, 120, "Shall we meet at eight?", "EN", True, "right")
    return g + "</g>"

def chips(x, y, items, size=22):
    out, cx = "", x
    for t in items:
        w = len(t) * size * 0.56 + 36
        out += (f'<rect x="{cx}" y="{y}" width="{w}" height="{size*1.9}" rx="{size*0.95}" fill="#fff" opacity="0.14"/>'
                f'<text x="{cx+w/2}" y="{y+size*1.32}" text-anchor="middle" font-family="{FONT}" font-size="{size}" fill="#fff">{t}</text>')
        cx += w + 12
    return out

def title(x, y, size, sub, sub_size, lines=1):
    return (f'<text x="{x}" y="{y}" font-family="{FONT}" font-size="{size}" font-weight="800" fill="#fff" letter-spacing="-1">Rosetta SMS</text>'
            f'<text x="{x}" y="{y+sub_size*1.9}" font-family="{FONT}" font-size="{sub_size}" fill="#fff" opacity="0.92">{sub}</text>')

def svg(name, w, h, body):
    doc = f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" viewBox="0 0 {w} {h}">{defs(w,h)}{background(w,h)}{body}</svg>'
    (OUT / f"{name}.svg").write_text(doc)
    subprocess.run(["rsvg-convert", "-w", str(w), "-h", str(h), "-o", str(PNG / f"{name}.png"), str(OUT / f"{name}.svg")], check=True)

TAG = "Translate any SMS app — on-device, automatically."
CHIPS = ["On-device", "Auto or manual", "Rule-based", "Any SMS app"]

# 1. GitHub social preview (Settings -> Social preview): 1280x640
svg("github-social-preview", 1280, 640,
    icon(90, 110, 150) + title(90, 340, 92, TAG, 30) + chips(90, 450, CHIPS, 24) + chat(730, 120, 0.85))

# 2. README header: 1280x320 (wide, short)
svg("readme-header", 1280, 320,
    icon(70, 80, 160) + title(270, 160, 84, "Translate any SMS app — on-device, automatically.", 28) + chips(270, 236, CHIPS, 20) + chat(950, 36, 0.56))

# 3. LinkedIn profile/company banner: 1584x396 (keep content away from the bottom-left where the avatar sits)
svg("linkedin-banner", 1584, 396,
    icon(300, 96, 140) + title(480, 190, 84, TAG, 26) + chips(480, 270, CHIPS, 20) + chat(1190, 70, 0.5))

# 4. LinkedIn post / link preview: 1200x627
svg("linkedin-post-landscape", 1200, 627,
    icon(80, 70, 110) + title(80, 270, 88, "Read SMS in any language.", 34) +
    f'<text x="80" y="370" font-family="{FONT}" font-size="26" fill="#fff" opacity="0.85">On-device translation · works with any SMS app</text>' +
    chips(80, 500, CHIPS, 22) + chat(640, 100, 0.9))

# 5. LinkedIn square post: 1200x1200
svg("linkedin-post-square", 1200, 1200,
    icon(80, 80, 140) + title(80, 360, 110, "Read SMS in any language.", 44) +
    chat(150, 480, 1.5) + chips(80, 1090, CHIPS, 28))

# 6. Plain icon renders (transparent background, for avatars/favicons)
for size in (512, 256):
    doc = f'<svg xmlns="http://www.w3.org/2000/svg" width="{size}" height="{size}" viewBox="0 0 {size} {size}">{defs(size,size)}{icon(0,0,size)}</svg>'
    (OUT / f"icon-{size}.svg").write_text(doc)
    subprocess.run(["rsvg-convert", "-w", str(size), "-h", str(size), "-o", str(PNG / f"icon-{size}.png"), str(OUT / f"icon-{size}.svg")], check=True)
print("brand assets written to", OUT)
