"""Builds the Play Store screenshots and feature graphic as HTML in the Dotline style, rendered
with headless Chromium. Run: python store_assets/template/build.py  ->  store_assets/android/ (phone) and android/tablet/.

Raw captures in raw/ are 1080 x 2362 phone screenshots (status bar 09:41, no notifications).
"""
import glob, os, pathlib, shutil, subprocess, sys

ROOT = pathlib.Path(__file__).parent
RAW = ROOT / "raw"
OUT = ROOT.parent / "android"
OUT.mkdir(exist_ok=True)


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


BROWSER = find_browser()

# Lucide line icons (the app's DotlineIcons), 24 x 24.
ICONS = {
    "note": "M6 22a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h8a2.4 2.4 0 0 1 1.704.706l3.588 3.588A2.4 2.4 0 0 1 20 8v12a2 2 0 0 1-2 2zM14 2v5a1 1 0 0 0 1 1h5M10 9H8M16 13H8M16 17H8",
    "grid": "M4 3h5a1 1 0 0 1 1 1v5a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1zM15 3h5a1 1 0 0 1 1 1v5a1 1 0 0 1-1 1h-5a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1zM15 14h5a1 1 0 0 1 1 1v5a1 1 0 0 1-1 1h-5a1 1 0 0 1-1-1v-5a1 1 0 0 1 1-1zM4 14h5a1 1 0 0 1 1 1v5a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1v-5a1 1 0 0 1 1-1z",
    "list": "M3 5h.01M3 12h.01M3 19h.01M8 5h13M8 12h13M8 19h13",
    "lock": "M5 11h14a2 2 0 0 1 2 2v7a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-7a2 2 0 0 1 2 -2zM7 11V7a5 5 0 0 1 10 0v4",
    "git": "M15 6a9 9 0 0 0-9 9V3M15 6a3 3 0 1 0 6 0a3 3 0 1 0 -6 0zM3 18a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z",
    "edit": "M21.174 6.812a1 1 0 0 0-3.986-3.987L3.842 16.174a2 2 0 0 0-.5.83l-1.321 4.352a.5.5 0 0 0 .623.622l4.353-1.32a2 2 0 0 0 .83-.497zM15 5l4 4",
    "code": "M16 18l6-6-6-6M8 6l-6 6 6 6",
    "eye": "M2.062 12.348a1 1 0 0 1 0-.696 10.75 10.75 0 0 1 19.876 0 1 1 0 0 1 0 .696 10.75 10.75 0 0 1-19.876 0M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z",
    "check": "M3 17l2 2 4-4M3 7l2 2 4-4M13 6h8M13 12h8M13 18h8",
    "table": "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2zM3 9h18M3 15h18M9 3v18M15 3v18",
    "image": "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2zM9 9m-2 0a2 2 0 1 0 4 0a2 2 0 1 0-4 0M21 15l-3.086-3.086a2 2 0 0 0-2.828 0L6 21",
    "search": "M21 21l-4.34-4.34M3 11a8 8 0 1 0 16 0a8 8 0 1 0 -16 0z",
    "plus": "M5 12h14M12 5v14",
    "folder": "M20 20a2 2 0 0 0 2-2V8a2 2 0 0 0-2-2h-7.9a2 2 0 0 1-1.69-.9L9.6 3.9A2 2 0 0 0 7.93 3H4a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2Z",
    "pin": "M12 17v5M9 10.76a2 2 0 0 1-1.11 1.79l-1.78.9A2 2 0 0 0 5 15.24V16a1 1 0 0 0 1 1h12a1 1 0 0 0 1-1v-.76a2 2 0 0 0-1.11-1.79l-1.78-.9A2 2 0 0 1 15 10.76V7a1 1 0 0 1 1-1 2 2 0 0 0 0-4H8a2 2 0 0 0 0 4 1 1 0 0 1 1 1z",
    "moon": "M12 3a6 6 0 0 0 9 9 9 9 0 1 1-9-9Z",
    "sun": "M12 8a4 4 0 1 0 0 8a4 4 0 1 0 0-8zM12 2v2M12 20v2M4.93 4.93l1.41 1.41M17.66 17.66l1.41 1.41M2 12h2M20 12h2M6.34 17.66l-1.41 1.41M19.07 4.93l-1.41 1.41",
    "language": "M5 8l6 6M4 14l6-6 2-3M2 5h12M7 2h1M22 22l-5-10-5 10M14 18h6",
    "columns": "M3 5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2zM12 3v18",
    "widget": "M4 3h6a1 1 0 0 1 1 1v16a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1zM14 3h6a1 1 0 0 1 1 1v5a1 1 0 0 1-1 1h-6a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1zM14 14h6a1 1 0 0 1 1 1v5a1 1 0 0 1-1 1h-6a1 1 0 0 1-1-1v-5a1 1 0 0 1 1-1z",
}


def icon(name, size):
    return (f'<svg viewBox="0 0 24 24" width="{size}" height="{size}" fill="none" stroke="currentColor" '
            f'stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><path d="{ICONS[name]}"/></svg>')


# Dotline: black ground, white ink, one red signal; Doto (dot matrix) for display, Geist to read,
# Geist Mono for labels.
BASE_CSS = """
@font-face{font-family:Doto;font-weight:100 900;src:url(assets/doto.ttf)}
@font-face{font-family:Geist;font-weight:100 900;src:url(assets/geist.ttf)}
@font-face{font-family:GeistMono;font-weight:100 900;src:url(assets/geist_mono.ttf)}
:root{--bg:#000;--surface:#111;--raised:#1C1C1C;--line:rgba(255,255,255,.12);--ink:#fff;--muted:#A6A6A6;
 --faint:#808080;--red:#E5211C}
*{margin:0;padding:0;box-sizing:border-box}
html,body{width:var(--w);height:var(--h);overflow:hidden;background:var(--bg)}
body{font-family:Geist;color:var(--ink);position:relative}
.grid{position:absolute;inset:0;background:radial-gradient(rgba(255,255,255,.07) 1.6px,transparent 1.9px) 0 0/28px 28px}
.glow{position:absolute;inset:0;background:radial-gradient(900px 700px at 85% 70%,rgba(229,33,28,.10),transparent 65%)}
.mark{display:flex;align-items:center;gap:20px}
.mark img{border-radius:22%}
.word{font:800 var(--word) Doto;letter-spacing:.04em}
.dots{display:flex;gap:12px}
.dots b{display:block;border-radius:50%;background:var(--ink)}
.dots b:last-child{background:var(--red)}
.matrix{position:absolute;display:grid;gap:var(--g)}
.matrix b{display:block;width:var(--d);height:var(--d);border-radius:50%;background:rgba(255,255,255,.14)}
.matrix b.on{background:rgba(255,255,255,.85)}
.matrix b.red{background:var(--red)}
"""


def dots(size):
    return '<div class="dots">' + "".join(f'<b style="width:{size}px;height:{size}px"></b>' for _ in range(3)) + "</div>"


def matrix(rows, d, gap, style):
    """A dot-matrix block like the app icon: rows of '.', 'o' (lit) and 'r' (the red dot)."""
    cols = len(rows[0])
    cells = "".join(f'<b class="{dict(o="on", r="red").get(c, "")}"></b>' for row in rows for c in row)
    return (f'<div class="matrix" style="--d:{d}px;--g:{gap}px;grid-template-columns:repeat({cols},{d}px);{style}">'
            f"{cells}</div>")


PHONE_CSS = """
.phone{position:absolute;background:#0b0b0b;border:2px solid #2a2a2a;
 box-shadow:0 0 0 1px rgba(255,255,255,.06),0 50px 100px rgba(0,0,0,.8)}
.phone .screen{overflow:hidden;position:relative}
.phone img{display:block;width:100%}
"""


def phone(img, width, extra=""):
    radius = int(width * 0.11)
    bez = int(width * 0.026)
    return (f'<div class="phone" style="width:{width}px;padding:{bez}px;border-radius:{radius}px;{extra}">'
            f'<div class="screen" style="border-radius:{radius - bez}px"><img src="{img}"></div></div>')


SHOT_CSS = """
:root{--w:1080px;--h:1920px;--word:44px}
.top{position:absolute;left:84px;right:84px;top:72px}
.brand{display:flex;align-items:center;justify-content:space-between}
.eyebrow{margin-top:52px;font:500 24px GeistMono;letter-spacing:.2em;color:var(--faint);text-transform:uppercase}
.eyebrow b{color:var(--red);font-weight:500}
h1{margin-top:16px;font:900 96px/1.02 Doto;letter-spacing:.01em;text-transform:uppercase}
h1 em{font-style:normal;color:var(--red);display:block}
.sub{margin-top:22px;font:400 32px/1.4 Geist;color:var(--muted);max-width:880px}
.chips{position:absolute;left:0;top:490px;width:256px;display:flex;flex-direction:column;gap:14px}
.chip{background:var(--surface);border:1.5px solid var(--line);border-radius:28px;padding:18px 8px 14px;
 text-align:center}
.chip i{display:inline-flex;width:56px;height:56px;border-radius:50%;background:var(--raised);color:var(--ink);
 align-items:center;justify-content:center}
.chip span{display:block;margin-top:10px;font:500 19px/1.3 GeistMono;letter-spacing:.08em;color:var(--ink);
 text-transform:uppercase}
.side{position:absolute;right:16px;top:700px;writing-mode:vertical-rl;font:500 22px GeistMono;letter-spacing:.5em;
 color:var(--faint)}
.side b{color:var(--red);font-weight:500}
.sticker{position:absolute;left:84px;bottom:84px;width:190px;height:190px;border-radius:50%;background:var(--red);
 color:#fff;display:flex;align-items:center;justify-content:center;text-align:center;font:900 32px/1.05 Doto;
 text-transform:uppercase;transform:rotate(-10deg);box-shadow:0 24px 48px rgba(0,0,0,.6)}
"""

# The app icon as a matrix: three rows of three, the middle right red, the last one dim.
ICON_ROWS = ["ooo", "oor", "oo."]


def screenshot_html(s):
    chips = "".join(f'<div class="chip"><i>{icon(ic, 34)}</i><span>{label}</span></div>' for ic, label in s["chips"])
    sticker = f'<div class="sticker">{s["sticker"]}</div>' if s.get("sticker") else ""
    deco = matrix(["oooo.", "ooo..", "oor..", "o....", "....."], 22, 22, "left:-60px;top:1330px;opacity:.9")
    return f"""<!doctype html><html><head><meta charset="utf-8"><style>{BASE_CSS}{PHONE_CSS}{SHOT_CSS}</style></head>
<body><div class="grid"></div><div class="glow"></div>
{deco}
<div class="top">
  <div class="brand"><div class="mark"><img src="assets/icon.png" width="64" height="64"><span class="word">DOTNOTE</span></div>{dots(16)}</div>
  <div class="eyebrow">{s["eyebrow"]}</div>
  <h1>{s["title"]}<em>{s["accent"]}</em></h1>
  <div class="sub">{s["sub"]}</div>
  <div class="chips">{chips}</div>
</div>
{phone(s["img"], 620, extra="left:372px;top:560px")}
{sticker}
<div class="side">PLAIN <b>·</b> MARKDOWN <b>·</b> YOURS</div>
</body></html>"""


SHOT_CSS_CHIPS = """
.chips{display:flex;gap:16px}
.chip{background:var(--surface);border:1.5px solid var(--line);border-radius:28px;text-align:center}
.chip i{display:inline-flex;border-radius:50%;background:var(--raised);color:var(--ink);align-items:center;justify-content:center}
.chip span{display:block;margin-top:14px;font:500 19px/1.3 GeistMono;letter-spacing:.08em;color:var(--ink);text-transform:uppercase}
"""

SCREENS = [
    dict(name="01_files", img="files.png", eyebrow="Markdown notes <b>·</b> your folder",
         title="Your notes", accent="Your folder",
         sub="Plain .md files in a folder you pick. No account, no database, no lock-in.",
         chips=[("note", "Plain<br>.md"), ("grid", "Grid &amp;<br>tree"), ("lock", "Locked<br>notes"), ("git", "Git<br>sync")],
         sticker="Open<br>source"),
    dict(name="02_live", img="live.png", eyebrow="Live editor",
         title="Write in", accent="Markdown",
         sub="Live mode hides the syntax as you type. The markers come back on the line you edit.",
         chips=[("edit", "Live"), ("code", "Source"), ("eye", "Preview"), ("check", "Tasks &amp;<br>lists")]),
    dict(name="03_preview", img="preview_code.png", eyebrow="Preview",
         title="Read it", accent="Clearly",
         sub="Headings, quotes, tables, images and code with syntax colours.",
         chips=[("code", "Code<br>colours"), ("table", "Tables"), ("image", "Images"), ("check", "Task<br>lists")]),
    dict(name="04_search", img="search.png", eyebrow="Quick switcher",
         title="Find any", accent="Note fast",
         sub="Search every note by name and jump straight in, or create it if it isn't there yet.",
         chips=[("search", "By<br>name"), ("folder", "Every<br>folder"), ("plus", "Create<br>on the go"), ("pin", "Pin<br>notes")]),
    dict(name="05_tree", img="list.png", eyebrow="Two layouts",
         title="Grid", accent="or tree",
         sub="Browse folder by folder with previews, or see the whole vault as a tree.",
         chips=[("grid", "Grid"), ("list", "Tree"), ("pin", "Open<br>notes"), ("widget", "Home<br>widget")]),
    dict(name="06_light", img="files_light.png", eyebrow="Your way",
         title="Dark", accent="or light",
         sub="Dark first, light when you want it, in nine languages. Phones and tablets.",
         chips=[("moon", "Dark"), ("sun", "Light"), ("language", "9<br>languages"), ("lock", "Fingerprint<br>unlock")]),
]

# Tablet (landscape, 2560 x 1440, 16:9 as Play wants for featuring): the whole 1920 x 1200 capture
# in a tablet frame, never cut off. Captures live in raw/tablet/.
TABLET_CSS = """
:root{--w:2560px;--h:1440px;--word:46px}
.tablet{position:absolute;background:#0b0b0b;border:2px solid #2a2a2a;padding:22px;border-radius:56px;
 box-shadow:0 0 0 1px rgba(255,255,255,.06),0 50px 100px rgba(0,0,0,.8)}
.tablet .screen{overflow:hidden;border-radius:34px}
.tablet img{display:block;width:100%}
.tl{position:absolute;left:110px;top:100px;width:720px}
.tl .eyebrow{margin-top:70px;font:500 26px GeistMono;letter-spacing:.2em;color:var(--faint);text-transform:uppercase}
.tl .eyebrow b{color:var(--red);font-weight:500}
.tl h1{margin-top:22px;font:900 100px/1.04 Doto;letter-spacing:.01em;text-transform:uppercase}
.tl h1 em{font-style:normal;color:var(--red);display:block}
.tl .sub{margin-top:30px;font:400 34px/1.4 Geist;color:var(--muted);max-width:680px}
.tl .chips{display:grid;grid-template-columns:1fr 1fr;gap:16px;margin-top:44px;max-width:640px}
.tl .chip{padding:20px 8px 18px}
.tl .chip i{width:60px;height:60px}
.tl .chip span{font-size:18px}
.tdots{position:absolute;right:110px;top:100px}
.tsticker{position:absolute;left:640px;bottom:90px;width:190px;height:190px;border-radius:50%;background:var(--red);
 color:#fff;display:flex;align-items:center;justify-content:center;text-align:center;font:900 32px/1.05 Doto;
 text-transform:uppercase;transform:rotate(-10deg);box-shadow:0 24px 48px rgba(0,0,0,.6)}
"""

TABLET_SCREENS = [
    dict(name="tablet/01_files", img="tablet/files.png", eyebrow="Markdown notes <b>·</b> your folder",
         title="Your notes", accent="Your folder",
         sub="Plain .md files in a folder you pick. No account, no database, no lock-in.",
         chips=[("note", "Plain<br>.md"), ("grid", "Grid &amp;<br>tree"), ("lock", "Locked<br>notes"), ("git", "Git<br>sync")],
         sticker="Open<br>source"),
    dict(name="tablet/02_live", img="tablet/live.png", eyebrow="Live editor",
         title="Write in", accent="Markdown",
         sub="Live mode hides the syntax as you type. Tabs keep your open notes one tap away.",
         chips=[("edit", "Live"), ("code", "Source"), ("eye", "Preview"), ("check", "Tasks &amp;<br>lists")]),
    dict(name="tablet/03_split", img="tablet/split.png", eyebrow="Split view",
         title="Side by", accent="Side",
         sub="Write the markdown on the left and watch the result on the right, with code colours.",
         chips=[("code", "Source"), ("eye", "Preview"), ("columns", "Split"), ("note", "Tabs")]),
    dict(name="tablet/04_search", img="tablet/search.png", eyebrow="Quick switcher",
         title="Find any", accent="Note fast",
         sub="Search every note by name and jump straight in, or create it if it isn't there yet.",
         chips=[("search", "By<br>name"), ("folder", "Every<br>folder"), ("plus", "Create<br>on the go"), ("pin", "Pin<br>notes")]),
    dict(name="tablet/05_tree", img="tablet/list.png", eyebrow="Two layouts",
         title="Grid", accent="or tree",
         sub="Browse folder by folder with previews, or see the whole vault as a tree.",
         chips=[("grid", "Grid"), ("list", "Tree"), ("pin", "Open<br>notes"), ("widget", "Home<br>widget")]),
    dict(name="tablet/06_light", img="tablet/light.png", eyebrow="Your way",
         title="Dark", accent="or light",
         sub="Dark first, light when you want it, in nine languages. Phones and tablets.",
         chips=[("moon", "Dark"), ("sun", "Light"), ("language", "9<br>languages"), ("lock", "Fingerprint<br>unlock")]),
]


def tablet_html(s):
    chips = "".join(f'<div class="chip"><i>{icon(ic, 30)}</i><span>{label}</span></div>' for ic, label in s["chips"])
    sticker = f'<div class="tsticker">{s["sticker"]}</div>' if s.get("sticker") else ""
    deco = matrix(["oooo.", "ooo..", "oor..", "o....", "....."], 24, 24, "left:-60px;top:1000px;opacity:.9")
    return f"""<!doctype html><html><head><meta charset="utf-8"><style>{BASE_CSS}{SHOT_CSS_CHIPS}{TABLET_CSS}</style></head>
<body><div class="grid"></div><div class="glow"></div>
{deco}
<div class="tl">
  <div class="mark"><img src="assets/icon.png" width="68" height="68"><span class="word">DOTNOTE</span></div>
  <div class="eyebrow">{s["eyebrow"]}</div>
  <h1>{s["title"]}<em>{s["accent"]}</em></h1>
  <div class="sub">{s["sub"]}</div>
  <div class="chips">{chips}</div>
</div>
<div class="tablet" style="left:880px;top:212px;width:1570px"><div class="screen"><img src="{s["img"]}"></div></div>
{sticker}
</body></html>"""


FG_CSS = """
:root{--w:1024px;--h:500px;--word:26px}
.l{position:absolute;left:52px;top:48px;width:500px}
.l .eyebrow{margin-top:34px;font:500 14px GeistMono;letter-spacing:.2em;color:var(--faint);text-transform:uppercase}
.l .eyebrow b{color:var(--red);font-weight:500}
.l h1{margin-top:10px;font:900 60px/1.02 Doto;text-transform:uppercase}
.l h1 em{font-style:normal;color:var(--red);display:block}
.l .sub{margin-top:16px;font:400 18px/1.4 Geist;color:var(--muted);max-width:430px}
"""


def feature_html():
    deco = matrix(ICON_ROWS, 16, 16, "left:52px;top:388px")
    return f"""<!doctype html><html><head><meta charset="utf-8"><style>{BASE_CSS}{PHONE_CSS}{FG_CSS}</style></head>
<body><div class="grid"></div><div class="glow"></div>
{deco}
<div class="l">
  <div class="mark"><img src="assets/icon.png" width="40" height="40"><span class="word">DOTNOTE</span></div>
  <div class="eyebrow">Markdown notes <b>·</b> your folder</div>
  <h1>Your notes<em>Your folder</em></h1>
  <div class="sub">Plain .md files you own. Live editor, git sync and locked notes.</div>
</div>
{phone("files.png", 220, extra="left:590px;top:56px;transform:rotate(-6deg)")}
{phone("live.png", 220, extra="left:760px;top:104px;transform:rotate(5deg)")}
</body></html>"""


def render(html, name, w, h):
    page = RAW / f"_{name.replace('/', '_')}.html"
    # Assets live next to build.py; raw screenshots next to the page.
    page.write_text(html.replace('src="assets/', f'src="{(ROOT / "assets").as_uri()}/')
                        .replace("url(assets/", f"url({(ROOT / 'assets').as_uri()}/"), encoding="utf-8")
    out = OUT / f"{name}.png"
    out.parent.mkdir(exist_ok=True)
    subprocess.run([BROWSER, "--headless=new", "--disable-gpu", "--hide-scrollbars", "--force-device-scale-factor=1",
                    f"--window-size={w},{h}", "--allow-file-access-from-files", "--virtual-time-budget=3000",
                    f"--screenshot={out}", page.as_uri()], check=True,
                   stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    print(out)


if __name__ == "__main__":
    for s in SCREENS:
        render(screenshot_html(s), s["name"], 1080, 1920)
    render(feature_html(), "feature_graphic", 1024, 500)
    for s in TABLET_SCREENS:
        render(tablet_html(s), s["name"], 2560, 1440)
