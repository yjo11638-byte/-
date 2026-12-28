"""What the people of the towns are made of. They are little round figures: a big head, big shining eyes, short arms
and legs and hands like mittens. Who they are stands in people.py.
Heads, hair and hats are drawn in the old head space of kit.py and blown up by Doll; the body has its own small measures."""
from heads import *
from mathutils.bvhtree import BVHTree
import kit

UP, FRONT = V((0, 0, 1)), V((0, -1, 0))
LID = .60                                                   # how far in front of the face the closed eyes are kept; the game puts them on for a blink

SMALL = {
    'root': (0, 0, 0), 'pelvis': (0, 0, .40), 'spine': (0, 0, .48), 'chest': (0, 0, .58), 'neck': (0, 0, .76), 'head': (0, 0, .775),
    'clav.L': (.05, 0, .72), 'armU.L': (.132, 0, .700), 'armL.L': (.214, .004, .620), 'hand.L': (.290, -.010, .536), 'held.L': (.322, -.018, .500),
    'thigh.L': (.070, 0, .38), 'shin.L': (.075, -.004, .235), 'foot.L': (.078, .008, .085),
    'cape1': (0, .10, .70), 'cape2': (0, .15, .50), 'cape3': (0, .18, .30), 'skirtF': (0, -.07, .41), 'skirtB': (0, .07, .41), 'skirt.L': (.10, 0, .41), 'halo': (0, .2, .9)}
for _n in [n for n in SMALL if n.endswith('.L')]:
    SMALL[_n[:-1] + 'R'] = (-SMALL[_n][0],) + SMALL[_n][1:]
HEAD = Matrix.Translation((0, 0, .772)) @ Matrix.Diagonal((2.55, 2.12, 2.15, 1)) @ Matrix.Translation((0, -.004, -1.70))


class Doll(Sculpt):
    def __init__(s, name):
        super().__init__(name, {n: (SMALL[n], JOINTS[n][1]) for n in JOINTS})
        s.skull = False

    def add(s, bone, mat, verts, faces, smooth=True, uv=None):
        if s.skull or bone in ('head', 'lid.L', 'lid.R'):
            verts = [HEAD @ V(v) for v in verts]
            if bone in ('lid.L', 'lid.R'):
                verts = [v + V((0, -LID, 0)) for v in verts]
        super().add(bone, mat, verts, faces, smooth, uv)


def tint(c, kind='cloth', **more):
    """A clean material from one colour."""
    h = c.lstrip('#')
    name = '_'.join([kind, h] + [f'{k}{v}' for k, v in sorted(more.items())])
    if name not in MATS:
        q = [int(h[i:i + 2], 16) for i in (0, 2, 4)]
        low, high = {'skin': (.86, .10), 'metal': (.42, .50), 'fur': (.62, .30), 'leather': (.62, .22)}.get(kind, (.70, .20))
        paint(name, '#%02x%02x%02x' % tuple(int(x * low) for x in q), '#' + h, '#%02x%02x%02x' % tuple(int(x + (255 - x) * high) for x in q), kind,
              {'cloth': 7, 'leather': 18, 'fur': 26, 'skin': 6, 'metal': 10, 'stone': 8, 'bone': 12}[kind], {'cloth': .12, 'skin': .02, 'fur': .10, 'leather': .22}.get(kind, .4), **more)
    return name


SKIN = {'fair': '#f6cdb2', 'rose': '#f9d0bd', 'warm': '#eab890', 'tan': '#d59c70', 'brown': '#b07a54', 'deep': '#85583c', 'pale': '#f8ddd0', 'ruddy': '#f0b494', 'elf': '#f8dcbc'}
HAIR = {'gold': '#e8b557', 'straw': '#f2d08a', 'brown': '#7d4f30', 'dark': '#4a3228', 'black': '#332d38', 'red': '#c9532a', 'copper': '#d9793a', 'grey': '#a9a7ab', 'white': '#f1eee9', 'silver': '#d3dae8', 'ash': '#bd9f78', 'plum': '#84507c', 'teal': '#4fa3a5'}
EYES = {'blue': '#3f8fe0', 'green': '#4cae62', 'brown': '#94582c', 'grey': '#8496a8', 'amber': '#dc9330', 'violet': '#9468dc', 'dark': '#5d3f34', 'teal': '#2fb0b0'}


def shade(c, f):
    q = [int(c.lstrip('#')[i:i + 2], 16) for i in (0, 2, 4)]
    return '#%02x%02x%02x' % tuple(int(max(0, min(255, x * f if f <= 1 else x + (255 - x) * (f - 1)))) for x in q)


def blend(a, b, t):
    a, b = [[int(c.lstrip('#')[i:i + 2], 16) for i in (0, 2, 4)] for c in (a, b)]
    return '#%02x%02x%02x' % tuple(int(lerp(x, y, t)) for x, y in zip(a, b))


def Zm(z):
    """Heights of a grown body turned into those of the little one."""
    return .40 + (z - 1.0) * .62 if z > .9 else z * .376


class Folk:
    def __init__(p, name):
        p.s = Doll(name)
        p.fem, p.fat, p.build = 0, 0, {}
        p.hold, p.shell, p.skin, p.locks = '', [], None, []
        p.w = skin(p.s, 'pelvis', 'spine', 'chest', 'clav.L', 'clav.R', sharp=6)

    def wrap(p, v):
        """What lies on the body and may hang over the skirt."""
        return p.w(v) if v.z > .42 else ('pelvis', 'skirtF' if v.y < 0 else 'skirtB', max(0, min(1, (.42 - v.z) / .22)) * .9)

    # ------------------------------------------------ places on the body, given in the measures of a grown one
    def cover(p, verts, faces):
        p.shell.append(BVHTree.FromPolygons([tuple(v) for v in verts], [tuple(f) for f in faces]))

    def cast(p, a, d, lift):
        best, d = None, V(d).normalized()
        for t in p.shell:
            hit = t.ray_cast(V(a), d)
            if hit[0] is not None and (best is None or hit[3] < best[1]):
                best = (hit[0], hit[3])
        return best and best[0] - d * lift

    def front(p, x, z, lift=.004, back=False, raw=False):
        x, z = (x, z) if raw else (x * .64, Zm(z))
        q = p.cast((x, 1 if back else -1, z), (0, -1 if back else 1, 0), lift)
        return q or V((x, .09 if back else -.09, z))

    def around(p, a, z, lift=.004, raw=False):
        c, s_, z = math.cos(a), math.sin(a), z if raw else Zm(z)
        q = p.cast((c, s_ + .001, z), (-c, -s_, 0), lift)
        return q or V((c * .12, s_ * .10, z))

    def band(p, mat, path, width, lift=.005, thick=.009, n=12, back=False, bone=None):
        """A strip lying on the chest (or the back), given by its middle line (x, z)."""
        pts = spline([(x * .64, 0, Zm(z)) for x, z in path], n + 1)
        width *= .80

        def fn(u, v):
            i = min(n, round(v * n))
            t = (pts[min(i + 1, n)] - pts[max(i - 1, 0)]).normalized()
            q = pts[i] + V((t.z, 0, -t.x)) * (u - .5) * width
            return p.front(q.x, q.z, lift, back, True)
        p.s.sheet(bone or p.wrap, mat, fn, 2, n, thick, smooth='soft')

    def girdle(p, mat, z, high, lift=.006, thick=.012, n=26, arc=(0, 360), rows=2):
        z, high = Zm(z), high * .72
        p.s.sheet(p.w, mat, lambda u, v: p.around(math.radians(lerp(arc[0], arc[1], u)), z + high * (.5 - v), lift + .003 * math.sin(v * math.pi), True), n, rows, thick, smooth='soft')

    def dot(p, mat, x, z, r=.008, flat=.5, back=False):
        p.s.ball(p.w, mat, p.front(x, z, .003, back), r * 1.15, 9, 5, (1, flat, 1))


@contextmanager
def dense(s, f):
    """More pixels for what matters."""
    a = len(s.charts)
    yield
    s.charts[a:] = [(w, h, d * f) for w, h, d in s.charts[a:]]


@contextmanager
def skull(s):
    s.skull = True
    yield
    s.skull = False


# ---------------------------------------------------------------- the head
def disc(p, cx, cz, rings, lift, bone='head', n=26, push=0.0):
    """Rings of colour lying on the face. rings: (dx, dz, rx, rz, lift, colour or angle -> colour), from the rim to the middle."""
    s = p.s

    def at(dx, dz, rx, rz, up, k):
        a = TAU * k / n
        x, z = cx + dx + math.cos(a) * rx, cz + dz + math.sin(a) * rz
        hit = p.face.ray_cast(V((x, -1, z)), V((0, 1, 0)))
        return (hit[0] if hit[0] is not None else V((x, -.05, z))) + V((0, -(lift + up) - push, 0))
    verts = [at(*r[:5], k) for r in rings for k in range(n)]
    dx, dz, rx, rz, up, _ = rings[-1]
    verts.append(at(dx, dz, 0, 0, up + .0004, 0))
    by = {}
    for i, r in enumerate(rings):
        for k in range(n):
            mat = r[5](math.degrees(TAU * (k + .5) / n)) if callable(r[5]) else r[5]
            j = (k + 1) % n
            if i < len(rings) - 1:
                f = (i * n + k, i * n + j, (i + 1) * n + j, (i + 1) * n + k)
            else:
                f = (i * n + k, i * n + j, len(verts) - 1)
            by.setdefault(mat, []).append(f)
    for mat, fs in by.items():
        s.add(bone, mat, verts, fs, 'soft')


def stroke(p, mat, pts, r, bone='head', n=9, lift=.0006, ends=(.35, .35), flat=.7):
    """A drawn line on the face: pts are (x, z)."""
    row = spline([(x, 0, z) for x, z in pts], n)
    out = []
    for q in row:
        hit = p.face.ray_cast(V((q.x, -1, q.z)), V((0, 1, 0)))
        out.append((hit[0] if hit[0] is not None else V((q.x, -.06, q.z))) + V((0, -lift, 0)))
    rad = []
    for i in range(n):
        t = i / (n - 1)
        k = min(1, lerp(ends[0], 1, min(1, t / .35)), lerp(ends[1], 1, min(1, (1 - t) / .35)))
        rad.append((r * k, r * k * flat))
    p.s.sweep(bone, mat, out, rad, 6, up=(0, 0, 1), smooth='soft')


def visage(p, tone='fair', eye='brown', brow='brown', age=0.0, w=1.0, nose=.5, jaw=1.0, lip=None, smile=.5, ears=None, lash=None, brows=1.0, look='open', faces=1900):
    """w, jaw: a little wider or narrower. look: open, happy (closed and smiling) or calm (half closed)."""
    s, fem = p.s, p.fem
    base = SKIN.get(tone, tone)
    p.skin = sk = tint(base, 'skin', rough=.55)
    w = 1 + (w - 1) * .6
    c = Clay(.0046, .030)
    c.ball((0, .014, 1.838), (.0830 * w, .0960, .1040))
    c.ball((0, -.026, 1.800), (.0740 * w, .0610, .0720))
    c.both('ball', (.0400 * w, -.0330, 1.7640), (.0400, .0480, .0430), k=.034)
    c.ball((0, -.0440, 1.7280), (.0430 * w * jaw, .0420, .0330), k=.034)
    if p.fat > .3:
        c.both('ball', (.0430 * w, -.0300, 1.7480), (.0420, .0500, .0400), k=.03)
    c.ball((0, -.0880, 1.7720), (.0072 + .0062 * max(0, nose - .4), .0095 + .0090 * max(0, nose - .4), .0066 + .0054 * max(0, nose - .4)), k=.007)
    if ears == 'elf':
        c.both('path', [(.0780 * w, .008, 1.784), (.1020 * w, .022, 1.806), (.1360 * w, .044, 1.842)], [.0170, .0130, .0030], k=.008, seg=9, flat=((1, -.4, 0), .5))
    else:
        c.both('ball', (.0830 * w, .010, 1.7830), (.0110, .0170, .0210), rot=(10, 0, 14), k=.005)
        c.both('ball', (.0920 * w, .002, 1.7840), (.0060, .0090, .0120), cut=True, k=.004)
    with dense(s, 1.7):
        v = c.put(s, 'head', sk, faces, True)
    p.face = BVHTree.FromPolygons([tuple(q) for q in v], [tuple(f) for f in s.parts[-1][3]])
    s.sweep(p.w, sk, [(0, .002, .69), (0, .002, .77), (0, .002, .86)], [(.060, .056), (.052, .050), (.056, .054)], 12, up=(1, 0, 0), cap=(False, False), smooth='soft')

    ink = tint('#33222a' if brow in ('black', 'dark', 'brown', 'plum', 'teal') else '#4a2f2c', 'skin', rough=.5)
    white, black, glint = tint('#fffdf8', 'skin', rough=.22), tint('#1c141c', 'skin', rough=.15), tint('#ffffff', 'skin', rough=.15)
    e, soft = EYES.get(eye, eye), tint(shade(base, .72), 'skin', rough=.5)
    dark, mid, light = [tint(shade(e, f), 'skin', rough=.16) for f in (.42, .92, 1.45)]
    ex, ez, rx, rz = .0372 * w, 1.7845, .0172 + .0012 * fem, .0238 + .0024 * fem
    if look == 'calm':
        rz *= .80
    closed = lambda bone, push=0.0: None
    with dense(s, 2.0):
        for d, q in ((1, 'L'), (-1, 'R')):
            x = d * ex
            if look != 'happy':
                tone_ = lambda a: dark if 20 < a < 160 else (light if 225 < a < 315 else mid)
                disc(p, x, ez, [(0, .0006, rx + .0012, rz + .0010, 0, lambda a: ink if 8 < a < 172 else soft), (0, 0, rx, rz, .0010, white), (-d * .0012, .0006, rx * .93, rz * .95, .0016, dark), (-d * .0012, .0003, rx * .84, rz * .88, .0020, tone_),
                                (-d * .0012, 0, rx * .62, rz * .70, .0024, tone_), (-d * .0012, .0012, rx * .46, rz * .52, .0026, black), (-d * .0012, .0012, rx * .2, rz * .22, .0028, black)], .0006)
                disc(p, x + .0056, ez + rz * .44, [(0, 0, .0060, .0072, 0, glint), (0, 0, .0034, .0040, .0008, glint)], .0040, n=14)
                disc(p, x - .0058, ez - rz * .46, [(0, 0, .0030, .0036, 0, glint)], .0036, n=10)
                a = [(x - d * (rx + .0010), ez + rz * .30), (x - d * rx * .55, ez + rz * .93), (x + d * rx * .25, ez + rz * 1.08), (x + d * (rx + .0010), ez + rz * .52)]
                if fem:                                     # lashes swing out at the corner
                    a.append((x + d * (rx + .0085), ez + rz * .66))
                    stroke(p, ink, [(x + d * rx * .85, ez + rz * .74), (x + d * (rx + .0070), ez + rz * 1.02)], .0016, n=5, lift=.0012, ends=(1, .2))
                stroke(p, ink, a, .0036 if fem else .0032, lift=.0014, ends=(.4, .25), n=11)
            # the closed eye: a patch of skin with a happy curve, kept in front of the face until it is needed
            bone = 'head' if look == 'happy' else 'lid.' + q
            if look != 'happy':
                s.joints[bone] = (tuple(HEAD @ V((x, -.09, ez)) + V((0, -LID, 0))), 'head')
                disc(p, x, ez, [(0, .001, rx + .0052, rz + .0062, .0004, sk), (0, .001, rx + .0016, rz + .0020, .0030, sk), (0, 0, rx * .5, rz * .5, .0042, sk)], .0006, bone)
            up = .0050 if look != 'happy' else .0008
            curve_ = [(x - rx * 1.02, ez - .0052), (x - rx * .55, ez + .0046), (x, ez + .0080), (x + rx * .55, ez + .0046), (x + rx * 1.02, ez - .0052)]
            stroke(p, ink, curve_, .0030, bone, 11, up, (.6, .6))
            if fem:
                stroke(p, ink, [(x + d * rx * .98, ez - .0040), (x + d * (rx + .0070), ez + .0005)], .0018, bone, 5, up, (1, .2))
            # brows: short and round
            t, stern = (.0036 - .0008 * fem) * brows, max(0, .4 - smile) * 1.6
            z = ez + rz + .0125
            stroke(p, tint(HAIR.get(brow, brow), 'skin', rough=.6), [(x - d * .0110, z - .0010 - .0060 * stern), (x + d * .0010, z + .0042 - .0010 * stern), (x + d * .0135, z + .0010 + .0030 * stern)], t, n=8, lift=.0010, ends=(.7, .45), flat=.8 * min(1.5, brows))
            # rosy cheeks
            pink = blend(base, '#ff7a80', .42 if fem else .30)
            disc(p, d * .0545 * w, 1.7570, [(0, 0, .0145, .0092, 0, tint(blend(base, pink, .35), 'skin', rough=.55)), (0, 0, .0112, .0070, .0002, tint(blend(base, pink, .7), 'skin', rough=.55)), (0, 0, .0074, .0045, .0003, tint(pink, 'skin', rough=.55))], .0005, n=18)
        lp = tint(lip or blend(shade(base, .52), '#b0303a', .45), 'skin', rough=.45)
        z = 1.7495
        if smile >= .85:                                    # laughing
            red, tongue = tint('#8c2632', 'skin', rough=.4), tint('#f2848a', 'skin', rough=.4)
            n, top, verts, by = 14, z + .0022, [], {}
            def m_(x_, z_, up):
                hit = p.face.ray_cast(V((x_, -1, z_)), V((0, 1, 0)))
                return hit[0] + V((0, -up, 0))
            rows = 5
            for i in range(rows + 1):
                for k in range(n + 1):
                    t = k / n * 2 - 1
                    low = -.0125 * math.sqrt(max(0, 1 - t * t)) + .0020 * t * t
                    verts.append(m_(t * .0130, top + .0020 * t * t + (low - .0020 * t * t) * i / rows, .0008))
            for i in range(rows):
                for k in range(n):
                    a = i * (n + 1) + k
                    by.setdefault(tongue if i >= 3 and 3 <= k <= 10 else red, []).append((a, a + n + 1, a + n + 2, a + 1))
            for mat, fs in by.items():
                s.add('head', mat, verts, fs, 'soft')
            stroke(p, lp, [(-.0150, top + .0032), (-.007, top + .0004), (0, top - .0002), (.007, top + .0004), (.0150, top + .0032)], .0016, n=11, lift=.0010)
        else:
            k = (smile - .25) * .011
            stroke(p, lp, [(-.0105, z + k), (-.0052, z - k * .35), (0, z - k * .8), (.0052, z - k * .35), (.0105, z + k)], .0017, n=11, lift=.0009, ends=(.7, .7))


# ---------------------------------------------------------------- hair
def down(v):
    """Hair under the chin follows the chest."""
    return 'head', 'chest', max(0, min(1, (.772 - v.z) / .20)) * .9


HC, HR = V((0, .020, 1.842)), V((.0930, .1070, .1120))


def on(a, h, l=0.0):
    """A place on the hair: a = 0 in front, 90 on the left side, h = height angle, l = how far it stands off."""
    a, h = math.radians(a), math.radians(h)
    return HC + V((math.sin(a) * math.cos(h) * HR.x, -math.cos(a) * math.cos(h) * HR.y, math.sin(h) * HR.z)) * (1 + l)


def lock(c, pts, r0=.020, r1=.005, fat=.35, k=.0045, seg=10):
    """One thick strand, widest a third of the way down."""
    row = spline(pts, seg)
    rad = [r0 * (.75 + .25 * min(1, t / fat)) if t < fat else lerp(r0, r1, ((t - fat) / (1 - fat)) ** 1.3) for t in [i / (seg - 1) for i in range(seg)]]
    c.path(row, rad, k=k, seg=seg)


def mane(p, style, colour, seed=1, long=.40, volume=1.0, bangs=None):
    s, rnd = p.s, random.Random(seed)
    m = tint(HAIR.get(colour, colour), 'skin', rough=.50)
    L = min(.24, long * .36)
    c = Clay(.0050, .006)
    if style != 'bald':
        c.ball(HC, tuple(HR * .985))
        c.ball((0, -.122, 1.774), (.0830, .0800, .0880), cut=True, k=.008)
        c.box((0, 0, 1.752 - .15), (.5, .5, .30), cut=True, k=.012)
        c.both('ball', (.0960, .000, 1.7780), (.0180, .0230, .0280), cut=True, k=.006)
    r = .0215

    def fringe(kind):
        if kind == 'side':                                  # swept from a parting
            d = 1 if seed % 2 else -1
            for a, h in ((52, -4), (30, 9), (8, 12), (-14, 9), (-36, 3), (-58, -12)):
                lock(c, [on(d * 30, 74, .01), on(d * lerp(30, a, .55), 46, .07), on(d * a, h + 16, .065), on(d * (a - 9), h, .025)], r, .006)
        elif kind == 'full':                                # straight across
            for i, a in enumerate((-60, -40, -20, 0, 20, 40, 60)):
                lock(c, [on(a * .4, 72, .01), on(a * .8, 44, .06), on(a, 18, .065), on(a * 1.02, (4, 7)[i % 2] - 10 * (abs(a) > 50), .03)], r, .009)
        elif kind == 'curtain':                             # open in the middle
            for d in (-1, 1):
                for a, h in ((20, 22), (40, 6), (60, -14)):
                    lock(c, [on(d * 4, 76, .01), on(d * a * .55, 50, .07), on(d * a, h + 14, .075), on(d * (a + 8), h, .035)], r * .95, .006)
        elif kind == 'wild':
            for a, h in ((-56, -2), (-34, 10), (-10, 6), (14, 13), (36, 5), (58, -4)):
                lock(c, [on(a * .3 + 10, 74, .02), on(a * .75, 46, .10), on(a, h + 16, .10), on(a + rnd.uniform(-10, 10), h - 2, .05)], r, .004)

    def around(rows, a0=72, a1=288, n=11, r_=None, tip=.006, turn=0):
        """rows(o, a) -> points under the first one, all the way round the back."""
        for i in range(n):
            a = lerp(a0, a1, i / (n - 1))
            lock(c, rows(a, i), r_ or r, tip)

    def swept(goal, n=13, r_=.0150, h=8):
        """Everything combed towards one point."""
        g = (V(goal) - HC)
        g = V((g.x / HR.x, g.y / HR.y, g.z / HR.z)).normalized()
        for i in range(n):
            a = 360 * (i + .5) / n
            q = on(a, h + (22 if abs((a + 180) % 360 - 180) < 60 else (6 if abs((a + 180) % 360 - 180) < 100 else -30))) - HC
            q = V((q.x / HR.x, q.y / HR.y, q.z / HR.z)).normalized()
            pts = []
            for t in (0, .3, .65, 1):
                e = (q * (1 - t) + g * t)
                e = e.normalized() if e.length > .05 else V((0, 0, 1))
                pts.append(HC + V((e.x * HR.x, e.y * HR.y, e.z * HR.z)) * (1.0 + .05 * math.sin(t * math.pi)))
            lock(c, pts, r_, r_ * .8, .5, .0030)

    def chain(pts, r0, n=9):
        """A plait."""
        n = max(6, int(sum((V(a) - V(b)).length for a, b in zip(pts, pts[1:])) / (r0 * .78)))
        for i, q in enumerate(spline(pts, n)):
            t = i / (n - 1)
            c.ball(q + V((.0050 if i % 2 else -.0050, 0, 0)), (r0 * (1 - .35 * t), r0 * (1 - .35 * t), r0 * (1.0 - .35 * t)), k=.003)

    def ribbon(q, colour_='#c8404a', size=1.0):
        q, t = V(q), tint(colour_)
        with skull(s):
            for d in (-1, 1):
                s.ball(down, t, q + V((d * .015 * size, 0, .002)), .0125 * size, 9, 6, (1.15, .55, .85), rot=(0, d * 18, 0), smooth='soft')
            s.ball(down, t, q, .0070 * size, 7, 5)

    low = []
    if style == 'bald':
        around(lambda a, i: [on(a, 4, .0), on(a, -12, .05), on(a, -34, .06)], 78, 282, 11, .0200, .010)
    elif style == 'short':
        fringe(bangs or 'side')
        around(lambda a, i: [on(a, 58, .0), on(a, 24, .05), on(a, -8, .06), on(a, -34, .035)])
    elif style == 'messy':
        fringe(bangs or 'wild')
        around(lambda a, i: [on(a, 58, .0), on(a, 24, .07), on(a + 6, -6, .11), on(a + rnd.uniform(-14, 14), -30, .15)], tip=.004)
        for i in range(9):
            a = 40 * i + rnd.uniform(-12, 12)
            lock(c, [on(a, 78, -.02), on(a, 60, .10), on(a + 14, 42, .20)], .0180, .003)
    elif style == 'back':
        for a in (-58, -38, -19, 0, 19, 38, 58):
            lock(c, [on(a, 20, -.02), on(a, 42, .09), on(a * .8, 78, .07), on(180 - a, 60, .03)], .0200, .010, .4, .004)
        around(lambda a, i: [on(a, 40, .0), on(a, 10, .05), on(a, -20, .05), on(a, -42, .05)])
    elif style == 'bob':
        fringe(bangs or 'full')
        around(lambda a, i: [on(a, 52, .0), on(a, 20, .07), on(a, -14, .12), on(a, -40, .17), on(a, -58, .10)], 64, 296, 13, .0230, .010)
    elif style in ('long', 'waves'):
        fringe(bangs or ('curtain' if style == 'long' else 'side'))

        def fall(a, i):
            o = V((math.sin(math.radians(a)), -math.cos(math.radians(a)), 0))
            pts = [on(a, 50, .0), on(a, 14, .08), on(a, -20, .13)]
            n = 4
            for k in range(1, n + 1):
                t = k / n
                g = (.088 + (.022 * math.sin(k * 2.0 + i) * .5 + .016 * volume * math.sin(t * 3) if style == 'waves' else .006 * math.sin(t * 3))) * (1 - .10 * t)
                pts.append(V((o.x * g, .030 + max(-.02, o.y * (g + .010)), 1.770 - (L + .055) * t)))
            return pts
        for i in range(12):
            lock(c, fall(lerp(74, 286, i / 11), i), .0235 if style == 'waves' else .0215, .007 if style == 'waves' else .010, .5, .0045, 15)
    elif style in ('bun', 'topknot', 'crown', 'tail', 'braid', 'twins'):
        goal = {'bun': (0, .112, 1.905), 'topknot': (0, .024, 1.954), 'crown': (0, .125, 1.830), 'tail': (0, .110, 1.905), 'braid': (0, .124, 1.815), 'twins': (0, .127, 1.842)}[style]
        if style != 'twins':
            swept(goal)
        if style == 'bun':
            g = V((0, .132, 1.930))
            c.ball(g, (.0400, .0380, .0400), k=.004)
            for i in range(3):
                a = i * 2.1
                lock(c, [g + V((math.cos(a + t) * .036, math.sin(a + t) * .012 + .012, math.sin(a + t) * .036)) for t in (0, .8, 1.6, 2.4)], .0130, .006, .5, .003)
        elif style == 'topknot':
            c.ball((0, .030, 1.978), (.0270, .0290, .0260), k=.003)
            c.ball((0, .034, 2.002), (.0170, .0190, .0150), k=.004)
        elif style == 'tail':
            e = V((0, .175, 1.885 - L * .9))
            for d in (-1, 0, 1):
                lock(c, [V((0, .118, 1.905)), V((d * .020, .158, 1.915)), V((d * .032, .186, 1.870)), e + V((d * .012, 0, .012 * abs(d)))], .0300, .005, .55, .004, 12)
        elif style == 'crown':
            for k in range(22):
                a = 360 * k / 22
                c.ball(on(a, 34 + 10 * math.cos(math.radians(a)), .06), (.0165, .0165, .0150), k=.0025)
        elif style == 'braid':
            chain([(0, .128, 1.810), (.004, .150, 1.770), (0, .142, 1.770 - L * .6), (0, .134, 1.755 - L)], .0235)
        elif style == 'twins':
            fringe(bangs or 'full')
            around(lambda a, i: [on(a, 60, .0), on(a, 24, .04), on(a + (90 - a if a < 180 else 270 - a) * .35, -8, .04), on(a + (90 - a if a < 180 else 270 - a) * .6, -30, .02)], 80, 280, 11, .0190, .010)
            for d in (-1, 1):
                chain([(d * .096, .018, 1.768), (d * .114, .002, 1.728), (d * .108, -.014, 1.728 - L * .55), (d * .092, -.030, 1.735 - L)], .0215)
        if style in ('bun', 'crown', 'tail', 'braid') and (p.fem or style == 'tail'):
            fringe(bangs or ('curtain' if p.fem else 'side'))
    elif style == 'curly':
        n = 62
        for i in range(n):
            a, h = i * 137.5, 1 - (i + .5) / n * 1.62
            h = math.degrees(math.asin(max(-1, h)))
            f = abs((a + 180) % 360 - 180)
            if h < 26 and f < 62 or h < 6 and f < 78 or h < -38:
                continue
            q = rnd.uniform(.0215, .0275) * volume
            c.ball(on(a, h, .05), (q, q, q), k=.0035)
    with dense(s, 1.2), skull(s):
        v = c.put(s, down, m, 2100 if style in ('long', 'waves', 'curly', 'twins', 'messy') else 1700, False)
    p.locks.append(len(s.parts) - 1)
    if style == 'tail':
        with skull(s):
            s.ring('head', tint('#c8404a'), (0, .122, 1.906), (0, 1, .15), .0200, .0085, 12, 6)
    elif style == 'braid':
        ribbon((0, .146, 1.762 - L), '#c8404a')
    elif style == 'twins':
        for d in (-1, 1):
            ribbon((d * .092, -.044, 1.742 - L), '#e0a83a', .9)


def whiskers(p, colour, style='full', long=.16, seed=2):
    s = p.s
    m = tint(HAIR.get(colour, colour), 'skin', rough=.55)
    L = long * .42
    c = Clay(.0046, .006)
    if style in ('full', 'long', 'fork'):
        c.both('path', [(.0830, -.010, 1.7720), (.0760, -.034, 1.7400), (.0500, -.068, 1.7160), (0, -.084, 1.7060)], [.0110, .0170, .0220, .0240], k=.012, seg=12)
        n = 7
        for i in range(n):
            t = i / (n - 1) * 2 - 1
            l = L * (1 - .62 * abs(t) ** 1.5)
            e = V((t * .030, -.088 + .020 * abs(t), 1.700 - l))
            if style == 'fork':
                l = L * (1 - .25 * abs(abs(t) - .5) * 2)
                e = V((.030 * (1 if t > 0 else -1) * (abs(t) > .1) + t * .012, -.092, 1.700 - l * (.55 if abs(t) < .1 else 1)))
            lock(c, [V((t * .062, -.072 + .036 * t * t, 1.722)), V((t * .056, -.092 + .030 * t * t, 1.702)), V((t * .044, -.098 + .020 * t * t, 1.700 - l * .5)), e], .0240, .006, .45, .0045)
        c.ball((0, -.112, 1.7480), (.0190, .0260, .0085), cut=True, k=.004)
    elif style == 'goatee':
        lock(c, [V((0, -.084, 1.722)), V((0, -.094, 1.708)), V((0, -.092, 1.700 - L - .02))], .0190, .004, .4)
    if style in ('full', 'long', 'fork', 'goatee', 'moustache', 'walrus'):
        b = {'walrus': 1.55, 'goatee': .75, 'moustache': 1.15}.get(style, 1.05)
        for d in (-1, 1):
            lock(c, [V((d * .002, -.0960, 1.7625)), V((d * .013 * b, -.0990, 1.7630)), V((d * .027 * b, -.0900, 1.7560)), V((d * .037 * b, -.0800, 1.7600 if style != 'walrus' else 1.7440))], .0088 * b, .0025, .45, .003)
    with dense(s, 1.2), skull(s):
        c.put(s, down, m, 1000 if style in ('full', 'long', 'fork') else 420, True)


# ---------------------------------------------------------------- the body and what covers it
def trunk(p, mat, g=0.0, collar=True, faces=620, low=.90, v=0.0, wide=.045, short=False):
    """Shirt, vest or bodice. g: how far it stands off the body. v: depth of the neckline."""
    f, t = p.fem, p.fat
    g *= .85
    faces = min(faces, 760)
    c = Clay(.0100, .028)
    c.ball((0, -.004 - .022 * t, .505), (.116 - .010 * f + .050 * t + g, .100 - .004 * f + .056 * t + g, .130))
    c.ball((0, .002, .625), (.110 - .008 * f + .014 * t + g, .088 - .004 * f + .016 * t + g, .108))
    c.ball((0, 0, .420), (.121 + .036 * t + g, .100 + .036 * t + g, .075))
    for q in (-1, 1):
        c.cap((q * .02, .003, .712), (q * (.112 if not short else .092), 0, .696), .040 + g, .046 + g)
    if collar:
        c.cap((0, .003, .72), (0, .003, .774), .062 + g, .056 + g)
    if v:
        c.path([(0, -.17, .81), (0, -.135, Zm(1.56 - v))], [wide * 1.15, .006], cut=True, k=.006)
        c.cap((0, -.02, .83), (0, .0, .765), .066 + g, .056 + g, cut=True, k=.008)
    c.box((0, 0, Zm(low) - .25), (1, 1, .5), cut=True, k=.008)
    q = c.put(p.s, p.w, mat, faces, not v)
    p.cover(q, p.s.parts[-1][3])


def sleeves_(p, up, low=None, r=1.0, puff=0.0, cuff=None, end=.95, faces=230, bare=False):
    """Arms. low: another material below the elbow; bare: that part is skin and slimmer."""
    s = p.s
    r *= 1 - .06 * p.fem + .10 * p.fat
    for side, q in (('.L', 1), ('.R', -1)):
        a, b, d = [s.j(n + side) for n in ('armU', 'armL', 'hand')]
        w = skin(s, 'clav' + side, 'armU' + side, 'armL' + side, 'hand' + side, sharp=6)
        c = Clay(.0092, .016)
        c.ball(a + V((-q * .006, 0, -.004)), .050 * r + puff * .8)
        c.cap(a, b if not bare else a.lerp(b, .92), .049 * r + puff * .6, .045 * r + puff * .5)
        if not bare:
            c.cap(b, b.lerp(d, end), .046 * r, .042 * r)
        c.put(s, w, up, faces)
        if bare:
            c = Clay(.0092, .012)
            c.cap(a.lerp(b, .7), d, .036 * r, .032 * r)
            c.put(s, w, low or p.skin, faces // 2)
            s.ring(w, up, a.lerp(b, .93), b - a, .045 * r + puff * .4, .011, 14, 6)
        if cuff:
            s.sweep('armL' + side, cuff, [b.lerp(d, end - .34), b.lerp(d, end - .30), b.lerp(d, end), b.lerp(d, end + .05)], [(.044 * r, .044 * r), (.051 * r, .051 * r), (.053 * r, .053 * r), (.044 * r, .044 * r)], 14, cap=(False, False), smooth='soft')


def hands_(p, mat=None, hold=''):
    """Mittens. hold: the sides that close around something."""
    s, mat = p.s, mat or p.skin
    for side, q in (('.L', 1), ('.R', -1)):
        c, h = s.j('hand' + side), s.j('held' + side)
        k = Clay(.0068, .012)
        k.cap(c + V((-q * .010, 0, .012)), c, .026, .028)
        if side[1] in hold:
            k.ball(h + V((0, 0, .004)), (.041, .044, .042))
            k.ball(h + V((-q * .010, -.034, .014)), (.017, .020, .017), k=.006)
        else:
            k.ball(c.lerp(h, .72), (.033, .041, .046))
            k.cap(c.lerp(h, .3) + V((-q * .006, -.028, 0)), c.lerp(h, .8) + V((-q * .010, -.046, .002)), .016, .015, k=.006)
        k.put(s, 'hand' + side, mat, 200)


def trousers(p, mat, loose=0.0, faces=190):
    s = p.s
    for side, q in (('.L', 1), ('.R', -1)):
        a, b, d = [s.j(n + side) for n in ('thigh', 'shin', 'foot')]
        t = 1 + .15 * p.fat
        c = Clay(.0105, .020)
        c.cap(a + V((-q * .008, .002, .03)), b, .068 * t + loose * .6, .060 * t + loose * .6)
        c.cap(b, d + V((0, 0, .02)), .055 * t + loose * .6, .043 + loose * .8)
        c.put(s, skin(s, 'pelvis', 'thigh' + side, 'shin' + side, 'foot' + side, sharp=7), mat, faces)


def boots(p, mat, high=.42, cuff=None, sole='#4a3226', toe=0.0, wide=1.0):
    s, top = p.s, .075 + high * .36
    wide *= 1.0
    for side, q in (('.L', 1), ('.R', -1)):
        d = s.j('foot' + side)
        c = Clay(.0086, .018)
        if high > .12:
            c.cap((d.x, .004, top), (d.x, .004, .070), .069 * wide, .060 * wide)
        c.ball((d.x, -.004, .056), (.060 * wide, .064, .046))
        c.ball((d.x + q * .004, -.054 - toe * .3, .046 + toe * .1), (.060 * wide, .066 + toe * .8, .042), k=.02)
        if toe:
            c.ball((d.x + q * .004, -.120 - toe, .058 + toe * .5), (.016, .020, .016), k=.014)
        c.box((d.x, 0, -.088), (.6, .8, .2), cut=True, k=.004)
        c.box((d.x, 0, top + .2), (.6, .8, .4), cut=True, k=.006)
        c.put(s, skin(s, 'shin' + side, 'foot' + side, sharp=9), mat, 230)
        k = 18
        ring = [(d.x + q * .003 + math.cos(TAU * i / k) * .061 * wide, -.027 + math.sin(TAU * i / k) * (.094 + toe * .4)) for i in range(k)]
        s.sweep('foot' + side, tint(sole, 'leather'), [(d.x + q * .003, -.027, z) for z in (.002, .018)], [(.062 * wide, .095 + toe * .4)] * 2, k, up=(1, 0, 0), smooth=True)
        if cuff:
            s.sweep('shin' + side, cuff, [(d.x, .005, top - .040), (d.x, .005, top - .034), (d.x, .005, top + .004), (d.x, .005, top + .010)], [(.064 * wide, .064 * wide), (.077 * wide, .077 * wide), (.078 * wide, .078 * wide), (.060 * wide, .060 * wide)], 14, up=(1, 0, 0), cap=(False, False), smooth='soft')


def skirt(p, mat, long=.40, gather=1.5, flare=.35, arc=None, trim=None, z=1.02, lining=None, cols=40, rows=9, seed=5, trim_r=.008, r=1.0, folds=None):
    """A bell of cloth from the waist. arc: (from, to) in degrees leaves it open, 270 is the front."""
    s, z0 = p.s, Zm(z)
    z1 = max(.050, z0 - long * .37)
    drop = (z0 - z1) / .36
    wide = .030 + .125 * flare * drop + .030 * drop + .012 * max(0, gather - 1.2)
    folds = folds if folds is not None else (9 if gather > 1.25 else 5)
    start = {}

    def at(u, v, off=0.0):
        a = TAU * u if arc is None else math.radians(lerp(arc[0], arc[1], u))
        key = round(math.degrees(a) * 4) % 1440
        if key not in start:
            start[key] = p.around(a, z0, .003, True)
        q = start[key]
        n = V((math.cos(a), math.sin(a), 0))
        out = wide * math.sin(min(1, v) * math.pi / 2) ** .85 + .011 * min(1, gather - .75) * v * math.cos(folds * a + .6 * math.sin(a * 2 + seed)) + off
        return V((q.x + n.x * out, q.y + n.y * out * 1.05, lerp(z0, z1, v) + .004 * v * math.cos(folds * a + 1)))

    def w(v):
        t = max(0, min(1, (z0 - v.z) / .24)) * .92
        side = max(0, min(1, .5 - v.y / .24))
        side = side * side * (3 - 2 * side)
        return 'pelvis', 'skirtF', t * side, 'skirtB', t * (1 - side)
    f0 = len(s.parts)
    s.sheet(w, lining or mat, lambda u, v: at(u, v), cols, rows, .012, smooth='soft', back=mat)
    p.cover(s.parts[f0][2], s.parts[f0][3])
    edge = trim or mat
    line = [at(u / cols, 1, -.004) for u in range(cols + (0 if arc is None else 1))]
    s.tube(w, edge, line, trim_r if trim else .0075, 6, closed=arc is None)
    if arc is not None:
        for u in (0, 1):
            s.tube(w, edge, [at(u, v / 8, -.004) for v in range(9)], trim_r if trim else .0075, 6)


def cloak(p, mat, long=1.30, lining=None, trim=None, gather=1.25, flare=.45, cols=26, rows=14, seed=3, y=None):
    s = p.s
    z1 = max(.075, .745 - long * .47)

    def at(u, v):
        a = math.radians(lerp(8, 172, u) + (90 - lerp(8, 172, u)) * .10 * (1 - v))
        t = v ** .8
        r = .118 + .040 * p.fat + (.045 + .16 * flare) * t + .010 * v * math.cos(u * 34 + seed)
        z = lerp(.760, z1, v) - .012 * abs(math.cos(a)) * (1 - v) * 3
        shoulder = max(0, 1 - v * 5)
        return V((math.cos(a) * (r + .018 * (1 - shoulder)), .020 + math.sin(a) * (r * .92 + .020 * v) - .02 * shoulder, z))

    def w(v):
        t = (.70 - v.z) / .20
        return ('chest', 'cape1', max(0, min(1, (.76 - v.z) / .06))) if t < 0 else ('cape1', 'cape2', t) if t < 1 else ('cape2', 'cape3', min(1, t - 1))
    s.sheet(w, lining or mat, at, cols, rows, .012, smooth='soft', back=mat)
    edge = trim or mat
    s.tube(w, edge, [at(u / cols, 1) for u in range(cols + 1)], .0085, 6)
    for u in (0, 1):
        s.tube(w, edge, [at(u, v / rows) for v in range(rows + 1)], .0080, 6)
    for d in (-1, 1):
        s.ball('chest', 'gold', at(0 if d > 0 else 1, .04) + V((0, -.012, 0)), .014, 9, 6, (1, .7, 1))


def wide_sleeves(p, mat, trim=None, wide=.095, drop=.12, lining=None):
    """Hanging sleeves of robes and kimonos."""
    s = p.s
    hang = .058 + drop * .20 + (wide - .09) * .5
    for side, q in (('.L', 1), ('.R', -1)):
        a, b, d = [s.j(n + side) for n in ('armU', 'armL', 'hand')]
        w = skin(s, 'clav' + side, 'armU' + side, 'armL' + side, sharp=6)
        path = [a + V((-q * .02, 0, .034)), a + V((-q * .004, 0, .010)), a.lerp(b, .5), b, b.lerp(d, .55), b.lerp(d, .96)]
        rad = [(.020, .026), (.050, .052), (.052, .056), (.052, .062), (.056, lerp(.062, hang, .6)), (.060, hang)]
        off = [0, 0, 0, .004, (hang - .055) * .45, (hang - .055) * .8]
        s.sweep(w, mat, [c + V((0, o, 0)) for c, o in zip(path, off)], rad, 16, up=(1, 0, 0), cap=(True, False), smooth='soft')
        e = b.lerp(d, .96) + V((0, off[5], 0))
        s.sweep('armL' + side, lining or tint('#5a4048'), [e, b.lerp(d, .50) + V((0, off[4], 0))], [(.058, hang * .97), (.036, .040)], 16, up=(1, 0, 0), cap=(False, True), smooth='soft')
        x = (V((1, 0, 0)) - (d - b).normalized() * (d - b).normalized().x).normalized()
        y = (d - b).normalized().cross(x)
        s.tube('armL' + side, trim or mat, [e + x * math.cos(TAU * k / 20) * .059 + y * math.sin(TAU * k / 20) * hang for k in range(20)], .0085, 6, closed=True)


def lapels(p, mat, low=1.12, wide=.055, trim=None, lift=.008, cross=False, stand_=True):
    """Collar bands. cross: laid over each other like a kimono, otherwise a coat folded open."""
    for q in (1, -1):
        if cross:
            path = [(q * .078, 1.565), (q * .055, 1.470), (-q * .012, 1.350), (-q * .090, 1.200)]
        else:
            path = [(q * .078, 1.560), (q * .078, 1.480), (q * .062, 1.350), (q * .044, low)]
        p.band(mat, path, wide, lift + (.006 if q < 0 and cross else 0), .012, 11)
        if trim:
            p.band(trim, [(x + (-q if cross else q) * wide * .52, z) for x, z in path], .012, lift + .008, .008, 11)
    if stand_:
        p.s.sweep('chest', mat, [(0, .004, .735), (0, .008, .775), (0, .012, .806)], [(.088, .078), (.078, .072), (.088, .082)], 18, up=(1, 0, 0), arc=(-36, 216), thick=.014, smooth='soft', cap=(False, False))


def buttons(p, mat, x=0.0, top=1.46, low=1.08, n=5, r=.011):
    n = min(n, 4)
    for i in range(n):
        p.dot(mat, x, lerp(top, low, i / max(1, n - 1)), r)


def belt_(p, mat, buckle='gold', z=1.03, high=.045, lift=.010, sash=False, tail=.30, knot=.05):
    p.girdle(mat, z, max(high, .055), lift, .014, 28, rows=3 if sash else 2)
    if sash:
        q = p.front(knot, z, lift + .010)
        p.s.ball(p.w, mat, q, .021, 9, 6, (1.1, .7, 1), smooth='soft')
        for d in (-1, 1):
            p.s.sheet('skirtF', mat, lambda u, v, d=d: q + V(((u - .5) * (.032 + .014 * v) + d * .012 + d * .014 * v, -.008 - .040 * math.sin(v * 1.4), -.008 - tail * .42 * v * (1 if d > 0 else .8))), 2, 6, .010, smooth='soft')
    elif buckle:
        q = p.front(0, z, lift + .008)
        p.s.box(p.w, buckle, q, (.048, .016, .042), bevel=.007)
        p.s.box(p.w, mat, q + V((0, -.005, 0)), (.022, .012, .018), bevel=.003)


def apron(p, mat, bib=True, long=.58, wide=.26, pocket=True, strap=None, trim=None):
    s, top, low = p.s, Zm(1.40 if bib else 1.05), .395 - long * .40
    hip = Zm(1.02)

    def fn(u, v):
        z = lerp(top, low, v)
        h = 1 if z < hip + .03 else lerp(.66, 1, max(0, min(1, (hip + .16 - z) / .13)))
        x = (u - .5) * wide * .80 * h
        a = p.front(x, max(z, low + .01), .011, raw=True)
        if z < hip:                                         # hangs free once the belly is passed
            b = p.front(x, hip, .011, raw=True)
            a.y = min(a.y - .010, b.y - .02 * ((hip - z) / .3))
        r = max(0, 1 - (1 - v) / .10) * abs(u - .5) * 2      # rounded corners
        return V((a.x * (1 - .10 * r * r), a.y, z + .020 * r * r))
    hold = lambda v: p.w(v) if v.z > hip else ('pelvis', 'skirtF', max(0, min(1, (hip - v.z) / .16)))
    s.sheet(hold, mat, fn, 10, 14, .012, smooth='soft')
    rim = [fn(0, v / 12) for v in range(13)] + [fn(u / 8, 1) for u in range(1, 8)] + [fn(1, v / 12) for v in range(12, -1, -1)]
    s.tube(hold, trim or mat, [q + V((0, -.004, 0)) for q in rim], .0065, 5)
    p.girdle(strap or mat, 1.045, .040, .008, .012, 24, arc=(-62, 242))
    if bib:
        for q in (-1, 1):
            p.band(strap or mat, [(q * .085, 1.385), (q * .092, 1.47), (q * .085, 1.545)], .028, .010, .010, 6)
    q = p.front(0, 1.045, .020, True)                       # a bow behind
    for d in (-1, 1):
        s.ball(p.w, strap or mat, q + V((d * .036, .006, .006)), .030, 9, 6, (1.15, .5, .8), rot=(0, d * 14, 0), smooth='soft')
    s.ball(p.w, strap or mat, q + V((0, .010, .004)), .014, 8, 5)
    if pocket:
        c = fn(.5, .66)
        s.sheet('skirtF', mat, lambda u, v: c + V(((u - .5) * .105, -.012 - .006 * math.sin(u * math.pi), .034 - .062 * v)), 4, 3, .010, smooth='soft')


def ruff(p, mat, r=.190, z=1.535, size=1.0, seed=4, tufts=84):
    """A thick fur collar."""
    rnd = random.Random(seed)
    c = Clay(.0092, .008)
    n = 15
    for k in range(n):
        a = TAU * (k + .5) / n
        q = .043 * size * rnd.uniform(.92, 1.10)
        c.ball((math.cos(a) * (.112 + .03 * p.fat), .004 + math.sin(a) * (.092 + .03 * p.fat), .735 + rnd.uniform(-.006, .006) - .010 * abs(math.cos(a))), (q, q, q * .95), k=.008)
    c.put(p.s, 'chest', mat, 760)


def fur_ring(p, bone, mat, c, axis, r, w=.022, n=18, seed=1, x=None):
    """A puffy edge of fur."""
    rnd, c, axis = random.Random(seed), V(c), V(axis).normalized()
    e = V(x) if x else (V((1, 0, 0)) if abs(axis.x) < .8 else V((0, 1, 0)))
    e = (e - axis * e.dot(axis)).normalized()
    f = axis.cross(e)
    k_ = Clay(max(.0045, w * .24), w * .3)
    for k in range(n):
        a = TAU * k / n
        q = w * rnd.uniform(1.0, 1.25)
        k_.ball(c + (e * math.cos(a) + f * math.sin(a)) * r, (q, q, q), k=w * .3)
    k_.put(p.s, bone, mat, 420)


# ---------------------------------------------------------------- what they wear on the head
def dome(p, mat, low=1.885, top=1.985, rx=.092, ry=.110, y=.014, n=18, point=0.0, power=2.0):
    rows = 6
    path, rad = [], []
    for i in range(rows + 1):
        t = i / rows
        a = t * math.pi / 2
        path.append((0, y + point * t * t, lerp(low, top, math.sin(a))))
        rad.append((max(.004, rx * math.cos(a) ** .8), max(.004, ry * math.cos(a) ** .8)))
    p.s.sweep('head', mat, path, rad, n, up=(1, 0, 0), cap=(True, True), smooth='soft', power=power)


def brim(p, mat, z=1.888, r0=.086, r1=.175, y=.014, shape=lambda a, t: 0, n=30, long=1.12, trim=None, under=None):
    fn = lambda u, v: V((math.cos(TAU * u) * lerp(r0, r1, v), y + math.sin(TAU * u) * lerp(r0 * 1.18, r1 * long, v), z + shape(TAU * u, v)))
    p.s.sheet('head', mat, fn, n, 4, .008, smooth='soft', back=under)
    if trim:
        p.s.tube('head', trim, [fn(k / n, 1) for k in range(n)], .0055, 5, closed=True)


def hat_(p, kind, a='#22355c', b='gold', c=None):
    """a: main colour, b: trim material or colour."""
    s = p.s
    m = tint(a, c or 'cloth') if a.startswith('#') else a
    t = tint(b) if b.startswith('#') else b
    if kind == 'captain':                                   # three corners, turned up
        dome(p, m, 1.885, 1.985, .090, .108)
        brim(p, m, 1.885, .084, .158, shape=lambda q, v: v ** 1.3 * (.075 - .062 * max(0, math.cos(3 * (q - math.pi / 2 + math.pi)))), trim=t)
        s.ring('head', t, (0, .014, 1.895), (0, 0, 1), .094, .006, 22, 5)
    elif kind == 'peaked':                                  # a ship officer's cap
        s.sweep('head', m, [(0, .014, 1.880), (0, .014, 1.915), (0, .010, 1.955), (0, .006, 1.972)], [(.090, .108), (.092, .110), (.112, .130), (.090, .105)], 20, up=(1, 0, 0), smooth='soft')
        s.ring('head', t, (0, .014, 1.900), (0, 0, 1), .097, .006, 22, 5)
        s.sheet('head', tint('#15161b', 'leather'), lambda u, v: V((math.sin((u - .5) * 2.2) * (.088 + .012 * v), .012 - math.cos((u - .5) * 2.2) * (.104 + .055 * v), 1.886 - .026 * v)), 10, 3, .008, smooth='soft')
        s.ball('head', t, (0, -.105, 1.928), .013, 8, 5, (1, .5, 1.2))
    elif kind == 'straw':
        dome(p, m, 1.880, 1.965, .092, .110)
        brim(p, m, 1.882, .086, .166, shape=lambda q, v: -.030 * v * v + .008 * math.sin(q * 3) * v)
        s.ring('head', t, (0, .014, 1.893), (0, 0, 1), .097, .011, 22, 5)
    elif kind == 'kasa':                                    # the wide cone of the east
        s.sweep('head', m, [(0, .014, 1.872), (0, .014, 1.920), (0, .014, 1.965), (0, .014, 2.000)], [(.176, .196), (.120, .134), (.060, .067), (.006, .006)], 26, up=(1, 0, 0), cap=(False, True), smooth='soft')
        for k in range(12):
            q = TAU * k / 12
            s.tube('head', t, [(math.cos(q) * r, .014 + math.sin(q) * r, z + .003) for r, z in ((.174, 1.873), (.121, 1.920), (.061, 1.965), (.006, 2.000))], .0030, 4)
        s.tube('head', t, [(math.cos(TAU * k / 30) * .176, .014 + math.sin(TAU * k / 30) * .196, 1.873) for k in range(30)], .0050, 5, closed=True)
    elif kind == 'turban':
        dome(p, m, 1.890, 1.990, .092, .108)
        for i in range(6):
            d = (-1) ** i
            pts = []
            for k in range(18):
                q = TAU * k / 18
                x, y = math.cos(q), math.sin(q)
                pts.append((x * (.092 + .010 * math.sin(i)), .016 + y * (.112 + .008 * math.sin(i)), 1.895 + .016 * i * .75 + d * x * .020 + .018 * (1 if y < 0 else -.2) * (i % 3) * .5))
            s.tube('head', m, pts, .021 - .0015 * i, 7, closed=True)
        with skull(s):
            s.sheet(down, m, lambda u, v: V((.030 + (u - .5) * .06 + .01 * v, .128 + .016 * v, 1.90 - .22 * v)), 3, 7, .008, smooth='soft')
        s.gem('head', t, (0, -.122, 1.930), .017, .026, 8)
    elif kind == 'scarf':                                   # tied at the back
        dome(p, m, 1.862, 1.968, .090, .110, .020)
        s.ring('head', m, (0, .018, 1.876), (0, -.12, 1), .095, .014, 24, 6)
        s.ball('head', m, (0, .135, 1.850), .020, 8, 5, smooth='soft')
        for d in (-1, 1):
            s.sheet('head', m, lambda u, v, d=d: V((d * (.012 + .030 * v) + (u - .5) * .036 * (1 - .4 * v), .140 + .022 * v, 1.850 - .085 * v)), 2, 5, .007, smooth='soft')
    elif kind == 'veil':                                    # a cloth over hair and shoulders
        s.sweep('head', m, [(0, .034, 1.700), (0, .030, 1.760), (0, .024, 1.830), (0, .022, 1.890), (0, .022, 1.940), (0, .022, 1.966)], [(.098, .100), (.106, .116), (.106, .122), (.092, .110), (.058, .074), (.012, .016)], 26, up=(1, 0, 0), arc=(-48, 228), thick=.008, cap=(False, False), smooth='soft')
        shawl(p, m, t, 1.38)
        rim = lambda q: [(math.cos(math.radians(q)) * rx, y + math.sin(math.radians(q)) * ry, z) for z, rx, ry, y in ((1.700, .098, .100, .034), (1.760, .106, .116, .030), (1.830, .106, .122, .024), (1.890, .092, .110, .022), (1.940, .058, .074, .022), (1.964, .014, .018, .022))]
        s.tube('head', t, spline(rim(228), 14) + spline(rim(-48), 14)[::-1], .0048, 6)
    elif kind == 'hood':                                    # worn up, the face stays free
        s.sweep('head', m, [(0, .034, 1.696), (0, .030, 1.760), (0, .026, 1.836), (0, .026, 1.900), (0, .034, 1.956), (0, .046, 1.985)], [(.106, .108), (.114, .126), (.114, .134), (.100, .122), (.064, .082), (.014, .020)], 26, up=(1, 0, 0), arc=(-46, 226), thick=.012, cap=(False, False), smooth='soft')
        s.horn('head', m, [(0, .05, 1.966), (0, .12, 1.945), (0, .165, 1.880)], .046, .008, 10, 8)
        rim = lambda q: [(math.cos(math.radians(q)) * rx, y + math.sin(math.radians(q)) * ry, z) for z, rx, ry, y in ((1.696, .106, .108, .034), (1.760, .114, .126, .030), (1.836, .114, .134, .026), (1.900, .100, .122, .026), (1.956, .064, .082, .034), (1.984, .016, .022, .046))]
        s.tube('head', t or m, spline(rim(226), 14) + spline(rim(-46), 14)[::-1], .0058, 6)
        shawl(p, m, t, 1.36)
    elif kind == 'beret':
        s.sweep('head', m, [(.006, .014, 1.900), (.014, .018, 1.922), (.030, .026, 1.950), (.034, .030, 1.966)], [(.088, .106), (.122, .138), (.104, .118), (.020, .020)], 20, up=(1, 0, 0), smooth='soft')
        s.ring('head', t, (.004, .014, 1.898), (.05, 0, 1), .094, .007, 22, 5)
        s.ball('head', m, (.036, .030, 1.972), .010, 6, 4)
    elif kind == 'flat':
        s.sweep('head', m, [(0, .014, 1.890), (0, .010, 1.918), (0, .000, 1.946), (0, -.004, 1.958)], [(.090, .108), (.102, .124), (.082, .100), (.020, .030)], 20, up=(1, 0, 0), smooth='soft')
        s.sheet('head', m, lambda u, v: V((math.sin((u - .5) * 1.9) * (.090 + .006 * v), .006 - math.cos((u - .5) * 1.9) * (.106 + .046 * v), 1.905 - .018 * v)), 8, 3, .010, smooth='soft')
    elif kind == 'baker':
        s.sweep('head', m, [(0, .014, 1.885), (0, .014, 1.935), (0, .016, 1.960), (0, .018, 2.010), (0, .018, 2.035)], [(.090, .108), (.090, .108), (.116, .132), (.108, .122), (.030, .034)], 34, up=(1, 0, 0), smooth='soft', wave=lambda q, v: .05 * math.cos(q * 9) * (v > .4))
    elif kind == 'fur':
        fur = tint(b, 'fur') if b.startswith('#') else t
        dome(p, m, 1.890, 1.990, .092, .110)
        fur_ring(p, 'head', fur, (0, .014, 1.895), (0, 0, 1), .100, .026, 18, 3)
        for d in (-1, 1):
            s.ball('head', fur, (d * .094, .020, 1.805), .038, 8, 6, (.45, 1, 1.5), smooth='soft')
    elif kind == 'helm':                                    # a mountain folk's iron cap
        iron = tint(a, 'metal', orn=.2)
        dome(p, iron, 1.872, 1.990, .096, .114)
        s.sweep('head', t, [(0, .014, 1.862), (0, .014, 1.892)], [(.101, .119), (.099, .117)], 22, up=(1, 0, 0), smooth=True)
        for k in range(10):
            q = TAU * k / 10
            s.ball('head', t, (math.cos(q) * .102, .014 + math.sin(q) * .120, 1.877), .0055, 6, 4)
        s.tube('head', t, [(0, -.106, 1.880), (0, -.090, 1.935), (0, .010, 1.996), (0, .110, 1.940), (0, .128, 1.880)], .008, 5, 12)
    elif kind == 'horned':
        hat_(p, 'helm', a, b)
        for d in (-1, 1):
            s.horn('head', tint('#d8c7a4', 'bone'), [(d * .090, .014, 1.910), (d * .150, .010, 1.930), (d * .182, .000, 1.985), (d * .176, -.010, 2.040)], .024, .003, 8, 9, .06)
    elif kind == 'circlet':
        s.ring('head', t, (0, .016, 1.892), (0, -.10, 1), .090, .0052, 26, 5, x=(1, 0, 0))
        s.gem('head', m, (0, -.092, 1.905), .010, .017, 6)
        for d in (-1, 1):
            s.horn('head', t, [(d * .010, -.093, 1.900), (d * .030, -.092, 1.922), (d * .050, -.080, 1.918)], .0048, .001, 5, 6)
    elif kind == 'mitre':
        s.sweep('head', m, [(0, .014, 1.880), (0, .014, 1.950), (0, .014, 2.030), (0, .014, 2.085)], [(.088, .104), (.090, .096), (.076, .062), (.010, .010)], 34, up=(1, 0, 0), smooth='soft')
        s.ring('head', t, (0, .014, 1.892), (0, 0, 1), .098, .010, 22, 5)
        s.tube('head', t, [(0, -.100, 1.900), (0, -.094, 1.960), (0, -.062, 2.035), (0, .004, 2.082)], .009, 5, 9)
        star4(s, 'head', t, (0, -.100, 1.975), .030, .012, 4)
    elif kind == 'wizard':
        dome(p, m, 1.885, 1.930, .092, .110)
        s.sweep('head', m, [(0, .014, 1.890), (0, .018, 1.960), (.004, .034, 2.040), (.012, .066, 2.110), (.020, .110, 2.150)], [(.090, .106), (.070, .080), (.045, .050), (.025, .027), (.006, .006)], 16, up=(1, 0, 0), smooth='soft')
        brim(p, m, 1.888, .084, .162, shape=lambda q, v: .014 * math.sin(q * 2 + 1) * v - .012 * v, trim=t)
        s.ring('head', t, (0, .014, 1.900), (0, 0, 1), .094, .009, 22, 5)
    elif kind == 'flowers':
        for k in range(13):
            q = TAU * k / 13
            c_ = V((math.cos(q) * .092, .018 + math.sin(q) * .108, 1.905 + .008 * math.sin(3 * q)))
            s.stamp = 'petal%d' % (k % 3)
            for j in range(5):
                e = TAU * j / 5
                d = V((math.cos(q), math.sin(q), .5)).normalized()
                x = d.cross(UP).normalized()
                y = d.cross(x)
                s.ball('head', (m, t, tint('#f4e8d2'))[k % 3], c_ + d * .006 + (x * math.cos(e) + y * math.sin(e)) * .011, .0095, 6, 4, (1, 1, .8))
            s.stamp = None
            s.ball('head', tint('#e2b23c'), c_ + V((math.cos(q), math.sin(q), .5)).normalized() * .014, .006, 6, 4)
        s.ring('head', tint('#4d6b34'), (0, .018, 1.900), (0, 0, 1), .093, .007, 24, 5)
    elif kind == 'goggles':
        s.ring('head', tint('#3a2519', 'leather'), (0, .016, 1.905), (0, -.10, 1), .094, .008, 24, 5, x=(1, 0, 0))
        for d in (-1, 1):
            s.ring('head', t, (d * .034, -.098, 1.914), (d * .20, -1, .30), .023, .007, 14, 6)
            s.ball('head', tint('#6fb7c9', 'skin', rough=.12), (d * .034, -.096, 1.914), .020, 10, 6, (1, .45, 1))
    elif kind == 'pins':                                    # flowers and long pins in the knot
        for d in (-1, 1):
            s.tube('head', t, [(d * .075, .110, 1.905), (0, .125, 1.880), (-d * .070, .140, 1.850)], .0035, 5)
            s.ball('head', t, (d * .078, .109, 1.907), .0085, 7, 5)
        for k in range(5):
            e = TAU * k / 5
            s.ball('head', m, V((.082, .030, 1.895)) + V((.006, math.cos(e) * .014, math.sin(e) * .014)), .012, 7, 5, (.6, 1, 1))
        s.ball('head', tint('#e8c24e'), (.093, .030, 1.895), .007, 6, 4)
        for k in range(3):
            s.tube('head', t, [(.088, .030 + k * .006, 1.880), (.090, .030 + k * .008, 1.830 - k * .012)], .0022, 4)
            s.ball('head', m, (.090, .030 + k * .008, 1.826 - k * .012), .006, 6, 4)


def star4(s, bone, mat, c, r, thick=.012, points=4, inner=.34):
    c = V(c)
    pts = []
    for k in range(points * 2):
        a = TAU * k / (points * 2)
        q = r if k % 2 == 0 else r * inner
        pts.append((math.sin(a) * q, math.cos(a) * q))
    s.slab(bone, mat, pts, c, (1, 0, 0), (0, 0, 1), thick, 0, r * .16)


def hat(p, kind, a='#22355c', b='gold', c=None):
    """Hair makes room for whatever covers it."""
    s, back = p.s, HEAD.inverted()
    size, line = {'goggles': (.965, 0), 'circlet': (.955, 0), 'flowers': (.985, 0), 'pins': (1, 0), 'veil': (1, 1.72), 'hood': (1, 1.72), 'scarf': (1.10, 1.862)}.get(kind, (1.075, 1.878))
    if line:
        for i in p.locks:
            vs = s.parts[i][2]
            for k, v in enumerate(vs):
                q = back @ v
                f = max(0, min(1, (q.z - line) / .012))
                if kind in ('veil', 'hood'):
                    f = max(0, min(1, (q.y - .000) / .03)) if q.z < 1.86 else 1
                if kind in ('veil', 'hood') and q.z < 1.87 and abs(q.x) > .084:
                    q = V((math.copysign(.084 + (abs(q.x) - .084) * .08, q.x), q.y, q.z))
                    vs[k] = HEAD @ q
                if f <= 0:
                    continue
                d = q - HC
                n = math.sqrt((d.x / HR.x) ** 2 + (d.y / HR.y) ** 2 + (d.z / HR.z) ** 2)
                far = lerp(1.01, .93, max(0, min(1, (q.y + .035) / .04))) if kind in ('veil', 'hood') else .90
                if n > far:
                    q = q.lerp(HC + d * far / n, f)
                    vs[k] = HEAD @ q
    a0 = Matrix.Translation((0, .016, 1.89)) @ Matrix.Diagonal((size, size, 1 + (size - 1) * .5, 1)) @ Matrix.Translation((0, -.016, -1.89 - (.004 if line > 1.8 else 0)))
    f0 = len(s.parts)
    hat_(p, kind, a, b, c)
    for part in s.parts[f0:]:
        if part[0] == 'head':
            m = HEAD @ a0 @ back
            part[2][:] = [m @ v for v in part[2]]


# ---------------------------------------------------------------- on belts and shoulders
def necklace(p, mat, gem=None, drop=.10, r=.005, z=1.545, wide=.085, beads=0):
    s, pts = p.s, []
    for k in range(13):
        t = k / 12 * 2 - 1
        q = p.front(t * wide, z - drop * (1 - t * t) ** .8, .008)
        pts.append(q)
        if beads:
            s.ball(p.w, mat, q, beads, 8, 5)
    if not beads:
        s.tube(p.w, mat, pts, r, 6)
    if gem:
        q = p.front(0, z - drop - .020, .012)
        s.gem(p.w, gem, q, .016, .021, 6)
        s.ring(p.w, mat, q, (0, 1, 0), .017, .0045, 14, 5)


def satchel(p, mat='#6b4325', side=1, z=1.00, size=1.0, strap=True):
    s, m = p.s, tint(mat, 'leather')
    q = p.around(math.radians(0 if side > 0 else 180), 1.0, .026)
    c = V((q.x, -.005, .385))
    s.box('pelvis', m, c, (.056 * size, .125 * size, .098 * size), (0, 0, 0), .020)
    s.box('pelvis', tint(shade(mat, .8), 'leather'), c + V((side * .010, 0, .022)), (.056 * size, .130 * size, .058 * size), (0, 0, 0), .018)
    s.ball('pelvis', 'gold', c + V((side * .040 * size, 0, .000)), .010, 9, 5)
    if strap:
        for back in (False, True):
            p.band(m, [(side * .175, 1.05), (side * .070, 1.24), (-side * .060, 1.42), (-side * .130, 1.530)], .034, .012, .010, 12, back=back)


def pouch(p, mat='#8a5a34', a=-40, z=.985, size=1.0):
    q = p.around(math.radians(a), 1.02, .026)
    m = tint(mat, 'leather')
    p.s.ball('pelvis', m, (q.x, q.y, .380), .036 * size, 11, 8, (1, .85, 1.05), smooth='soft')
    p.s.ring('pelvis', tint('#e2b55c'), (q.x, q.y, .408), (0, 0, 1), .019 * size, .0055, 12, 5)
    p.s.ball('pelvis', m, (q.x, q.y, .420), .020 * size, 9, 6, (1.1, 1, .7), smooth='soft')


def bottle(p, colour, a=-60, z=.985, size=1.0, bone='pelvis', at=None):
    q = V(at) if at else p.around(math.radians(a), 1.02, .028)
    if not at:
        q.z = .385
    glass = tint(colour, 'skin', rough=.12)
    p.s.sweep(bone, glass, [q + V((0, 0, h * size)) for h in (-.036, -.033, -.014, .008, .020, .032)], [(r * size, r * size) for r in (.014, .025, .029, .019, .011, .013)], 12, smooth='soft')
    p.s.ball(bone, tint('#c89a62', 'leather'), q + V((0, 0, .038 * size)), .013 * size, 8, 6)


def keys(p, a=-30):
    q = p.around(math.radians(a), 1.02, .020)
    p.s.ring('pelvis', 'gold', (q.x, q.y - .004, .392), (.3, 1, 0), .022, .005, 14, 5)
    for k in range(2):
        x = q.x + (k - .5) * .018
        p.s.tube('pelvis', 'gold', [(x, q.y - .010, .372), (x + (k - .5) * .008, q.y - .014, .322)], .0055, 6)
        p.s.box('pelvis', 'gold', (x + (k - .5) * .008 + .009, q.y - .014, .330), (.016, .007, .016), bevel=.002)


def rope(p, side=1, mat='#d9b981'):
    m = tint(mat)
    for back in (False, True):
        for k in range(3):
            pts = [p.front(x + (k - 1) * .030, z, .012, back) for x, z in ((side * .150, 1.10), (side * .085, 1.22), (side * .0, 1.34), (-side * .080, 1.45), (-side * .125, 1.535))]
            p.s.tube(p.w, m, pts, .0105, 6, 11)


def shawl(p, mat, trim=None, low=1.28, open_=True):
    """A wrap over the shoulders."""
    s, zl = p.s, Zm(low) + .035
    top = lambda a: V((math.cos(a) * .066, .004 + math.sin(a) * .062, .778))

    def f(u, v):
        a = math.radians(lerp(-78, 258, u))
        q = top(a)
        t = math.sin(v * math.pi / 2)
        r = .118 + .018 * p.fat
        front = max(0, -math.sin(a))
        return V((math.cos(a) * lerp(.066, r + .072, t ** .9), .004 + math.sin(a) * lerp(.062, r + .012 + .030 * p.fat, t ** .8), .778 - (.778 - zl) * v ** 1.6 - .020 * front * v + .005 * math.cos(a * 8) * v))
    s.sheet(p.w, mat, f, 28, 7, .013, smooth='soft')
    s.tube(p.w, trim or mat, [f(u / 28, 1) for u in range(29)], .009, 6)


def mantle(p, mat, trim=None, size=1.0):
    """Round shoulder pieces, for people of rank."""
    for d in (-1, 1):
        q = '.L' if d > 0 else '.R'
        p.s.ball('clav' + q, mat, (d * .138, 0, .722), .064 * size, 14, 8, (1.05, 1.05, .70), smooth='soft', rot=(0, d * 26, 0))
        if trim:
            p.s.ring('clav' + q, trim, (d * .148, 0, .708), (d * .48, 0, 1), .063 * size, .0080, 20, 6)


def fringe_(p, mat, d=1):
    """The golden brush of an officer's shoulder."""
    b = 'clav' + ('.L' if d > 0 else '.R')
    p.s.ball(b, mat, (d * .132, 0, .752), .046, 12, 6, (1, 1.05, .32), rot=(0, d * 16, 0))
    for k in range(9):
        a = math.radians(lerp(-95, 95, k / 8))
        x, y = math.cos(a), math.sin(a)
        p.s.tube(b, mat, [(d * (.138 + x * .036), y * .042, .742), (d * (.142 + x * .044), y * .050, .728), (d * (.144 + x * .048), y * .053, .700)], .0070, 5)


# ---------------------------------------------------------------- in the hands
@contextmanager
def grip_(s, side='R', size=.86):
    """Space of a thing held up in front: z is up, -y away from the body, once the forearm is raised."""
    m = Matrix(((1, 0, 0), (0, 0, -1), (0, 1, 0))).to_4x4()
    with place(s, Matrix.Translation(s.j('held.' + side)) @ m @ Matrix.Scale(size, 4)):
        yield 'held.' + side


def prop(p, kind, colour=None):
    """Something in the right hand. Raised things need the pose 'carry', long ones 'staff', the rest hangs from the arm."""
    s = p.s
    p.hold = {'lantern': 'hang', 'basket': 'hang', 'bucket': 'hang', 'fish': 'hang', 'staff': 'staff', 'hook': 'staff', 'broom': 'staff', 'spear': 'staff'}.get(kind, 'carry')
    wood, iron, gold = tint('#7b5433', 'leather'), tint('#5d6068', 'metal', orn=0), 'gold'
    h = s.j('held.R')
    b = 'held.R'
    small = Matrix.Translation(h) @ Matrix.Scale(.80, 4) @ Matrix.Translation(-h)
    f0 = len(s.parts)
    if kind == 'lantern':
        c = h + V((0, 0, -.205))
        s.ring(b, iron, h + V((0, 0, -.055)), (0, 1, 0), .050, .0045, 16, 5)
        s.tube(b, iron, [h + V((0, -.03, 0)), h + V((0, .03, 0))], .006, 5)
        for z, r in ((.075, .040), (-.075, .046)):
            s.sweep(b, iron, [c + V((0, 0, z - .008)), c + V((0, 0, z + .008))], [(r, r)] * 2, 8, smooth=True)
        s.sweep(b, iron, [c + V((0, 0, .080)), c + V((0, 0, .110))], [(.038, .038), (.006, .006)], 8, smooth=True)
        for k in range(6):
            a = TAU * k / 6
            s.tube(b, iron, [c + V((math.cos(a) * .040, math.sin(a) * .040, -.075)), c + V((math.cos(a) * .036, math.sin(a) * .036, .075))], .0038, 4)
        if 'lamp_glow' not in MATS:
            paint('lamp_glow', '#ffb648', '#ffcf70', '#ffe7a8', 'skin', 8, 0, True, rough=0)
        s.ball(b, 'lamp_glow', c, .030, 10, 7, (1, 1, 1.7))
    elif kind == 'basket':
        c = h + V((0, 0, -.235))
        w = tint('#a87e48', 'leather')
        s.tube(b, w, [c + V((0, -.085, .055)), c + V((0, -.075, .17)), h + V((0, 0, -.004)), c + V((0, .075, .17)), c + V((0, .085, .055))], .0075, 6, 13)
        s.sweep(b, w, [c + V((0, 0, -.060)), c + V((0, 0, .0)), c + V((0, 0, .055))], [(.060, .085), (.075, .105), (.082, .112)], 16, up=(1, 0, 0), cap=(True, False))
        s.ring(b, w, c + V((0, 0, .055)), (0, 0, 1), .096, .010, 20, 5)
        rnd = random.Random(3)
        for k in range(9):
            q = c + V((rnd.uniform(-.045, .045), rnd.uniform(-.070, .070), .062 + rnd.uniform(0, .012)))
            {'bread': lambda: s.ball(b, tint('#c98b45'), q, .034, 8, 5, (.8, 1.5, .75), smooth='soft'),
             'mushroom': lambda: (s.ball(b, tint(('#b5382c', '#c78a4f', '#7c5bb0')[k % 3]), q + V((0, 0, .012)), .027, 9, 5, (1, 1, .6)), s.ball(b, tint('#eee0c8'), q - V((0, 0, .012)), .013, 6, 4)),
             'flower': lambda: s.ball(b, tint(('#d9618a', '#e8c04a', '#8f7bd0', '#f0ece2')[k % 4]), q + V((0, 0, .010)), .024, 7, 5, (1, 1, .7)),
             'herb': lambda: s.ball(b, tint(('#5b8b45', '#7ea450', '#4a7552')[k % 3]), q + V((0, 0, .006)), .030, 6, 4, (1, 1.2, .7)),
             'fruit': lambda: s.ball(b, tint(('#c8402e', '#e0952f', '#93a83a')[k % 3], 'skin', rough=.35), q, .029, 9, 6)}[colour or 'bread']()
    elif kind == 'fish':
        c = h + V((0, 0, -.02))
        sc = tint(colour or '#7f9db0', 'metal', orn=0, rough=.35)
        s.tube(b, tint('#c9b58a'), [h + V((0, 0, .01)), h + V((0, -.004, -.05))], .004, 5)
        for d in (-1, 1):
            o = c + V((d * .018, d * .02, -.04))
            s.sweep(b, sc, [o + V((0, 0, -z)) for z in (0, .03, .09, .16, .22, .25)], [(.004, .008), (.016, .026), (.021, .040), (.016, .030), (.007, .012), (.004, .006)], 9, smooth='soft')
            s.slab(b, sc, [(-.030, -.045), (0, -.018), (.030, -.045), (.006, .010), (-.006, .010)], o + V((0, 0, -.262)), (0, 1, 0), (0, 0, 1), .003, 0, .004)
    elif kind == 'staff':
        with hold_(s) as q:
            s.tube(q, wood, [(0, 0, -.82), (.004, 0, -.3), (-.003, 0, .3), (0, 0, .62)], .0135, 8, 9)
            m = tint(colour or '#59b9d6', 'skin', rough=.12)
            s.gem(q, m, (0, 0, .735), .034, .062, 6)
            for k in range(4):
                a = TAU * k / 4 + .4
                s.horn(q, gold, [(0, 0, .60), (math.cos(a) * .050, math.sin(a) * .050, .66), (math.cos(a) * .058, math.sin(a) * .058, .74), (math.cos(a) * .022, math.sin(a) * .022, .80)], .0095, .002, 6, 9)
            for z in (.60, .18, -.78):
                s.ring(q, gold, (0, 0, z), (0, 0, 1), .0165, .005, 10, 5)
    elif kind == 'hook':                                    # a shepherd's crook
        with hold_(s) as q:
            s.tube(q, wood, [(0, 0, -.82), (0, 0, .2), (0, 0, .62), (0, -.03, .74), (0, -.10, .77), (0, -.14, .70), (0, -.11, .64)], .0135, 8, 22)
    elif kind == 'broom':
        with hold_(s) as q:
            s.tube(q, wood, [(0, 0, -.72), (0, 0, .55)], .012, 7)
            s.sweep(q, tint('#c5a45a', 'fur'), [(0, 0, -.70), (0, 0, -.80), (0, 0, -1.03)], [(.020, .020), (.040, .055), (.050, .095)], 12, smooth='soft')
            s.ring(q, tint('#8a3a2c'), (0, 0, -.76), (0, 0, 1), .036, .007, 12, 5)
    elif kind in ('book', 'ledger'):
        with grip_(s) as q:
            m = tint(colour or '#7a2f2a', 'leather')
            with place(s, Matrix.Translation((.02, -.060, .035)) @ Matrix.Rotation(math.radians(-32), 4, 'X')):
                for d in (-1, 1):
                    with place(s, Matrix.Rotation(math.radians(-d * 10), 4, 'Y')):
                        s.box(q, m, (d * .068, 0, 0), (.136, .185, .010), bevel=.004)
                        s.box(q, tint('#ece0c4'), (d * .064, 0, .012), (.122, .170, .018), bevel=.004)
                        for k in range(6):
                            s.box(q, tint('#4c3b30'), (d * .064, -.060 + k * .024, .0222), (.090, .0035, .001), bevel=0)
    elif kind in ('scroll', 'map'):
        with grip_(s) as q:
            pp = tint('#e6d3a4')
            f = lambda u, v: V(((u - .5) * .235, -.075 + .012 * math.sin(u * 3), .190 - .230 * v))
            s.sheet(q, pp, f, 8, 8, .004, smooth='soft')
            for z in (.196, -.044):
                s.tube(q, wood, [(-.135, -.066, z), (.135, -.066, z)], .012, 8)
                for d in (-1, 1):
                    s.ball(q, gold, (d * .140, -.066, z), .015, 8, 5)
            ink = tint('#6a4a34')
            for d in (-1, 1):                               # both sides are written on
                for k in range(5):
                    s.box(q, ink, (.0, -.066 + d * .0068 - .008, .150 - .038 * k), (.165 - .03 * (k % 2), .0012, .0055), bevel=0)
    elif kind == 'mug':
        with grip_(s) as q:
            s.sweep(q, wood, [(0, -.055, z) for z in (-.055, -.050, .060)], [(.036, .036), (.040, .040), (.044, .044)], 12, cap=(True, True))
            for z in (-.035, .040):
                s.ring(q, iron, (0, -.055, z), (0, 0, 1), .043, .004, 14, 5)
            s.ball(q, tint('#f3ead2'), (0, -.055, .064), .042, 10, 5, (1, 1, .5), smooth='soft')
            s.tube(q, wood, [(0, -.010, .045), (0, .018, .030), (0, .018, -.025), (0, -.012, -.035)], .008, 6, 9)
    elif kind == 'hammer':
        with grip_(s) as q:
            s.tube(q, wood, [(0, 0, -.13), (0, 0, .235)], .0135, 8)
            s.box(q, iron, (0, 0, .250), (.068, .145, .070), bevel=.010)
            for d in (-1, 1):
                s.box(q, tint('#8d929c', 'metal', orn=0), (0, d * .070, .250), (.076, .020, .078), bevel=.006)
            s.ball(q, gold, (0, 0, -.135), .017, 8, 5)
    elif kind == 'pick':
        with grip_(s) as q:
            s.tube(q, wood, [(0, 0, -.22), (0, 0, .30)], .0135, 8)
            for d in (-1, 1):
                s.horn(q, iron, [(0, 0, .30), (0, d * .09, .305), (0, d * .185, .255)], .021, .003, 7, 9, flat=.8)
    elif kind == 'ladle':
        with grip_(s) as q:
            s.tube(q, wood, [(0, 0, -.08), (0, 0, .20)], .009, 7)
            s.ball(q, wood, (0, -.018, .235), .034, 10, 6, (1, .6, 1.1))
    elif kind == 'bottle':
        with grip_(s) as q:
            bottle(p, colour or '#b0405a', bone=q, at=(0, -.010, .055), size=1.9)
    elif kind == 'gem':
        with grip_(s) as q:
            s.gem(q, tint(colour or '#cf3550', 'skin', rough=.10), (0, -.045, .075), .042, .046, 8)
    elif kind == 'spyglass':
        with grip_(s) as q:
            brass = tint('#b98a35', 'metal', orn=0)
            with place(s, Matrix.Rotation(math.radians(-24), 4, 'X')):
                s.sweep(q, brass, [(0, .10, .02), (0, -.02, .02), (0, -.021, .02), (0, -.13, .02), (0, -.131, .02), (0, -.21, .02)], [(.017, .017), (.017, .017), (.022, .022), (.022, .022), (.028, .028), (.030, .030)], 12)
                s.ball(q, tint('#9fd2e0', 'skin', rough=.08), (0, -.209, .02), .024, 10, 5, (1, .3, 1))
    elif kind == 'tray':                                    # tea for guests
        with grip_(s) as q:
            s.sweep(q, tint('#6e2320', 'skin', rough=.25), [(0, -.075, .032), (0, -.075, .044), (0, -.075, .056)], [(.120, .120), (.142, .142), (.146, .146)], 22, up=(1, 0, 0), smooth=True)
            pot = tint(colour or '#49605a', 'skin', rough=.30)
            s.ball(q, pot, (.030, -.085, .095), .045, 12, 7, (1, 1, .85), smooth='soft')
            s.horn(q, pot, [(-.005, -.085, .090), (-.035, -.085, .108), (-.045, -.085, .125)], .013, .006, 7, 7)
            s.tube(q, wood, [(.000, -.085, .125), (.012, -.085, .165), (.050, -.085, .165), (.062, -.085, .125)], .0052, 5, 9)
            s.ball(q, pot, (.030, -.085, .137), .010, 7, 5)
            for x, y in ((-.070, -.045), (-.060, -.120)):
                s.sweep(q, tint('#e9e2d2', 'skin', rough=.3), [(x, y, .050), (x, y, .062), (x, y, .084)], [(.012, .012), (.021, .021), (.025, .025)], 11, cap=(True, True))
    elif kind == 'quill':
        with grip_(s) as q:
            s.sheet(q, tint('#f1ece2'), lambda u, v: V(((u - .5) * .040 * math.sin(math.pi * min(1, v * 1.05 + .02)), -.02 + .05 * v * v, .02 + .22 * v)), 3, 9, .003, smooth='soft')
            s.tube(q, tint('#d8cfbf'), [(0, -.022, -.045), (0, -.018, .10), (0, .028, .235)], .0028, 5)
    elif kind == 'cloth':                                   # a folded bale over the arm
        with grip_(s) as q:
            for k in range(4):
                s.box(q, tint((colour or '#8f3b46', '#e2d2ae', '#3d5f86', '#c08d3b')[k]), (.0, -.05, .030 + k * .026), (.18 - k * .012, .13, .024), bevel=.010)
    elif kind == 'flute':
        with grip_(s) as q:
            s.tube(q, tint('#a9824c', 'leather'), [(0, 0, -.14), (0, 0, .24)], .012, 8)
    if p.hold == 'hang':
        for part in s.parts[f0:]:
            part[2][:] = [small @ v for v in part[2]]


@contextmanager
def hold_(s, side='R'):
    """Long things: z runs along the shaft and points up when the forearm is level."""
    with grip_(s, side, .66) as b:
        yield b


def finish(p):
    """Hands last, then the whole figure gets its size."""
    s, k = p.s, p.build
    hands_(p, getattr(p, 'glove', None), 'R' if p.hold else '')
    wide = k.get('wide', 1 + (k.get('shoulder', 1) - 1) * .6)
    leg, tall = k.get('leg', 1), k.get('tall', 1) * 1.16 * (.965 if p.fem else 1)
    hip = .38

    def warp(v):
        t = max(0, min(1, (v.z - .67) / .11))
        t = t * t * (3 - 2 * t)
        f = lerp(wide, 1, t)
        z = v.z * leg if v.z < hip else v.z - hip * (1 - leg)
        return V((v.x * f, v.y * lerp(1 + (wide - 1) * .8, 1, t), z)) * tall
    for part in s.parts:
        part[2][:] = [warp(v) for v in part[2]]
    s.joints = {n: (tuple(warp(V(q))), up) for n, (q, up) in s.joints.items()}
    p.tall = tall
