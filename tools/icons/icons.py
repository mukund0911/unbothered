"""App icon candidates for Unbothered.

Each icon is a solid background color plus foreground shapes on the 108 x 108 adaptive-icon
grid (keep content inside the 66 dp safe circle centred at 54, 54). For every candidate this
writes an SVG preview, the Android foreground and monochrome vector drawables, and the
background color:  python3 tools/icons/icons.py

To switch the app icon:  python3 tools/icons/icons.py --use <key>
"""
import math
import pathlib
import sys

OUT = pathlib.Path(__file__).parent / "candidates"
RES = pathlib.Path(__file__).resolve().parents[2] / "app" / "src" / "main" / "res"


def circle(cx, cy, r):
    return f"M{cx - r},{cy} a{r},{r} 0 1,0 {2 * r},0 a{r},{r} 0 1,0 {-2 * r},0 Z"


def ellipse(cx, cy, rx, ry):
    return f"M{cx - rx},{cy} a{rx},{ry} 0 1,0 {2 * rx},0 a{rx},{ry} 0 1,0 {-2 * rx},0 Z"


def rrect(x, y, w, h, r):
    return (f"M{x + r},{y} H{x + w - r} A{r},{r} 0 0,1 {x + w},{y + r} V{y + h - r} "
            f"A{r},{r} 0 0,1 {x + w - r},{y + h} H{x + r} A{r},{r} 0 0,1 {x},{y + h - r} "
            f"V{y + r} A{r},{r} 0 0,1 {x + r},{y} Z")


def crescent(ax, ay, ar, bx, by, br):
    """Circle A minus circle B, as one closed path."""
    d = math.hypot(bx - ax, by - ay)
    a = (ar * ar - br * br + d * d) / (2 * d)
    h = math.sqrt(ar * ar - a * a)
    mx, my = ax + a * (bx - ax) / d, ay + a * (by - ay) / d
    p1 = (mx + h * (by - ay) / d, my - h * (bx - ax) / d)
    p2 = (mx - h * (by - ay) / d, my + h * (bx - ax) / d)
    return (f"M{p1[0]:.2f},{p1[1]:.2f} A{ar},{ar} 0 1,0 {p2[0]:.2f},{p2[1]:.2f} "
            f"A{br},{br} 0 0,1 {p1[0]:.2f},{p1[1]:.2f} Z")


def star(cx, cy, r):
    k = r * 0.28
    return (f"M{cx},{cy - r} Q{cx + k},{cy - k} {cx + r},{cy} Q{cx + k},{cy + k} {cx},{cy + r} "
            f"Q{cx - k},{cy + k} {cx - r},{cy} Q{cx - k},{cy - k} {cx},{cy - r} Z")


def arc(cx, cy, r, start_deg, sweep_deg):
    a0, a1 = math.radians(start_deg), math.radians(start_deg + sweep_deg)
    x0, y0 = cx + r * math.cos(a0), cy + r * math.sin(a0)
    x1, y1 = cx + r * math.cos(a1), cy + r * math.sin(a1)
    return f"M{x0:.2f},{y0:.2f} A{r},{r} 0 0,1 {x1:.2f},{y1:.2f}"


# Shape: dict(d=path, fill=color|None, stroke=color|None, w=width, evenodd=bool,
#             mono=True (both versions) | False (color only) | "only" (themed/monochrome only))
def S(d, fill=None, stroke=None, w=0, evenodd=False, mono=True):
    return dict(d=d, fill=fill, stroke=stroke, w=w, evenodd=evenodd, mono=mono)


ICONS = {
    "rope": dict(
        name="Velvet rope", bg="#16131A",
        note="Brass stanchions and a red rope: only callers on your list get in.",
        shapes=[
            S("M38,52 Q54,70 70,52", stroke="#C42B3C", w=4.5),
            S(rrect(36, 46, 4, 26, 1), fill="#E3B24F"),
            S(rrect(68, 46, 4, 26, 1), fill="#E3B24F"),
            S(circle(38, 44, 4.2), fill="#F2CF7A"),
            S(circle(70, 44, 4.2), fill="#F2CF7A"),
            S(ellipse(38, 73, 7.5, 2.4), fill="#E3B24F"),
            S(ellipse(70, 73, 7.5, 2.4), fill="#E3B24F"),
        ],
    ),
    "shades": dict(
        name="Unbothered", bg="#6CB6FF",
        note="The voicemail symbol, worn as sunglasses. Spam goes to voicemail; you stay cool.",
        shapes=[
            S(circle(40, 54, 12) + " " + circle(68, 54, 12) + " " + rrect(40, 62.5, 28, 3.5, 1.2),
              fill="#0E1A2B"),
            S(arc(40, 54, 7.5, 200, 55), stroke="#FFFFFF", w=2.2, mono=False),
            S(arc(68, 54, 7.5, 200, 55), stroke="#FFFFFF", w=2.2, mono=False),
        ],
    ),
    "nopitch": dict(
        name="No pitch", bg="#0E3A2C",
        note="A speech bubble with the dollar sign struck out. Aimed squarely at loan offers.",
        shapes=[
            S(rrect(29, 31, 50, 40, 13) + " M38,70 L34,82 L50,70 Z", fill="#F3EADB", mono=False),
            S(rrect(30.75, 32.75, 46.5, 36.5, 11.5), stroke="#000", w=3.5, mono="only"),
            S("M38.5,70.5 L35,80 L48,70.5", stroke="#000", w=3.5, mono="only"),
            S("M61,47.5 C59.5,43.5 48.5,43 48,48.5 C47.5,53 52,53.6 54,54 "
              "C57,54.6 61.5,55.6 60.5,60 C59.5,64.8 49,64.6 47,60.5", stroke="#0E3A2C", w=3.6),
            S("M54,39.5 V68.5", stroke="#0E3A2C", w=3.6),
            S("M42,65 L66,41", stroke="#F3EADB", w=8.5, mono=False),
            S("M42,65 L66,41", stroke="#FF5A3C", w=4),
        ],
    ),
    "sieve": dict(
        name="Sieve", bg="#121831",
        note="Many calls go in, one comes out. The spam is the red; the call worth taking is mint.",
        shapes=[
            S("M31,43 H77 L59,61 V73 L49,78 V61 Z", fill="#E8ECF6"),
            S(circle(40, 35, 3.2), fill="#FF5C6A"),
            S(circle(49, 31, 3.2), fill="#FF5C6A"),
            S(circle(58, 35, 3.2), fill="#FF5C6A"),
            S(circle(67, 31, 3.2), fill="#FF5C6A"),
            S(circle(54, 86, 3.6), fill="#5EF0B5"),
        ],
    ),
    "moon": dict(
        name="Quiet hours", bg="#1E1650",
        note="A crescent moon over still water: unknown callers never wake you.",
        shapes=[
            S(crescent(52, 52, 22, 62, 45, 18.5), fill="#F6DD94"),
            S(star(72, 34, 4.2), fill="#F6DD94"),
            S(star(79, 50, 2.6), fill="#C9BCF5"),
            S("M40,80 H68", stroke="#5C4FB0", w=2.4),
        ],
    ),
    "wall": dict(
        name="Sound wall", bg="#F1ECE2",
        note="Ring waves hit a wall and stop. A single dot, the call that matters, gets past.",
        shapes=[
            S(arc(50, 54, 8, 145, 70), stroke="#B9B1A3", w=3),
            S(arc(50, 54, 15, 145, 70), stroke="#9A9183", w=3),
            S(arc(50, 54, 22, 145, 70), stroke="#7A7264", w=3),
            S(rrect(52, 31, 7, 46, 3.5), fill="#1A1814"),
            S(circle(70, 54, 4.5), fill="#FF5A1F"),
        ],
    ),
}


def keep(s, mono):
    return s["mono"] is not False if mono else s["mono"] != "only"


def svg_shape(s, mono=False):
    if not keep(s, mono):
        return ""
    fill = ("#000" if mono else s["fill"]) if s["fill"] else "none"
    attrs = f'd="{s["d"]}" fill="{fill}"'
    if s["evenodd"]:
        attrs += ' fill-rule="evenodd"'
    if s["stroke"]:
        stroke = "#000" if mono else s["stroke"]
        attrs += f' stroke="{stroke}" stroke-width="{s["w"]}" stroke-linecap="round" stroke-linejoin="round"'
    return f"  <path {attrs}/>\n"


def svg(icon, size=512):
    body = "".join(svg_shape(s) for s in icon["shapes"])
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108" width="{size}" height="{size}">\n'
            f'  <rect width="108" height="108" fill="{icon["bg"]}"/>\n{body}</svg>\n')


def vector(icon, mono=False):
    out = []
    for s in icon["shapes"]:
        if not keep(s, mono):
            continue
        a = [f'android:pathData="{s["d"]}"']
        if s["fill"]:
            a.append(f'android:fillColor="{"#FF000000" if mono else s["fill"]}"')
        if s["evenodd"]:
            a.append('android:fillType="evenOdd"')
        if s["stroke"]:
            a += [f'android:strokeColor="{"#FF000000" if mono else s["stroke"]}"',
                  f'android:strokeWidth="{s["w"]}"', 'android:strokeLineCap="round"',
                  'android:strokeLineJoin="round"']
        out.append("    <path\n        " + "\n        ".join(a) + " />")
    return ('<?xml version="1.0" encoding="utf-8"?>\n'
            '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
            '    android:width="108dp" android:height="108dp"\n'
            '    android:viewportWidth="108" android:viewportHeight="108">\n'
            + "\n".join(out) + "\n</vector>\n")


def write_all():
    for key, icon in ICONS.items():
        d = OUT / key
        d.mkdir(parents=True, exist_ok=True)
        (d / "icon.svg").write_text(svg(icon))
        (d / "ic_launcher_foreground.xml").write_text(vector(icon))
        (d / "ic_launcher_monochrome.xml").write_text(vector(icon, mono=True))
        (d / "background.txt").write_text(icon["bg"] + "\n")


def use(key):
    icon = ICONS[key]
    (RES / "drawable" / "ic_launcher_foreground.xml").write_text(vector(icon))
    (RES / "drawable" / "ic_launcher_monochrome.xml").write_text(vector(icon, mono=True))
    (RES / "values" / "colors.xml").write_text(
        '<?xml version="1.0" encoding="utf-8"?>\n<resources>\n'
        f'    <color name="ic_launcher_background">{icon["bg"]}</color>\n'
        '    <color name="surface">#F3F6FA</color>\n</resources>\n')
    print(f"App icon set to {key} ({icon['name']})")


if __name__ == "__main__":
    write_all()
    if len(sys.argv) == 3 and sys.argv[1] == "--use":
        use(sys.argv[2])
