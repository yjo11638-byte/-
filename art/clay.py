"""Sculpting in volume. Strokes of clay are blended into one body on a grid, meshed, thinned out and handed to the Sculpt.
Also cloth: a small position based simulation that lets capes and skirts fall over the body and fold by themselves."""
import numpy as np
import openvdb as vdb
from kit import *

F = np.float32


def _noise3(p, seed=0):
    """Smooth value noise in -1..1 for points (n, 3)."""
    rnd = np.random.RandomState(seed)
    table = rnd.uniform(-1, 1, (32, 32, 32)).astype(F)
    i = np.floor(p).astype(np.int32)
    f = p - i
    f = f * f * (3 - 2 * f)
    i &= 31
    j = (i + 1) & 31
    x0, y0, z0, x1, y1, z1 = i[..., 0], i[..., 1], i[..., 2], j[..., 0], j[..., 1], j[..., 2]
    fx, fy, fz = f[..., 0], f[..., 1], f[..., 2]
    a = table[x0, y0, z0] * (1 - fx) + table[x1, y0, z0] * fx
    b = table[x0, y1, z0] * (1 - fx) + table[x1, y1, z0] * fx
    c = table[x0, y0, z1] * (1 - fx) + table[x1, y0, z1] * fx
    d = table[x0, y1, z1] * (1 - fx) + table[x1, y1, z1] * fx
    return (a * (1 - fy) + b * fy) * (1 - fz) + (c * (1 - fy) + d * fy) * fz


def fbm(p, octaves=3, seed=0, ridge=False):
    out, amp = 0, 1.0
    for o in range(octaves):
        n = _noise3(p * (2 ** o), seed + o)
        out = out + amp * ((1 - 2 * np.abs(n)) if ridge else n)
        amp *= .5
    return out


class Clay:
    """k: how softly a stroke melts into what is already there. A stroke with cut=True is taken away."""

    def __init__(self, cell=.01, soft=.03):
        self.cell, self.soft, self.strokes, self.wrinkles = cell, soft, [], []

    def _add(self, fn, lo, hi, k, cut):
        self.strokes.append((fn, np.array(lo, F), np.array(hi, F), self.soft if k is None else k, cut))
        return self

    def ball(self, c, r, rot=None, k=None, cut=False):
        c = np.array(V(c), F)
        r = np.array((r, r, r) if isinstance(r, (int, float)) else r, F)
        m = np.array(Euler([math.radians(x) for x in rot]).to_matrix(), F) if rot else np.eye(3, dtype=F)

        def fn(p):
            q = (p - c) @ m
            a = np.linalg.norm(q / r, axis=-1)
            b = np.linalg.norm(q / (r * r), axis=-1)
            return np.where(b > 1e-6, a * (a - 1) / np.maximum(b, 1e-6), -r.min())
        e = float(r.max())
        return self._add(fn, c - e, c + e, k, cut)

    def cap(self, a, b, ra, rb=None, k=None, cut=False, flat=None, mid=None):
        """Tapered stroke. flat: (direction, factor) squeezes it. mid: radius half way, for muscles."""
        a, b = np.array(V(a), F), np.array(V(b), F)
        rb = ra if rb is None else rb
        d = b - a
        l = max(1e-9, float(d @ d))
        ax = np.array(V(flat[0]).normalized(), F) if flat else None

        def fn(p):
            t = np.clip(((p - a) @ d) / l, 0, 1)
            q = p - a - t[..., None] * d
            if flat:
                h = q @ ax
                q = q + ax * (h * (1 / flat[1] - 1))[..., None]
            r = ra + (rb - ra) * t
            if mid is not None:
                r = r + (mid - (ra + rb) / 2) * np.maximum(np.sin(np.pi * t), 0) ** 1.5
            e = np.linalg.norm(q, axis=-1) - r
            return e * (flat[1] if flat and flat[1] < 1 else 1)
        e = max(ra, rb, mid or 0)
        return self._add(fn, np.minimum(a, b) - e, np.maximum(a, b) + e, k, cut)

    def path(self, pts, radii, k=None, cut=False, seg=None, flat=None):
        pts = [V(p) for p in pts]
        if not isinstance(radii, (list, tuple)):
            radii = [radii] * len(pts)
        if seg:
            t = [i / (len(pts) - 1) for i in range(len(pts))]
            radii = [float(np.interp(i / (seg - 1), t, radii)) for i in range(seg)]
            pts = spline(pts, seg)
        fns = [Clay().cap(pts[i], pts[i + 1], radii[i], radii[i + 1], flat=flat).strokes[0][0] for i in range(len(pts) - 1)]

        def fn(p):
            out = fns[0](p)
            for f in fns[1:]:
                out = np.minimum(out, f(p))
            return out
        e = max(radii)
        q = np.array([tuple(p) for p in pts], F)
        return self._add(fn, q.min(0) - e, q.max(0) + e, k, cut)

    def box(self, c, size, rot=None, round_=.01, k=None, cut=False):
        c, h = np.array(V(c), F), np.array(size, F) / 2 - round_
        m = np.array(Euler([math.radians(x) for x in rot]).to_matrix(), F) if rot else np.eye(3, dtype=F)

        def fn(p):
            q = np.abs((p - c) @ m) - h
            return np.linalg.norm(np.maximum(q, 0), axis=-1) + np.minimum(q.max(-1), 0) - round_
        e = float(np.linalg.norm(h) + round_)
        return self._add(fn, c - e, c + e, k, cut)

    def wrinkle(self, amp, freq, stretch=(1, 1, 1), seed=0, octaves=3, ridge=False, where=None):
        """Real relief: skin folds, bark, hewn rock."""
        self.wrinkles.append((amp, freq, np.array(stretch, F), seed, octaves, ridge, where))
        return self

    def both(self, name, *a, **kw):
        """The stroke and its mirror image."""
        flip = lambda v: (-v[0], v[1], v[2])
        getattr(self, name)(*a, **kw)
        b = list(a)
        n = {'ball': 1, 'cap': 2, 'box': 1}.get(name)
        if name == 'path':
            b[0] = [flip(V(p)) for p in a[0]]
        else:
            for i in range(n):
                b[i] = flip(V(a[i]))
        kw = dict(kw)
        if kw.get('rot'):
            r = kw['rot']
            kw['rot'] = (r[0], -r[1], -r[2])
        if kw.get('flat'):
            kw['flat'] = (flip(V(kw['flat'][0])), kw['flat'][1])
        getattr(self, name)(*b, **kw)
        return self

    def field(self):
        h = self.cell
        solid = [q for q in self.strokes if not q[4]]
        pad = max(q[3] for q in self.strokes) + 4 * h + sum(abs(w[0]) * 2 for w in self.wrinkles)
        lo, hi = np.min([q[1] for q in solid], 0) - pad, np.max([q[2] for q in solid], 0) + pad
        n = np.ceil((hi - lo) / h).astype(int) + 1
        while n.prod() > 9e6:
            h *= 1.12
            n = np.ceil((hi - lo) / h).astype(int) + 1
        self.at, self.step = lo, h
        ax = [lo[i] + h * np.arange(n[i], dtype=F) for i in range(3)]
        out = np.full(n, 1.0, F)
        for fn, a, b, k, cut in self.strokes:
            m = k + 5 * h
            i0 = np.clip(((a - m - lo) / h).astype(int), 0, n - 1)
            i1 = np.clip(((b + m - lo) / h).astype(int) + 2, 1, n)
            if (i1 <= i0).any():
                continue
            box = tuple(slice(i0[i], i1[i]) for i in range(3))
            p = np.stack(np.meshgrid(*[ax[i][box[i]] for i in range(3)], indexing='ij'), -1)
            d = fn(p).astype(F)
            old = out[box]
            if cut:
                d = -d
                e = np.maximum(k - np.abs(old - d), 0) / max(k, 1e-6)
                out[box] = np.maximum(old, d) + e * e * k * .25
            else:
                e = np.maximum(k - np.abs(old - d), 0) / max(k, 1e-6)
                out[box] = np.minimum(old, d) - e * e * k * .25
        if self.wrinkles:
            near = np.abs(out) < 6 * h + sum(abs(w[0]) * 2 for w in self.wrinkles)
            i = np.nonzero(near)
            p = np.stack([ax[j][i[j]] for j in range(3)], -1)
            add = np.zeros(len(p), F)
            for amp, freq, st, seed, octv, ridge, where in self.wrinkles:
                v = amp * fbm(p * freq * st + 7.3, octv, seed, ridge)
                add += v * where(p) if where else v
            out[i] += add
        return out

    def mesh(self, faces=4000, symmetric=False):
        d = self.field()
        g = vdb.FloatGrid(1.0)
        g.copyFromArray(d)
        pts, quads = g.convertToQuads(0.0)
        pts = pts * self.step + self.at
        me = bpy.data.meshes.new('clay')
        me.from_pydata(pts.tolist(), [], quads[:, ::-1].tolist())
        ob = bpy.data.objects.new('clay', me)
        bpy.context.collection.objects.link(ob)
        sm = ob.modifiers.new('s', 'SMOOTH')
        sm.factor, sm.iterations = .5, 2
        if len(quads) * 2 > faces:
            m = ob.modifiers.new('d', 'DECIMATE')
            m.ratio = faces / (len(quads) * 2)
            m.use_symmetry = symmetric
        e = ob.evaluated_get(bpy.context.evaluated_depsgraph_get())
        q = e.to_mesh()
        verts, fs = [v.co.copy() for v in q.vertices], [tuple(p.vertices) for p in q.polygons]
        vol = sum(verts[f[0]].dot(verts[f[1]].cross(verts[f[2]])) for f in fs)
        if vol < 0:
            fs = [f[::-1] for f in fs]
        e.to_mesh_clear()
        bpy.data.objects.remove(ob)
        bpy.data.meshes.remove(me)
        return verts, fs

    def put(self, s, bone, mat, faces=4000, symmetric=False):
        v, f = self.mesh(faces, symmetric)
        s.add(bone, mat, v, f, 'soft')
        return v


# ---------------------------------------------------------------- weights
SEG = {'pelvis': 'spine', 'spine': 'chest', 'chest': 'neck', 'neck': 'head'}
for _s in ('.L', '.R'):
    for _a, _b in (('clav', 'armU'), ('armU', 'armL'), ('armL', 'hand'), ('hand', 'held'), ('thigh', 'shin'), ('shin', 'foot')):
        SEG[_a + _s] = _b + _s


def skin(s, *bones, sharp=5, tail=None):
    """Weights from the two nearest bones. tail: end points for bones without a child."""
    seg = []
    for b in bones:
        a = s.j(b)
        if tail and b in tail and isinstance(tail[b], tuple) and isinstance(tail[b][0], tuple):
            a, tail = V(tail[b][0]), {**tail, b: tail[b][1]}
        e = V(tail[b]) if tail and b in tail else (s.j(SEG[b]) if b in SEG else a + V((0, 0, .12)))
        d = e - a
        seg.append((b, a, d, max(1e-9, d.length_squared)))

    def at(p):
        got = []
        for b, a, d, l in seg:
            t = max(0, min(1, (p - a).dot(d) / l))
            got.append(((p - a - d * t).length + 1e-4, b))
        got.sort(key=lambda q: q[0])
        if len(got) < 2:
            return got[0][1], got[0][1], 0
        # three bones, so that the surface never jumps where the second nearest bone changes
        far = got[3][0] if len(got) > 3 else 1e9
        q = [max(0, (got[0][0] / d) ** sharp - (got[0][0] / far) ** sharp) for d, _ in got[:3]] + [0]
        n = sum(q)
        w, x = q[1] / n, q[2] / n
        return got[0][1], got[1][1], (w if w > .01 else 0), got[2][1] if len(got) > 2 else got[0][1], (x if x > .01 else 0)
    return at


# ---------------------------------------------------------------- cloth
def drape(rest, pinned, balls=(), caps=(), steps=150, wind=(0, .5, 0), gust=.6, floor=.006, loop=False, stiff=.35, seed=1, gravity=2.2, iters=14):
    """rest: (rows, cols, 3) start position. The rest lengths come from size: see fall(). pinned: mask (rows, cols)."""
    x, lu, lv = rest
    x = x.astype(F).copy()
    old = x.copy()
    rows, cols = x.shape[:2]
    free = (~pinned)[..., None].astype(F)
    rnd = np.random.RandomState(seed)
    dt = 1 / 30
    wind = np.array(wind, F)
    lu = np.broadcast_to(np.asarray(lu, F).reshape(-1, 1, 1), (rows, 1, 1))            # every row may have its own width
    diag = np.sqrt(lu * lu + lv * lv)

    def pull(a, b, l, k):
        """a, b: index tuples of slices."""
        d = x[b] - x[a]
        n = np.linalg.norm(d, axis=-1, keepdims=True) + 1e-9
        fa, fb = free[a], free[b]
        m = np.maximum(fa + fb, 1e-6)
        c = d * ((n - l) / n) * k
        x[a] += c * fa / m
        x[b] -= c * fb / m
    S = slice
    for step in range(steps):
        v = (x - old) * .965
        old = x.copy()
        t = step / steps
        blow = wind * (1 + gust * fbm(x.reshape(-1, 3) * 1.6 + step * .035, 2, seed).reshape(rows, cols, 1))
        x += (v + (np.array((0, 0, -gravity), F) + blow) * dt * dt) * free
        for _ in range(iters):
            for o in (0, 1):
                pull((S(o, rows - 1, 2),), (S(o + 1, rows, 2),), lv, 1.0)
                pull((S(None), S(o, cols - 1, 2)), (S(None), S(o + 1, cols, 2)), lu, 1.0)
            if loop:
                pull((S(None), S(cols - 1, cols)), (S(None), S(0, 1)), lu, 1.0)
            for o in (0, 1):
                pull((S(o, rows - 1, 2), S(0, cols - 1)), (S(o + 1, rows, 2), S(1, cols)), diag[o:rows - 1:2], .25)
                pull((S(o, rows - 1, 2), S(1, cols)), (S(o + 1, rows, 2), S(0, cols - 1)), diag[o:rows - 1:2], .25)
            for o in (0, 1):                               # resist sharp creases
                pull((S(None), S(o, cols - 2, 3)), (S(None), S(o + 2, cols, 3)), lu * 2, stiff * .3)
                pull((S(o, rows - 2, 3),), (S(o + 2, rows, 3),), lv * 2, stiff)
        for a, b, r in caps:
            a_, d = np.array(V(a), F), np.array(V(b), F) - np.array(V(a), F)
            u = np.clip(((x - a_) @ d) / max(1e-9, float(d @ d)), 0, 1)[..., None]
            q = x - a_ - u * d
            n = np.linalg.norm(q, axis=-1, keepdims=True) + 1e-9
            r_ = r if np.isscalar(r) else r[0] + (r[1] - r[0]) * u
            hit = (n < r_) & (free > 0)
            x = np.where(hit, x + q / n * (r_ - n), x)
            old = np.where(hit, old + (x - old) * .35, old)
        for c, r in balls:
            r = np.array((r, r, r) if np.isscalar(r) else r, F)
            q = (x - np.array(V(c), F)) / r
            n = np.linalg.norm(q, axis=-1, keepdims=True) + 1e-9
            hit = (n < 1) & (free > 0)
            x = np.where(hit, np.array(V(c), F) + q / n * r, x)
        low = x[..., 2] < floor
        x[..., 2] = np.where(low, floor + .004 * (np.arange(cols)[None, :] % 3), x[..., 2])
        old[..., :2] = np.where(low[..., None], old[..., :2] + (x[..., :2] - old[..., :2]) * .6, old[..., :2])
    return x


def bodyshape(s, fat=1.0):
    """Capsules that stand for the body while cloth falls over it."""
    k = getattr(s, 'k', {}) or {}
    g = lambda n: k.get(n) or 1
    j = s.j
    out = [(j('pelvis'), j('chest'), (.165 * g('waist') * fat, .175 * g('chest') * fat)), (j('chest'), j('neck'), (.185 * g('chest') * fat, .10 * g('chest') * fat))]
    for q in ('.L', '.R'):
        out += [(j('clav' + q), j('armU' + q), .10 * g('limb') * fat), (j('armU' + q), j('armL' + q), .085 * g('limb') * fat),
                (j('thigh' + q), j('shin' + q), (.115 * g('thigh') * fat, .085 * g('thigh') * fat)), (j('shin' + q), j('foot' + q), (.085 * g('thigh') * fat, .075 * g('thigh') * fat)),
                (j('foot' + q) + V((0, .05, -.04)), j('foot' + q) + V((0, -.16 * g('foot'), -.05)), .06 * g('foot'))]
    return out


def ragged(seed, deep=.35, teeth=26, slits=3):
    """How much of the length is left at every place along the hem: small teeth, long bites, a few slits."""
    r = np.random.RandomState(seed)
    ph = r.uniform(0, TAU, 5)
    cut = [(r.uniform(.06, .94), r.uniform(.012, .035), r.uniform(.4, 1.0)) for _ in range(slits)]

    def at(u):
        big = .5 + .5 * math.sin(u * 7.3 + ph[0]) * math.sin(u * 13.7 + ph[1])
        t = u * teeth + .8 * math.sin(u * 31 + ph[2])
        saw = abs((t % 1) - .5) * 2
        q = deep * (.45 * big + .40 * saw * (.4 + .6 * abs(math.sin(u * 19 + ph[3]))))
        for c, w, d in cut:
            q = max(q, deep * 1.7 * d * max(0, 1 - abs(u - c) / w))
        return max(.2, 1 - q)
    return at


def cloth(s, bone, mat, x, hem=None, back=None, thick=.010, loop=False, holes=0, seed=0, detail=.62, trim=None, trim_r=.012):
    """Turns a draped grid (rows, cols) into cloth with a torn hem. Two sides, so the lining can differ."""
    mat, back = [{'black': 'lining'}.get(q, q) for q in (mat, back)]      # cloth is never made of iron
    rows, cols = x.shape[:2]
    g = x
    if hem:
        g = np.empty_like(x)
        for k in range(cols):
            f = hem(k / (cols if loop else cols - 1))
            t = np.linspace(0, 1, rows) ** .9 * f * (rows - 1)
            i = np.minimum(t.astype(int), rows - 2)
            w = (t - i)[:, None]
            g[:, k] = x[i, k] * (1 - w) + x[i + 1, k] * w
    if loop:
        g = np.concatenate([g, g[:, :1]], 1)
    n = g.shape[1]
    du, dv = np.gradient(g, axis=1), np.gradient(g, axis=0)
    if loop:
        e = (g[:, 1] - g[:, -2]) / 2
        du[:, 0] = du[:, -1] = e
    nor = np.cross(du, dv)
    nor /= np.linalg.norm(nor, axis=-1, keepdims=True) + 1e-9
    taper = np.ones((rows, 1, 1), F)
    taper[-1] = .15
    top, low = (g + nor * thick * .5 * taper).reshape(-1, 3), (g - nor * thick * .5 * taper).reshape(-1, 3)
    m = rows * n
    verts = [V(p) for p in np.concatenate([top, low]).tolist()]
    gone = set()
    if holes:
        r = np.random.RandomState(seed + 5)
        for _ in range(holes):
            ci, ck, rad = r.uniform(rows * .35, rows * .95), r.uniform(1, n - 2), r.uniform(.8, 2.2)
            for i in range(rows - 1):
                for k in range(n - 1):
                    if ((i - ci) / 1.7) ** 2 + (k - ck) ** 2 < rad * rad:
                        gone.add((i, k))
    wide = float(np.linalg.norm(np.diff(g, axis=1), axis=-1).sum(1).max())
    tall = float(np.linalg.norm(np.diff(g, axis=0), axis=-1).sum(0).max())
    ch = (s.chart(wide, tall, detail), s.chart(wide, tall, detail * .6))
    at = lambda i, k: (wide * k / (n - 1), tall * i / (rows - 1))
    f0, u0, f1, u1 = [], [], [], []
    for i in range(rows - 1):
        for k in range(n - 1):
            if (i, k) in gone:
                continue
            a = i * n + k
            uv = [at(i, k), at(i, k + 1), at(i + 1, k + 1), at(i + 1, k)]
            f0.append((a, a + 1, a + 1 + n, a + n))
            u0.append((ch[0], uv))
            f1.append((a + n + m, a + 1 + n + m, a + 1 + m, a + m))
            u1.append((ch[1], uv[::-1]))
    s.add(bone, mat, verts, f0, 'soft', u0)
    s.add(bone, back or mat, verts, f1, 'soft', u1)
    if trim:
        s.tube(bone, trim, [V(p) for p in g[-1].tolist()], trim_r, 5)
    return g


def cape_(s, mat, long=1.5, gather=1.5, top=None, arc=1.15, back=None, wind=(0, .35, 0), seed=3, deep=.35, cols=64, rows=52, holes=3, z=None, y=None, thick=.010, detail=.62, bone=None, steps=170, trim=None, flare=1.0, side=0.0, trim_r=.012):
    """A cape pinned over the shoulders. gather: how much wider the cloth is than the line it hangs from. flare: how much wider the hem is cut."""
    n = s.j('neck')
    k = getattr(s, 'k', {}) or {}
    y = n.y + (.05 if y is None else y)
    z = (n.z - .02) if z is None else z
    w = s.j('armU.L').x * .92 if top is None else top
    d = .12 * (k.get('deep') or 1)
    u = np.linspace(-1, 1, cols)
    line = np.stack([np.sin(u * arc) / math.sin(arc) * w, y + d * np.cos(u * arc * 1.05) + .02, z - .10 * np.abs(u) ** 2.2], -1)
    span = float(np.linalg.norm(np.diff(line, axis=0), axis=-1).sum())
    v = np.linspace(0, 1, rows)
    lu, lv = span * gather * (1 + flare * v) / (cols - 1), long / (rows - 1)
    x = np.zeros((rows, cols, 3), F)
    ruffle = np.cos(np.arange(cols) * math.pi / 2 + .6 * np.sin(np.arange(cols) * .7))
    high = z - .03
    for i in range(rows):
        t = v[i]
        run = t * long                                      # falls to the ground, the rest already lies behind
        fall = min(run, high * 1.02)
        x[i] = line
        x[i, :, 0] *= 1 + (min(gather, 1.35) * (1 + flare * t * .8) - 1) * min(1, t * 1.6)
        x[i, :, 0] += side * t * long
        x[i, :, 1] += fall * .30 + (run - fall) + lu[i] * .55 * ruffle * min(1, .3 + t * 3)
        x[i, :, 2] -= fall * .94
    pin = np.zeros((rows, cols), bool)
    pin[0] = True
    x = drape((x, lu, lv), pin, caps=bodyshape(s), wind=wind, seed=seed, steps=steps)
    b = bone or chain(['cape1', 'cape2', 'cape3'], s.joints)
    return cloth(s, b, mat, x, ragged(seed, deep), back or mat, thick, holes=holes, seed=seed, detail=detail, trim=trim, trim_r=trim_r)

def skirt_(s, mat, long=1.0, gather=2.0, rx=None, ry=None, z=None, back=None, wind=(0, .4, 0), seed=5, deep=.25, cols=72, rows=30, arc=None, bone=None, detail=.6, holes=2, steps=110, flare=.5, slits=4, thick=.010, trim=None, y=0):
    """A skirt or robe hanging from the hips. arc: (from, to) in degrees leaves it open, 270 is the front (-Y)."""
    p = s.j('pelvis')
    k = getattr(s, 'k', {}) or {}
    rx = rx or .185 * (k.get('waist') or 1)
    ry = ry or .150 * (k.get('waist') or 1)
    z = p.z + .04 if z is None else z
    loop = arc is None
    a = np.linspace(0, TAU, cols, endpoint=False) if loop else np.radians(np.linspace(arc[0], arc[1], cols))
    line = np.stack([np.cos(a) * rx, p.y + y + np.sin(a) * ry, np.full(cols, z)], -1)
    span = float(np.linalg.norm(np.diff(line, axis=0), axis=-1).sum())
    lu, lv = span * gather / (cols - 1), long / (rows - 1)
    x = np.zeros((rows, cols, 3), F)
    for i in range(rows):
        t = i / (rows - 1)
        q = 1 + t * long * flare / max(rx, ry) + .35 * lu / max(rx, .1) * np.cos(np.arange(cols) * math.pi / 2 + .5 * np.sin(np.arange(cols) * .9)) * min(1, t * 4)
        x[i, :, 0] = np.cos(a) * rx * q
        x[i, :, 1] = p.y + y + np.sin(a) * ry * q
        x[i, :, 2] = z - t * long * .9
    pin = np.zeros((rows, cols), bool)
    pin[0] = True
    x = drape((x, lu, lv), pin, caps=bodyshape(s, 1.06), wind=wind, seed=seed, steps=steps, loop=loop)

    def w(v):
        # the front follows the forward knee and the back the other one, the sides stretch gently between them
        t = max(0, min(1, (z - v.z) / max(.2, long * .4))) * .96
        side = max(0, min(1, .5 - (v.y - p.y) / (2.0 * ry)))
        side = side * side * (3 - 2 * side)
        return 'pelvis', 'skirtF', t * side, 'skirtB', t * (1 - side)
    return cloth(s, bone or w, mat, x, ragged(seed, deep, 34, slits), back or mat, thick, loop=loop, holes=holes, seed=seed, detail=detail, trim=trim)


# ---------------------------------------------------------------- bodies
def anatomy(s, up, arm=None, fore=None, leg=None, calf=None, hand=None, foot=None, bulk=1.0, gaunt=0.0, neck=True, claws=None, veins=0.0, faces=1.0, parts='torso arms legs hands feet'):
    """Muscle by muscle over the joints of this boss. gaunt 0 is a champion, 1 is skin on bone."""
    k = s.k
    arm, leg = arm or up, leg or up
    fore, calf, hand, foot = fore or arm, calf or leg, hand or arm, foot or leg
    W, D, T = k['chest'], k['deep'], k['torso']
    L, Q = k['limb'] * bulk, k['thigh'] * bulk
    lean = 1 - .42 * gaunt
    P, S, C, N, H = [s.j(n) for n in ('pelvis', 'spine', 'chest', 'neck', 'head')]
    soft = .030 * W
    if 'torso' in parts:
        c = Clay(.0125 * max(1, W * .85), soft)
        rib = C.lerp(N, .42)
        c.ball(rib + V((0, .010, -.02)), (.178 * W, .128 * D * (1 - .06 * gaunt), .215 * T), rot=(8, 0, 0))
        c.ball(C.lerp(S, .55) + V((0, .0, 0)), (.135 * W * lean, .098 * D * lean, .17 * T))
        c.ball(P + V((0, .008, .01)), (.155 * k['waist'], .112 * k['waist'], .12 * T))
        for q in (-1, 1):
            a = s.j('armU.L' if q > 0 else 'armU.R')
            # collar bone, trapezius, shoulder blade, lat
            c.cap(N + V((q * .02, -.045 * D, -.045)), a + V((-q * .02, -.035, .035)), .016 * W, .018 * W, k=.018)
            c.cap(N + V((q * .015, .035, .05)), a + V((-q * .03, .02, .03)), .046 * W * lean, .050 * W * lean, mid=.055 * W * lean)
            c.ball(rib + V((q * .095 * W, .085 * D, .03)), (.070 * W, .040 * D, .105 * T), rot=(0, q * 12, q * 14))
            c.cap(a + V((-q * .05, .03, -.07)), S + V((q * .085 * W, .035 * D, .02)), .046 * W * lean, .030 * W, mid=.062 * W * lean, flat=((0, 1, 0), .75))
            if gaunt < .6:                                  # chest and belly muscles
                c.cap(rib + V((q * .030 * W, -.100 * D, .012 * T)), a + V((-q * .015, -.030 * D, -.030)), .056 * W, .040 * W, mid=.066 * W * (1 - gaunt * .3), flat=((0, 1, 0), .62), k=.016)
                for i in range(4):
                    z = lerp(C.z - .02 * T, P.z + .10 * T, i / 3)
                    y = lerp(C.y, P.y, i / 3) - (.093 - .004 * i) * D
                    c.ball((q * .036 * W, y, z), (.036 * W, .024 * D, .034 * T), k=.012)
                c.cap(C + V((q * .115 * W, -.055 * D, -.02)), P + V((q * .115 * k['waist'], -.045 * D, .07)), .036 * W, .030 * W, mid=.044 * W, k=.02, flat=((0, 1, 0), .8))
            for i in range(int(3 + 5 * gaunt)):             # ribs
                z = rib.z + (.075 - .046 * i) * T
                pts = [(q * .020 * W, rib.y - .118 * D, z - .030 * T), (q * .105 * W, rib.y - .096 * D, z - .012 * T), (q * .170 * W, rib.y - .010, z + .02 * T), (q * .140 * W, rib.y + .080 * D, z + .05 * T)]
                c.path(pts, .0095 * W * (.7 + .5 * gaunt), k=.012, seg=9)
        c.cap(N + V((0, .02, -.05)), H + V((0, .012, .05)), .066 * k['head'] * (1 - .18 * gaunt) * bulk ** .5, .058 * k['head'])
        for q in (-1, 1):
            c.cap(N + V((q * .018, -.045 * D, -.03)), H + V((q * .050 * k['head'], .015, .06)), .016, .018, k=.014)
        for i in range(9):                                  # spine
            p = C.lerp(N, 1.0).lerp(P, i / 8)
            c.ball(p + V((0, (.118 if i < 5 else .096) * D, 0)), .016 * W * (.8 + .6 * gaunt), k=.018)
        c.wrinkle(.0035 + .004 * gaunt, 14, (1, 1, .7), 4)
        if veins:
            c.wrinkle(veins, 7, (1, 1, .5), 9, 2, True)
        c.put(s, skin(s, 'pelvis', 'spine', 'chest', 'neck', sharp=6), up, int(7000 * faces), True)
    for side, q in (('.L', 1), ('.R', -1)):
        r = k['right'] if q < 0 else 1
        l = L * r * lean
        a, b, d, g = [s.j(n + side) for n in ('armU', 'armL', 'hand', 'held')]
        if 'arms' in parts:
            c = Clay(.0105 * max(1, l * .8), .022 * l)
            e = (b - a)
            c.ball(a + V((q * .012, .0, .004)), (.078 * l, .082 * l, .092 * l))
            c.cap(a + V((q * .035 * l, 0, .01)), a + e * .42 + V((q * .030 * l, 0, 0)), .046 * l, .020 * l, mid=.050 * l, k=.014)     # deltoid
            c.cap(a + V((0, -.030 * l, -.04)), b + V((0, -.012 * l, .02)), .032 * l, .028 * l, mid=.052 * l, k=.014)                 # biceps
            c.cap(a + V((q * .010 * l, .035 * l, -.02)), b + V((0, .026 * l, .02)), .036 * l, .026 * l, mid=.054 * l, k=.014)       # triceps
            c.cap(a, b, .044 * l, .042 * l)
            c.ball(b + V((0, .024 * l, 0)), .036 * l, k=.014)
            f = (d - b)
            fl = k['fore'] * r * bulk * lean
            c.cap(b + V((q * .020 * fl, -.012 * fl, -.01)), b + f * .72 + V((q * .012 * fl, -.006, 0)), .038 * fl, .022 * fl, mid=.052 * fl, k=.012)
            c.cap(b + V((-q * .018 * fl, -.010 * fl, -.015)), b + f * .62, .036 * fl, .020 * fl, mid=.047 * fl, k=.012)
            c.cap(b + V((0, .026 * fl, -.01)), b + f * .95 + V((0, .010 * fl, 0)), .026 * fl, .020 * fl, mid=.034 * fl, k=.010)
            c.cap(b, d, .034 * fl, .030 * fl)
            if gaunt > .4:
                c.cap(b + f * .2 + V((q * .02 * fl, .0, 0)), d + V((q * .012 * fl, 0, 0)), .012 * fl, .012 * fl, k=.008)
            c.wrinkle(.0030, 18, (1, 1, .5), 6)
            if veins:
                c.wrinkle(veins, 9, (1, 1, .4), 12, 2, True)
            mid = b.z
            if arm == fore:
                c.put(s, skin(s, 'clav' + side, 'armU' + side, 'armL' + side, 'hand' + side, sharp=7), arm, int(3200 * faces))
            else:
                v, fs = c.mesh(int(3200 * faces))
                cut = lambda t: sum(((v[i] - b).dot(f.normalized()) > .01) for i in t) * 2 > len(t)
                for m, keep in ((arm, False), (fore, True)):
                    s.add(skin(s, 'clav' + side, 'armU' + side, 'armL' + side, 'hand' + side, sharp=7), m, v, [t for t in fs if cut(t) == keep], 'soft')
        if 'hands' in parts:
            fist(s, side, hand, k['hand'] * r, claws, gaunt, int(2600 * faces))
        a, b, d = [s.j(n + side) for n in ('thigh', 'shin', 'foot')]
        if 'legs' in parts:
            l = Q * lean
            c = Clay(.0125 * max(1, l * .8), .024 * l)
            c.ball(a + V((-q * .01, .045 * l, .02)), (.088 * l, .085 * l, .095 * l))                                                  # hip
            for x, y, m, e0 in ((.030, -.045, .062, .02), (-.034, -.036, .056, .05), (.052, .0, .050, .0), (-.045, .012, .054, -.02)):
                c.cap(a + V((q * x * l, y * l, .0)), b + V((q * x * .6 * l, y * .55 * l, .06 + e0)), .042 * l, .026 * l, mid=m * l, k=.014)
            for x in (-.026, .028):
                c.cap(a + V((q * x * l, .050 * l, -.03)), b + V((q * x * l, .034 * l, .02)), .040 * l, .020 * l, mid=.050 * l, k=.014)
            c.cap(a, b, .060 * l, .048 * l)
            c.ball(b + V((0, -.030 * l, .005)), (.044 * l, .036 * l, .050 * l), k=.012)
            f = (d - b)
            for x in (-.022, .024):
                c.cap(b + V((q * x * l, .026 * l, -.02)), b + f * .60 + V((q * x * .5 * l, .024 * l, 0)), .028 * l, .016 * l, mid=.050 * l, k=.012)
            c.cap(b + V((0, -.028 * l, -.03)), d + V((0, -.012 * l, .02)), .026 * l, .024 * l, k=.012)
            c.cap(b, d + V((0, .006, 0)), .042 * l, .034 * l)
            c.wrinkle(.0032, 15, (1, 1, .5), 8)
            w = skin(s, 'pelvis', 'thigh' + side, 'shin' + side, 'foot' + side, sharp=8)
            if leg == calf:
                c.put(s, w, leg, int(3600 * faces))
            else:
                v, fs = c.mesh(int(3600 * faces))
                cut = lambda t: sum(v[i].z < b.z for i in t) * 2 > len(t)
                for m, keep in ((leg, False), (calf, True)):
                    s.add(w, m, v, [t for t in fs if cut(t) == keep], 'soft')
        if 'feet' in parts:
            bare(s, side, foot, k['foot'], claws, faces=int(1500 * faces))


def bare(s, side, mat, f=1.0, claws=None, faces=1500):
    """A foot with toes."""
    q = 1 if side == '.L' else -1
    d = s.j('foot' + side)
    z = lambda h: h * f - (d.z if False else 0)
    c = Clay(.0085 * f, .016 * f)
    g = V((d.x, d.y, 0))
    c.cap(d + V((0, .005, .01)), g + V((0, .035 * f, .036 * f)), .040 * f, .038 * f)
    c.cap(g + V((0, .02 * f, .045 * f)), g + V((q * .008 * f, -.105 * f, .026 * f)), .040 * f, .030 * f, flat=((0, 0, 1), .8))
    c.ball(g + V((q * .010 * f, -.105 * f, .024 * f)), (.052 * f, .040 * f, .024 * f))
    for i in range(5):
        x = (.040 - .020 * i) * q * f * (1 if q > 0 else 1)
        l = (.040, .050, .054, .056, .060)[i]
        r = (.011, .012, .0125, .013, .018)[i] * f
        a, b = g + V((x + q * .008 * f, -.120 * f, .024 * f)), g + V((x * 1.12 + q * .008 * f, -(.120 + l) * f, .016 * f))
        c.cap(a, b, r * 1.05, r, k=.008 * f)
        c.ball(a.lerp(b, .55) + V((0, 0, .006 * f)), r * 1.1, k=.006 * f)
        if claws:
            s.horn('foot' + side, claws, [b + V((0, .006, .004)), b + V((0, -.028 * f, .008 * f)), b + V((0, -.056 * f, -.010 * f))], r * .8, .001, 7, 6)
    c.wrinkle(.002 * f, 26, seed=3)
    c.put(s, 'foot' + side, mat, faces)


def fist(s, side, mat, w=1.0, claws=None, gaunt=0.0, faces=2600):
    """A hand closed around the grip, knuckles and tendons included."""
    q = 1 if side == '.L' else -1
    c, h = s.j('hand' + side), s.j('held' + side)
    X = lambda x, y, z: V((q * x * w, y * w, z * w))
    thin = 1 - .25 * gaunt
    k = Clay(.0052 * w, .012 * w)
    k.cap(c + V((0, 0, .02)), c + X(.004, 0, -.02), .029 * w * thin, .028 * w * thin, flat=((1, 0, 0), .85))
    k.box(c.lerp(h, .55) + X(.016, 0, 0), (.036 * w * thin, .092 * w, max(.06 * w, (c - h).length * .95)), round_=.014 * w, k=.014 * w)
    for i in range(4):
        y = -.036 + i * .0238
        e = (1, 1.10, 1.05, .88)[i]
        pts = [h + X(.022, y, .014), h + X(.034 * e, y, -.022 * e), h + X(.012, y, -.048 * e), h + X(-.018 * e, y, -.040 * e), h + X(-.027 * e, y, -.012)]
        r = .0118 * w * thin
        k.path(pts, [r * 1.10, r * 1.02, r, r * .95, r * .80], k=.004 * w)
        for p in pts[:3]:
            k.ball(p + X(.003, 0, 0), r * 1.28, k=.005 * w)
        k.cap(c + X(.018, y * .6, -.01), h + X(.030, y, .012), .0045 * w, .0055 * w, k=.006 * w)           # tendon
        if claws:
            s.horn('hand' + side, claws, [pts[3], pts[4] + X(-.006, -.002, -.004), pts[4] + X(-.020, -.012, .030)], .0105 * w, .0008, 8, 8)
    pts = [c + X(-.002, -.032, -.018), h + X(-.018, -.056, .036), h + X(-.032, -.050, .006), h + X(-.024, -.032, -.026)]
    k.path(pts, [.018 * w * thin, .0150 * w * thin, .0135 * w * thin, .011 * w * thin], k=.010 * w)
    k.ball(pts[1], .0165 * w * thin, k=.005 * w)
    if claws:
        s.horn('hand' + side, claws, [pts[2], pts[3], pts[3] + X(.008, .012, -.030)], .011 * w, .0008, 8, 6)
    k.wrinkle(.0012 * w, 60 / w, (1, 1, .6), 3)
    k.put(s, 'hand' + side, mat, faces)