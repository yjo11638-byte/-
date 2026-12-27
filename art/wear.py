"""Clothes, armour and weapons that fit the shared skeleton."""
from kit import *
from contextlib import contextmanager

J_ = J


@contextmanager
def both(s):
    s.mirror = True
    yield
    s.mirror = False


@contextmanager
def place(s, m):
    old, s.move = s.move, s.move @ m
    yield
    s.move = old


@contextmanager
def hold(s, side='R', roll=90, at=0.0, pitch=90):
    """Weapon space: +Z runs out of the fist, X is the flat of the blade, the grip is at the origin."""
    with place(s, Matrix.Translation(s.j('held.' + side)) @ Matrix.Rotation(math.radians(pitch), 4, 'X') @ Matrix.Rotation(math.radians(roll), 4, 'Z') @ Matrix.Translation((0, 0, at))):
        yield 'held.' + side


def hoop(s, bone, mat, z, rx, ry, r, y=0, tilt=0, n=20, sect=6, power=2.0):
    pts = []
    for k in range(n):
        a = TAU * k / n
        c, q = math.cos(a), math.sin(a)
        e = 2 / power
        x_, y_ = math.copysign(abs(c) ** e, c) * rx, math.copysign(abs(q) ** e, q) * ry
        pts.append((x_, y_ + y, z + tilt * y_))
    s.tube(bone, mat, pts, r, sect, closed=True)


# ---------------------------------------------------------------- body
def torso(s, mat, w=1.0, d=1.0, low=.98):
    rows = [(1.63, .062, .062, .0), (1.585, .085, .078, 0), (1.545, .175, .105, 0), (1.49, .215, .128, 0), (1.41, .212, .142, .008), (1.31, .185, .132, .008), (1.21, .155, .112, .004), (1.12, .150, .110, 0), (1.03, .168, .120, 0), (low, .165, .118, 0)]
    s.sweep(lambda p: ('chest', 'spine', max(0, min(1, (1.31 - p.z) / .1))) if p.z > 1.17 else ('spine', 'pelvis', max(0, min(1, (1.17 - p.z) / .08))),
            mat, [(0, -r[3], r[0]) for r in rows], [(r[1] * w, r[2] * d) for r in rows], 18, up=(1, 0, 0), power=2.3)


def arms(s, up, low, w=1.0, bare=False):
    with both(s):
        a, b, c = s.j('armU.L'), s.j('armL.L'), s.j('hand.L')
        k = 1.12 if bare else 1
        s.sweep(bend('armU.L', 'armL.L', 1.21, .045), up, [a + V((0, 0, .045)), a, a.lerp(b, .3), a.lerp(b, .65), b, b.lerp(c, .12)],
                [(.045 * w, .05 * w), (.068 * w, .070 * w), (.066 * w * k, .070 * w * k), (.057 * w, .062 * w), (.050 * w, .053 * w), (.050 * w, .052 * w)], 12, up=(1, 0, 0))
        s.sweep('armL.L', low, [b.lerp(c, .06), b.lerp(c, .28), b.lerp(c, .62), b.lerp(c, .95), c + V((0, 0, -.01))], [(.050 * w, .054 * w), (.056 * w, .062 * w), (.046 * w, .050 * w), (.034 * w, .038 * w), (.03 * w, .034 * w)], 12, up=(1, 0, 0))


def hands(s, mat, w=1.0, claws=None):
    with both(s):
        c, h = s.j('hand.L'), s.j('held.L')
        s.sweep('hand.L', mat, [c + V((0, 0, .015)), c + V((.004, 0, -.03)), h + V((.012, 0, .03)), h + V((.018, 0, -.004))], [(.027 * w, .034 * w), (.030 * w, .044 * w), (.026 * w, .048 * w), (.018 * w, .044 * w)], 10, up=(1, 0, 0), power=2.6)
        for i in range(4):
            s.stamp = 'finger'
            y = -.036 + i * .0235
            k = [1, 1.08, 1.04, .88][i]
            s.tube('hand.L', mat, [h + V((.022, y, .012)) * 1, h + V((.030 * k, y, -.022 * k)), h + V((.012, y, -.043 * k)), h + V((-.016 * k, y, -.036 * k)), h + V((-.024 * k, y, -.012))], .0125 * w, 6, 9)
            if claws:
                s.horn('hand.L', claws, [h + V((-.016 * k, y, -.036 * k)), h + V((-.03 * k, y, -.03)), h + V((-.045, y - .01, -.005))], .009, .001, 5, 5)
        s.stamp = None
        s.tube('hand.L', mat, [c + V((-.004, -.03, -.02)), h + V((-.02, -.052, .034)), h + V((-.030, -.046, .004)), h + V((-.022, -.030, -.024))], .0135 * w, 6, 9)


def legs(s, up, low, boot, w=1.0):
    with both(s):
        a, b, c = s.j('thigh.L'), s.j('shin.L'), s.j('foot.L')
        s.sweep(bend('thigh.L', 'shin.L', .53, .05), up, [a + V((-.01, 0, .06)), a + V((0, 0, -.02)), a.lerp(b, .35), a.lerp(b, .75), b, b.lerp(c, .1)], [(.082 * w, .096 * w), (.090 * w, .102 * w), (.083 * w, .092 * w), (.066 * w, .072 * w), (.060 * w, .064 * w), (.056 * w, .062 * w)], 14, up=(1, 0, 0))
        s.sweep('shin.L', low, [b.lerp(c, .05), b.lerp(c, .3) + V((0, .012, 0)), b.lerp(c, .65), b.lerp(c, .98)], [(.057 * w, .062 * w), (.062 * w, .070 * w), (.047 * w, .052 * w), (.040 * w, .046 * w)], 12, up=(1, 0, 0))
        s.sweep(lambda p: ('foot.L', 'foot.L', 0), boot, [c + V((0, .055, -.052)), c + V((0, .035, -.045)), c + V((0, -.03, -.045)), c + V((.006, -.11, -.066)), c + V((.01, -.165, -.078))], [(.030 * w, .034), (.044 * w, .050), (.048 * w, .053), (.045 * w, .032), (.024 * w, .018)], 12, up=(1, 0, 0), power=2.5)


def head(s, mat, w=1.0):
    s.sweep('head', mat, [(0, .012, 1.655), (0, -.012, 1.70), (0, -.018, 1.745), (0, -.008, 1.80), (0, .004, 1.865), (0, .010, 1.915), (0, .010, 1.945)],
            [(.050 * w, .055 * w), (.058 * w, .080 * w), (.076 * w, .096 * w), (.086 * w, .106 * w), (.084 * w, .104 * w), (.058 * w, .074 * w), (.02, .025)], 16, up=(1, 0, 0))
    s.sweep('neck', mat, [(0, .015, 1.57), (0, .008, 1.70)], [(.055 * w, .058 * w), (.050 * w, .053 * w)], 12, up=(1, 0, 0), cap=(False, False))


def face(s, mat, dark, eye=None, w=1.0):
    """Nose, brow and sunken eyes on top of head()."""
    s.horn('head', mat, [(0, -.112 * w, 1.812), (0, -.130 * w, 1.785), (0, -.137 * w, 1.762), (0, -.112 * w, 1.752)], .010, .012, 6, 6)
    s.tube('head', mat, [(-.066, -.078, 1.822), (-.035, -.108, 1.830), (0, -.112, 1.824), (.035, -.108, 1.830), (.066, -.078, 1.822)], .013, 6, 12)
    with both(s):
        s.ball('head', dark, (.034, -.100 * w, 1.803), .019, 8, 5, (1.2, .5, .75))
        if eye:
            s.ball('head', eye, (.034, -.109 * w, 1.803), .008, 6, 4, (1.3, .6, .8))
    s.tube('head', dark, [(-.024, -.104 * w, 1.722), (0, -.110 * w, 1.724), (.024, -.104 * w, 1.722)], .005, 5, 5)


# ---------------------------------------------------------------- armour
def ridge(k=.07, at=90, wide=16):
    return lambda a, t: k * math.exp(-(((math.degrees(a) - at + 180) % 360 - 180) / wide) ** 2)


def cuirass(s, mat, trim, w=1.0, d=1.0, gem=None, belly=None):
    rows = [(1.575, .112, .098, 0), (1.545, .185, .122, 0), (1.49, .222, .146, .004), (1.42, .226, .164, .012), (1.34, .208, .160, .014), (1.27, .180, .142, .010), (1.225, .168, .132, .006)]
    s.sweep(lambda p: ('chest', 'spine', max(0, min(1, (1.30 - p.z) / .14)) * .6), mat, [(0, -r[3], r[0]) for r in rows], [(r[1] * w, r[2] * d) for r in rows], 24, up=(1, 0, 0), power=2.35, wave=ridge(.055, 90, 13), cap=(False, False))
    s.sweep('chest', trim, [(0, -.004, 1.585), (0, -.004, 1.560)], [(.108 * w, .100 * d), (.128 * w, .110 * d)], 24, up=(1, 0, 0))
    hoop(s, 'spine', trim, 1.225, .170 * w, .134 * d, .010, y=-.006)
    m = belly or mat
    for i in range(3):
        z = 1.20 - i * .055
        s.sweep(lambda p: ('spine', 'pelvis', max(0, min(1, (1.16 - p.z) / .1))), m, [(0, -.004, z + .035), (0, -.004, z - .028)], [(.160 * w + i * .004, .124 * d + i * .003), (.170 * w + i * .006, .134 * d + i * .003)], 22, up=(1, 0, 0), cap=(False, False), power=2.3)
    if gem:
        s.gem('chest', gem, (0, -.182 * d, 1.44), .030, .045, 6, (0, 0, 1))
        s.ring('chest', trim, (0, -.172 * d, 1.44), (0, 1, .1), .045, .010, 16, 6)
        for q in (-1, 1):
            s.horn('chest', trim, [(q * .045, -.172 * d, 1.45), (q * .10, -.165 * d, 1.475), (q * .16, -.140 * d, 1.465)], .012, .002, 6, 8)


def gorget(s, mat, trim, w=1.0):
    s.sweep('chest', mat, [(0, -.002, 1.665), (0, -.002, 1.61), (0, -.004, 1.56)], [(.082 * w, .088 * w), (.092 * w, .098 * w), (.135 * w, .120 * w)], 20, up=(1, 0, 0), cap=(False, False))
    hoop(s, 'chest', trim, 1.665, .083 * w, .089 * w, .008)


def pauldrons(s, mat, trim, size=1.0, lames=3, spikes=None, out=0.0, up=0.0):
    with both(s):
        a = s.j('armU.L') + V((.022 + out, 0, .012 + up))
        for i in range(lames):
            k = 1 - i * .10
            c = a + V((.012 * i, 0, -.045 * i * size))
            tilt = Matrix.Translation(c) @ Matrix.Rotation(math.radians(28 + 9 * i), 4, 'Y')
            r = .108 * size * k
            with place(s, tilt):
                s.sweep('clav.L' if i == 0 else 'armU.L', mat, [(0, 0, .085 * size), (0, 0, .070 * size), (0, 0, .035 * size), (0, 0, -.015 * size)], [(r * .28, r * .32), (r * .66, r * .74), (r * .95, r * 1.06), (r * 1.06, r * 1.18)], 16, up=(1, 0, 0), cap=(True, False))
                hoop(s, 'clav.L' if i == 0 else 'armU.L', trim, -.015 * size, r * 1.06, r * 1.18, .008 * size, n=16, sect=5)
        if spikes:
            for j in range(3):
                y = (j - 1) * .062 * size
                s.horn('clav.L', spikes, [a + V((.03 * size, y, .07 * size)), a + V((.085 * size, y * 1.2, .115 * size)), a + V((.12 * size, y * 1.35, .20 * size * (1.25 if j == 1 else .8)))], .022 * size, .002, 7, 7)


def vambraces(s, mat, trim, w=1.0, fin=None):
    with both(s):
        b, c = s.j('armL.L'), s.j('hand.L')
        s.sweep('armL.L', mat, [b.lerp(c, t) for t in (.10, .16, .5, .88, .97)], [(.056 * w, .062 * w), (.066 * w, .072 * w), (.060 * w, .066 * w), (.047 * w, .052 * w), (.053 * w, .058 * w)], 14, up=(1, 0, 0), cap=(False, False), wave=ridge(.12, 0, 22))
        for t, r in ((.13, .064), (.94, .051)):
            q = b.lerp(c, t)
            s.ring('armL.L', trim, q, c - b, r * w, .007, 14, 5)
        s.ball('armL.L', mat, b + V((.012, .012, 0)), .056 * w, 12, 6, (.95, 1.05, .8))
        s.horn('armL.L', trim, [b + V((.03, .04, 0)), b + V((.055, .075, .015)), b + V((.065, .105, .045))], .022 * w, .002, 6, 6)
        if fin:
            s.slab('armL.L', fin, [(0, 0), (.05, .02), (.10, .10), (.05, .09), (.02, .16), (-.005, .13)], b.lerp(c, .8) + V((.045, 0, 0)), (.9, .35, 0), (0, 0, 1), .008, .001, .012)


def greaves(s, mat, trim, w=1.0, knee=True):
    with both(s):
        a, b, c = s.j('thigh.L'), s.j('shin.L'), s.j('foot.L')
        s.sweep('thigh.L', mat, [a.lerp(b, t) for t in (.18, .24, .6, .86)], [(.090 * w, .104 * w), (.097 * w, .110 * w), (.084 * w, .092 * w), (.072 * w, .078 * w)], 16, up=(1, 0, 0), cap=(False, False), wave=ridge(.05, 90, 18))
        s.sweep('shin.L', mat, [b.lerp(c, t) for t in (.10, .16, .42, .80, .98)], [(.064 * w, .070 * w), (.073 * w, .080 * w), (.071 * w, .079 * w), (.052 * w, .060 * w), (.058 * w, .068 * w)], 16, up=(1, 0, 0), cap=(False, False), wave=ridge(.13, 90, 16))
        for bone, p, d, r in (('thigh.L', a.lerp(b, .86), b - a, .074), ('shin.L', b.lerp(c, .14), c - b, .076), ('shin.L', b.lerp(c, .97), c - b, .063)):
            s.ring(bone, trim, p, d, r * w, .007, 16, 5)
        if knee:
            s.ball('shin.L', mat, b + V((0, -.030, .008)), .060 * w, 12, 6, (1, .85, 1))
            s.horn('shin.L', trim, [b + V((0, -.07, -.01)), b + V((0, -.092, .035)), b + V((0, -.085, .095))], .026 * w, .002, 6, 7, flat=.6)
        for i in range(3):
            t = i / 2
            s.sweep('foot.L', mat, [c + V((.005 * t, .01 - .055 * i, -.030 - .012 * i)), c + V((.005 * t, -.045 - .055 * i, -.040 - .016 * i))], [(.052 * w - .003 * i, .056 - .010 * i), (.054 * w - .004 * i, .054 - .012 * i)], 12, up=(1, 0, 0), power=2.4, cap=(False, True))


def tassets(s, mat, trim, w=1.0, long=1.0, count=3):
    """Hanging hip plates."""
    with both(s):
        for i in range(count):
            a = math.radians(62 - i * 46)
            c = V((math.cos(a) * .175 * w, -math.sin(a) * .135 * w, 1.04))
            d = V((math.cos(a), -math.sin(a) * .8, 0)).normalized()
            t = V((-d.y, d.x, 0))
            low = V((0, 0, -1)) + d * .24
            h = .24 * long * (1 - .10 * i)
            q = lambda u, v: c + t * (u - .5) * (.125 + .03 * v) * w + low * (v * h) + d * (.020 * math.cos((u - .5) * 2.6))
            b = 'skirt.L' if i == 1 else ('thigh.L' if i == 0 else 'skirt.L')
            s.sheet(b, mat, q, 4, 4, .014)
            s.tube(b, trim, [q(0, 1), q(.25, 1.05), q(.5, 1.12), q(.75, 1.05), q(1, 1)], .008, 5)
            s.tube(b, trim, [q(0, 0), q(0, .5), q(0, 1)], .006, 5)
            s.tube(b, trim, [q(1, 0), q(1, .5), q(1, 1)], .006, 5)


def belt(s, mat, buckle, w=1.0, gem=None):
    s.sweep('pelvis', mat, [(0, 0, 1.075), (0, 0, 1.025)], [(.172 * w, .130 * w), (.178 * w, .134 * w)], 22, up=(1, 0, 0), power=2.3)
    s.box('pelvis', buckle, (0, -.137 * w, 1.05), (.085, .022, .075), bevel=.014)
    if gem:
        s.gem('pelvis', gem, (0, -.150 * w, 1.05), .020, .026, 6)


def loincloth(s, mat, trim=None, wide=.20, long=.55, back=True, ragged=0.0, seed=1):
    rnd = random.Random(seed)
    cut = [rnd.random() * ragged for _ in range(9)]
    for sign, bone in ((-1, 'skirtF'), (1, 'skirtB')):
        if sign == 1 and not back:
            continue
        q = lambda u, v, z=sign: V(((u - .5) * wide * (1 - .12 * v), z * (.142 + .055 * v + .010 * math.sin(u * 9 + 1) * v), 1.03 - long * v))
        s.sheet(bone, mat, q, 6, 6, .008, fringe=(lambda u: cut[int(u * 8)]) if ragged else None)
        if trim:
            for u in (0, 1):
                s.tube(bone, trim, [q(u, v / 4) for v in range(5)], .006, 5)
            if not ragged:
                s.tube(bone, trim, [q(u / 4, 1) for u in range(5)], .007, 5)


def cape(s, mat, trim=None, wide=.40, long=1.40, ragged=0.0, seed=3, folds=5, top=.23, lining=None, flare=0.0):
    rnd = random.Random(seed)
    cut = [rnd.random() * ragged for _ in range(17)]

    def q(u, v):
        x = (u - .5) * 2
        w = lerp(top, wide, v ** .7)
        depth = .015 + .05 * v
        return V((x * w, .150 + .05 * (1 - abs(x) ** 2) + .13 * v + flare * v * v + depth * math.cos(x * folds * math.pi * .5) - .07 * abs(x) ** 3 * (1 - v * .5), 1.545 - long * v - .02 * (1 - abs(x)) * (1 - v)))
    w = chain(['cape1', 'cape2', 'cape3'], s.joints)
    s.sheet(w, mat, q, 18, 12, .010, fringe=(lambda u: cut[int(u * 16)]) if ragged else None, back=lining, detail=.62)
    if trim and not ragged:
        s.tube(w, trim, [q(k / 20, 1) for k in range(21)], .009, 5)
        for u in (0, 1):
            s.tube(w, trim, [q(u, k / 12) for k in range(13)], .008, 5)
    return q


def robe(s, mat, trim=None, wide=.36, deep=.32, low=.03, folds=9, open_=0.0, ragged=0.0, seed=5, inner=None):
    """Floor length skirt; its hem follows the front and back skirt bones."""
    def w(p):
        k = max(0, min(1, (.98 - p.z) / .35))
        if p.y < -.05:
            return 'pelvis', 'skirtF', k * .9
        if p.y > .05:
            return 'pelvis', 'skirtB', k * .9
        return 'pelvis', 'skirtF' if p.y < 0 else 'skirtB', k * .45
    rnd = random.Random(seed)
    cut = [rnd.random() * ragged for _ in range(36)]
    rows = 12
    n = 36
    verts, faces = [], []
    for side in (0, 1):
        for i in range(rows + 1):
            v = i / rows
            for k in range(n):
                a = TAU * k / n
                r = lerp(.170, wide, v ** 1.25) + .022 * v * math.cos(a * folds) + .010 * v * math.cos(a * 5 + 1) - side * .009
                d = lerp(.130, deep, v ** 1.25) + .022 * v * math.cos(a * folds) - side * .009
                z = lerp(1.06, low, v * (1 - cut[k] * v ** 3))
                verts.append(V((math.cos(a) * r, math.sin(a) * d, z)))
    b = (rows + 1) * n
    for i in range(rows):
        for k in range(n):
            a, c = i * n + k, i * n + (k + 1) % n
            faces += [(a, a + n, c + n, c), (b + c, b + c + n, b + a + n, b + a)]
    for k in range(n):
        a, c = rows * n + k, rows * n + (k + 1) % n
        faces.append((a, a + b, c + b, c))
    girth, tall = TAU * (wide + deep) / 2, 1.08 - low
    ch = (s.chart(girth, tall, .72), s.chart(girth, tall, .25))
    at = lambda i, k: (girth * k / n, tall * i / rows)
    uv = []
    for i in range(rows):
        for k in range(n):
            uv += [(ch[0], [at(i, k), at(i + 1, k), at(i + 1, k + 1), at(i, k + 1)]), (ch[1], [at(i, k + 1), at(i + 1, k + 1), at(i + 1, k), at(i, k)])]
    uv += [(ch[0], [at(rows, k), at(rows, k), at(rows, k + 1), at(rows, k + 1)]) for k in range(n)]
    s.add(w, mat, verts, faces, True, uv)
    if trim and not ragged:
        s.tube(w, trim, [verts[rows * n + k] + V((0, 0, .012)) for k in range(n)], .012, 5, closed=True)


def sleeves(s, mat, trim=None, wide=.12, drop=.10):
    with both(s):
        a, b, c = s.j('armU.L'), s.j('armL.L'), s.j('hand.L')
        s.sweep(bend('armU.L', 'armL.L', 1.21, .05), mat, [a + V((-.02, 0, .06)), a + V((.01, 0, 0)), a.lerp(b, .5), b, b.lerp(c, .4), b.lerp(c, .92)], [(.045, .055), (.080, .084), (.074, .078), (.070, .078), (wide * .78, wide * .9), (wide, wide * 1.25)], 16, up=(1, 0, 0), cap=(True, False), wave=lambda t, v: .05 * v * math.cos(t * 6))
        s.sweep('armL.L', 'void', [b.lerp(c, .90), b.lerp(c, .55)], [(wide * .93, wide * 1.17), (wide * .5, wide * .6)], 16, up=(1, 0, 0), cap=(False, True))
        q = b.lerp(c, .92)
        s.sheet('armL.L', mat, lambda u, v: q + V(((u - .5) * wide * .5, wide * 1.15 + .02 * v, .10 - (drop + .10) * v)), 2, 3, .01)
        if trim:
            s.ring('armL.L', trim, q, c - b, wide * 1.02, .009, 18, 5, x=(1, 0, 0))


def hood(s, mat, trim=None, peak=.10, deep=.03, dark='void', w=1.0):
    ys = [(1.60, .118, .110, .012), (1.66, .125, .122, .008), (1.74, .124, .134, .004), (1.83, .122, .138, .006), (1.90, .108, .126, .018), (1.95, .076, .096, .040), (1.975, .030, .045, .070)]
    path = [(0, r[3], r[0]) for r in ys][::-1]
    s.sweep('head', mat, path, [(r[1] * w, r[2] * w) for r in ys][::-1], 26, up=(1, 0, 0), arc=(128, 412), thick=.016, cap=(False, False))
    s.horn('head', mat, [(0, .03, 1.955), (0, .11, 1.93), (0, .16 + peak, 1.84), (0, .17 + peak, 1.76)], .058, .006, 10, 9)
    rim = [(-math.cos(math.radians(128)) * 0 + q * math.cos(math.radians(52)) * r[1] * w, r[3] - math.sin(math.radians(52)) * r[2] * w - deep * .3, r[0]) for q in (1,) for r in ys]
    left = [(-x, y, z) for x, y, z in rim]
    s.tube('head', trim or mat, rim + [(0, -.05, 1.985)] + left[::-1], .013, 6, 34)
    s.ball('head', dark, (0, .005, 1.795), .098 * w, 12, 8, (1, 1.05, 1.3))
    s.sweep('chest', mat, [(0, .012, 1.65), (0, .008, 1.58), (0, .004, 1.525), (0, 0, 1.47)], [(.112 * w, .108 * w), (.140 * w, .125 * w), (.225 * w, .148 * w), (.262 * w, .172 * w)], 26, up=(1, 0, 0), cap=(False, False), wave=lambda a, t: .025 * t * math.cos(a * 7))
    if trim:
        hoop(s, 'chest', trim, 1.47, .264 * w, .174 * w, .008, n=26)


def eyes(s, mat, z=1.803, x=.034, y=-.098, r=.012, slant=.25):
    with both(s):
        s.ball('head', mat, (x, y, z), r, 8, 5, (1.55, .6, .62), rot=(0, -math.degrees(slant), 0))


def fur_collar(s, mat, r=.215, z=1.545, seed=4, size=1.0):
    """A thick shaggy roll with loose tufts over it."""
    rnd = random.Random(seed)
    n = 30
    pts = [V((math.cos(TAU * k / n) * (r - .035), math.sin(TAU * k / n) * (r - .035) * .74, z + .004 + rnd.uniform(-.008, .008))) for k in range(n)]
    rad = [(.052 * size * rnd.uniform(.85, 1.15), .058 * size * rnd.uniform(.85, 1.15)) for _ in range(n + 1)]
    s.sweep('chest', mat, pts + [pts[0]], rad, 9, up=(0, 0, 1), cap=(False, False), wave=lambda a, t: .16 * math.sin(a * 4 + t * 71) + .08 * math.sin(a * 7 - t * 133))
    for row in range(3):
        for k in range(26):
            a = TAU * (k + row / 3) / 26 + rnd.uniform(-.05, .05)
            o = V((math.cos(a), math.sin(a) * .85, 0))
            p = V((math.cos(a) * (r - .02), math.sin(a) * (r - .02) * .74, z + .035 - .034 * row))
            l = (.062 + .03 * rnd.random() + .012 * row) * size
            s.stamp = 'tuft%d' % (k % 3)
            s.horn('chest', mat, [p - o * .02, p + o * l * .55 + V((0, 0, .012 - .012 * row)), p + o * l + V((rnd.uniform(-.015, .015), 0, -.035 - .02 * row))], .022 * size, .002, 4, 4)
    s.stamp = None


# ---------------------------------------------------------------- helmets and crowns
def helm(s, mat, trim, slit='void', glow=None, crest=None, w=1.0, visor='cross'):
    ys = [(1.655, .088, .100, 0), (1.70, .098, .118, -.006), (1.76, .104, .126, -.008), (1.83, .106, .126, -.002), (1.89, .097, .115, .004), (1.94, .068, .084, .008), (1.965, .022, .028, .010)]
    s.sweep('head', mat, [(0, r[3], r[0]) for r in ys][::-1], [(r[1] * w, r[2] * w) for r in ys][::-1], 22, up=(1, 0, 0), wave=ridge(.10, 90, 14))
    hoop(s, 'head', trim, 1.658, .090 * w, .103 * w, .009)
    s.tube('head', trim, [(0, -.138 * w, 1.68), (0, -.143 * w, 1.78), (0, -.136 * w, 1.86), (0, -.095 * w, 1.945), (0, .01, 1.978), (0, .085 * w, 1.945), (0, .125 * w, 1.85)], .010, 6, 18)
    with both(s):
        s.box('head', slit, (.044 * w, -.118 * w, 1.805), (.062, .030, .018), (0, 6, 20), .004)
        if glow:
            s.box('head', glow, (.044 * w, -.124 * w, 1.805), (.044, .022, .008), (0, 6, 20), .002)
        for i in range(3):
            x = .034 + .017 * i
            s.box('head', slit, (x * w, (-.004 - .124 * math.sqrt(max(0, 1 - (x / .101) ** 2))) * w, 1.725 - .004 * i), (.006, .016, .052), (0, 0, 8 + 15 * i), 0)
    if crest:
        crest()


def crown(s, mat, gem=None, r=.108, z=1.90, points=8, high=.085, y=.004, lean=.18):
    s.sweep('head', mat, [(0, y, z - .018), (0, y, z + .022)], [(r, r * 1.14), (r * 1.05, r * 1.19)], 24, up=(1, 0, 0), cap=(False, False), arc=(0, 360), thick=.010)
    for k in range(points):
        a = TAU * (k + .5) / points - math.pi / 2
        o = V((math.cos(a), math.sin(a) * 1.14, 0))
        p = V((0, y, z + .015)) + o * r * 1.04
        h = high * (1.35 if abs(math.sin(a) + 1) < .25 else (1 if k % 2 else .72))
        s.horn('head', mat, [p, p + V((0, 0, h * .5)) + o * h * lean * .3, p + V((0, 0, h)) + o * h * lean], .020, .002, 6, 7, flat=.7)
        if gem:
            s.gem('head', gem, V((0, y, z)) + o * r * 1.10, .010, .014, 6)


def beard(s, mat, long=.20, w=.075):
    for k in range(9):
        x = (k / 8 - .5) * 2
        s.horn('head', mat, [(x * w, -.070 - .040 * (1 - x * x), 1.735), (x * w * 1.05, -.105 - .035 * (1 - x * x), 1.69), (x * w * .5, -.115 - .02 * (1 - x * x), 1.735 - long * (1 - .45 * x * x))], .024, .003, 6, 7)


def hair(s, mat, long=.55, seed=2, n=15, wide=.105, bone=None):
    rnd = random.Random(seed)
    s.sweep('head', mat, [(0, .012, 1.955), (0, .014, 1.93), (0, .020, 1.87), (0, .030, 1.80)], [(.03, .035), (.070, .085), (.096, .112), (.098, .100)], 18, up=(1, 0, 0))
    for k in range(n):
        x = (k / (n - 1) - .5) * 2
        j = rnd.uniform(-.02, .02)
        s.horn(bone or (lambda p: ('head', 'cape1', max(0, min(1, (1.62 - p.z) / .25)))), mat,
               [(x * wide * .8, .03 + .06 * (1 - x * x), 1.90), (x * wide * 1.05, .055 + .07 * (1 - x * x), 1.76), (x * wide * 1.2 + j, .10 + .08 * (1 - x * x), 1.55), (x * wide * 1.3 + j * 2, .13 + .07 * (1 - x * x), 1.80 - long * (1 - .25 * abs(x)))], .030, .004, 6, 11)


def skull(s, mat, eye, jaw=True, w=1.0):
    s.ball('head', mat, (0, .010, 1.835), .108 * w, 16, 10, (.86, 1.06, .98))
    s.sweep('head', mat, [(0, -.055, 1.80), (0, -.065, 1.755), (0, -.068, 1.725)], [(.062, .048), (.050, .045), (.040, .036)], 12, up=(1, 0, 0), power=2.6)
    with both(s):
        s.ball('head', 'void', (.036, -.088 * w, 1.812), .025, 8, 6, (1.05, .7, .95))
        s.ball('head', eye, (.036, -.095 * w, 1.812), .011, 8, 5)
        s.tube('head', mat, [(.066, -.040, 1.775), (.070, -.070, 1.782), (.046, -.100, 1.776)], .011, 6, 7)
        s.tube('head', mat, [(.008, -.106, 1.843), (.036, -.112, 1.848), (.070, -.085, 1.832)], .012, 6, 7)
    s.slab('head', 'void', [(0, .024), (-.012, -.004), (.012, -.004)], (0, -.112, 1.772), (1, 0, 0), (0, 0, 1), .004, .004, .002)
    for k in range(7):
        x = (k - 3) * .0105
        s.box('head', mat, (x, -.106 + abs(x) * .4, 1.716), (.009, .012, .022), (0, 0, 0), .003)
    if jaw:
        s.sweep('head', mat, [(0, -.045, 1.708), (0, -.052, 1.685), (0, -.052, 1.668)], [(.050, .050), (.046, .050), (.034, .040)], 12, up=(1, 0, 0), power=2.6)


# ---------------------------------------------------------------- weapons, built upwards from the grip
def grip(s, b, wrap, metal, low=-.12, high=.12, r=.013):
    s.tube(b, wrap, [(0, 0, low), (0, 0, high)], r, 8)
    for k in range(int((high - low) / .025)):
        s.stamp = 'wrap'
        s.ring(b, metal if k % 5 == 0 else wrap, (0, 0, low + .012 + k * .025), (.25, 0, 1), r * 1.05, .0035, 8, 4)
        s.stamp = None


def greatsword(s, metal, edge, trim, wrap, gem=None, long=1.25, wide=.060, side='R', at=0.0, glow=None, broken=0.0):
    with hold(s, side, at=at) as b:
        grip(s, b, wrap, trim, -.20, .10)
        s.ball(b, trim, (0, 0, -.225), .028, 10, 6)
        for q in (-1, 1):
            s.horn(b, trim, [(0, 0, .12), (q * .10, 0, .125), (q * .175, 0, .175), (q * .19, 0, .225)], .024, .004, 8, 10, flat=.7)
        s.box(b, trim, (0, 0, .125), (.085, .045, .06), bevel=.012)
        if gem:
            for y in (-1, 1):
                s.gem(b, gem, (0, y * .026, .125), .018, .024, 6)
        s.blade(b, metal, (0, 0, .13), (0, 0, .13 + long), (1, 0, 0), [(0, wide * .85), (.04, wide * 1.12), (.12, wide * .92), (.80, wide * .80), (.93, wide * .55), (1, .002)], .013, edge)
        if glow:
            for y in (-1, 1):
                s.tube(b, glow, [(0, y * .0125, .18), (0, y * .0125, .13 + long * .72)], .0055, 5)


def pole(s, b, mat, trim, low, high, r=.014, rings=5):
    s.tube(b, mat, [(0, 0, low), (0, 0, (low + high) / 2), (0, 0, high)], r, 8)
    for k in range(rings):
        s.ring(b, trim, (0, 0, lerp(low + .02, high - .02, k / max(1, rings - 1))), (0, 0, 1), r * 1.15, .006, 10, 5)


AXE = [(.02, -.07), (.10, -.12), (.20, -.20), (.255, -.10), (.27, .0), (.255, .10), (.20, .20), (.10, .11), (.02, .07)]


def twinaxe(s, metal, edge, trim, wood, size=1.0, both_sides=True, side='R', at=0.0, high=.80, low=-.45, glow=None):
    with hold(s, side, at=at) as b:
        pole(s, b, wood, trim, low, high + .10, .016)
        s.gem(b, trim, (0, 0, high + .16), .030, .09, 6, low=.05)
        s.gem(b, trim, (0, 0, low - .03), .026, .05, 6)
        for q in ((1, -1) if both_sides else (1,)):
            s.slab(b, metal, [(x * size, y * size) for x, y in AXE], (0, 0, high), (q, 0, 0), (0, 0, 1), .020, .0015, .034 * size, edge)
        if not both_sides:
            s.horn(b, metal, [(0, 0, high), (-.10 * size, 0, high + .01), (-.19 * size, 0, high - .06)], .034, .003, 6, 7)
        s.box(b, trim, (0, 0, high), (.075, .062, .18 * size), bevel=.014)
        if glow:
            for y in (-1, 1):
                s.gem(b, glow, (0, y * .034, high), .022, .036, 6)


def halberd(s, metal, edge, trim, wood, size=1.0):
    with hold(s) as b:
        pole(s, b, wood, trim, -.62, 1.0, .015, 6)
        s.blade(b, metal, (0, 0, .98), (0, 0, 1.36), (1, 0, 0), [(0, .020), (.12, .040), (.5, .024), (1, .001)], .010, edge)
        s.slab(b, metal, [(.01, -.06), (.08, -.10), (.19, -.17), (.215, -.04), (.20, .07), (.15, .15), (.08, .06), (.01, .06)], (0, 0, .90), (1, 0, 0), (0, 0, 1), .014, .0015, .03, edge)
        s.horn(b, metal, [(0, 0, .90), (-.10, 0, .90), (-.17, 0, .84)], .024, .002, 6, 7)
        s.box(b, trim, (0, 0, .90), (.05, .05, .15), bevel=.012)


def scythe(s, metal, edge, trim, wood, glow=None, size=1.0):
    with hold(s) as b:
        s.tube(b, wood, [(0, 0, -.62), (.02, 0, -.2), (0, 0, .25), (-.03, 0, .70), (0, 0, 1.02)], .015, 8, 20)
        for z in (-.55, -.1, .35, .80):
            s.ring(b, trim, (-.01 if z > .3 else .01, 0, z), (0, 0, 1), .018, .007, 10, 5)
        out = [(-.03, .05), (.10, .10), (.26, .115), (.42, .07), (.56, -.03), (.66, -.17), (.70, -.30), (.61, -.16), (.49, -.045), (.36, .015), (.22, .035), (.08, .01), (-.03, -.05)]
        s.slab(b, metal, [(x * size, y * size) for x, y in out], (0, 0, 1.0), (1, 0, 0), (0, 0, 1), .012, .001, .022, edge)
        s.box(b, trim, (0, 0, 1.0), (.07, .055, .13), bevel=.014)
        s.horn(b, metal, [(0, 0, 1.05), (-.06, 0, 1.12), (-.15, 0, 1.12)], .022, .002, 6, 7)
        if glow:
            for y in (-1, 1):
                s.gem(b, glow, (0, y * .030, 1.0), .020, .032, 6)


def spear(s, metal, edge, trim, wood, long=.42, wide=.055, glow=None, wings=True, low=-.70, high=.90):
    with hold(s) as b:
        pole(s, b, wood, trim, low, high, .0135, 6)
        s.gem(b, trim, (0, 0, low - .03), .018, .07, 6)
        s.blade(b, metal, (0, 0, high - .02), (0, 0, high + long), (1, 0, 0), [(0, wide * .35), (.16, wide), (.40, wide * .72), (.8, wide * .38), (1, .001)], .012, edge)
        if wings:
            for q in (-1, 1):
                s.horn(b, metal, [(0, 0, high), (q * .06, 0, high + .01), (q * .10, 0, high + .08), (q * .085, 0, high + .15)], .015, .002, 6, 9, flat=.6)
        if glow:
            for y in (-1, 1):
                s.gem(b, glow, (0, y * .016, high + .03), .016, .040, 6)


def katana(s, metal, edge, trim, wrap, side='R', long=.95, glow=None):
    with hold(s, side, roll=-90) as b:
        grip(s, b, wrap, trim, -.14, .13, .012)
        s.ring(b, trim, (0, 0, .135), (0, 0, 1), .030, .010, 14, 6, .5)
        prof = [(k / 10, .017 if k < 10 else .001, -.10 * (k / 10) ** 2) for k in range(11)]
        s.blade(b, metal, (0, 0, .14), (0, 0, .14 + long), (1, 0, 0), prof, .006, edge)
        if glow:
            s.tube(b, glow, [(-.10 * (k / 8) ** 2 + .013, 0, .14 + long * k / 8) for k in range(8)], .004, 5)


def hammer(s, metal, trim, wood, size=1.0, glow=None, spike=None):
    with hold(s) as b:
        pole(s, b, wood, trim, -.50, .80, .018, 6)
        z = .82
        s.box(b, metal, (0, 0, z), (.30 * size, .17 * size, .17 * size), bevel=.022)
        for q in (-1, 1):
            s.box(b, trim, (q * .155 * size, 0, z), (.045, .20 * size, .20 * size), bevel=.016)
            s.sweep(b, metal, [(q * .17 * size, 0, z), (q * .235 * size, 0, z)], [.085 * size, .100 * size], 8, up=(0, 1, 0))
        s.box(b, trim, (0, 0, z), (.075, .185 * size, .185 * size), bevel=.012)
        if spike:
            s.gem(b, spike, (0, 0, z + .13 * size), .035, .11, 6, low=.03)
        if glow:
            for y in (-1, 1):
                s.gem(b, glow, (0, y * .098 * size, z), .034 * size, .045 * size, 8)


def staff(s, wood, trim, top, low=-.80, high=.72, r=.014, side='R'):
    with hold(s, side) as b:
        pole(s, b, wood, trim, low, high, r, 6)
        s.gem(b, trim, (0, 0, low - .02), .018, .05, 6)
        with place(s, Matrix.Translation((0, 0, high))):
            top(b)


def bow(s, wood, trim, string, glow=None, side='L', size=1.0):
    with hold(s, side, roll=0, pitch=0) as b:
        for q in (-1, 1):
            s.horn(b, wood, [(0, -.03, 0), (0, -.075, q * .16 * size), (0, -.03, q * .38 * size), (0, .10, q * .56 * size), (0, .11, q * .66 * size), (0, .05, q * .72 * size)], .020, .006, 8, 18, flat=.75)
            s.tube(b, string, [(0, .102, q * .60 * size), (0, .102, 0)], .0025, 4)
            for k in (.10, .30, .50):
                s.ring(b, trim, (0, -.065 + (k - .1) * .25 * (k > .15), q * k * size), (0, .3 * q, 1), .022, .005, 10, 5)
            s.slab(b, trim, [(0, 0), (.10, .03), (.16, .10), (.06, .08), (.02, .14)], (0, -.07, q * .17 * size), (0, -1, 0), (0, 0, q), .008, .001, .014)
        s.tube(b, trim, [(0, -.035, -.06), (0, -.040, .06)], .022, 8)
        if glow:
            s.gem(b, glow, (0, -.075, 0), .020, .040, 6)


def wing(s, bone, plume, trim, root, side=1, size=1.0, feathers=9, spread=(12, 118), curl=.10, tip=None):
    """Metal wing: long blades fanned around the shoulder. Angles from straight up, outwards."""
    root = V(root)
    for layer, (k0, l0, n) in enumerate(((1.0, 1.0, feathers), (.66, .55, feathers - 2), (.42, .34, feathers - 3))):
        for k in range(n):
            t = k / max(1, n - 1)
            a = math.radians(lerp(spread[0], spread[1], t))
            d = V((math.sin(a) * side, .10 - .04 * layer, math.cos(a)))
            l = size * l0 * (.80 + .35 * math.sin(math.pi * (.25 + t * .6)))
            o = root + V((math.sin(a) * side * .05, .012 * layer, math.cos(a) * .05)) * size
            w = V((d.z, 0, -d.x)).normalized()
            s.stamp = 'plume%d%d' % (layer, k % 3)
            s.blade(bone, plume if layer or not tip else tip, o, o + d * l, w, [(0, .016 * size), (.2, .040 * size, 0), (.65, .046 * size, .010 * size), (.88, .030 * size, .022 * size), (1, .001, .035 * size)], .005, trim)
            s.stamp = None
    s.horn(bone, trim, [root + V((-.04 * side, 0, -.06)) * size, root + V((.05 * side, -.03, .05)) * size, root + V((.20 * side, -.03, .16)) * size, root + V((.40 * side, 0, .13)) * size], .040 * size, .010, 8, 10)
