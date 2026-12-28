"""Towns are built here as one big block array and written as chunk columns the mod stamps while the world is made.

    x east, z south, y up. A state is 'name' or 'name[key=value,...]' without minecraft:.
"""
import json, math, os, random, struct, sys, zlib
import numpy as np

KEEP, AIR = 0, 1
DIRS = ['north', 'east', 'south', 'west']
STEP = {'north': (0, -1), 'east': (1, 0), 'south': (0, 1), 'west': (-1, 0)}
turn_cache = {}


def split(state):
    if '[' not in state: return state, {}
    n, p = state[:-1].split('[', 1)
    return n, dict(q.split('=') for q in p.split(','))


def join(n, p):
    return n if not p else n + '[' + ','.join(k + '=' + p[k] for k in sorted(p)) + ']'


def turned(state, r):
    """The state after r quarter turns clockwise."""
    if r == 0 or not isinstance(state, str) or '[' not in state: return state
    k = (state, r)
    if k not in turn_cache:
        n, p = split(state)
        if p.get('facing') in STEP: p['facing'] = DIRS[(DIRS.index(p['facing']) + r) % 4]
        if p.get('axis') in ('x', 'z') and r % 2: p['axis'] = 'z' if p['axis'] == 'x' else 'x'
        if 'rotation' in p: p['rotation'] = str((int(p['rotation']) + 4 * r) % 16)
        old = {d: p[d] for d in DIRS if d in p}
        for d, v in old.items(): p[DIRS[(DIRS.index(d) + r) % 4]] = v
        turn_cache[k] = join(n, p)
    return turn_cache[k]


class Town:
    def __init__(self, key, name, sx, sz, y0, y1, sea=None):
        self.key, self.name, self.sx, self.sz, self.y0, self.y1, self.sea = key, name, sx, sz, y0, y1, sea
        self.v = np.zeros((sx, sz, y1 - y0), np.uint16)
        self.names, self.ids = ['keep', 'air'], {'keep': 0, 'air': 1}
        self.things, self.mobs, self.meta = [], [], {}

    def id(self, state):
        if isinstance(state, (int, np.integer)): return int(state)
        i = self.ids.get(state)
        if i is None:
            i = self.ids[state] = len(self.names); self.names.append(state)
        return i

    def set(self, x, y, z, state):
        if 0 <= x < self.sx and 0 <= z < self.sz and self.y0 <= y < self.y1: self.v[x, z, y - self.y0] = self.id(state)

    def get(self, x, y, z):
        return self.names[self.v[x, z, y - self.y0]] if 0 <= x < self.sx and 0 <= z < self.sz and self.y0 <= y < self.y1 else 'air'

    def free(self, x, y, z):
        return 0 <= x < self.sx and 0 <= z < self.sz and self.y0 <= y < self.y1 and self.v[x, z, y - self.y0] <= 1

    def put(self, x, y, z, state):
        """Only into the air."""
        if self.free(x, y, z): self.v[x, z, y - self.y0] = self.id(state)

    def box(self, x0, y0, z0, x1, y1, z1, state):
        x0, x1 = sorted((int(x0), int(x1))); y0, y1 = sorted((int(y0), int(y1))); z0, z1 = sorted((int(z0), int(z1)))
        self.v[max(0, x0):max(0, x1 + 1), max(0, z0):max(0, z1 + 1), max(0, y0 - self.y0):max(0, y1 + 1 - self.y0)] = self.id(state)

    def mix(self, x0, y0, z0, x1, y1, z1, states, rng, weights=None):
        x0, x1 = sorted((int(x0), int(x1))); y0, y1 = sorted((int(y0), int(y1))); z0, z1 = sorted((int(z0), int(z1)))
        x0, z0 = max(0, x0), max(0, z0); y0 = max(self.y0, y0)
        part = self.v[x0:x1 + 1, z0:z1 + 1, y0 - self.y0:y1 + 1 - self.y0]
        if part.size:
            X, Z, Y = np.meshgrid(np.arange(x0, x0 + part.shape[0]), np.arange(z0, z0 + part.shape[1]), np.arange(y0, y0 + part.shape[2]), indexing='ij')
            part[...] = weathered([self.id(q) for q in states], X, Y, Z, weights)

    def disc(self, cx, cz, r, y0, y1, state, hole=-1.0):
        """Every column whose middle lies within r, but not within hole."""
        a, b = max(0, int(cx - r - 1)), min(self.sx, int(cx + r + 2)); c, d = max(0, int(cz - r - 1)), min(self.sz, int(cz + r + 2))
        if a >= b or c >= d: return
        X, Z = np.meshgrid(np.arange(a, b), np.arange(c, d), indexing='ij'); q = np.hypot(X - cx, Z - cz)
        m = (q <= r) & (q > hole); part = self.v[a:b, c:d, max(0, int(y0) - self.y0):max(0, int(y1) + 1 - self.y0)]
        if callable(state):
            for x, z in zip(*np.nonzero(m)):
                for y in range(int(y0), int(y1) + 1): self.set(a + x, y, c + z, state(a + x, y, c + z))
        else: part[m] = self.id(state)

    def thing(self, x, y, z, state, nbt):
        self.set(x, y, z, state); self.things.append([int(x), int(y), int(z), nbt])

    def mob(self, x, y, z, yaw, nbt):
        self.mobs.append([round(float(x), 2), round(float(y), 2), round(float(z), 2), int(yaw), nbt])

    # ---- how blocks join their neighbours -------------------------------------------------------------------------
    def join(self):
        v = self.v; n = len(self.names)
        kind = np.zeros(n, np.uint8); full = np.zeros(n, bool); face = np.full(n, -1, np.int8); half = np.zeros(n, np.int8); glass = np.zeros(n, bool)
        for i, st in enumerate(self.names):
            name, p = split(st)
            if name.endswith('_fence'): kind[i] = 1
            elif name.endswith('_wall') and 'torch' not in name: kind[i] = 2
            elif name.endswith('glass_pane') or name.endswith('_bars'): kind[i] = 3
            elif name.endswith('_stairs'): kind[i] = 4; face[i] = DIRS.index(p.get('facing', 'north')); half[i] = p.get('half') == 'top'
            elif name.endswith('_fence_gate'): kind[i] = 5
            full[i] = solid(st)
        def move(a, d):
            dx, dz = STEP[DIRS[d]]; out = np.zeros_like(a)
            xs, xd = (slice(1, None), slice(0, -1)) if dx > 0 else (slice(0, -1), slice(1, None)) if dx < 0 else (slice(None), slice(None))
            zs, zd = (slice(1, None), slice(0, -1)) if dz > 0 else (slice(0, -1), slice(1, None)) if dz < 0 else (slice(None), slice(None))
            out[xd, zd] = a[xs, zs]; return out
        near = [None] * 4
        where = [np.nonzero(kind[v] == k) for k in range(5)]
        def around(w, d):
            dx, dz = STEP[DIRS[d]]; x, z = w[0] + dx, w[1] + dz
            ok = (x >= 0) & (x < self.sx) & (z >= 0) & (z < self.sz)
            return np.where(ok, v[np.clip(x, 0, self.sx - 1), np.clip(z, 0, self.sz - 1), w[2]], 1)
        new = []
        def rename(w, code, make):
            if not len(w[0]): return
            pair = v[w].astype(np.int64) * 65536 + code; u, back = np.unique(pair, return_inverse=True)
            new.append((w, np.array([self.id(make(self.names[int(q) // 65536], int(q) % 65536)) for q in u], np.uint16)[back.ravel()]))
        for k in (1, 3):
            w = where[k]; code = np.zeros(len(w[0]), np.int64)
            for d in range(4):
                a = around(w, d); ka = kind[a]
                on = full[a] | (ka == k) | ((ka == 5) if k == 1 else (ka == 2))
                code |= on.astype(np.int64) << d
            def make(st, c):
                nme, p = split(st)
                for d in range(4): p[DIRS[d]] = 'true' if c >> d & 1 else 'false'
                return join(nme, p)
            rename(w, code, make)
        w = where[2]; code = np.zeros(len(w[0]), np.int64)
        up = v[w[0], w[1], np.minimum(w[2] + 1, v.shape[2] - 1)]
        for d in range(4):
            a = around(w, d); ka = kind[a]; on = full[a] | (ka == 2) | (ka == 3) | (ka == 5)
            code |= on.astype(np.int64) << d
        code |= (full[up] | (kind[up] == 2)).astype(np.int64) << 4
        code |= ((up > 1) & ~full[up]).astype(np.int64) << 5
        def make(st, c):
            nme, p = split(st); s = [c >> d & 1 for d in range(4)]
            for d in range(4): p[DIRS[d]] = 'none' if not s[d] else 'tall' if c >> 4 & 1 else 'low'
            p['up'] = 'false' if (s in ([1, 0, 1, 0], [0, 1, 0, 1])) and not c >> 5 & 1 else 'true'
            return join(nme, p)
        rename(w, code, make)
        w = where[4]; me = v[w]; f = face[me].astype(np.int64); h = half[me]; shape = np.zeros(len(f), np.int64)
        by = [around(w, d) for d in range(4)]; bf = np.array([face[a] for a in by]); bh = np.array([half[a] for a in by]); i = np.arange(len(f))
        def can(d): return (bf[d, i] < 0) | (bf[d, i] != f) | (bh[d, i] != h)
        back, front = f, (f + 2) % 4
        nf = bf[back, i]; ok = (nf >= 0) & (bh[back, i] == h) & (nf % 2 != f % 2); ok &= can((np.maximum(nf, 0) + 2) % 4)
        shape = np.where(ok, np.where(nf == (f + 3) % 4, 1, 2), 0)
        nf = bf[front, i]; ok = (shape == 0) & (nf >= 0) & (bh[front, i] == h) & (nf % 2 != f % 2); ok &= can(np.maximum(nf, 0))
        shape = np.where(ok, np.where(nf == (f + 3) % 4, 3, 4), shape)
        def make(st, c):
            nme, p = split(st)
            if c: p['shape'] = ['straight', 'outer_left', 'outer_right', 'inner_left', 'inner_right'][c]
            return join(nme, p)
        rename(w, shape, make)
        for w, q in new: v[w] = q

    # ---- writing --------------------------------------------------------------------------------------------------
    def save(self, path):
        used = np.unique(self.v); table = np.zeros(len(self.names), np.uint16); names = ['keep', 'air']
        table[1] = 1
        for i in used:
            if i > 1: table[i] = len(names); names.append(self.names[i])
        v = table[self.v]; H = v.shape[2]
        solid_ = np.array([i > 1 and not soft(n) for i, n in enumerate(names)]); solid_[0] = True
        hard = solid_[v]; top = np.where(hard.any(2), H - 1 - np.argmax(hard[:, :, ::-1], 2), 0) + self.y0
        out = bytearray(b'AFT1'); out += struct.pack('>HHhHhH', self.sx, self.sz, self.y0, H, self.sea if self.sea is not None else -999, len(names))
        for n in names: b = n.encode(); out += struct.pack('>H', len(b)) + b
        for rim in (top[:, 0], top[:, -1], top[0, :], top[-1, :]): out += rim.astype('>i2').tobytes()
        by = {}
        for q in self.things: by.setdefault((q[0] >> 4, q[2] >> 4), [[], []])[0].append(q)
        for q in self.mobs: by.setdefault((int(q[0]) >> 4, int(q[2]) >> 4), [[], []])[1].append(q)
        self.meta['name'] = self.name; b = json.dumps(self.meta, ensure_ascii=False).encode(); out += struct.pack('>I', len(b)) + b
        blobs = []
        for cz in range(self.sz // 16):
            for cx in range(self.sx // 16):
                c = v[cx * 16:cx * 16 + 16, cz * 16:cz * 16 + 16].transpose(1, 0, 2).reshape(256, H)
                raw = bytearray()
                for col in c:
                    cut = np.flatnonzero(np.diff(col)) + 1; start = np.concatenate(([0], cut)); size = np.diff(np.concatenate((start, [H]))); what = col[start]
                    if what[-1] == 1: start, size, what = start[:-1], size[:-1], what[:-1]
                    raw += struct.pack('>H', len(what)) + np.stack((what, size), 1).astype('>u2').tobytes()
                extra = by.get((cx, cz)); e = json.dumps(extra, ensure_ascii=False).encode() if extra else b''
                raw += struct.pack('>I', len(e)) + e
                blobs.append(zlib.compress(bytes(raw), 9))
        for b in blobs: out += struct.pack('>I', len(b))
        for b in blobs: out += b
        os.makedirs(os.path.dirname(path), exist_ok=True); open(path, 'wb').write(out)
        print('TOWN %s %dx%d palette %d, %d things, %d mobs, %.2f MB' % (self.key, self.sx, self.sz, len(names), len(self.things), len(self.mobs), len(out) / 1e6))


_f = None
def weathered(ids, X, Y, Z, weights=None, rough=.22):
    """The same for whole arrays of blocks."""
    weather(('a',), 0, 0, 0); v = _f[0][X % 48, Y % 48, Z % 48] + (_f[1][X % 48, Y % 48, Z % 48] - .5) * 2 * rough; ids = np.array(ids, np.uint16)
    if weights is None: return ids[np.clip((v * len(ids)).astype(int), 0, len(ids) - 1)]
    return ids[np.clip(np.searchsorted(np.cumsum(weights), v), 0, len(ids) - 1)]


def weather(mats, x, y, z, rough=.22):
    """Which of these stones lies here: patches a few blocks wide, from the first of the list to the last."""
    global _f
    if _f is None:
        g = np.random.default_rng(5); n = 48; q = g.random((n // 4,) * 3)
        a = np.arange(n) / 4; i = a.astype(int); t = a - i; t = t * t * (3 - 2 * t); j = (i + 1) % (n // 4)
        q = q[i] * (1 - t)[:, None, None] + q[j] * t[:, None, None]; q = q[:, i] * (1 - t)[None, :, None] + q[:, j] * t[None, :, None]; q = q[:, :, i] * (1 - t)[None, None] + q[:, :, j] * t[None, None]
        q = np.argsort(np.argsort(q.ravel())).reshape(q.shape) / q.size; _f = (q, g.random((n, n, n)))
    v = _f[0][x % 48, y % 48, z % 48] + (_f[1][x % 48, y % 48, z % 48] - .5) * 2 * rough
    return mats[min(len(mats) - 1, max(0, int(v * len(mats))))]


SOFT = ('air', 'water', 'lava', '_leaves', 'vine', 'torch', 'lantern', 'carpet', 'flower', 'grass', 'fern', 'petals', 'poppy', 'dandelion', 'tulip', 'daisy', 'orchid', 'allium', 'bluet', 'cornflower', 'lily', 'bush',
        'rail', 'kelp', 'lilac', 'peony', 'wheat', 'carrots', 'potatoes', 'beetroots', 'sugar_cane', 'cobweb', 'candle', 'sapling', 'campfire', 'chain', 'button', 'lever', 'sign', 'banner', 'potted', 'seagrass', 'pickle', 'litter', 'roots')
def soft(state):
    n = split(state)[0]
    return n == 'light' or n != 'grass_block' and any(q in n for q in SOFT)


PART = ('_stairs', '_slab', '_fence', '_fence_gate', '_wall', '_pane', '_bars', '_door', '_trapdoor', '_bed', '_head', '_skull', '_shelf', '_rod', '_bud', '_cluster', '_egg', '_pot')
NOT = ('keep', 'air', 'barrier', 'chest', 'ender_chest', 'anvil', 'bell', 'lectern', 'brewing_stand', 'enchanting_table', 'grindstone', 'stonecutter', 'hopper', 'cauldron', 'water_cauldron', 'ladder', 'scaffolding', 'cactus', 'bamboo',
       'dirt_path', 'farmland', 'cake', 'conduit', 'dripstone', 'pointed_dripstone', 'composter', 'azalea', 'flowering_azalea', 'snow', 'cocoa', 'end_rod', 'decorated_pot', 'heavy_core', 'flower_pot', 'lightning_rod', 'tripwire_hook')
def solid(state):
    """A full block other blocks hold on to."""
    n = split(state)[0]
    return not (soft(state) or n in NOT or n.endswith(PART) or 'dripleaf' in n or 'glow_lichen' in n)


class Frame:
    """A building's own axes: u along the front, w away from the street, front looks north before turning."""
    def __init__(self, town, x, y, z, r, W, D):
        self.t, self.x, self.y, self.z, self.r, self.W, self.D = town, x, y, z, r % 4, W, D

    def at(self, u, w):
        r = self.r
        if r == 0: return self.x + u, self.z + w
        if r == 1: return self.x + self.D - 1 - w, self.z + u
        if r == 2: return self.x + self.W - 1 - u, self.z + self.D - 1 - w
        return self.x + w, self.z + self.W - 1 - u

    def set(self, u, y, w, state):
        x, z = self.at(u, w); self.t.set(x, self.y + y, z, turned(state, self.r) if isinstance(state, str) else state)

    def put(self, u, y, w, state):
        x, z = self.at(u, w)
        if self.t.free(x, self.y + y, z): self.t.set(x, self.y + y, z, turned(state, self.r))

    def get(self, u, y, w):
        x, z = self.at(u, w); return self.t.get(x, self.y + y, z)

    def free(self, u, y, w):
        x, z = self.at(u, w); return self.t.free(x, self.y + y, z)

    def box(self, u0, y0, w0, u1, y1, w1, state):
        a, b = self.at(u0, w0), self.at(u1, w1)
        self.t.box(a[0], self.y + y0, a[1], b[0], self.y + y1, b[1], turned(state, self.r) if isinstance(state, str) else state)

    def thing(self, u, y, w, state, nbt):
        x, z = self.at(u, w); self.t.thing(x, self.y + y, z, turned(state, self.r), nbt)

    def mob(self, u, y, w, yaw, nbt):
        x, z = self.at(u, w); self.t.mob(x + .5, self.y + y, z + .5, yaw + 90 * self.r, nbt)


def noise(sx, sz, cell, seed):
    """Smooth noise from -1 to 1."""
    g = np.random.default_rng(seed); nx, nz = int(sx / cell) + 3, int(sz / cell) + 3; q = g.uniform(-1, 1, (nx, nz))
    X, Z = np.meshgrid(np.arange(sx) / cell, np.arange(sz) / cell, indexing='ij'); i, j = X.astype(int), Z.astype(int); a, b = X - i, Z - j
    a, b = a * a * (3 - 2 * a), b * b * (3 - 2 * b)
    return (q[i, j] * (1 - a) + q[i + 1, j] * a) * (1 - b) + (q[i, j + 1] * (1 - a) + q[i + 1, j + 1] * a) * b


# ---- a look from above without starting the game ------------------------------------------------------------------
def png(path, rgb):
    h, w = rgb.shape[:2]; raw = np.zeros((h, w * 3 + 1), np.uint8); raw[:, 1:] = rgb.reshape(h, -1)
    def part(t, d): return struct.pack('>I', len(d)) + t + d + struct.pack('>I', zlib.crc32(t + d))
    open(path, 'wb').write(b'\x89PNG\r\n\x1a\n' + part(b'IHDR', struct.pack('>IIBBBBB', w, h, 8, 2, 0, 0, 0)) + part(b'IDAT', zlib.compress(raw.tobytes(), 6)) + part(b'IEND', b''))


def tone(state):
    n = split(state)[0]
    for k, c in (('water', (40, 80, 160)), ('grass_block', (96, 140, 60)), ('leaves', (60, 110, 45)), ('sand', (216, 204, 156)), ('dark_prismarine', (50, 92, 80)), ('prismarine', (98, 160, 150)), ('oxidized', (82, 162, 132)), ('weathered', (108, 153, 110)),
                 ('deepslate', (72, 72, 78)), ('blackstone', (44, 38, 46)), ('red_nether', (70, 8, 10)), ('nether_brick', (46, 24, 28)), ('mud_brick', (138, 104, 80)), ('brick', (122, 122, 122)), ('dark_oak', (66, 43, 21)), ('spruce', (114, 84, 48)), ('mangrove', (118, 54, 48)), ('birch', (192, 175, 121)),
                 ('warped', (43, 104, 99)), ('crimson', (101, 48, 70)), ('quartz', (236, 230, 223)), ('calcite', (224, 224, 220)), ('diorite', (189, 188, 189)), ('andesite', (136, 136, 137)), ('snow', (249, 254, 254)), ('ice', (150, 185, 250)), ('gold', (246, 208, 62)), ('copper', (192, 108, 80)),
                 ('red_', (160, 39, 34)), ('blue_', (53, 57, 157)), ('cyan', (21, 119, 136)), ('white', (232, 236, 236)), ('yellow', (240, 176, 5)), ('orange', (216, 127, 51)), ('green', (94, 124, 22)), ('terracotta', (152, 94, 68)), ('oak', (162, 131, 79)), ('planks', (162, 131, 79)), ('hay', (190, 160, 30)), ('path', (148, 122, 65)), ('dirt', (134, 96, 67)), ('cobble', (127, 127, 127)), ('stone', (125, 125, 125)), ('gravel', (131, 127, 126)), ('glow', (250, 220, 130)), ('lantern', (250, 220, 130)), ('lava', (240, 110, 20)), ('cherry', (226, 178, 172))):
        if k in n: return c
    return (140, 130, 120)


def map_(town, path, cut=None, scale=2):
    v = town.v if cut is None else town.v[:, :, :cut - town.y0]
    full = v > 1; top = v.shape[2] - 1 - np.argmax(full[:, :, ::-1], 2); ids = np.take_along_axis(v, top[:, :, None], 2)[:, :, 0]
    colors = np.array([tone(n) for n in town.names], float); c = colors[ids]; h = top.astype(float)
    lit = 1 + 0.05 * np.clip(h - np.roll(h, 1, 0), -8, 8) + 0.05 * np.clip(h - np.roll(h, 1, 1), -8, 8); c = np.clip(c * lit[:, :, None], 0, 255).astype(np.uint8)
    png(path, np.repeat(np.repeat(c.transpose(1, 0, 2), scale, 0), scale, 1))