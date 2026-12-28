"""Tools for the fields the giants are fought on: islands, colonnades, crystals, bones, colossi, vaults."""
import math, os, random
import numpy as np
from grand import *

S, C, G = 192, 96, 100                                  # size of a plan, its middle, the floor
KEEP_AIR = AIR


def bez(*P, n=60):
    """Points along a curve through space with these handles."""
    P = [np.array(p, float) for p in P]; t = np.linspace(0, 1, n)[:, None]
    while len(P) > 1: P = [a + (b - a) * t if a.ndim == 1 and b.ndim == 1 else a * (1 - t) + b * t for a, b in zip(P, P[1:])]
    return P[0]


class Field:
    def __init__(s, key, name, R, seed, y1=196):
        s.key, s.R, s.seed = key, R, seed; s.T = T = Town(key, name, S, S, 24, y1, None); s.rng = random.Random(seed); s.g = np.random.default_rng(seed)
        s.X, s.Z = np.meshgrid(np.arange(S), np.arange(S), indexing='ij'); s.dx, s.dz = s.X - C, s.Z - C
        s.D = np.hypot(s.dx, s.dz); s.A = np.degrees(np.arctan2(s.dz, s.dx)) % 360; s.half = None
        T.meta.update(area=name, floats=True)

    # ---- filling ---------------------------------------------------------------------------------------------------
    def fill(s, m, a, b, mats, w=None, rough=.22, soft_=False):
        """Every column of the mask from a to b (numbers or maps)."""
        v, y0 = s.T.v, s.T.y0; xs, zs = np.nonzero(m)
        if not len(xs): return
        lo = np.broadcast_to(np.asarray(a), m.shape)[m]; hi = np.broadcast_to(np.asarray(b), m.shape)[m]
        ids = None if isinstance(mats, (str, int)) else [s.T.id(q) for q in mats]; one = s.T.id(mats) if ids is None else 0
        for y in range(max(int(lo.min()), y0), min(int(hi.max()), y0 + v.shape[2] - 1) + 1):
            k = (lo <= y) & (y <= hi)
            if soft_: k &= v[xs, zs, y - y0] <= 1
            if not k.any(): continue
            x, z = xs[k], zs[k]; v[x, z, y - y0] = one if ids is None else weathered(ids, x, np.full(len(x), y), z, w, rough)

    def top(s, m, mats, w=None, y=G, rough=.3): s.fill(m, y, y, mats, w, rough)

    def dots(s, P, mats, w=None, soft_=False):
        """Blocks at these whole coordinates (n, 3: x y z)."""
        P = np.unique(P.astype(int), axis=0); v = s.T.v; y = P[:, 1] - s.T.y0
        ok = (P[:, 0] >= 0) & (P[:, 0] < S) & (P[:, 2] >= 0) & (P[:, 2] < S) & (y >= 0) & (y < v.shape[2]); P, y = P[ok], y[ok]
        if soft_: k = v[P[:, 0], P[:, 2], y] <= 1; P, y = P[k], y[k]
        v[P[:, 0], P[:, 2], y] = s.T.id(mats) if isinstance(mats, (str, int)) else weathered([s.T.id(q) for q in mats], P[:, 0], P[:, 1], P[:, 2], w)

    # ---- shapes ----------------------------------------------------------------------------------------------------
    def tube(s, P, r, mats, w=None, soft_=False):
        """A limb along these points; r is a number or a start and an end."""
        P = np.asarray(P, float); r = np.linspace(*r, len(P)) if isinstance(r, tuple) else np.full(len(P), r) if np.isscalar(r) else np.asarray(r); n = int(math.ceil(r.max())) + 1
        q = np.arange(-n, n + 1); O = np.stack(np.meshgrid(q, q, q, indexing='ij'), -1).reshape(-1, 3); L = np.linalg.norm(O, axis=1); out = []
        for p, k in zip(P, r): out.append(np.round(p) + O[L <= k + .15])
        s.dots(np.concatenate(out), mats, w, soft_)

    def ball(s, x, y, z, r, mats, w=None, flat=1.0, soft_=False, hole=0):
        n = int(r + 1); q = np.arange(-n, n + 1); O = np.stack(np.meshgrid(q, q, q, indexing='ij'), -1).reshape(-1, 3).astype(float); L = np.sqrt(O[:, 0] ** 2 + (O[:, 1] / flat) ** 2 + O[:, 2] ** 2)
        s.dots(np.round(O[(L <= r) & (L >= hole)] + (x, y, z)), mats, w, soft_)

    def shard(s, x, y, z, way, long, r, mats, core=None, blunt=.62, w=None):
        """A six-sided crystal, or with blunt 0 a plain spike, growing along way."""
        a = np.array(way, float); a /= np.linalg.norm(a); e = np.array((x, y, z), float); f = e + a * long; lo, hi = np.floor(np.minimum(e, f) - r - 1).astype(int), np.ceil(np.maximum(e, f) + r + 1).astype(int)
        lo, hi = np.maximum(lo, (0, s.T.y0, 0)), np.minimum(hi, (S - 1, s.T.y1 - 1, S - 1))
        if (hi < lo).any(): return
        P = np.stack(np.meshgrid(*[np.arange(l, h + 1) for l, h in zip(lo, hi)], indexing='ij'), -1).reshape(-1, 3); q = P - e; t = q @ a
        u = np.cross(a, (0, 1, 0) if abs(a[1]) < .9 else (1, 0, 0)); u /= np.linalg.norm(u); v = np.cross(a, u); b, c = q @ u, q @ v
        wide = np.max([np.abs(b * math.cos(k) + c * math.sin(k)) for k in (0, math.pi / 3, 2 * math.pi / 3)], 0) if blunt else np.hypot(b, c)
        f = t / long; lim = r * np.where(f < blunt, .72 + .28 * f / max(blunt, .01), (1 - f) / (1 - blunt)) if blunt else r * np.clip(1 - f, 0, 1) ** .85
        k = (t >= 0) & (t <= long) & (wide <= np.maximum(lim, .45)); s.dots(P[k], mats, w)
        if core: k = (t >= 1) & (f <= .85) & (wide <= lim * .42); s.dots(P[k], core)

    def island(s, R, mats, skin, depth=50, rough=5, w=None, soil=None, low=0):
        """A floating rock; gives the map of its extent."""
        n = noise(S, S, 24, s.seed + 1) * rough + noise(S, S, 9, s.seed + 2) * rough * .4; r = s.D + n; m = r < R; f = np.clip(r / R, 0, 1)
        deep = depth * np.clip(1 - f ** 2.4, 0, 1) ** .75 * (.8 + .35 * noise(S, S, 13, s.seed + 3)) + np.maximum(0, noise(S, S, 5, s.seed + 4) - .45) * 34 * (1 - f)
        s.fill(m, np.round(G - 3 - deep), G - 1 - low, mats, w); s.fill(m, G - 3 - low, G - 1 - low, soil or mats, None if soil else w); s.fill(m, G - low, G - low, skin); return m

    # ---- floors ----------------------------------------------------------------------------------------------------
    def disc(s, r0, r1): return (s.D >= r0) & (s.D < r1)
    def rays(s, n, wide, r0, r1, turn=0):
        m = np.zeros_like(s.D, bool)
        for i in range(n):
            a = math.radians(turn + i * 360 / n); t = s.dx * math.cos(a) + s.dz * math.sin(a); m |= (t >= r0) & (t < r1) & (np.abs(-s.dx * math.sin(a) + s.dz * math.cos(a)) <= wide)
        return m

    def star(s, n, k, r, wide, turn=-90):
        """The lines of a star with n points."""
        m = np.zeros_like(s.D, bool); P = [(math.cos(math.radians(turn + 360 * i / n)) * r, math.sin(math.radians(turn + 360 * i / n)) * r) for i in range(n)]
        for i in range(n): m |= s.stroke(*P[i], *P[(i + k) % n], wide)
        return m

    def stroke(s, x0, z0, x1, z1, wide):
        lx, lz = x1 - x0, z1 - z0; L = lx * lx + lz * lz or 1; t = np.clip(((s.dx - x0) * lx + (s.dz - z0) * lz) / L, 0, 1); return np.hypot(s.dx - x0 - t * lx, s.dz - z0 - t * lz) <= wide

    def sectors(s, n, turn=0): return (((s.A - turn) % 360) // (360 / n)).astype(int)
    def cracks(s, cell, wide, seed=0):
        """Thin winding lines, as in cooling lava or old ice."""
        a = noise(S, S, cell, s.seed + 50 + seed) + .35 * noise(S, S, cell / 2.7, s.seed + 51 + seed); b = noise(S, S, cell, s.seed + 52 + seed) + .35 * noise(S, S, cell / 2.7, s.seed + 53 + seed)
        return (np.abs(a) < wide) | (np.abs(b) < wide * .8)

    def patches(s, share, cell=9, seed=0): q = noise(S, S, cell, s.seed + 70 + seed) + .4 * noise(S, S, 3, s.seed + 71 + seed); return q > np.quantile(q, 1 - share)

    # ---- buildings -------------------------------------------------------------------------------------------------
    def at(s, deg, r): a = math.radians(deg); return C + math.cos(a) * r, C + math.sin(a) * r
    def column(s, x, z, r, h, mats, foot=None, crown=True, y=G, w=None, whole=True):
        T = s.T; d = np.hypot(s.X - x, s.Z - z); foot = foot or mats
        s.fill(d <= r + 1.6, y + 1, y + 1, foot); s.fill(d <= r + .9, y + 2, y + 3, foot); s.fill(d <= r, y + 4, y + h, mats, w)
        if not whole:
            n = noise(S, S, 2.4, s.seed + int(x * 7 + z)); s.fill(d <= r, np.round(y + h + 1), np.round(y + h + 2.5 + n * 3.5), mats, w)
        elif crown: s.fill(d <= r + .8, y + h - 1, y + h, foot); s.fill(d <= r + 1.6, y + h + 1, y + h + 2, foot)

    def arch(s, p, q, y, rise, thick, mats, deep=1.2, w=None, part=1.0, start=0.0):
        """A stone arch from p to q (x, z) springing at y."""
        p, q = np.array(p, float), np.array(q, float); n = int(np.linalg.norm(q - p) * 2.4 + rise * 2.4) + 8; t = np.linspace(start, part, n); X = p + (q - p) * t[:, None]; Y = y + np.sin(np.pi * t) ** .8 * rise; s.tube(np.stack((X[:, 0], Y, X[:, 1]), 1), deep, mats, w)
        for e in range(1, thick): s.tube(np.stack((X[:, 0], Y + e, X[:, 1]), 1), deep, mats, w)

    def ruin_ring(s, r, n, size, h, mats, foot, skip=(90,), gap=9, whole=.6, arches=.6, lift=0, w=None, rise=6):
        """Columns in a circle, some broken, some still joined by arches."""
        spots = []
        for i in range(n):
            deg = i * 360 / n + 180 / n; ok = all(abs((deg - k + 180) % 360 - 180) > gap for k in skip); x, z = s.at(deg, r); w_ = s.rng.random() < whole; k = h if w_ else s.rng.randint(int(h * .25), int(h * .75)); spots.append((x, z, ok and w_))
            if ok: s.column(x, z, size, k, mats, foot, whole=w_, y=G + lift, w=w)
        for i in range(n):
            a, b = spots[i], spots[(i + 1) % n]
            if a[2] and b[2] and s.rng.random() < arches: s.arch(a[:2], b[:2], G + lift + h + 1, rise, 3, mats, size * .62, w)
        return spots

    def tiers(s, r0, n, step, rise, mats, edge=None, w=None, base=0, m=None):
        """Seats of an arena, or the steps of a pit."""
        m = np.ones_like(s.D, bool) if m is None else m; k = np.floor((s.D - r0) / step); a = m & (s.D >= r0) & (k < n); H = G + base + (k + 1) * rise
        s.fill(a, G - 4, H, mats, w)
        if edge: s.fill(a & ((s.D - r0) % step < 1), H, H, edge)
        return a, H

    def ring_wall(s, r0, r1, h, mats, w=None, crenel=None, y=G, m=None):
        a = s.disc(r0, r1) if m is None else s.disc(r0, r1) & m; s.fill(a, y - 4, y + h, mats, w)
        if crenel: k = (s.A * math.pi / 180 * r1 / 3).astype(int) % 2 == 0; s.fill(a & k & (s.D > r1 - 1.6), y + h + 1, y + h + 2, crenel)

    def tower(s, x, z, r, h, mats, roof=None, roof_h=0, y=G, w=None, crown=True, windows=None):
        d = np.hypot(s.X - x, s.Z - z); s.fill(d <= r + 1.2, y - 6, y + 3, mats, w); s.fill(d <= r, y - 6, y + h, mats, w)
        if crown:
            s.fill(d <= r + 1.6, y + h - 1, y + h + 1, mats, w); a = np.degrees(np.arctan2(s.Z - z, s.X - x)) % 360
            s.fill((d <= r + 1.6) & (d > r + .4) & ((a // (360 / max(8, int(r * 2)))).astype(int) % 2 == 0), y + h + 2, y + h + 3, mats, w)
        if windows:
            for q in range(8, h - 4, 9):
                for k in range(4): a = math.radians(45 * (q // 9 % 2) + 90 * k); X, Z = round(x + math.cos(a) * r), round(z + math.sin(a) * r); s.T.box(X, y + q, Z, X, y + q + 3, Z, windows)
        if roof: cone(s.T, round(x), round(z), r + 1.5, y + h + 1, roof_h or int(r * 2.4), roof)

    def cloth(s, x, y, z, deg, wide, long, color, trim='gold_block', mark='white_wool', cut=3):
        """A banner that hangs in the air at x, z and faces along deg."""
        a = math.radians(deg + 90); P = {}
        for u in np.arange(-wide, wide + .1, .5):
            for q in range(long + int(cut * (1 - abs(u) / wide)) + 1):
                m = trim if q == 0 else mark if abs(u) + abs(q - long * .38) * .8 < wide * .55 else trim if abs(u) > wide - .6 else color; P.setdefault(m, []).append((round(x + math.cos(a) * u), y - q, round(z + math.sin(a) * u)))
        for m, q in P.items(): s.dots(np.array(q), m)

    def fire(s, x, z, h, post, soul=False, y=G, wide=1):
        """A fire bowl on a pillar."""
        x, z = round(x), round(z); d = np.maximum(np.abs(s.X - x), np.abs(s.Z - z)); s.fill(d <= wide, y + 1, y + 1, post); s.fill(d <= 0, y + 2, y + h, post); s.fill(d <= wide, y + h + 1, y + h + 1, post); f = ('soul_' if soul else '') + 'campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]'
        for a in range(-wide, wide + 1):
            for b in range(-wide, wide + 1): s.T.set(x + a, y + h + 2, z + b, f)

    def colossus(s, who, x, y, z, yaw, high, stones, plinth=None, wide=0):
        """The likeness of a giant, cut in stone; yaw 0 looks south, 180 north."""
        q = np.load(os.path.join(STATUES, who + '.npz')); P, shade = q['at'], q['shade']; k = high / q['high']; a = math.radians(yaw); c, e = math.cos(a), math.sin(a); p = P * k
        X = np.round(x + p[:, 0] * c - p[:, 2] * e).astype(int); Z = np.round(z + p[:, 0] * e + p[:, 2] * c).astype(int); Y = np.round(y + p[:, 1]).astype(int); T = s.T; ids = [T.id(t) for t in stones]
        key = X.astype(np.int64) * 4000000 + Z * 2000 + Y; u, first, back = np.unique(key, return_index=True, return_inverse=True); mean = np.bincount(back.ravel(), shade) / np.bincount(back.ravel()); n = len(ids)
        lo = np.array([X.min(), Y.min(), Z.min()]) - 3; box = np.zeros((np.ptp(X) + 7, np.ptp(Y) + 7, np.ptp(Z) + 7), np.float32); ix, iy, iz = X[first] - lo[0], Y[first] - lo[1], Z[first] - lo[2]; box[ix, iy, iz] = 1
        for ax in range(3): box = sum(np.roll(box, d, ax) for d in (-2, -1, 0, 1, 2)) / 5
        deep = box[ix, iy, iz]; mean = np.clip(mean * 1.25 - .18 - (deep - np.median(deep)) * 1.6, 0, 1); pick_ = np.clip((mean * n + np.random.default_rng(1).normal(0, .16, len(mean))).astype(int), 0, n - 1)
        X, Y, Z = X[first], Y[first], Z[first]; ok = (X >= 0) & (X < S) & (Z >= 0) & (Z < S) & (Y >= T.y0) & (Y < T.y1)
        if plinth:
            r = wide or max(np.ptp(X), np.ptp(Z)) * .34; d = np.hypot(s.X - x, s.Z - z); h = y - G; s.fill(d <= r + 2, G - 3, G + max(1, h // 3), plinth); s.fill(d <= r + 1, G, G + max(1, h * 2 // 3), plinth); s.fill(d <= r, G, y - 1, plinth); s.fill((d <= r + .7) & (d > r - .7), y - 1, y - 1, plinth[-1:])
        T.v[X[ok], Z[ok], Y[ok] - T.y0] = np.array(ids, np.uint16)[pick_[ok]]

    def sword(s, x, z, h, lean=(0, 0), blade='iron_block', guard='polished_blackstone', grip='dark_oak_planks', y=G, turn=0):
        """A giant's sword driven into the ground."""
        up = np.array((lean[0], 1, lean[1]), float); up /= np.linalg.norm(up); a = math.radians(turn); side = np.array((math.cos(a), 0, math.sin(a))); base = np.array((x, y - 3, z), float); w = max(1.2, h * .055); t = np.arange(0, h * .74 + 3, .45); P = []
        for k in np.arange(-w, w + .1, .45): P.append(base + up * t[:, None] + side * k)
        s.dots(np.round(np.concatenate(P)), blade if isinstance(blade, list) else [blade, blade, 'light_gray_concrete']); m = base + up * (h * .74 + 3); g_ = np.arange(-w * 3.1, w * 3.1 + .1, .4)[:, None]; s.tube(m + side * g_, .9, guard); s.tube(m + up * np.arange(0, h * .2, .4)[:, None], .8, grip); s.ball(*(m + up * h * .22), 1.5, guard)

    def bigtree(s, x, z, h, trunk, wood, leaf, spread=12, limbs=7, y=G, r=3.2, blob=6, flat=.6, droop=0, gaps=.16):
        """An old tree with limbs of its own."""
        g = s.g; bend = g.uniform(-3, 3, 2); top = np.array((x + bend[0], y + h, z + bend[1])); base = np.array((x, y - 2, z)); mid = (base + top) / 2 + (g.uniform(-3, 3), 0, g.uniform(-3, 3)); P = bez(base, mid, top, n=int(h * 1.6)); s.tube(P, (r, r * .42), trunk)
        for i in range(5): a = i * 1.26 + g.uniform(-.3, .3); s.tube(bez((x, y + 3, z), (x + math.cos(a) * r * 1.4, y + 2, z + math.sin(a) * r * 1.4), (x + math.cos(a) * r * 2.8, y - 1, z + math.sin(a) * r * 2.8), n=14), (r * .55, .7), trunk)
        ends = [(top, blob)]
        for i in range(limbs):
            a = i * 2.4 + g.uniform(-.4, .4); k = g.uniform(.45, .95); p = P[int(k * (len(P) - 1))]; e = p + (math.cos(a) * spread * g.uniform(.6, 1), h * g.uniform(.08, .28) - droop, math.sin(a) * spread * g.uniform(.6, 1)); s.tube(bez(p, (p + e) / 2 + (0, h * .1, 0), e, n=26), (r * .42, .7), wood); ends.append((e, blob * g.uniform(.65, 1)))
        for e, b in ends:
            if leaf is None: continue
            n = int(b + 1); q = np.arange(-n, n + 1); O = np.stack(np.meshgrid(q, q, q, indexing='ij'), -1).reshape(-1, 3).astype(float); L = np.sqrt(O[:, 0] ** 2 + (O[:, 1] / flat) ** 2 + O[:, 2] ** 2); k = (L <= b) & (g.random(len(O)) > gaps * (.3 + L / b)); s.dots(np.round(O[k] + e), leaf, soft_=True)
        return [e for e, _ in ends]

    def rubble(s, r0, r1, n, mats, big=2.6, skip=16):
        for _ in range(n):
            deg = s.rng.uniform(0, 360)
            if abs((deg - 90 + 180) % 360 - 180) < skip: continue
            x, z = s.at(deg, s.rng.uniform(r0, r1)); s.ball(x, G + .4, z, s.rng.uniform(1, big), mats, flat=s.rng.uniform(.5, .9))

    def drum(s, x, z, deg, long, r, mats):
        """A column lying on the ground."""
        a = math.radians(deg); s.tube(np.array([(x + math.cos(a) * t, G + r * .8, z + math.sin(a) * t) for t in np.arange(0, long, .5)]), r, mats)

    def floating(s, n, r0, r1, y0, y1, mats, skin, size=(3, 8)):
        """Pieces of the land that broke away."""
        for _ in range(n):
            x, z = s.at(s.rng.uniform(0, 360), s.rng.uniform(r0, r1)); y, r = s.rng.uniform(y0, y1), s.rng.uniform(*size)
            for q in range(int(r * 1.8)): k = r * (1 - q / (r * 1.8)) ** .7; s.fill(np.hypot(s.X - x, s.Z - z) + noise(S, S, 4, s.seed + 90) * 1.2 <= k, round(y) - q, round(y) - q, skin if q == 0 else mats)

    # ---- the way in, light and the end -----------------------------------------------------------------------------
    def portal(s, mats, light, r=None, wide=7, h=17):
        """The gateway people come out of, in the south."""
        z = C + (r or s.R) + 1; T = s.T
        for e in (-1, 1): x = C + e * (wide + 2.5); m = (np.abs(s.X - x) <= 2.6) & (np.abs(s.Z - z - 2) <= 2.6); s.fill(m, G - 3, G + h, mats); s.fill((np.abs(s.X - x) <= 3.4) & (np.abs(s.Z - z - 2) <= 3.4), G - 3, G + 2, mats); s.fill((np.abs(s.X - x) <= 3.4) & (np.abs(s.Z - z - 2) <= 3.4), G + h + 1, G + h + 2, mats); T.set(round(x), G + h + 3, z + 2, light); T.set(round(x - e * 3), G + 6, z, light)
        m = np.abs(s.X - C) <= wide + 1
        for x in range(C - wide, C + wide + 1):
            top = G + h - 2 - int((abs(x - C) / (wide + .5)) ** 2 * 6); s.fill((s.X == x) & (np.abs(s.Z - z - 2) <= 1.6), top, G + h, mats)
        s.fill(m & (np.abs(s.Z - z - 2) <= 2.6), G + h + 1, G + h + 2, mats); s.fill((np.abs(s.X - C) <= 3) & (np.abs(s.Z - z - 2) <= 2.6), G + h + 3, G + h + 4, mats); T.box(C - 1, G + h + 5, z + 1, C + 1, G + h + 6, z + 3, light)

    def glow(s, level=12, step=4, high=6, r=None):
        """Unseen light over the floor, so that nobody fights in the dark."""
        for x in range(C - 60, C + 61, step):
            for z in range(C - 60, C + 61, step):
                if s.inside()[x, z]: s.T.put(x, G + high, z, 'light[level=%d,waterlogged=false]' % level)

    def inside(s, more=0):
        if s.half: return (np.abs(s.dx) <= s.half[0] + more) & (np.abs(s.dz) <= s.half[1] + more)
        return s.D <= s.R + more

    def finish(s, out, fence=True, clear=34):
        T = s.T; m = s.inside(); v = T.v; i = G + 1 - T.y0; low = v[:, :, i:i + clear]
        # nothing may stand on the floor itself except plants and light
        names = np.array([n.startswith(('light[', 'pink_petals', 'short_grass', 'fern', 'snow[')) or n in ('keep', 'air') for n in T.names]); q = low[m]; q[~names[q]] = AIR; low[m] = q
        f = v[:, :, G - T.y0]; holes = m & ((f <= 1) | np.array([soft(n) for n in T.names])[f]); f[holes] = T.id('stone')
        if fence:
            e = s.inside(1.6) & ~s.inside(.2)
            for y in range(G + 1, G + 46): p = v[:, :, y - T.y0]; p[e & (p <= 1)] = T.id('barrier')
        z = C + (s.half[1] if s.half else s.R)
        T.meta.update(spawn=[C, G + 1, z - 9, 180], gate=[C, G + 1, z - 3], middle=[C, G + 1, C], reach=[int(math.hypot(*s.half)) if s.half else s.R], ground=G)
        T.join(); T.save(os.path.join(out, s.key + '.town')); print('   floor %d blocks' % m.sum())


STATUES = ''
