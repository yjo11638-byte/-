"""Large pieces for the giants: hanging cloth, repeated trophies, extra arms, torn wings, fire."""
from titan import *


def hang(s, bone, mat, line, long, gather=1.35, flare=.3, out=(0, .10, 0), wind=(0, .25, 0), seed=1, deep=.4, cols=40, rows=30, back=None, holes=2, steps=110, solid=True, thick=.009, detail=.55, slits=4, trim=None):
    """Cloth that falls from any line. out: the way it leans, also where the part goes that reaches the ground."""
    pts = spline([V(p) for p in line], cols)
    line = np.array([tuple(p) for p in pts], F)
    span = float(np.linalg.norm(np.diff(line, axis=0), axis=-1).sum())
    v = np.linspace(0, 1, rows)
    lu, lv = span * gather * (1 + flare * v) / (cols - 1), long / (rows - 1)
    mid, d = line.mean(0), line[-1] - line[0]
    d = d / (np.linalg.norm(d) + 1e-9)
    n = np.cross(d, (0, 0, 1))
    n = n / (np.linalg.norm(n) + 1e-9)
    ruffle = np.cos(np.arange(cols) * math.pi / 2 + .6 * np.sin(np.arange(cols) * .8 + seed))[:, None]
    out = np.array(out, F)
    x = np.zeros((rows, cols, 3), F)
    for i in range(rows):
        t = v[i]
        run = t * long
        fall = np.minimum(run, np.maximum(line[:, 2:3] - .02, .05))
        f = 1 + (min(gather, 1.3) * (1 + flare * t * .7) - 1) * min(1, t * 2)
        x[i] = line + (((line - mid) @ d)[:, None] * d) * (f - 1) + n * ruffle * lu[i] * .5 * min(1, .3 + t * 3) + out * run
        x[i, :, 2:3] -= fall * .95
        x[i] += out / (np.linalg.norm(out) + 1e-9) * (run - fall)
    pin = np.zeros((rows, cols), bool)
    pin[0] = True
    x = drape((x, lu, lv), pin, caps=bodyshape(s) if solid and 'thigh.L' in s.joints else (), wind=wind, seed=seed, steps=steps)
    return cloth(s, bone, mat, x, ragged(seed, deep, 24, slits), back or mat, thick, holes=holes, seed=seed, detail=detail, trim=trim)


def repeat(s, make, spots):
    """Sculpt once, set down many times. spots: (bone, matrix)."""
    n = len(s.parts)
    make(s)
    got = s.parts[n:]
    del s.parts[n:]
    for bone, m in spots:
        flip = m.determinant() < 0
        for _, mat, vs, fs, sm, uv in got:
            s.parts.append((bone, mat, [m @ V(v) for v in vs], [f[::-1] for f in fs] if flip else fs, sm, [(c, q[::-1]) for c, q in uv] if flip and uv else uv))


def at(p, size=1.0, rot=(0, 0, 0), mid=(0, 0, 1.80)):
    """Where a head sculpted at its usual place goes."""
    return Matrix.Translation(V(p)) @ Euler([math.radians(x) for x in rot]).to_matrix().to_4x4() @ Matrix.Scale(size, 4) @ Matrix.Translation(-V(mid))


def arm_(s, bone, mat, a, b, d, r=.05, side=(1, 0, 0), curl=.5, gaunt=.6, claws=None, faces=2600, hand=1.0, spread=1.0, swell=1.0):
    """An arm with an open or grasping hand. side: across the palm. curl 0 is flat, 1 is a claw."""
    a, b, d = V(a), V(b), V(d)
    f = (d - b).normalized()
    x = V(side)
    x = (x - f * x.dot(f)).normalized()
    n = f.cross(x)
    c = Clay(max(.0045, r * .13), r * .34)
    c.ball(a, r * 1.30 * swell).cap(a, b, r * 1.10, r * .66, mid=r * (1.22 - .30 * gaunt) * swell).ball(b, r * .84)
    c.cap(b, d, r * .80, r * .44, mid=r * (.92 - .16 * gaunt) * swell)
    w = r * 1.95 * hand
    c.path([d, d + f * w * .35, d + f * w * .80], [r * .48, w * .27, w * .30], flat=(n, .52), k=r * .3)
    for i in range(4):
        q = i - 1.5
        l = (.86, 1.0, .96, .76)[i]
        p0 = d + f * w * .84 + x * q * w * .19
        d1 = (f + x * q * .16 * spread + n * .25 * curl).normalized()
        p1 = p0 + d1 * w * .46 * l
        d2 = (d1 * (1 - .55 * curl) + n * curl).normalized()
        p2 = p1 + d2 * w * .34 * l
        d3 = (d2 * (1 - .65 * curl) + (n - f * .5 * curl) * curl).normalized() if curl else d2
        p3 = p2 + d3 * w * .24 * l
        e = w * .082
        c.path([p0 - f * w * .3, p0, p1, p2, p3], [e, e * 1.08, e * .98, e * .88, e * .62], k=e * .45)
        c.ball(p1, e * 1.16, k=e * .4).ball(p2, e * 1.04, k=e * .4)
        if claws:
            s.horn(bone, claws, [p3 - d3 * e, p3 + d3 * w * .12, p3 + (d3 + n * .5 * curl).normalized() * w * .32], e * .74, .0008, 8, 8)
    t0 = d + f * w * .22 - x * w * .20
    t1 = t0 + (f * .5 - x * .75 + n * .3 * curl).normalized() * w * .36
    t2 = t1 + (f * .9 - x * .2 + n * .6 * curl).normalized() * w * .30
    c.path([d + f * w * .15, t0, t1, t2], [w * .13, w * .125, w * .095, w * .06], k=w * .05)
    if claws:
        s.horn(bone, claws, [t2, t2 + (t2 - t1) * .4, t2 + (t2 - t1) * .8 + n * w * .06], w * .062, .0008, 8, 7)
    c.wrinkle(r * .035, 1.1 / r, (1, 1, .6), 4)
    c.put(s, bone, mat, faces)
    return d + f * w * .8 + n * w * .3


def bat(s, bone, skin_, bones, root, elbow, wrist, tips, r=.05, torn=.30, seed=1, claw=None, sag=.10):
    """A wing of stretched hide: arm, long fingers, membranes with ripped edges."""
    root, elbow, wrist = V(root), V(elbow), V(wrist)
    tips = [V(t) for t in tips]
    c = Clay(max(.006, r * .16), r * .5)
    c.path([root, root.lerp(elbow, .5) + V((0, .02, .03)), elbow], [r * 1.35, r * 1.1, r * .85]).ball(elbow, r * 1.12)
    c.path([elbow, elbow.lerp(wrist, .5) + V((0, -.02, .02)), wrist], [r * .85, r * .78, r * .66]).ball(wrist, r * 1.0)
    c.wrinkle(r * .06, .8 / r, (1, 1, .6), seed)
    c.put(s, bone, bones, 2600)
    lines = []
    for i, t in enumerate(tips):
        d = t - wrist
        bow = V((0, 0, .10 * d.length)) + (d.cross(V((0, 1, 0)))).normalized() * .06 * d.length * (1 if d.x > 0 else -1)
        path = spline([wrist, wrist + d * .35 + bow, wrist + d * .72 + bow * .7, t], 14)
        s.horn(bone, bones, path, r * .62, r * .06, 9, 16, ridges=.06)
        lines.append(path)
    if claw:
        u = (wrist - elbow).normalized()
        s.horn(bone, claw, [wrist, wrist + u * r * 3 + V((0, -.03, .05)), wrist + u * r * 4.5 + V((0, -.12, .02))], r * .7, .002, 9, 9)
    lines.append([root.lerp(tips[-1], .02 + .60 * k / 13) + V((0, .02, -.10 * math.sin(k / 13 * math.pi))) for k in range(14)])
    rnd = random.Random(seed)

    def on_(path, v):
        q = max(0, min(1, v)) * 13
        i = min(12, int(q))
        return path[i].lerp(path[i + 1], q - i)
    for i in range(len(lines) - 1):
        f0, f1 = lines[i], lines[i + 1]
        hem = ragged(seed * 7 + i, torn, 9, 3)
        deep = rnd.uniform(.20, .32)

        def q(u, v, f0=f0, f1=f1):
            p = on_(f0, v).lerp(on_(f1, v), u)
            l = (on_(f0, v) - on_(f1, v)).length
            return p + V((0, sag * l * 4 * u * (1 - u) * (.6 + .4 * math.sin(v * 9 + i)), -.04 * l * math.sin(u * math.pi)))
        s.sheet(bone, skin_, q, 14, 14, .008, smooth='soft', fringe=lambda u, hem=hem, deep=deep: min(.8, deep * math.sin(math.pi * u) ** .8 + (1 - hem(u)) * min(1, 6 * u * (1 - u))))


def flames(s, bone, mat, spots, h=.3, r=.05, seed=1, n=3, lean=(0, .25, 1)):
    """Tongues of fire: twisted, leaning with the wind."""
    rnd = random.Random(seed)
    lean = V(lean).normalized()
    for p in spots:
        p = V(p)
        for i in range(n):
            a = rnd.uniform(0, TAU)
            o = V((math.cos(a), math.sin(a), 0))
            l = h * rnd.uniform(.55, 1.15)
            q = [p + o * r * .4, p + o * r * .9 + lean * l * .35, p - o * r * .3 + lean * l * .7 + V((rnd.uniform(-.2, .2) * l, 0, 0)), p + o * r * .2 + lean * l]
            s.horn(bone, mat, q, r * rnd.uniform(.6, 1.0), .001, 7, 10, flat=.7)


def rock(s, bone, mat, c, size, seed=1, faces=900, squash=(1, 1, 1), rough=.22, cell=None):
    """One hewn boulder."""
    k = Clay(cell or size * .09, size * .1)
    k.ball(c, (size * squash[0], size * squash[1], size * squash[2]))
    k.wrinkle(size * rough, 1.2 / size, seed=seed, ridge=True, octaves=4)
    k.put(s, bone, mat, faces)


def spire(s, bone, mat, base, d, long, r, seed=0, sides=6, twist=0):
    """A crystal: hewn prism with a broken, slanted point."""
    rnd = random.Random(seed)
    base, d = V(base), V(d).normalized()
    x = d.orthogonal().normalized()
    x = Quaternion(d, rnd.uniform(0, TAU)) @ x
    y = d.cross(x)
    ring = [(math.cos(TAU * k / sides) * rnd.uniform(.80, 1.15), math.sin(TAU * k / sides) * rnd.uniform(.80, 1.15)) for k in range(sides)]
    rows = ((0, .62), (.18, 1.0), (.70, .84))
    verts, faces = [], []
    for t, f in rows:
        for k, (u, v) in enumerate(ring):
            slip = 0 if t < .5 else (u * .5 + v * .2) * r * 1.2
            verts.append(base + d * (long * t + slip) + (x * u + y * v) * r * f)
    tip = len(verts)
    verts.append(base + d * long + (x * rnd.uniform(-.3, .3) + y * rnd.uniform(-.3, .3)) * r)
    for i in range(len(rows) - 1):
        for k in range(sides):
            j = (k + 1) % sides
            faces.append((i * sides + k, i * sides + j, (i + 1) * sides + j, (i + 1) * sides + k))
    for k in range(sides):
        faces.append(((len(rows) - 1) * sides + k, (len(rows) - 1) * sides + (k + 1) % sides, tip))
    s.add(bone, mat, verts, faces, 'plate')

def onhead(s, size=1.0, turn=(0, 0, 0)):
    """From the plain head at z 1.82 to the head of this giant."""
    return Matrix.Translation(s.j('head')) @ Euler([math.radians(x) for x in turn]).to_matrix().to_4x4() @ Matrix.Scale(s.k['head'] * size, 4) @ Matrix.Translation(-V(JOINTS['head'][0]))


def mane(s, mat, long=.8, seed=2, n=16, wide=.105, size=1.0):
    """Long hair over the back."""
    z = s.j('head').z + .02
    with place(s, onhead(s, size)):
        hair(s, mat, long, seed, n, wide, lambda v: ('head', 'cape1', max(0, min(1, (z - v.z) / .45)) * .85))


def sickle(s, metal, edge, trim, wood, glow, long=1.9, low=-.95, high=1.35, wide=.20, side='R'):
    """A reaper's scythe: a shaft like a spine, a hooked blade with a ribbed back."""
    with hold(s, side) as b:
        shaft = spline([(0, 0, low), (.05, 0, low * .4), (-.02, 0, .25), (-.07, 0, high * .7), (0, 0, high)], 34)
        s.sweep(b, wood, shaft, [.024 + .004 * math.sin(k * 1.9) for k in range(34)], 9, up=(0, 1, 0), smooth='soft')
        for k in range(3, 33, 2):
            q = shaft[k]
            s.horn(b, trim, [q, q + V((-.045, 0, .018)), q + V((-.080, 0, .055))], .017, .002, 7, 6)
        s.horn(b, trim, [shaft[0] + V((0, 0, .04)), shaft[0] + V((0, 0, -.12)), shaft[0] + V((.03, 0, -.34))], .036, .002, 9, 9)
        back = spline([(-.10, .02), (.12, .20), (.50, .30), (.95, .16), (1.32, -.18), (1.50, -.62)], 26)
        front = spline([(-.06, -.17), (.16, -.04), (.50, .05), (.88, -.06), (1.20, -.30), (1.50, -.62)], 26)
        k_ = long / 1.9
        rnd = random.Random(3)
        cut = [V((p.x, p.y + (rnd.uniform(-.018, .03) if 2 < i < 23 else 0), 0)) for i, p in enumerate(front)]
        o = [(p.x * k_, p.y * k_) for p in back] + [(p.x * k_, p.y * k_) for p in cut[::-1][1:]]
        s.slab(b, metal, o, (0, 0, high), (1, 0, 0), (0, 0, 1), .018, .0012, .040, edge)
        for y in (-1, 1):
            s.tube(b, glow, [(lerp(p.x, q.x, .55) * k_, y * .021, high + lerp(p.y, q.y, .55) * k_) for p, q in zip(back[3:21:3], front[3:21:3])], .0075, 6, 18)
        for i in range(2, 20, 3):
            p = back[i] * k_
            s.horn(b, trim, [(p.x, 0, high + p.y - .02), (p.x - .03, 0, high + p.y + .06), (p.x - .09, 0, high + p.y + .12)], .024, .002, 7, 6)
        s.box(b, trim, (0, 0, high), (.13, .10, .26), bevel=.028)
        for y in (-1, 1):
            s.gem(b, glow, (0, y * .055, high), .032, .062, 6)
        s.horn(b, metal, [(-.03, 0, high + .02), (-.22, 0, high + .10), (-.42, 0, high + .02)], .052, .003, 9, 10)


def warbow(s, wood, trim, string, glow, size=1.0, side='L'):
    """A bow made of two antlers bound in the middle."""
    with hold(s, side, roll=0, pitch=0) as b:
        for q in (-1, 1):
            p = spline([(0, -.03, 0), (0, -.15, q * .22), (0, -.10, q * .55), (0, .10, q * .84), (0, .13, q * 1.05), (0, .02, q * 1.24)], 22)
            p = [v * size for v in p]
            s.horn(b, wood, p, .036 * size, .005, 11, 26, ridges=.08)
            for i, d in ((5, (0, -.20, .10)), (9, (.02, -.26, .18)), (12, (-.02, -.20, .22)), (15, (.02, -.12, .24))):
                e = V((d[0], d[1], d[2] * q)) * size
                s.horn(b, wood, [p[i], p[i] + e * .5 + V((0, -.02, 0)), p[i] + e], .020 * size, .002, 8, 9)
            s.tube(b, string, [p[-2], (0, .135 * size, 0)], .0040, 5)
            for k in (2, 4, 7):
                s.ring(b, trim, p[k], p[k + 1] - p[k - 1], .038 * size, .008, 12, 6)
        s.tube(b, trim, [(0, -.045 * size, -.09), (0, -.050 * size, .09)], .034 * size, 9)
        s.gem(b, glow, (0, -.095 * size, 0), .026, .055, 6)
        for k in range(3):
            s.tube(b, 'darkleather', [(0, -.08, -.20 - .05 * k), (.01, -.07, -.42 - .06 * k)], .005, 4)