"""Cleans the captures for the store pictures: one iPhone-style status bar (9:41, signal, wifi, battery), as Dotcash's.

The raw captures stay as they are; build.py works on the copies this makes. The phone captures have a short, flat bar
that cuts the tabs under it, so the screen gets LIFT more pixels at the top and the cut shapes are drawn whole again.
"""
import pathlib

from PIL import Image, ImageDraw, ImageFont

FONT = pathlib.Path(__file__).parent / "assets/geist.ttf"
S = 4  # drawn larger, then scaled down, for smooth edges
LIFT = 62
CUT = 57  # first row of the app in the phone captures


def _bar(width, height, bg, cy, k, margin):
    """The bar as a picture; k scales the glyphs, margin is the space at both sides."""
    ink = (0, 0, 0) if sum(bg) > 380 else (255, 255, 255)
    img = Image.new("RGB", (width * S, height * S), bg)
    d = ImageDraw.Draw(img)
    dim = tuple(round(b + (i - b) * .4) for b, i in zip(bg, ink))
    u = k * S
    y = cy * S

    def box(x0, y0, x1, y1, r, **kw):
        d.rounded_rectangle([round(x0), round(y0), round(x1), round(y1)], radius=r * u, **kw)

    font = ImageFont.truetype(str(FONT), round(46 * u))
    font.set_variation_by_axes([620])
    d.text((margin * S, y), "9:41", font=font, fill=ink, anchor="lm")
    right = (width - margin) * S
    box(right - 72 * u, y - 17 * u, right - 6 * u, y + 17 * u, 11, outline=dim, width=round(3 * u))
    box(right - 67 * u, y - 12 * u, right - 11 * u, y + 12 * u, 7, fill=ink)
    box(right - 3 * u, y - 6 * u, right + u, y + 6 * u, 2, fill=dim)
    wx, wy = right - 112 * u, y + 17 * u
    for outer, inner in ((36, 28), (24, 16), (12, 0)):
        d.pieslice([wx - outer * u, wy - outer * u, wx + outer * u, wy + outer * u], 225, 315, fill=ink)
        if inner:
            d.pieslice([wx - inner * u, wy - inner * u, wx + inner * u, wy + inner * u], 220, 320, fill=bg)
    for i, h in enumerate((12, 19, 26, 34)):
        x = right - (216 - i * 14) * u
        box(x, y + (17 - h) * u, x + 9 * u, y + 17 * u, 3, fill=ink)
    return img.resize((width, height), Image.LANCZOS)


def _mend(img, name):
    """Draws the tabs and the close button whole again where the old bar cut them."""
    bg = img.getpixel((2, 100))
    big = img.crop((0, 0, 1080, 200)).resize((1080 * S, 200 * S), Image.LANCZOS)
    d = ImageDraw.Draw(big)
    d.rectangle((0, 0, 1080 * S, 74 * S), fill=bg)
    top = Image.new("RGB", big.size, bg)
    t = ImageDraw.Draw(top)
    if name in ("live", "preview_code"):
        for x0, x1 in ((21, 312), (324, 624), (636, 948)):
            t.rounded_rectangle((x0 * S, CUT * S, x1 * S, 159 * S), radius=22 * S, fill=img.getpixel((x0 + 16, 100)))
    elif name == "search":
        t.ellipse((912 * S, 65 * S, 1038 * S, 191 * S), fill=img.getpixel((925, 128)))
    else:
        return
    big.paste(top.crop((0, 0, 1080 * S, 76 * S)), (0, 0))
    img.paste(big.resize((1080, 200), Image.LANCZOS).crop((0, 0, 1080, 76)), (0, 0))


def phone(src, dest):
    img = Image.open(src).convert("RGB")
    bg = img.getpixel((2, 100))
    _mend(img, pathlib.Path(src).stem)
    out = Image.new("RGB", (img.width, img.height + LIFT), bg)
    out.paste(img.crop((0, CUT, img.width, img.height)), (0, CUT + LIFT))
    out.paste(_bar(img.width, CUT + LIFT - 6, bg, 66, .86, 84), (0, 0))
    out.save(dest)


def tablet(src, dest):
    img = Image.open(src).convert("RGB")
    img.paste(_bar(img.width, 42, img.getpixel((2, 100)), 23, .5, 44), (0, 0))
    img.save(dest)
