"""Turns the shared skeleton into giants: every boss gets its own build, then the big pieces that make its outline."""
from wear import *
from regal import *
import kit

NEXT = {'pelvis': 'spine', 'spine': 'chest', 'chest': 'neck', 'neck': 'head', 'cape1': 'cape2', 'cape2': 'cape3'}
for _s in ('.L', '.R'):
    for _a, _b in (('armU', 'armL'), ('armL', 'hand'), ('hand', 'held'), ('thigh', 'shin'), ('shin', 'foot')):
        NEXT[_a + _s] = _b + _s


def build(leg=1, torso=1, shoulder=1, arm=1, chest=1, deep=None, waist=1, limb=1, fore=None, thigh=None, hand=1, head=1, foot=1, stance=1, hunch=0, held=1, cape=1, halo=1, wing=1, neck=1, pad=None, right=1):
    """right: extra size of the right arm, for lopsided builds."""
    return dict(locals())


def joints(old, k):
    """New places for the joints."""
    new = {}
    foot = .10 * k['foot']
    hip = foot + .90 * k['leg']
    top = hip + .60 * k['torso']

    def z(v):
        return foot + (v - .10) * k['leg'] if v <= 1.0 else hip + (v - 1.0) * k['torso']
    for n, (p, q) in old.items():
        x, y, h = p
        side = n[-2:] in ('.L', '.R')
        r = k['right'] if n.endswith('.R') else 1
        if n in ('root',):
            c = (0, 0, 0)
        elif n in ('pelvis', 'spine', 'chest'):
            c = (0, y - k['hunch'] * {'pelvis': 0, 'spine': .25, 'chest': .6}[n], z(h))
        elif n == 'neck':
            c = (0, y - k['hunch'], top)
        elif n == 'head':
            c = (0, y - k['hunch'] * 1.25, top + .08 * k['neck'])
        elif n[:4] == 'clav':
            c = (x * k['shoulder'], y - k['hunch'] * .8, z(h))
        elif n[:4] in ('armU', 'armL', 'hand', 'held'):
            a = V(old['armU' + n[-2:]][0])
            o = V((a.x * k['shoulder'], a.y - k['hunch'] * .8, z(a.z)))
            d = (V(p) - a) * k['arm'] * (1 + (r - 1) * .35)
            c = o + V((d.x * (1 + .5 * (k['limb'] - 1)), d.y, d.z))
        elif n[:5] == 'thigh' or n[:4] in ('shin', 'foot'):
            c = (x * k['stance'], y, z(h) if n[:4] != 'foot' else foot)
        elif n[:4] == 'cape':
            c = (0, .15 * k['deep'] + (y - .15) * k['cape'] - k['hunch'] * .5 * (n == 'cape1'), z(1.50) - (1.50 - h) * (z(1.50) / 1.50) * 1.0)
        elif n[:5] == 'skirt':
            c = (x * k['waist'], y * k['waist'], z(h))
        elif n == 'halo':
            c = (0, y * k['deep'] - k['hunch'] * .6, z(1.60) + (h - 1.60) * k['head'])
        elif n[:4] == 'wing':
            b = V(old['wing' + n[-2:]][0]) if n[:5] != 'wingD' else V(p)
            c = V((b.x * k['chest'], b.y * k['deep'], z(b.z))) + (V(p) - b) * k['wing']
        else:
            c = p
        new[n] = (tuple(c), q)
    return new


def frame(d, e, fx, fy):
    """Stretch along a bone from length d to length e, thicker across it."""
    a = V(d).normalized()
    x = V((1, 0, 0)) if abs(a.x) < .8 else V((0, 1, 0))
    x = (x - a * x.dot(a)).normalized()
    y = a.cross(x)
    b = Matrix((x, y, a)).transposed()
    m = b @ Matrix.Diagonal((fx, fy, V(e).length / V(d).length)) @ b.transposed()
    return V(d).rotation_difference(V(e)).to_matrix() @ m


def grow(s, **kw):
    """Move every shape onto the new skeleton. Each corner follows its bones, so nothing tears."""
    k = build(**kw)
    k['deep'] = k['deep'] or (1 + (k['chest'] - 1) * .8)
    k['fore'] = k['fore'] or k['limb']
    k['thigh'] = k['thigh'] or k['limb']
    k['pad'] = k['pad'] or k['shoulder']
    old, new = s.joints, joints(s.joints, k)
    lean = lambda f: Matrix.Diagonal((f, f, f))
    maps = {}
    for n in old:
        p, q = V(old[n][0]), V(new[n][0])
        kind, r = n[:-2] if n[-2:] in ('.L', '.R') else n, k['right'] if n.endswith('.R') else 1
        c = NEXT.get(n)
        if kind == 'clav':
            c = 'armU' + n[-2:]
            p, q, m = V(old[c][0]), V(new[c][0]), lean(k['pad'] * r)
        elif kind in ('armU', 'armL', 'thigh', 'shin'):
            f = {'armU': k['limb'] * r, 'armL': k['fore'] * r, 'thigh': k['thigh'], 'shin': k['thigh']}[kind]
            m = frame(V(old[c][0]) - p, V(new[c][0]) - q, f, f)
        elif kind == 'hand':
            m = lean(k['hand'] * r)
        elif kind == 'held':
            m = lean(k['held'])
        elif kind == 'foot':
            m = lean(k['foot'])
        elif kind in ('neck', 'head'):
            m = lean(k['head'])
        elif kind in ('pelvis', 'spine'):
            w = k['waist'] if kind == 'pelvis' else (k['waist'] + k['chest']) / 2
            m = Matrix.Diagonal((w, 1 + (w - 1) * .8, (new[c][0][2] - q.z) / (old[c][0][2] - p.z)))
        elif kind == 'chest':
            m = Matrix.Diagonal((k['chest'], k['deep'], k['torso']))
        elif kind[:4] == 'cape':
            m = Matrix.Diagonal((k['cape'] * k['chest'], k['cape'], new['cape1'][0][2] / old['cape1'][0][2]))
        elif kind[:5] == 'skirt':
            m = Matrix.Diagonal((k['waist'], k['waist'], k['leg']))
        elif kind == 'halo':
            m = lean(k['halo'])
        elif kind[:4] == 'wing':
            m = lean(k['wing'])
        else:
            m = Matrix.Identity(3)
        maps[n] = (p, q, m)

    def at(n, v):
        p, q, m = maps[n]
        return q + m @ (v - p)
    parts = []
    for bone, mat, verts, faces, smooth, uv in s.parts:
        fixed, out = [], []
        for v in verts:
            a, b, w = bone(v) if callable(bone) else (bone, bone, 0)
            fixed.append((a, b, w))
            out.append(at(a, v) if w <= 0 or a == b else at(a, v) * (1 - w) + at(b, v) * w)
        look = {tuple(v): f for v, f in zip(out, fixed)}
        parts.append((bone if not callable(bone) else (lambda v, look=look: look[tuple(v)]), mat, out, faces, smooth, uv))
    s.parts, s.joints, s.k = parts, new, k
    return k


def drop(s, *bones):
    """Cut away everything that hangs on these bones."""
    s.parts = [p for p in s.parts if callable(p[0]) or p[0] not in bones]


TITANS = {}


def titan(name, tall, posture='', lift=0, clips=None, fresh=False, wings=False, top=None, **kw):
    """tall: blocks from the ground to the top of the head. fresh: forget the old shape. top: joint height that counts as the head."""
    def wrap(fn):
        TITANS[name] = dict(tall=tall, posture=posture, lift=lift, clips=clips, make=fn, build=kw, fresh=fresh, wings=wings, top=top)
        return fn
    return wrap


# ---------------------------------------------------------------- big pieces
def plate(s, bone, mat, trim, c, r, tilt, layers=3, squash=(1, 1.15, .8), gap=.30, spread=1.06):
    """A towering shoulder: a core, and rows of keeled plates breaking over it like waves. tilt: degrees outwards."""
    c = V(c)
    side = 1 if c.x > 0 else -1
    with place(s, Matrix.Translation(c) @ Matrix.Rotation(math.radians(side * tilt), 4, 'Y')):
        rows = [(.72, .10), (.66, .40), (.48, .68), (.20, .86), (-.10, .92)]
        s.sweep(bone, mat, [(0, 0, z * r * squash[2]) for z, _ in rows], [(w * r * squash[0], w * r * squash[1]) for _, w in rows], 18, up=(1, 0, 0), cap=(True, False), power=2.2)
    for i in range(layers + 1):
        n = 5
        for k in range(n):
            a = math.radians((k / (n - 1) - .5) * 150)
            o = V((side * math.cos(a), math.sin(a), 0))
            u = 1 - abs(k - 2) * .10
            z = (.74 - (.34 + gap * .25) * i) * r * squash[2] / .8
            q = spread ** i * r
            p = c + V((-side * .22 * r, 0, z)) + o * (.18 + .16 * i) * r
            lift = (.30 if i == 0 else .10 - .13 * i)
            leaf(s, bone, mat, trim, [p, p + o * .42 * q * u + V((0, 0, (.16 - .10 * i) * r)), p + o * .84 * q * u + V((0, 0, (.06 - .24 * i) * r)), p + o * (1.16 - .05 * i) * q * u + V((0, 0, lift * r - .22 * i * r))],
                 (-o.y, o.x, 0), (0, 0, 1) if i < 2 else o, (.40 - .02 * i) * r, 'petal', 6, ridge=.28, wrap=.34, thick=.05 * r)

def spikes(s, bone, mat, c, d, n, wide, long, r, along=(0, 1, 0), curl=(0, 0, .3), fall=.25):
    """A row of thorns standing on a surface."""
    c, d, along = V(c), V(d).normalized(), V(along).normalized()
    for i in range(n):
        t = (i / max(1, n - 1) - .5) * 2
        l = long * (1 - fall * abs(t))
        p = c + along * t * wide
        e = (d + along * t * .35).normalized()
        s.horn(bone, mat, [p - e * r, p + e * l * .5, p + e * l + V(curl) * l], r, .003, 8, 9, ridges=.06)


def cleaver(s, metal, edge, trim, wrap, glow, long=1.9, wide=.17, side='R', at=0.0, teeth=5, seed=1):
    """A slab of a sword: straight back, notched edge, a lit channel."""
    rnd = random.Random(seed)
    with hold(s, side, at=at) as b:
        grip(s, b, wrap, trim, -.34, .16, .024)
        s.ball(b, trim, (0, 0, -.38), .052, 12, 7)
        s.box(b, trim, (0, 0, .20), (.30, .085, .10), bevel=.022)
        for q in (-1, 1):
            s.horn(b, trim, [(q * .13, 0, .20), (q * .22, 0, .22), (q * .27, 0, .33)], .040, .004, 8, 8)
        out = [(-.55 * wide, .24)]
        for i in range(teeth * 2 + 1):
            t = i / (teeth * 2)
            out.append((wide * (.78 + .30 * t - (.16 if i % 2 else 0) + rnd.uniform(-.02, .02)), .26 + (long - .42) * t))
        out += [(wide * .55, .24 + long * .93), (-.42 * wide, .24 + long), (-.60 * wide, .24 + long * .82), (-.50 * wide, .24 + long * .5)]
        s.slab(b, metal, out, (0, 0, 0), (1, 0, 0), (0, 0, 1), .026, .002, wide * .20, edge)
        for y in (-1, 1):
            s.tube(b, glow, [(-.05 * wide + .02 * math.sin(k * 2.2), y * .029, .30 + (long * .78) * k / 8) for k in range(9)], .012, 6, 18)
            for k in range(3):
                z = .42 + long * .22 * k
                s.gem(b, glow, (-.05 * wide, y * .030, z), .030, .055, 6)


def banner(s, bone, pole_, cloth, trim, base, tip, long, wide, seed=1):
    """War flag on the back."""
    rnd = random.Random(seed)
    base, tip = V(base), V(tip)
    s.tube(bone, pole_, [base, base.lerp(tip, .5), tip], .022, 7)
    s.gem(bone, trim, tip + (tip - base).normalized() * .05, .035, .12, 6, tip - base, low=.04)
    side = 1 if tip.x >= 0 else -1
    a = tip - (tip - base).normalized() * .05
    s.tube(bone, trim, [a, a + V((side * wide, .02, .02))], .014, 6)
    cut = [rnd.uniform(.0, .45) for _ in range(9)]
    s.sheet(bone, cloth, lambda u, v: a + V((side * wide * u, .03 + .05 * math.sin(u * 5 + v * 4) * v, -.02 - long * v)), 8, 8, .010, fringe=lambda u: cut[int(u * 8)])

def crust(s, bone, mats, c, size, n, seed, gap=.90, thick=.05, skip=None):
    """Broken plates lying on an ellipsoid with cracks left open between them."""
    rnd = random.Random(seed)
    c, size = V(c), V(size)
    step = math.sqrt(4 * math.pi / n)
    for i in range(n):
        h = 1 - 2 * (i + .5) / n
        a = i * 2.39996 + seed
        d = V((math.cos(a) * math.sqrt(1 - h * h), math.sin(a) * math.sqrt(1 - h * h), h))
        p = c + V((d.x * size.x, d.y * size.y, d.z * size.z))
        if skip and skip(p):
            continue
        w = V((d.x / size.x, d.y / size.y, d.z / size.z)).normalized()
        chip(s, bone, mats[i % len(mats)], p, w, step * .62 * gap * (size.x + size.y + size.z) / 3, thick * rnd.uniform(.7, 1.4), rnd)


def chip(s, bone, mat, p, w, r, thick, rnd, sides=6, long=1.0, up=(0, 0, 1)):
    w = V(w).normalized()
    y = V(up) - w * w.dot(V(up))
    y = (y if y.length > .05 else w.orthogonal()).normalized()
    x = y.cross(w)
    o = [(math.cos(TAU * k / sides + .3) * r * rnd.uniform(.80, 1.16), math.sin(TAU * k / sides + .3) * r * long * rnd.uniform(.80, 1.16)) for k in range(sides)]
    s.slab(bone, mat, o, V(p) + w * thick * .2, x, y, thick, thick * .25, r * .26)


def crust_limb(s, bone, mats, a, b, r0, r1, rings, per, seed, thick=.045, gap=.92, long=1.25):
    """Overlapping plates around a limb, row by row."""
    rnd = random.Random(seed)
    a, b = V(a), V(b)
    d = (b - a).normalized()
    x = d.orthogonal().normalized()
    y = d.cross(x)
    for i in range(rings):
        t = (i + .5) / rings
        r = lerp(r0, r1, t)
        for k in range(per):
            q = TAU * (k + (i % 2) * .5) / per + rnd.uniform(-.12, .12)
            w = x * math.cos(q) + y * math.sin(q)
            chip(s, bone, mats[(i * per + k) % len(mats)], a.lerp(b, t) + w * r, (w - d * .22).normalized(), max(r * math.pi / per, (b - a).length / rings * .52) * gap, thick * rnd.uniform(.7, 1.5), rnd, long=long, up=d)


def crag(s, bone, mat, pts, radii, seed, n=8, rough=.14):
    """Rough hewn rock along a path."""
    s.sweep(bone, mat, pts, radii, n, up=(1, 0, 0) if abs((V(pts[-1]) - V(pts[0])).normalized().x) < .8 else (0, 0, 1), smooth=False, power=2.6, wave=lambda q, t: rough * noise.noise(V((math.cos(q) * 1.7 + seed, math.sin(q) * 1.7, t * 3 + seed * .7))) * 2)


def tatters(s, bone, mat, c, rx, ry, n, long, wide, seed, arc=(0, 360), lean=.16, back=None):
    """Strips of rotten cloth hanging from a ring."""
    rnd = random.Random(seed)
    c = V(c)
    for i in range(n):
        a = math.radians(lerp(arc[0], arc[1], (i + .5) / n) + rnd.uniform(-6, 6))
        o = V((math.cos(a), math.sin(a), 0))
        p = c + V((o.x * rx, o.y * ry, rnd.uniform(-.03, .03)))
        t = V((-o.y, o.x, 0))
        l, w, q = long * rnd.uniform(.55, 1.15), wide * rnd.uniform(.7, 1.25), rnd.uniform(0, 6)
        s.sheet(bone, mat, lambda u, v, p=p, t=t, o=o, l=l, w=w, q=q: p + t * (u - .5) * w * (1 - .45 * v) + o * (lean * v * l + .03 * math.sin(v * 6 + q)) + V((0, 0, -l * v)), 3, 6, .008, fringe=lambda u, q=q: .10 + .30 * abs(math.sin(u * 9 + q)), back=back)


def impale(s, bone, metal, trim, wrap, p, d, long=.55, wide=.036, roll=0):
    """An old sword left standing in the body. d points out of the wound."""
    p, d = V(p), V(d).normalized()
    x = d.orthogonal().normalized()
    x = Quaternion(d, math.radians(roll)) @ x
    s.blade(bone, metal, p - d * .10, p + d * long, x, [(0, wide * .8), (.5, wide), (1, wide * 1.05)], .008)
    g = p + d * long
    s.tube(bone, trim, [g - x * wide * 3.4 + d * .02, g, g + x * wide * 3.4 + d * .02], wide * .42, 6)
    s.tube(bone, wrap, [g, g + d * .20], wide * .40, 7)
    s.ball(bone, trim, g + d * .225, wide * .70, 8, 5)


def plumes(s, bone, mat, c, rx, ry, n, long, wide, seed, rows=2, drop=.75, out=.65, arc=(0, 360), glow=None):
    """A mantle of long dark feathers."""
    rnd = random.Random(seed)
    c = V(c)
    for r in range(rows):
        for i in range(n):
            a = math.radians(lerp(arc[0], arc[1], (i + .5 * (r % 2) + .25) / n))
            o = V((math.cos(a), math.sin(a), 0))
            p = c + V((o.x * rx, o.y * ry, -.07 * r)) * (1 + .06 * r)
            d = (o * out + V((rnd.uniform(-.12, .12), rnd.uniform(-.12, .12), -drop))).normalized()
            l = long * rnd.uniform(.75, 1.15)
            s.stamp = 'plume%d' % (i % 4)
            s.blade(bone, mat, p, p + d * l, (-o.y, o.x, 0), [(0, wide * .3), (.25, wide), (.7, wide * .85, wide * .2), (1, .002, wide * .4)], .006, glow)
    s.stamp = None


def chains(s, bone, mat, pts, r=.022, step=.06):
    """Links along a hanging line."""
    path = spline(pts, 40)
    run, last, flip = 0, path[0], False
    for p in path[1:]:
        run += (p - last).length
        if run >= step:
            run = 0
            d = (p - last).normalized() if (p - last).length > 1e-6 else V((0, 0, 1))
            x = d.orthogonal().normalized()
            s.stamp = 'link'
            s.ring(bone, mat, p, x if flip else d.cross(x), r, r * .30, 8, 4)
            flip = not flip
        last = p
    s.stamp = None


def sunburst(s, bone, mat, c, r0, r1, n, wide, thick=.012, edge=None, arc=(0, 360), broken=(), lean=0):
    """Rays standing around a disc; broken ones are snapped short."""
    c = V(c)
    for k in range(n):
        a = math.radians(lerp(arc[0], arc[1], k / (n if arc[1] - arc[0] >= 360 else max(1, n - 1))))
        o = V((math.sin(a), lean, math.cos(a)))
        l = (r1 if k % 2 == 0 else lerp(r0, r1, .62))
        if k in broken:
            s.blade(bone, mat, c + o * r0, c + o * lerp(r0, l, .45), (o.z, 0, -o.x), [(0, wide), (1, wide * .8)], thick, edge)
        else:
            s.blade(bone, mat, c + o * r0, c + o * l, (o.z, 0, -o.x), [(0, wide * .8), (.3, wide), (1, .002)], thick, edge)