#!/usr/bin/env python3
"""Buat ulang ikon launcher RuneeSync dan aset situs (docs/).

Gaya Google (plan/stddev/03-ui.md §5, branding/README.md §4):
latar putih, lingkaran Primary #4285F4, glyph sync putih dari
Material Symbols (pustaka/ikon/outlined/sync.svg, Apache 2.0).

Butuh ImageMagick (`magick`) dan Pillow. Jalankan dari root repo:
    python3 scripts/buat_ikon.py
"""
import os
import re
import subprocess
import tempfile

from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
GLYPH_SVG = os.environ.get(
    "GLYPH_SVG",
    os.path.join(ROOT, "..", "plan", "pustaka", "ikon", "outlined", "sync.svg"),
)
BLUE = "#4285F4"
WHITE = "#FFFFFF"

# Kanvas adaptif 108dp = 432 px (4 px/dp). Lingkaran 264 px = zona aman 66dp.
CANVAS = 432
CIRCLE_R = 132
GLYPH_W = 132  # lebar glyph di dalam lingkaran (50% diameter)
GLYPH_SCALE = GLYPH_W / 640.0  # glyph Material memakai bbox ~640 unit


def glyph_path_d():
    with open(GLYPH_SVG, encoding="utf-8") as f:
        m = re.search(r'<path d="([^"]+)"', f.read())
    if not m:
        raise SystemExit("path glyph tidak ditemukan di " + GLYPH_SVG)
    return m.group(1)


def glyph_group(center, fill, d):
    cx, cy = center
    return (
        f'<g transform="translate({cx} {cy}) scale({GLYPH_SCALE:.6f}) '
        f'translate(-480 480)"><path fill="{fill}" d="{d}"/></g>'
    )


def svg_doc(size, body, view=CANVAS):
    return (
        f'<svg xmlns="http://www.w3.org/2000/svg" width="{size}" height="{size}" '
        f'viewBox="0 0 {view} {view}">{body}</svg>'
    )


def render(svg_text, out_path, size):
    with tempfile.NamedTemporaryFile("w", suffix=".svg", delete=False) as t:
        t.write(svg_text)
        src = t.name
    try:
        subprocess.run(
            ["magick", "-background", "none", "-density", "384", src,
             "-resize", f"{size}x{size}", "-define", "png:color-type=6", out_path],
            check=True,
        )
    finally:
        os.unlink(src)


def write_svg(path, text):
    with open(path, "w", encoding="utf-8") as f:
        f.write(text)


def main():
    d = glyph_path_d()
    c = CANVAS / 2
    res = os.path.join(ROOT, "app", "src", "main", "res")
    docs = os.path.join(ROOT, "docs")

    # Latar adaptif: putih penuh.
    bg = Image.new("RGB", (CANVAS, CANVAS), (255, 255, 255))
    bg.save(os.path.join(res, "drawable-nodpi", "ic_launcher_background.png"))

    # Depan adaptif: lingkaran biru + glyph putih, latar transparan.
    fg_svg = svg_doc(
        CANVAS,
        f'<circle cx="{c}" cy="{c}" r="{CIRCLE_R}" fill="{BLUE}"/>'
        + glyph_group((c, c), WHITE, d),
    )
    render(fg_svg, os.path.join(res, "drawable-nodpi", "ic_launcher_foreground.png"), CANVAS)

    # Monokrom (ikon bertema): lingkaran di-tint sistem, glyph berlubang.
    mono_tmp = tempfile.mkdtemp()
    circle_png = os.path.join(mono_tmp, "circle.png")
    glyph_png = os.path.join(mono_tmp, "glyph.png")
    render(svg_doc(CANVAS, f'<circle cx="{c}" cy="{c}" r="{CIRCLE_R}" fill="#000"/>'),
           circle_png, CANVAS)
    render(svg_doc(CANVAS, glyph_group((c, c), "#000", d)), glyph_png, CANVAS)
    circ = Image.open(circle_png).convert("RGBA")
    gly = Image.open(glyph_png).convert("RGBA")
    ca, ga = circ.getchannel("A"), gly.getchannel("A")
    # hapus glyph dari lingkaran: alpha = circle * (1 - glyph)
    out_a = Image.composite(Image.new("L", (CANVAS, CANVAS), 0), ca, ga)
    mono = Image.new("RGBA", (CANVAS, CANVAS), (255, 255, 255, 0))
    mono.putalpha(out_a)
    mono.save(os.path.join(res, "drawable-nodpi", "ic_launcher_monochrome.png"))

    # Ikon lengkap untuk legacy (mipmap) dan situs: latar putih + lingkaran + glyph.
    full_svg = svg_doc(
        CANVAS,
        f'<rect width="{CANVAS}" height="{CANVAS}" fill="{WHITE}"/>'
        f'<circle cx="{c}" cy="{c}" r="{CIRCLE_R}" fill="{BLUE}"/>'
        + glyph_group((c, c), WHITE, d),
    )
    legacy = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
    for dpi, px in legacy.items():
        for name in ("ic_launcher.png", "ic_launcher_round.png"):
            render(full_svg, os.path.join(res, f"mipmap-{dpi}", name), px)

    # Situs GitHub Pages: SVG sumber, PNG apple-touch dan og.
    write_svg(os.path.join(docs, "icon.svg"), full_svg)
    render(full_svg, os.path.join(docs, "icon-180.png"), 180)
    render(full_svg, os.path.join(docs, "icon-512.png"), 512)
    print("ok")


if __name__ == "__main__":
    main()
