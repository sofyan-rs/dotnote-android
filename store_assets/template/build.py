"""Builds the Play Store screenshots and feature graphic: dark app screens on ruled notebook paper, rendered with
headless Chromium.

    python store_assets/template/build.py            # needs Pillow; BROWSER=/path/to/chrome if it is not found

Reads raw/ (phone 1080 x 2362, tablet/ 1920 x 1200) and writes store_assets/android/ (phone, feature graphic) and
android/tablet/. Popped-out cards are crops of the same captures. Work files (_*) go to raw/ and are git-ignored.
"""
import os
import pathlib
import shutil
import subprocess
import sys

from PIL import Image

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import statusbar  # noqa: E402

ROOT = pathlib.Path(__file__).resolve().parent
RAW = ROOT / "raw"
OUT = ROOT.parent / "android"

# name: (capture, x0, y0, x1, y1, corner radius), in pixels of the capture after statusbar.py (62 px taller).
CROPS = {
    "note": ("files", 42, 1079, 524, 1564, 48),
    "toolbar": ("live", 0, 2161, 1080, 2302, 56),
    "code": ("preview_code", 53, 581, 1027, 842, 40),
    "query": ("search", 42, 274, 1038, 421, 73),
}


def find_browser():
    """Brave/Chrome/Chromium: $BROWSER, then the usual installs."""
    candidates = [os.environ.get("BROWSER", ""),
                  os.path.expandvars(r"%LOCALAPPDATA%\BraveSoftware\Brave-Browser\Application\brave.exe"),
                  r"C:\Program Files\Google\Chrome\Application\chrome.exe",
                  "/Applications/Brave Browser.app/Contents/MacOS/Brave Browser",
                  "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome",
                  shutil.which("chromium") or "", shutil.which("google-chrome") or ""]
    for c in candidates:
        if c and os.path.isfile(c):
            return c
    sys.exit("No Chromium-based browser found; set BROWSER=/path/to/chrome")


def prepare():
    for f in RAW.glob("*.png"):
        if not f.name.startswith("_"):
            statusbar.phone(f, RAW / f"_{f.name}")
    for f in (RAW / "tablet").glob("*.png"):
        if not f.name.startswith("_"):
            statusbar.tablet(f, RAW / "tablet" / f"_{f.name}")
    for name, (shot, *box, _r) in CROPS.items():
        Image.open(RAW / f"_{shot}.png").crop(box).save(RAW / f"_crop_{name}.png")


# Notebook paper with ruled lines and a red margin. The headline is a markdown heading: a red "#" in the margin, Geist
# to read, then a line in Doto (dot matrix) that ends in the editor's red cursor.
CSS = """
@font-face{font-family:Doto;font-weight:100 900;src:url(ASSETS/doto.ttf)}
@font-face{font-family:Geist;font-weight:100 900;src:url(ASSETS/geist.ttf)}
@font-face{font-family:GeistMono;font-weight:100 900;src:url(ASSETS/geist_mono.ttf)}
:root{--ink:#0B0B0A;--muted:#55534E;--red:#E5211C}
*{margin:0;padding:0;box-sizing:border-box}
html,body{width:var(--w);height:var(--h);overflow:hidden}
body{font-family:Geist;color:var(--ink);position:relative;background:linear-gradient(180deg,#FAF9F6,#F1F0EC 50%,#E4E2DD)}
.rules{position:absolute;inset:0;background:repeating-linear-gradient(180deg,transparent 0 calc(var(--rule) - 2px),
 rgba(20,20,30,.075) calc(var(--rule) - 2px) var(--rule))}
.margin{position:absolute;top:0;bottom:0;left:var(--m);width:3px;background:rgba(229,33,28,.42)}
.text{position:absolute;left:calc(var(--m) + 36px)}
.eyebrow{font:500 calc(var(--u) * .2) GeistMono;letter-spacing:.2em;color:var(--muted);text-transform:uppercase;
 display:flex;align-items:center;gap:.7em}
h1{position:relative;margin-top:calc(var(--u) * .22);font:600 var(--u)/1 Geist;letter-spacing:-.042em;white-space:nowrap}
h1 i{position:absolute;right:calc(100% + 60px);font:500 .72em/1.36 GeistMono;color:var(--red)}
h1 em{display:flex;align-items:center;font:900 1.2em/.98 Doto;letter-spacing:-.01em;text-transform:uppercase;margin-top:.05em}
h1 em::after{content:"";width:.07em;height:.74em;margin-left:.1em;background:var(--red);border-radius:.03em}
.sub{margin-top:calc(var(--u) * .2);font:400 calc(var(--u) * .3)/1.38 Geist;color:var(--muted);text-wrap:pretty}
.mark{display:flex;align-items:center;gap:.4em;font:900 calc(var(--u) * .36) Doto;letter-spacing:.04em}
.mark img{width:1.6em;height:1.6em;border-radius:24%}
.dev{position:absolute;background:linear-gradient(150deg,#4a4a4c,#1b1b1c 22%,#2c2c2e 60%,#101011);
 box-shadow:0 60px 100px rgba(40,36,28,.34),0 16px 34px rgba(40,36,28,.22)}
.dev .bez{background:#000}
.dev .scr{overflow:hidden;position:relative}
.dev img{display:block;width:100%}
.dev img.over{position:absolute;inset:0}
.pop{position:absolute;overflow:hidden;box-shadow:0 0 0 2px rgba(255,255,255,.14),0 40px 76px rgba(0,0,0,.42),0 12px 26px rgba(0,0,0,.28)}
.pop img{display:block;width:100%}
.stamp{position:absolute;border-radius:50%;background:var(--red);color:#fff;display:flex;align-items:center;
 justify-content:center;text-align:center;text-transform:uppercase;transform:rotate(-10deg);
 box-shadow:0 22px 44px rgba(120,20,10,.32)}
"""


def uri(name):
    return (RAW / f"_{name}.png").as_uri()


def device(shot, x, y, w, rot=0, z=1, radius=.125, over=None):
    """A device without a brand; `over` is a second capture laid on the first, cut along a slope."""
    rim, bez = max(3, round(w * .008)), round(w * .02)
    r = w * radius
    top = f'<img class="over" src="{uri(over)}" style="clip-path:polygon(62% 0,100% 0,100% 100%,38% 100%)">' if over else ""
    return (f'<div class="dev" style="left:{x}px;top:{y}px;width:{w}px;padding:{rim}px;border-radius:{r}px;'
            f'transform:rotate({rot}deg);z-index:{z}"><div class="bez" style="padding:{bez}px;border-radius:{r - rim}px">'
            f'<div class="scr" style="border-radius:{r - rim - bez}px"><img src="{uri(shot)}">{top}</div></div></div>')


def pop(name, x, y, w, rot=0):
    _shot, x0, _y0, x1, _y1, r = CROPS[name]
    return (f'<div class="pop" style="left:{x}px;top:{y}px;width:{w}px;border-radius:{r * w / (x1 - x0):.0f}px;'
            f'transform:rotate({rot}deg);z-index:5"><img src="{uri("crop_" + name)}"></div>')


def text(s, top, width, u, mark=False):
    # Doto is monospaced: .62 em a letter, and the cursor. Long lines get smaller to fit.
    size = min(1.2, width / u / (len(s["accent"]) * .62 + .25))
    brand = f'<div class="mark" style="margin-bottom:calc(var(--u) * .42)"><img src="ASSETS/icon.png">DOTNOTE</div>' if mark else ""
    return (f'<div class="text" style="top:{top}px;width:{width}px">{brand}<div class="eyebrow">{s["eyebrow"]}</div>'
            f'<h1><i>#</i>{s["title"]}<em style="font-size:{size:.3f}em">{s["accent"]}</em></h1><div class="sub">{s["sub"]}</div></div>')


def page(body, w, h, m, u, rule):
    css = CSS.replace("ASSETS", (ROOT / "assets").as_uri())
    body = body.replace("ASSETS", (ROOT / "assets").as_uri())
    return (f'<!doctype html><html><head><meta charset="utf-8"><style>{css}:root{{--w:{w}px;--h:{h}px;--m:{m}px;--u:{u}px;'
            f'--rule:{rule}px}}</style></head><body><div class="rules"></div><div class="margin"></div>{body}</body></html>')


def stamp(x, y, d):
    return (f'<div class="stamp" style="left:{x}px;top:{y}px;width:{d}px;height:{d}px;font:900 {d * .17:.0f}px/1.05 Doto;'
            f'z-index:6">Open<br>source</div>')


# ---------------------------------------------------------------- the pictures

FILES = dict(eyebrow="Markdown notes", title="Your notes", accent="Your folder",
             sub="Plain .md files in a folder you pick. No account, no lock-in.")
LIVE = dict(eyebrow="Live editor", title="Write in", accent="Markdown",
            sub="The syntax hides as you type and comes back on the line you edit.")
PREVIEW = dict(eyebrow="Preview", title="Read it", accent="Clearly", sub="Tables, images, quotes, and code in colour.")
SPLIT = dict(eyebrow="Split view", title="Side by", accent="Side",
             sub="Write on the left, see the result on the right.")
SEARCH = dict(eyebrow="Search", title="Find any", accent="Note fast",
              sub="By name or by the text inside. Not there yet? Create it.")
TREE = dict(eyebrow="Two layouts", title="Cards", accent="Or tree",
            sub="Folders with previews, or the whole vault as a tree.")
LIGHT = dict(eyebrow="Your way", title="Dark", accent="Or light", sub="Easy on the eyes, day and night. In nine languages.")

PHONE = [
    ("01_files", FILES, device("files", 300, 730, 700) + pop("note", 96, 1290, 400, -5) + stamp(846, 1640, 200)),
    ("02_live", LIVE, device("live", 210, 660, 760, 4) + pop("toolbar", 60, 1610, 960, -3)),
    ("03_preview", PREVIEW, device("preview_code", 210, 640, 740) + pop("code", 70, 1040, 940, -3)),
    ("04_search", SEARCH, device("search", 230, 690, 740, -4) + pop("query", 76, 830, 930, 2)),
    ("05_tree", TREE, device("files", 60, 700, 600, -5) + device("list", 460, 800, 600, 5, 2)),
    ("06_light", LIGHT, device("files", 200, 660, 780, 0, 1, over="files_light")),
]
TABLET = [
    ("tablet/01_files", FILES, "tablet/_files", stamp(600, 1130, 210)), ("tablet/02_live", LIVE, "tablet/_live", ""),
    ("tablet/03_split", SPLIT, "tablet/_split", ""), ("tablet/04_search", SEARCH, "tablet/_search", ""),
    ("tablet/05_tree", TREE, "tablet/_list", ""), ("tablet/06_light", LIGHT, "tablet/_files", ""),
]


def render(browser, html, name, w, h):
    src = RAW / f"_{name.replace('/', '_')}.html"
    src.write_text(html, encoding="utf-8")
    out = OUT / f"{name}.png"
    out.parent.mkdir(exist_ok=True)
    subprocess.run([browser, "--headless=new", "--disable-gpu", "--hide-scrollbars", "--force-device-scale-factor=1",
                    f"--window-size={w},{h}", "--allow-file-access-from-files", "--virtual-time-budget=3000",
                    f"--screenshot={out}", src.as_uri()], check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    img = Image.open(out).convert("RGB")
    if img.size != (w, h):
        sys.exit(f"{name}: got {img.size}, wanted {(w, h)}")
    img.save(out, optimize=True)
    print(out.relative_to(ROOT.parent))


def main():
    browser = find_browser()
    prepare()
    for name, words, body in PHONE:
        first = name.startswith("01")
        render(browser, page(text(words, 84 if first else 130, 850, 124, first) + body, 1080, 1920, 136, 124, 60), name, 1080, 1920)
    for name, words, shot, extra in TABLET:
        # uri() adds the "_": tablet captures carry it after their folder already.
        body = device("SHOT", 900, 205, 1590, radius=.034, over="OVER" if "light" in name else None).replace(
            uri("SHOT"), (RAW / f"{shot}.png").as_uri()).replace(uri("OVER"), (RAW / "tablet/_light.png").as_uri())
        render(browser, page(text(words, 330, 640, 112, True) + body + extra, 2560, 1440, 150, 112, 72), name, 2560, 1440)
    feature = dict(FILES, sub="Live editor, git sync and locked notes.")
    render(browser, page(text(feature, 84, 440, 62, True) + device("files", 620, 60, 230, -6) + device("live", 800, 110, 230, 5, 2),
                         1024, 500, 62, 62, 28), "feature_graphic", 1024, 500)


if __name__ == "__main__":
    main()
