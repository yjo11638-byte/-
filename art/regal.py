"""Armour for giants. Everything is built from one forged plate: a keel down the middle, bent around the body,
a raised gilded rim, a point at the end. Rows of such plates make breastplates, shoulders, helms, wings and skirts."""
from wear import *
import wear

SHAPES = {
    'petal': [(0, .62), (.20, .92), (.42, 1.0), (.68, .80), (.86, .46), (1, .02)],
    'feather': [(0, .34), (.15, .72), (.45, 1.0), (.75, .88), (.90, .52), (1, .02)],
    'tongue': [(0, .90), (.25, 1.0), (.60, .92), (.82, .66), (.94, .34), (1, .04)],
    'fang': [(0, 1.0), (.25, .86), (.55, .58), (.80, .30), (1, .02)],
    'lame': [(0, .30), (.12, .80), (.35, 1.0), (.65, 1.0), (.88, .72), (1, .06)],
    'panel': [(0, .55), (.30, .72), (.70, .96), (.88, .88), (1, .10)],
}
MAIL = ('black', 'iron', 'f_night')


def leaf(s, bone, mat, trim, path, side, hint, width, shape='petal', n=7, ridge=.24, thick=.009, wrap=.22, lip=.17, bow=0.0, back=None):
    """path: middle line. side: the direction across. hint: which way is out. width: half width. bow: bends the plate sideways."""
    p = spline(path, n + 1)
    side, hint = V(side), V(hint)
    prof = SHAPES[shape] if isinstance(shape, str) else shape
    band = lip * width
    verts, run, wide = [], [0], 0
    for i, c in enumerate(p):
        t = i / n
        d = (p[min(i + 1, n)] - p[max(i - 1, 0)]).normalized()
        x = side - d * side.dot(d)
        x = (x if x.length > 1e-4 else d.orthogonal()).normalized()
        o = d.cross(x).normalized()
        if o.dot(hint) < 0:
            o = -o
        w = max(.0012, width * curve(prof, t)[0])
        b = 1 - min(.55, band / w)
        c = c + x * (bow * width * math.sin(math.pi * t))
        z = lambda u: ridge * w * (1 - abs(u)) ** 1.2 - wrap * w * u * u
        k = thick * min(1, .3 + w / width)
        row = [(-1, z(-1)), (-.99, z(-1) + k * 1.5), (-b, z(b) + k * 1.5), (-b * .95, z(b) + k * .35), (-b * .45, z(b * .45) + k * .35), (0, z(0) + k * .5),
               (b * .45, z(b * .45) + k * .35), (b * .95, z(b) + k * .35), (b, z(b) + k * 1.5), (.99, z(1) + k * 1.5), (1, z(1)), (0, z(0) - k * .9)]
        verts += [c + x * (u * w) + o * h for u, h in row]
        wide = max(wide, w)
        if i:
            run.append(run[-1] + max(1e-4, (c - last).length))
        last = c
    m = 12
    rim, body, under, ruv, buv, uuv = [], [], [], [], [], []
    front, rear = s.chart(wide * 2.3, run[-1]), s.chart(wide * 2.1, run[-1], .30)
    ux = [-1.12, -1.04, -.86, -.80, -.4, 0, .4, .80, .86, 1.04, 1.12]
    for i in range(n):
        for k in range(m):
            a, b = i * m + k, i * m + (k + 1) % m
            f = (a, b, b + m, a + m)
            if k in (10, 11):
                q = lambda j, u: ((u + 1.05) * wide, run[j])
                l, r = ((1, 0) if k == 10 else (0, -1))
                under.append(f)
                uuv.append((rear, [q(i, l), q(i, r), q(i + 1, r), q(i + 1, l)]))
            else:
                w0, w1 = [(verts[j * m + 10] - verts[j * m]).length * .5 for j in (i, i + 1)]
                e = [((ux[k] * w0 + wide * 1.15), run[i]), ((ux[k + 1] * w0 + wide * 1.15), run[i]), ((ux[k + 1] * w1 + wide * 1.15), run[i + 1]), ((ux[k] * w1 + wide * 1.15), run[i + 1])]
                (body if k in (3, 4, 5, 6) else rim).append(f)
                (buv if k in (3, 4, 5, 6) else ruv).append((front, e))
    for i in (0, n):                                       # close both ends
        for q in ((0, 1, 2, 3), (0, 3, 4, 11), (4, 5, 11, 11), (5, 6, 11, 11), (6, 7, 10, 11), (7, 8, 9, 10)):
            f = [i * m + k for k in dict.fromkeys(q)]
            rim.append(tuple(f))
            ruv.append((front, [(wide * 1.15, run[i])] * len(f)))
    old = s.stamp
    for tag, mt, fs, uv in (('r', trim, rim, ruv), ('b', mat, body, buv), ('u', back or mat, under, uuv)):
        s.stamp = old and old + tag
        s.add(bone, mt, verts, fs, 'plate', uv)
    s.stamp = old


# ---------------------------------------------------------------- the surface of the breast
TRUNK = [(1.60, .105, .095, 0), (1.55, .185, .124, 0), (1.49, .224, .150, .004), (1.42, .228, .168, .012), (1.34, .212, .164, .014), (1.27, .184, .148, .010), (1.20, .168, .136, .006), (1.12, .168, .132, .003), (1.03, .182, .142, 0), (.90, .205, .165, 0), (.60, .26, .22, 0)]


def on(a, z, lift=0.0, w=1.0, d=1.0):
    """A point on the body: a is 0 at the left side, 90 in front, 180 at the right side, 270 behind."""
    for i in range(len(TRUNK) - 1):
        if z >= TRUNK[i + 1][0] or i == len(TRUNK) - 2:
            p, q = TRUNK[i], TRUNK[i + 1]
            t = max(0, min(1, (p[0] - z) / (p[0] - q[0])))
            rx, ry, sh = [lerp(p[k], q[k], t) for k in (1, 2, 3)]
            break
    a = math.radians(a)
    c, e = math.cos(a), math.sin(a)
    x, y = math.copysign(abs(c) ** .87, c) * rx * w, -math.copysign(abs(e) ** .87, e) * ry * d - sh
    o = V((c / rx, -e / ry, 0)).normalized()
    return V((x, y, z)) + o * lift, o


def around(s, bone, mat, trim, line, width, w=1, d=1, shape='lame', side=(0, 0, 1), n=7, **kw):
    """A plate lying on the body along (angle, height, lift)."""
    pts = [on(a, z, l, w, d) for a, z, l in line]
    leaf(s, bone, mat, trim, [p for p, _ in pts], side, pts[len(pts) // 2][1], width, shape, n, **kw)


# ---------------------------------------------------------------- what is worn
def torso(s, mat, w=1.0, d=1.0, low=.98):
    if mat in MAIL:
        paint('mail', '#08090b', '#3a3d44', '#a9afb8', 'mail', 9, .2)
        mat = 'mail'
    wear.torso(s, mat, w, d, low)


def arms(s, up, low, w=1.0, bare=False):
    if up in MAIL:
        paint('mail', '#08090b', '#3a3d44', '#a9afb8', 'mail', 9, .2)
        up = low = 'mail'
    wear.arms(s, up, low, w, bare)


def legs(s, up, low, boot, w=1.0):
    if up in MAIL:
        paint('mail', '#08090b', '#3a3d44', '#a9afb8', 'mail', 9, .2)
        up = low = 'mail'
    wear.legs(s, up, low, boot, w)


def hands(s, mat, w=1.0, claws=None):
    wear.hands(s, mat, w, claws)
    if MATS[mat]['kind'] == 'metal':
        with both(s):
            c, h = s.j('hand.L'), s.j('held.L')
            leaf(s, 'hand.L', mat, mat, [c + V((.030, -.002, .045)), c + V((.044 * w, -.008, -.01)), h + V((.046 * w, -.004, .012)), h + V((.036 * w, -.004, -.020))], (0, 1, 0), (1, 0, 0), .046 * w, 'tongue', 5, thick=.006)
            for i in range(4):
                y = -.036 + i * .0235
                s.stamp = 'knuckle'
                s.horn('hand.L', mat, [h + V((.020, y, .010)), h + V((.040, y, .006)), h + V((.052, y, .012))], .0125 * w, .002, 5, 4)
            s.stamp = None


def cuirass(s, mat, trim, w=1.0, d=1.0, gem=None, belly=None):
    s.sweep(lambda p: ('chest', 'spine', max(0, min(1, (1.30 - p.z) / .14)) * .6), mat, [on(90, r[0])[0] * V((0, 0, 1)).z * 0 + V((0, -r[3], r[0])) for r in TRUNK[1:7]], [(r[1] * w * .98, r[2] * d * .98) for r in TRUNK[1:7]], 26, up=(1, 0, 0), power=2.3, cap=(False, False), wave=ridge(.05, 90, 12))
    soft = lambda p: ('chest', 'spine', max(0, min(1, (1.27 - p.z) / .16))) if p.z > 1.16 else ('spine', 'pelvis', max(0, min(1, (1.16 - p.z) / .12)))
    m = belly or mat
    with both(s):
        # ribs of steel closing towards the front, each one under the last
        for i in range(5):
            z = 1.315 - .058 * i
            around(s, soft, m, trim, [(-48, z + .050, .006), (-8, z + .036, .012 + .002 * i), (34, z + .008, .016 + .002 * i), (72 - 3 * i, z - .042, .018)], .040, w, d, 'fang', n=7, ridge=.30)
        # breast plates sweep from the keel up to the shoulder
        around(s, 'chest', mat, trim, [(80, 1.300, .018), (62, 1.385, .024), (36, 1.465, .022), (14, 1.535, .016)], .070, w, d, 'petal', (.8, .1, .6), 8, ridge=.20, wrap=.30)
        around(s, 'chest', mat, trim, [(74, 1.355, .034), (54, 1.440, .036), (30, 1.520, .026), (16, 1.580, .014)], .046, w, d, 'feather', (.8, .1, .6), 7, ridge=.26, wrap=.25)
        # shoulder blades
        around(s, 'chest', mat, trim, [(-62, 1.30, .012), (-50, 1.40, .020), (-32, 1.50, .020), (-14, 1.56, .012)], .062, w, d, 'petal', (.8, 0, .6), 7)
        for i in range(2):
            around(s, soft, mat, trim, [(-88, 1.24 - .075 * i, .012), (-60, 1.265 - .075 * i, .018), (-30, 1.30 - .075 * i, .012)], .036, w, d, 'fang', n=5)
    # keel from the throat to the belt
    around(s, 'chest', mat, trim, [(90, 1.565, .010), (90, 1.50, .026), (90, 1.42, .036), (90, 1.32, .034), (90, 1.225, .026)], .042, w, d, 'petal', (1, 0, 0), 8, ridge=.42)
    around(s, 'spine', m, trim, [(90, 1.235, .020), (90, 1.17, .028), (90, 1.09, .026), (90, 1.03, .030)], .036, w, d, 'tongue', (1, 0, 0), 6, ridge=.36)
    for i in range(5):                                     # spine
        p, o = on(270, 1.50 - .085 * i, .010, w, d)
        s.horn('chest' if i < 3 else 'spine', trim, [p + V((0, 0, .02)), p + V((0, .028, .024)), p + V((0, .056, .058))], .021, .002, 6, 6, flat=1.6)
    if gem:
        c, o = on(90, 1.432, .054, w, d)
        s.gem('chest', gem, c, .024, .046, 6)
        s.ring('chest', trim, c + V((0, .006, 0)), (0, 1, .1), .040, .008, 20, 6)
        for k in range(8):
            q = TAU * k / 8 + math.pi / 8
            e = V((math.cos(q), .10, math.sin(q)))
            leaf(s, 'chest', trim, trim, [c + e * .038, c + e * .062 + V((0, -.006, 0)), c + e * (.105 if k % 2 else .080)], (-math.sin(q), 0, math.cos(q)), (0, -1, 0), .013, 'petal', 3, thick=.004)


def gorget(s, mat, trim, w=1.0):
    s.sweep('chest', mat, [(0, -.002, 1.650), (0, -.002, 1.61), (0, -.004, 1.55)], [(.084 * w, .090 * w), (.094 * w, .100 * w), (.140 * w, .124 * w)], 20, up=(1, 0, 0), cap=(False, False))
    for row in range(2):                                   # a standing collar of plates, high behind the head
        n = 11 - row
        for k in range(n):
            a = TAU * (k + .5 * row) / n + math.pi / 2
            o = V((math.cos(a), math.sin(a), 0))
            rear = (o.y + 1) / 2
            h = (.045 + .125 * rear ** 1.5) * (1 - .30 * row)
            p = V((o.x * .108 * w, o.y * .104 * w, 1.575 - .012 * row)) + o * .012 * row
            leaf(s, 'chest', mat, trim, [p, p + o * .020 + V((0, 0, h * .5)), p + o * (.045 + .03 * rear) + V((0, 0, h)), p + o * (.085 + .07 * rear) + V((0, 0, h * 1.16))], (-o.y, o.x, 0), o, .040 * w, 'petal', 5, thick=.006)


def pauldrons(s, mat, trim, size=1.0, lames=3, spikes=None, out=0.0, up=0.0):
    with both(s):
        a = s.j('armU.L') + V((.010 + out, 0, .008 + up))
        k = size
        with place(s, Matrix.Translation(a) @ Matrix.Rotation(math.radians(30), 4, 'Y')):
            s.sweep('clav.L', mat, [(0, 0, z * k) for z in (.078, .064, .034, -.006, -.030)], [(.028 * k, .032 * k), (.066 * k, .074 * k), (.092 * k, .102 * k), (.102 * k, .114 * k), (.100 * k, .112 * k)], 16, up=(1, 0, 0), cap=(True, False))
        # upper crest: plates that rise from the neck and run out over the arm
        for i in range(lames + 1):
            t = i / max(1, lames)
            for j, y in ((0, 0), (1, -1), (2, 1)):
                l = k * (1 - .10 * i) * (1 if j == 0 else .80)
                yaw = V((1, y * .72, 0)).normalized()
                z = .098 - .052 * i
                c = a + V((-.052 + .020 * i, y * .030 * k, z * k))
                leaf(s, 'clav.L' if i < 2 else 'armU.L', mat, trim,
                     [c, c + yaw * .070 * l + V((0, 0, (.030 - .022 * i) * k)), c + yaw * .135 * l + V((0, 0, (.012 - .046 * i) * k)), c + yaw * (.185 + .018 * i) * l + V((0, 0, ((.040 if j == 0 else .016) - .085 * t - .050 * i) * k))],
                     (-yaw.y, yaw.x, 0), (0, 0, 1) if i < 2 else (1, 0, .5), (.066 if j == 0 else .054) * k, 'petal', 6, ridge=.30, wrap=.42)
        if spikes:
            for j in range(4):
                y = (j - 1.5) * .050 * k
                h = (1, 1.35, 1.2, .85)[j]
                s.horn('clav.L', spikes, [a + V((.0, y, .085 * k)), a + V((.045 * k, y * 1.25, .130 * k * h)), a + V((.055 * k, y * 1.55, .230 * k * h))], .020 * k, .002, 7, 8, ridges=.10)


def vambraces(s, mat, trim, w=1.0, fin=None):
    with both(s):
        b, c = s.j('armL.L'), s.j('hand.L')
        s.sweep('armL.L', mat, [b.lerp(c, t) for t in (.08, .18, .5, .88, .99)], [(.056 * w, .062 * w), (.064 * w, .070 * w), (.058 * w, .064 * w), (.046 * w, .052 * w), (.056 * w, .062 * w)], 14, up=(1, 0, 0), cap=(False, False))
        s.ring('armL.L', trim, b.lerp(c, .97), c - b, .056 * w, .008, 14, 5)
        d = (b - c).normalized()
        for i, (t, l, q) in enumerate(((.94, .30, 0), (.72, .32, 0), (.90, .24, -1), (.90, .24, 1))):
            o = V((1, q * 1.1, 0)).normalized()
            p = b.lerp(c, t) + o * .050 * w
            leaf(s, 'armL.L', mat, trim, [p, p + d * l * .35 + o * .018 * w, p + d * l * .72 + o * .024 * w, p + d * l + o * (.062 if q == 0 else .045) * w], (-o.y, o.x, 0), o, (.044 if q == 0 else .034) * w, 'petal', 6, ridge=.30, wrap=.35)
        leaf(s, 'armL.L', trim, trim, [b + V((.02, .045 * w, -.04)), b + V((.040, .072 * w, .01)), b + V((.055, .090 * w, .070)), b + V((.050, .125 * w, .140))], (1, -.4, 0), (.3, 1, 0), .030 * w, 'petal', 5)
        if fin:
            for k in range(3):
                p = b.lerp(c, .78 - .22 * k) + V((.050 * w, .012, 0))
                leaf(s, 'armL.L', fin, fin, [p, p + V((.030, .035, .035)), p + V((.045, .085, .100 - .01 * k))], (0, .3, 1), (.4, -1, 0), .024, 'fang', 4, thick=.005)


def greaves(s, mat, trim, w=1.0, knee=True):
    with both(s):
        a, b, c = s.j('thigh.L'), s.j('shin.L'), s.j('foot.L')
        s.sweep('thigh.L', mat, [a.lerp(b, t) for t in (.20, .30, .6, .88)], [(.092 * w, .104 * w), (.095 * w, .108 * w), (.083 * w, .092 * w), (.072 * w, .078 * w)], 16, up=(1, 0, 0), cap=(False, False))
        s.sweep('shin.L', mat, [b.lerp(c, t) for t in (.08, .20, .42, .80, .98)], [(.064 * w, .070 * w), (.072 * w, .080 * w), (.069 * w, .078 * w), (.052 * w, .060 * w), (.060 * w, .070 * w)], 16, up=(1, 0, 0), cap=(False, False))
        s.ring('shin.L', trim, b.lerp(c, .97), c - b, .064 * w, .008, 16, 5)
        for i in range(3):                                  # thigh plates
            p = a.lerp(b, .22 + .20 * i)
            leaf(s, 'thigh.L', mat, trim, [p + V((0, -.092 * w, .03)), p + V((.004, -.112 * w, -.05)), p + V((.004, -.104 * w, -.130)), p + V((.002, -.094 * w, -.185))], (1, 0, 0), (0, -1, 0), (.070 - .006 * i) * w, 'tongue', 5, wrap=.55)
        p, q = b.lerp(c, .92), b                            # one long plate from the ankle over the knee
        leaf(s, 'shin.L', mat, trim, [p + V((0, -.058 * w, 0)), p.lerp(q, .4) + V((0, -.084 * w, 0)), p.lerp(q, .8) + V((0, -.094 * w, 0)), q + V((0, -.108 * w, .045)), q + V((0, -.125 * w, .155))], (1, 0, 0), (0, -1, 0), .052 * w, 'petal', 8, ridge=.42, wrap=.45)
        for e in (-1, 1):
            leaf(s, 'shin.L', mat, trim, [p + V((e * .046 * w, -.010, .02)), p.lerp(q, .45) + V((e * .070 * w, -.012, 0)), p.lerp(q, .85) + V((e * .078 * w, .004, 0)), q + V((e * .098 * w, .040, .055))], (0, 1, 0), (e, 0, 0), .040 * w, 'feather', 6, wrap=.4)
        if knee:
            s.ball('shin.L', mat, b + V((0, -.020, .008)), .062 * w, 12, 6, (1, .9, 1))
        for i in range(4):                                  # pointed shoes of overlapping plates
            t = i / 3
            leaf(s, 'foot.L', mat, trim, [c + V((0, .010 - .045 * i, -.012 - .012 * i)), c + V((0, -.050 - .048 * i, -.022 - .016 * i)), c + V((0, -.095 - .052 * i, -.046 - .012 * i))], (1, 0, 0), (0, -.3, 1), (.052 - .006 * i) * w, 'tongue', 4, wrap=.75, thick=.006)


def tassets(s, mat, trim, w=1.0, long=1.0, count=3):
    with both(s):
        for row in range(2):
            n = count + 1 - row
            for i in range(n):
                a = 74 - (i + .5 * row) * 112 / max(1, n)
                h = (.30 if row == 0 else .20) * long * (1 - .07 * i)
                p, o = on(a, 1.045 + .012 * row, .014 + .016 * row, w, w)
                b = 'thigh.L' if a > 10 else 'skirt.L'
                if a < -52:
                    b = 'skirtB'
                leaf(s, b, mat, trim, [p, p + o * .034 + V((0, 0, -h * .35)), p + o * .058 + V((0, 0, -h * .72)), p + o * (.070 + .03 * row) + V((0, 0, -h))], (-o.y, o.x, 0), o, (.074 - .008 * row) * w, 'panel', 6, ridge=.24, wrap=.30)


def belt(s, mat, buckle, w=1.0, gem=None):
    s.sweep('pelvis', mat, [(0, 0, 1.080), (0, 0, 1.025)], [(.180 * w, .140 * w), (.186 * w, .144 * w)], 24, up=(1, 0, 0), power=2.3)
    p, o = on(90, 1.05, .022, w, w)
    for k in (-1, 1):
        leaf(s, 'pelvis', buckle, buckle, [p + V((k * .008, 0, .02)), p + V((k * .055, .010, .022)), p + V((k * .115, .034, .004)), p + V((k * .165, .074, .030))], (0, 0, 1), (0, -1, 0), .030, 'petal', 5, thick=.006)
    leaf(s, 'pelvis', buckle, buckle, [p + V((0, 0, .060)), p + V((0, -.012, .01)), p + V((0, -.010, -.05)), p + V((0, .004, -.115))], (1, 0, 0), (0, -1, 0), .034, 'petal', 5, ridge=.4)
    if gem:
        s.gem('pelvis', gem, p + V((0, -.022, .004)), .017, .028, 6)


def helm(s, mat, trim, slit='void', glow=None, crest=None, w=1.0, visor='cross'):
    ys = [(1.655, .086, .098, 0), (1.70, .096, .112, -.004), (1.76, .102, .120, -.006), (1.83, .104, .122, -.002), (1.89, .095, .112, .004), (1.94, .067, .082, .008), (1.965, .022, .028, .010)]
    s.sweep('head', mat, [(0, r[3], r[0]) for r in ys][::-1], [(r[1] * w, r[2] * w) for r in ys][::-1], 22, up=(1, 0, 0))
    # a mask with a keel, running up over the skull into a crest
    leaf(s, 'head', mat, trim, [(0, -.112 * w, 1.640), (0, -.146 * w, 1.700), (0, -.150 * w, 1.790), (0, -.136 * w, 1.865), (0, -.092 * w, 1.945), (0, -.02, 2.010), (0, .065, 2.085)], (1, 0, 0), (0, -1, .2), .036 * w, [(0, .25), (.14, .85), (.26, .74), (.40, .60), (.55, .95), (.78, .70), (1, .02)], 11, ridge=.70, wrap=.3, thick=.007)
    with both(s):
        s.box('head', slit, (.050 * w, -.108 * w, 1.803), (.070, .034, .030), (0, 10, 22), .006)
        if glow:
            s.box('head', glow, (.049 * w, -.121 * w, 1.801), (.040, .014, .0085), (0, 14, 22), .002)
        # brow plates run back into horns of steel
        for i, (z, l, r) in enumerate(((1.838, 1.0, .030), (1.878, .82, .026))):
            leaf(s, 'head', mat, trim, [(.010, (-.140 + .02 * i) * w, z - .006), (.074 * w, (-.112 + .02 * i) * w, z + .006), (.118 * w, -.010, z + .036), (.150 * w, .100 * l, z + .100 * l), (.158 * w, .190 * l, z + .215 * l)], (0, -.2, 1), (1, -.6, .2), r, [(0, .7), (.25, 1), (.55, .8), (.8, .45), (1, .02)], 8, ridge=.3, thick=.006)
        # cheeks
        leaf(s, 'head', mat, trim, [(.014, -.140 * w, 1.655), (.066 * w, -.112 * w, 1.690), (.104 * w, -.040, 1.725), (.128 * w, .050, 1.790)], (0, -.1, 1), (1, -.7, 0), .040 * w, 'petal', 6, thick=.006)
        leaf(s, 'head', mat, trim, [(.020, -.132 * w, 1.712), (.076 * w, -.104 * w, 1.742), (.112 * w, -.020, 1.770), (.140 * w, .074, 1.845)], (0, -.1, 1), (1, -.7, 0), .024 * w, 'feather', 6, thick=.006)
        for i in range(3):
            leaf(s, 'head', mat, trim, [(.004, (.108 + .006 * i) * w, 1.80 - .045 * i), (.060 * w, (.104 + .010 * i) * w, 1.785 - .048 * i), (.110 * w, (.060 + .014 * i) * w, 1.76 - .050 * i)], (0, .2, 1), (.4, 1, 0), .034, 'lame', 4, thick=.006)
    if crest:
        crest()


def crown(s, mat, gem=None, r=.108, z=1.90, points=8, high=.085, y=.004, lean=.18):
    s.sweep('head', mat, [(0, y, z - .018), (0, y, z + .022)], [(r, r * 1.14), (r * 1.05, r * 1.19)], 24, up=(1, 0, 0), cap=(False, False), arc=(0, 360), thick=.010)
    for k in range(points * 2):
        a = TAU * (k + .5) / (points * 2) - math.pi / 2
        o = V((math.cos(a), math.sin(a) * 1.14, 0))
        p = V((0, y, z + .004)) + o * r * 1.05
        h = high * (2.3 if k % 4 == 0 else (1.5 if k % 2 == 0 else 1.0))
        leaf(s, 'head', mat, mat, [p, p + V((0, 0, h * .4)) + o * h * lean * .5, p + V((0, 0, h * .8)) + o * h * lean * .9, p + V((0, 0, h * 1.1)) + o * h * lean * .6], (-o.y, o.x, 0), o, .017 if k % 2 == 0 else .012, 'petal', 4, thick=.004)
        if gem and k % 4 == 0:
            s.gem('head', gem, V((0, y, z)) + o * r * 1.10, .009, .014, 6)


def cape(s, mat, trim=None, wide=.40, long=1.40, ragged=0.0, seed=3, folds=5, top=.23, lining=None, flare=0.0):
    rnd = random.Random(seed)
    cut = [rnd.random() * max(.16, ragged) for _ in range(33)]
    phase = [rnd.uniform(0, 6) for _ in range(4)]

    def q(u, v):
        x = (u - .5) * 2
        w = lerp(top, wide, v ** .7)
        depth = .012 + .062 * v
        ruffle = math.cos(x * folds * math.pi * .62 + .5 * math.sin(v * 3 + phase[0])) + .45 * math.cos(x * folds * 2.3 + phase[1] + v * 1.4)
        return V((x * w + .012 * v * math.sin(x * 9 + phase[2]), .150 + .05 * (1 - abs(x) ** 2) + .13 * v + flare * v * v + depth * ruffle * .72 - .07 * abs(x) ** 3 * (1 - v * .5), 1.560 - long * v - .02 * (1 - abs(x)) * (1 - v)))
    w = chain(['cape1', 'cape2', 'cape3'], s.joints)
    s.sheet(w, mat, q, 32, 16, .009, fringe=lambda u: cut[int(u * 32)] * (.6 + .4 * math.sin(u * 40)), back=lining, detail=.62)
    if trim:
        for u in (0, 1):
            s.tube(w, trim, [q(u, k / 12 * .92) for k in range(13)], .010, 5)
    m = trim or 'oldgold'
    with both(s):                                          # clasps
        p = V((.150, .085, 1.560))
        for k in range(5):
            a = math.radians(-70 + 35 * k)
            e = V((math.sin(a) * .8, .25, math.cos(a)))
            leaf(s, 'chest', m, m, [p, p + e * .045, p + e * .095], (e.z, 0, -e.x), (.2, 1, .4), .018, 'petal', 3, thick=.005)
    return q


def robe(s, mat, trim=None, wide=.36, deep=.32, low=.03, folds=9, open_=0.0, ragged=0.0, seed=5, inner=None):
    wear.robe(s, mat, None, wide, deep, low, folds, open_, max(ragged, .10), seed, inner)

    def w(p):
        k = max(0, min(1, (.98 - p.z) / .35))
        if p.y < -.05:
            return 'pelvis', 'skirtF', k * .9
        if p.y > .05:
            return 'pelvis', 'skirtB', k * .9
        return 'pelvis', 'skirtF' if p.y < 0 else 'skirtB', k * .45
    if trim:                                               # long stiff panels over the skirt, like folded wings
        rnd = random.Random(seed)
        for row, (n, z0, l, wd) in enumerate(((10, 1.04, .92, .070), (9, 1.06, .58, .060))):
            for k in range(n):
                a = TAU * (k + .5 * row) / n + .1
                o = V((math.cos(a), math.sin(a), 0))
                h = l * rnd.uniform(.88, 1.06)
                r = lambda v: V((o.x * (lerp(.176, wide, v ** 1.2) + .020 + .012 * row), o.y * (lerp(.136, deep, v ** 1.2) + .020 + .012 * row), z0 - h * v))
                leaf(s, w, mat, trim, [r(0), r(.3), r(.62), r(.86), r(1) + o * .035], (-o.y, o.x, 0), o, wd, 'panel', 8, ridge=.16, wrap=.24, lip=.10)


def wing(s, bone, plume, trim, root, side=1, size=1.0, feathers=9, spread=(12, 118), curl=.10, tip=None, wide=1.0):
    """Blades of steel fanned around the shoulder in three layers, each one curved like a sabre."""
    root = V(root)
    for layer, (l0, w0, n) in enumerate(((1.0, .040, feathers), (.66, .040, feathers - 1), (.40, .038, max(3, feathers - 3)))):
        for k in range(n):
            t = k / max(1, n - 1)
            a = math.radians(lerp(spread[0], spread[1], t))
            d = V((math.sin(a) * side, .10 - .05 * layer, math.cos(a)))
            x = V((d.z, 0, -d.x)).normalized()
            l = size * l0 * (.78 + .38 * math.sin(math.pi * (.25 + t * .6)))
            o = root + V((math.sin(a) * side * .05, -.016 * layer, math.cos(a) * .05)) * size
            sag = -side * curl * l
            leaf(s, bone, plume if layer or not tip else tip, trim, [o, o + d * l * .32 + x * sag * -.45, o + d * l * .70 + x * sag * -.35 + V((0, .02, 0)), o + d * l + x * sag * .75 + V((0, .05, 0))], x, (0, -1, 0), w0 * size * wide, 'feather', 6, ridge=.20, wrap=.10, thick=.006, lip=.13)
    for k in range(4):                                     # the arm of the wing
        p = root + V((.08 * k * side, -.035, .035 * k - .02 * k * k * .5)) * size
        leaf(s, bone, trim, trim, [p + V((-.05 * side, 0, -.06)) * size, p + V((.03 * side, -.03, .03)) * size, p + V((.13 * side, -.02, .11)) * size, p + V((.20 * side, 0, .23)) * size], (.6 * side, 0, -.8), (0, -1, 0), .045 * size, 'petal', 5)


def greatsword(s, metal, edge, trim, wrap, gem=None, long=1.25, wide=.060, side='R', at=0.0, glow=None, broken=0.0):
    with hold(s, side, at=at) as b:
        grip(s, b, wrap, trim, -.22, .10)
        s.gem(b, gem or trim, (0, 0, -.245), .026, .034, 6)
        for q in (-1, 1):
            leaf(s, b, trim, trim, [(q * .012, 0, .105), (q * .075, 0, .125), (q * .150, 0, .165), (q * .205, 0, .255)], (0, 1, 0), (0, 0, -1), .030, 'petal', 6, ridge=.35)
            leaf(s, b, trim, trim, [(q * .010, 0, .150), (q * .055, 0, .190), (q * .080, 0, .260), (q * .070, 0, .345)], (0, 1, 0), (q, 0, -.3), .022, 'petal', 5, ridge=.35)
            for y in (-1, 1):
                leaf(s, b, trim, trim, [(q * .020, y * .014, .10), (q * .030, y * .026, .17), (q * .016, y * .022, .28), (0, y * .016, .42)], (1, 0, 0), (0, y, 0), .020, 'petal', 5, thick=.004)
        s.box(b, trim, (0, 0, .125), (.075, .046, .060), bevel=.014)
        if gem:
            for y in (-1, 1):
                s.gem(b, gem, (0, y * .030, .130), .017, .026, 6)
        s.blade(b, metal, (0, 0, .13), (0, 0, .13 + long), (1, 0, 0), [(0, wide * .80), (.05, wide * 1.15), (.10, wide * .92), (.35, wide * .84), (.60, wide * .88), (.80, wide * .98), (.90, wide * .74), (1, .002)], .014, edge)
        for y in (-1, 1):
            leaf(s, b, metal, trim, [(0, y * .012, .20), (0, y * .016, .13 + long * .30), (0, y * .015, .13 + long * .55), (0, y * .013, .13 + long * .80)], (1, 0, 0), (0, y, 0), wide * .40, 'feather', 6, thick=.003, ridge=.10, wrap=0)
            if glow:
                s.tube(b, glow, [(0, y * .0205, .22), (0, y * .0215, .13 + long * .42), (0, y * .0185, .13 + long * .72)], .0050, 5, 8)