"""The other towns, each with a face of its own. python villages.py <key> <out folder> [preview.png] [statue folder]"""
import os, sys; sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import time
from grand import *
from afar import *


class Land:
    """A piece of country with its own ground, ways and lots."""
    def __init__(s, key, name, area, S, G, y0, y1, seed, skin, amp=2.5, calm=60, under='stone', soil='dirt'):
        s.T = T = Town(key, name, S, S, y0, y1, None); s.S, s.G = S, G; s.rng = random.Random(seed); s.X, s.Z = np.meshgrid(np.arange(S), np.arange(S), indexing='ij')
        d = np.hypot(s.X - S / 2, s.Z - S / 2); w = np.clip((d - calm) / 30, 0, 1); s.H = (G + np.round(noise(S, S, 28, seed) * amp * w)).astype(int); s.d = d
        s.road = np.zeros((S, S), bool); s.block = np.zeros((S, S), bool); s.water = np.zeros((S, S), bool)
        top = weathered([T.id(q) for q in skin], s.X, s.H, s.Z, rough=.3); so, un = T.id(soil), T.id(under)
        for i in range(T.v.shape[2]):
            y = i + y0
            if y < G - 24 and y0 > 20: continue
            T.v[:, :, i] = np.where(y > s.H, AIR, np.where(y == s.H, top, np.where(y > s.H - 4, so, un)))
        T.meta.update(area=area, ground=G)

    def near(s, x, z, r): return np.hypot(s.X - x, s.Z - z) < r
    def claim(s, x, z, r): s.block |= s.near(x, z, r)
    def way(s, pts, w, mats, level=True):
        """A road through these points."""
        P = []; pts = [np.array(p, float) for p in pts]; Q = [pts[0]] + pts + [pts[-1]]
        for i in range(1, len(Q) - 2):
            for t in np.linspace(0, 1, 40): a, b, c, d = Q[i - 1:i + 3]; P.append(.5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t ** 3))
        m = np.zeros_like(s.road)
        for x, z in P: m |= s.near(x, z, w)
        m &= ~s.water; ids = [s.T.id(q) for q in mats]
        for x, z in zip(*np.nonzero(m & ~s.road)): s.T.v[x, z, s.H[x, z] - s.T.y0] = weathered(ids, x, s.H[x, z], z, rough=.4)
        s.road |= m; s.block |= m
    def plaza(s, x, z, r, rings, y=None):
        y = y or s.G; s.level(x - r, z - r, x + r, z + r, y, round_=r + 2); s.T.disc(x, z, r, y, y, lambda a, b, c: rings[int(math.hypot(a - x, c - z) / 2.6) % len(rings)]); s.road |= s.near(x, z, r); s.block |= s.near(x, z, r)
    def level(s, x0, z0, x1, z1, y, round_=None):
        for x in range(max(0, x0), min(s.S, x1 + 1)):
            for z in range(max(0, z0), min(s.S, z1 + 1)):
                if round_ and math.hypot(x - (x0 + x1) / 2, z - (z0 + z1) / 2) > round_: continue
                h = s.H[x, z]; t = s.T.get(x, h, z)
                for q in range(h, y + 1): s.T.set(x, q, z, t)
                for q in range(y + 1, h + 1): s.T.set(x, q, z, AIR)
                s.T.set(x, y, z, t); s.H[x, z] = y
    def dil(s, m, n):
        m = m.copy()
        for _ in range(n): q = m.copy(); q[1:] |= m[:-1]; q[:-1] |= m[1:]; q[:, 1:] |= m[:, :-1]; q[:, :-1] |= m[:, 1:]; m = q
        return m
    def pack(s, sizes, n, make, reach=2, ok=None, gap=1):
        """Houses along the ways; make builds one at (x, z, y, turn, W, D)."""
        S = s.S; near = s.dil(s.road, reach) & ~s.block; near = near & ok if ok is not None else near; spots = [(int(a), int(b)) for a, b in zip(*np.nonzero(near))]; s.rng.shuffle(spots); done = 0
        for x, z in spots:
            if done >= n: break
            if s.block[x, z]: continue
            way = next((q for q, (a, b) in enumerate(((0, -1), (1, 0), (0, 1), (-1, 0))) if any(0 <= x + a * d < S and 0 <= z + b * d < S and s.road[x + a * d, z + b * d] for d in range(1, reach + 2))), None)
            if way is None: continue
            for W, D in sizes:
                wx, wz = (W, D) if way % 2 == 0 else (D, W); x0 = x - W // 2 if way % 2 == 0 else x - D + 1 if way == 1 else x; z0 = z - W // 2 if way % 2 else z if way == 0 else z - D + 1
                if x0 < 5 or z0 < 5 or x0 + wx > S - 5 or z0 + wz > S - 5 or s.block[x0:x0 + wx, z0:z0 + wz].any() or (s.block & ~s.road)[x0 - gap:x0 + wx + gap, z0 - gap:z0 + wz + gap].any(): continue
                h = s.H[x0:x0 + wx, z0:z0 + wz]
                if h.max() - h.min() > 2: continue
                y = int(np.median(h)); s.level(x0, z0, x0 + wx - 1, z0 + wz - 1, y); make(x0, z0, y, way, W, D); s.block[x0 - gap:x0 + wx + gap, z0 - gap:z0 + wz + gap] = True; done += 1; break
        print('  %d houses' % done); return done
    def scatter(s, share, make, room=2, ok=None):
        m = ~s.block & ~s.road & ~s.water; m = m & ok if ok is not None else m; spots = [(int(a), int(b)) for a, b in zip(*np.nonzero(m))]; s.rng.shuffle(spots)
        for x, z in spots:
            if s.rng.random() > share or not (room <= x < s.S - room and room <= z < s.S - room) or not s.T.free(x, s.H[x, z] + 1, z): continue
            if room and s.block[x - room:x + room + 1, z - room:z + room + 1].any(): continue
            make(x, int(s.H[x, z]), z)
            if room: s.block[x - room + 1:x + room, z - room + 1:z + room] = True
    def lamps(s, every=23, kind=None, color='white', pattern='star', **k):
        if kind:
            for x, z in zip(*np.nonzero(s.dil(s.road, 1) & ~s.road & ~s.block)):
                y = int(s.H[x, z]); along = 'x' if s.road[x, min(s.S - 1, z + 1)] or s.road[x, z - 1] else 'z'; p, q = (1, 0) if along == 'x' else (0, 1)
                if (x * 5 + z * 11) % every == 0 and y and all(s.T.free(x + e * p, y + h, z + e * q) for e in (-1, 0, 1) for h in range(1, 7)): post(s.T, x, y, z, s.rng, kind, along, color, pattern); s.block[x, z] = True
            return
        for x, z in zip(*np.nonzero(s.dil(s.road, 1) & ~s.road & ~s.block)):
            if (x * 5 + z * 11) % every == 0 and s.T.free(x, s.H[x, z] + 1, z) and s.T.free(x, s.H[x, z] + 5, z): lamp(s.T, x, int(s.H[x, z]), z, s.rng, **k); s.block[x, z] = True
    def stone(s, x, z, y=None, yaw=180, dz=8): s.T.meta.update(stone=[x, (y or s.G) + 1, z], spawn=[x, (y or s.G) + 1, z + dz, yaw]); s.claim(x, z, 7)
    def finish(s): x, y, z = s.T.meta['stone']; plinth(s.T, x, y, z)


def pyramid(T, x0, z0, x1, z1, y, m, trim, eave=2, rise=99, lift=True, tip='gold_block', gap=1):
    """A hipped roof with wide eaves; the corners sweep up."""
    a, b, c, d = x0 - eave, z0 - eave, x1 + eave, z1 + eave; full, st, q = whole(m), stairs(m), 0
    while a <= c and b <= d and q < rise:
        flat = q < eave; yy = y + (q // 2 if flat else q - eave // 2)
        for x in range(a, c + 1):
            for z in range(b, d + 1):
                e = x in (a, c) or z in (b, d)
                if not e:
                    if not flat: T.set(x, yy, z, AIR)
                    continue
                corner = x in (a, c) and z in (b, d); f = 'east' if x == a else 'west' if x == c else 'south' if z == b else 'north'
                T.set(x, yy, z, (f'{slab(m)}[type={"bottom" if q % 2 == 0 else "top"}]' if flat else f'{st}[facing={f},half=bottom]') if not corner else (trim if not flat else f'{slab(m)}[type=top]'))
                if not flat: T.put(x, yy - 1, z, full)
        if q == 0 and lift:
            for x, z in ((a, b), (a, d), (c, b), (c, d)): T.set(x, yy + 1, z, slab(m)); T.set(x, yy, z, full); T.put(x + (-1 if x == a else 1), yy + 1, z + (-1 if z == b else 1), slab(m)); T.put(x, yy - 1, z, 'lantern[hanging=true]')
        a += 1; b += 1; c -= 1; d -= 1; q += 1
    top = y + q - eave // 2
    if tip and q < rise: X, Z = (x0 + x1) // 2, (z0 + z1) // 2; T.set(X, top - 1, Z, full); T.set(X, top, Z, tip)
    return top


# ---- 1 the fortress in the snow ------------------------------------------------------------------------------------
def frost(st):
    s = Land('frost', '프로스트헬름', '설원의 요새', 192, 70, 40, 180, 21, ['snow_block', 'snow_block', 'grass_block[snowy=true]', 'snow_block', 'snow_block'], 3, 74); T, rng, C = s.T, s.rng, 96
    # the glacier behind the hall
    for k in range(13):
        a = rng.uniform(-1, 1); x, z = int(C + a * 52 + rng.uniform(-6, 6)), int(20 + abs(a) * 14 + rng.uniform(-6, 5)); h = int((70 if k == 0 else rng.uniform(22, 52)) * (1 - abs(a) * .45)); r = h * .13 + 2; lx, lz = rng.uniform(-.2, .2), rng.uniform(-.1, .25)
        if k == 0: x, z, h, r = C, 18, 84, 12
        for q in range(-6, h):
            w = r * (1 - max(0, q) / h) ** .8 * (1 + .12 * math.sin(q * .7 + k)); T.disc(x + lx * q, z + lz * q, w, 70 + q, 70 + q, lambda i, y, j: weather(['packed_ice', 'packed_ice', 'blue_ice', 'blue_ice', 'packed_ice', 'snow_block'], i, y, j))
            if q > 3 and w > 3 and q % 3 == 0: T.disc(x + lx * q, z + lz * q, max(1, w * .4), 70 + q, 70 + q, 'sea_lantern')
        s.claim(x, z, r + 2)
    # ring wall of logs on a stone foot
    ring = (np.abs(s.d - 82) < 1.6) & ~((np.abs(s.X - C) < 7) & (s.Z > C)) & (s.Z > 34)
    for x, z in zip(*np.nonzero(ring)):
        h = s.H[x, z]; T.box(x, h - 2, z, x, h + 3, z, weather(['cobblestone', 'stone', 'cobbled_deepslate'], x, h, z)); tall = 9 + (x * 7 + z * 3) % 3; T.box(x, h + 4, z, x, h + tall, z, 'spruce_log[axis=y]' if (x + z) % 3 else 'stripped_spruce_log[axis=y]')
    s.block |= np.abs(s.d - 82) < 4
    walk = (np.abs(s.d - 79.4) < 1.3) & (s.Z > 36) & ~((np.abs(s.X - C) < 7) & (s.Z > C))
    for x, z in zip(*np.nonzero(walk)): T.set(x, 77, z, 'spruce_planks'); (x + z) % 6 == 0 and T.box(x, s.H[x, z] + 1, z, x, 76, z, 'spruce_fence')
    for deg in (-10, 20, 48, 132, 160, 190):
        a = math.radians(deg); x, z = int(C + math.cos(a) * 82), int(C + math.sin(a) * 82); s.claim(x, z, 8)
        for i in (-4, 4):
            for j in (-4, 4): T.box(x + i, s.H[x, z] - 3, z + j, x + i, 88, z + j, 'spruce_log[axis=y]')
        T.box(x - 4, 77, z - 4, x + 4, 77, z + 4, 'spruce_planks'); T.box(x - 5, 88, z - 5, x + 5, 88, z + 5, 'dark_oak_planks'); T.box(x - 3, 89, z - 3, x + 3, 91, z + 3, AIR)
        for i in range(-5, 6):
            for j in (-5, 5): T.set(x + i, 89, z + j, 'dark_oak_fence'); T.set(x + j, 89, z + i, 'dark_oak_fence')
        for i in (-4, 4):
            for j in (-4, 4): T.box(x + i, 89, z + j, x + i, 92, z + j, 'spruce_log[axis=y]')
        pyramid(T, x - 4, z - 4, x + 4, z + 4, 93, 'spruce', 'dark_oak_planks', 1, lift=False, tip='campfire[lit=true]'); T.set(x, 89, z, 'campfire[lit=true]'); [T.set(x + 3, q, z + 4, 'ladder[facing=north]') for q in range(71, 89)]
    # the gate: two tusks that nearly touch
    for sd in (-1, 1):
        for q in range(0, 34):
            t = q / 33; x = C + sd * (13 - 9.5 * t ** 2.2 + 3 * math.sin(t * 3)); w = 2.6 * (1 - t) + .6; T.disc(x, 178 + 3 * math.sin(t * 2.6), w, 70 + q, 70 + q, 'bone_block[axis=y]')
        T.disc(C + sd * 14, 178, 5, 68, 74, lambda i, y, j: weather(['cobbled_deepslate', 'cobblestone', 'stone'], i, y, j)); hang(T, C + sd * 9, 84, 181, 'x', 3, 9, 'light_blue')
    s.claim(C - 14, 178, 8); s.claim(C + 14, 178, 8)
    # ways, the square, the great hall
    wm = ['cobblestone', 'cobblestone', 'cobblestone', 'stone', 'andesite', 'gravel']; s.block |= s.near(C, 52, 27)
    s.way([(C, 190), (C, 150), (C, 104)], 4, wm); s.way([(C, 108), (136, 104), (160, 90), (160, 62)], 2.6, wm); s.way([(C, 108), (56, 104), (32, 90), (32, 62)], 2.6, wm); s.way([(C, 146), (132, 144), (156, 122), (160, 92)], 2.4, wm); s.way([(C, 146), (60, 144), (36, 122), (32, 92)], 2.4, wm); s.way([(56, 104), (58, 124), (60, 144)], 2, wm)
    s.plaza(C, 104, 17, ['polished_deepslate', 'cobbled_deepslate', 'polished_andesite', 'packed_ice']); s.stone(C, 104)
    for k in range(8):
        a = k * math.pi / 4 + math.pi / 8; x, z = round(C + math.cos(a) * 14), round(104 + math.sin(a) * 14); T.box(x, 71, z, x, 73, z, 'polished_deepslate_wall'); T.set(x, 74, z, 'soul_campfire[lit=true]')
    hall(T, C, 34, 74, 70, 15, rng, s)
    # the frozen lake with its longships
    lx, lz = 146, 136
    lake = s.near(lx, lz, 0)
    norse = style(wall=['spruce_planks', 'stripped_spruce_log[axis=x]', 'spruce_planks'], post='dark_oak_log', trim='dark_oak', roof=['spruce', 'dark_oak'], base=['cobblestone', 'stone', 'cobbled_deepslate', 'andesite'], steep=1, stone=.1, light='lantern', chimney='cobblestone', glass='yellow_stained_glass_pane')
    inside = s.d < 76; s.pack([(11, 15), (13, 11)], 9, lambda x, z, y, r, W, D: home(T, x, z, y, r, W, D, 2, LOOKS['frost'], rng, rng.choice(['inn', 'smith', 'shop', None]), sign=rng.choice([None, None, '여관', '대장간', '모피점'])), ok=inside); s.pack([(9, 11), (9, 9)], 26, lambda x, z, y, r, W, D: home(T, x, z, y, r, W, D, rng.choice([1, 2, 2]), LOOKS['frost'], rng), ok=inside); s.pack([(11, 9), (9, 9), (9, 7)], 16, lambda x, z, y, r, W, D: home(T, x, z, y, r, W, D, rng.choice([1, 1, 2]), LOOKS['frost'], rng), 9, inside)
    for x, z in ((60, 86), (132, 86), (70, 128), (122, 128)):
        if not s.block[x, z]: T.box(x - 1, 71, z, x + 1, 71, z, 'spruce_log[axis=x]'); T.set(x, 72, z, 'campfire[lit=true]')
    BLOOM[:] = ['spruce_leaves']
    def hides(x, y, z, d, flat): a, b = LINE[d]; return flat(x, z, x + 4 * a, z + 4 * b, 5) and (rack(T, x, y, z, 'x' if a else 'z', rng) or True)
    def sledge(x, y, z, d, flat): return flat(x, z - 1, x + 2, z + 1) and (sled(T, x, y, z, rng) or True)
    def rune(x, y, z, d, flat): return flat(x - 2, z - 2, x + 2, z + 2, 6) and (runestone(T, x, y, z, rng) or True)
    s.lamps(17, 'frost', 'light_blue', 'wolf'); edges(T, s.road, s.H, ['cobbled_deepslate', 'cobblestone', 'stone'], s.near(C, 104, 18)); strings(T, s.road & inside, s.H, rng, 26, 6, ('light', 'light', 'flag'), 'lantern', ('light_blue', 'white', 'red'))
    props(T, s.road, s.H, s.block, rng, 150, ['crates', 'logs', 'logs', 'cart', 'barrel', 'bench', 'bush', hides, hides, sledge, sledge, rune], 'spruce', 3, region=inside)
    s.scatter(.03, lambda x, y, z: pine(T, x, y, z, rng.randint(9, 17), rng, True), 3, s.d > 87); s.scatter(.006, lambda x, y, z: pine(T, x, y, z, rng.randint(7, 11), rng, True), 3, inside); s.scatter(.3, lambda x, y, z: T.set(x, y + 1, z, 'snow[layers=%d]' % rng.choice([1, 1, 2, 3])), 0)
    # old snow on every roof
    snow = noise(s.S, s.S, 9, 4)
    for x in range(s.S):
        for z in range(s.S):
            col = T.v[x, z]; k = np.flatnonzero(col > 1)
            if not len(k): continue
            y = int(k[-1]) + T.y0; n = T.get(x, y, z)
            if y > s.H[x, z] + 3 and snow[x, z] > -.2 and 'waterlogged=true' not in n:
                if n.startswith(('spruce_stairs', 'dark_oak_stairs')): T.set(x, y, z, n.replace('spruce_stairs', 'smooth_quartz_stairs').replace('dark_oak_stairs', 'smooth_quartz_stairs'))
                if n.startswith(('spruce_stairs', 'dark_oak_stairs')) and T.get(x, y - 1, z).startswith(('spruce_planks', 'dark_oak_planks', 'spruce_stairs', 'dark_oak_stairs')): T.set(x, y - 1, z, 'snow_block')
                elif n.startswith(('spruce_planks', 'dark_oak_planks', 'stripped_spruce_log')) or n.startswith(('spruce_slab', 'dark_oak_slab')) and 'type=top' in n: T.put(x, y + 1, z, 'snow[layers=%d]' % rng.choice([2, 3, 4]))
    folk(s, 'snow', [('장로 할바르', 'cleric'), ('모피 상인 잉그리드', 'leatherworker'), ('대장장이 토르발', 'weaponsmith'), ('사냥꾼 레이프', 'fletcher')], C, 104, 16)
    return s


def hall(T, cx, z0, z1, y, half, rng, s):
    """A mead hall under three roofs, one above the other, with dragons on the gables."""
    s.level(cx - half - 3, z0 - 3, cx + half + 3, z1 + 6, y); stone = ['cobbled_deepslate', 'cobblestone', 'stone', 'andesite']
    T.mix(cx - half - 1, y + 1, z0 - 1, cx + half + 1, y + 2, z1 + 1, stone, None); T.box(cx - half, y + 2, z0, cx + half, y + 2, z1, 'spruce_planks')
    for x in range(cx - half, cx + half + 1):
        for z in range(z0, z1 + 1):
            e = x in (cx - half, cx + half) or z in (z0, z1); post = (x - cx) % 5 == 0 if z in (z0, z1) else (z - z0) % 5 == 0
            for q in range(3, 13): T.set(x, y + q, z, ('dark_oak_log[axis=y]' if post else 'yellow_stained_glass_pane' if q in (6, 7, 8) and ((x - cx) % 5 in (2, 3) if z in (z0, z1) else (z - z0) % 5 in (2, 3)) else 'spruce_planks' if q > 4 else weather(stone, x, y + q, z)) if e else AIR)
    def tier(h, w, a, b, ov):
        l = w + ov; q = 0
        while l >= 0:
            for z in range(a - ov, b + ov + 1):
                for sd in (-1, 1):
                    x = cx + sd * l; T.set(x, h + q, z, 'spruce_planks'); T.set(x, h + q + 1, z, 'spruce_stairs[facing=%s,half=bottom]' % ('west' if sd > 0 else 'east'))
                if z in (a, b):
                    for x in range(cx - l + 1, cx + l): T.set(x, h + q, z, 'dark_oak_planks' if (q // 2) % 2 else 'spruce_planks'); T.set(x, h + q + 1, z, 'dark_oak_planks')
                elif a < z < b:
                    for x in range(cx - l + 1, cx + l): T.set(x, h + q, z, AIR); T.set(x, h + q + 1, z, AIR)
            q += 2; l -= 1
        return h + q
    for z in range(z0, z1 + 1):
        for sd in (-1, 1):
            X, d = cx + sd * (half + 1), 'east' if sd > 0 else 'west'; back = 'west' if sd > 0 else 'east'
            if (z - z0) % 5 == 0: T.box(X, y + 1, z, X, y + 10, z, 'spruce_log[axis=y]'); T.set(X, y + 11, z, 'dark_oak_stairs[facing=%s,half=top]' % back); T.box(X + sd, y + 1, z, X + sd, y + 3, z, 'cobbled_deepslate'); T.set(X + sd, y + 4, z, 'cobbled_deepslate_stairs[facing=%s,half=bottom]' % back); T.set(X + sd, y + 9, z, 'lantern[hanging=true]'); T.set(X + sd, y + 10, z, 'spruce_stairs[facing=%s,half=top]' % back)
            else: T.put(X, y + 3, z, 'spruce_stairs[facing=%s,half=bottom]' % back); T.put(X, y + 5, z, 'dark_oak_slab[type=top]'); T.put(X, y + 9, z, 'dark_oak_stairs[facing=%s,half=top]' % back)
            if (z - z0) % 10 == 4: flag(T, X, y + 8, z, d, rng.choice(['red', 'light_blue', 'white']), 'wolf')
    top = tier(y + 12, half, z0, z1, 2); m = (z0 + z1) // 2
    a, b = z0 + 8, z1 - 8; T.box(cx - 7, top - 14, a, cx + 7, top - 3, b, 'dark_oak_planks'); T.box(cx - 6, y + 12, a + 1, cx + 6, top - 3, b - 1, AIR)
    for z in range(a + 2, b - 1, 4): [T.box(cx + sd * 7, top - 8, z, cx + sd * 7, top - 6, z, 'yellow_stained_glass') for sd in (-1, 1)]
    t2 = tier(top - 2, 7, a, b, 2); round_ = tier(t2 - 2, 3, m - 5, m + 5, 1)
    for z, sd in ((z0 - 2, -1), (z1 + 2, 1)):
        for k in range(9): T.box(cx, top - 1 + k, z + sd * (k // 2), cx, top + k, z + sd * (k // 2), 'dark_oak_log[axis=y]')
        for k in range(5): T.box(cx - 1, top + 7, z + sd * (4 + k), cx + 1, top + 9 - (k > 2), z + sd * (4 + k), 'stripped_dark_oak_log[axis=z]')
        T.set(cx - 1, top + 9, z + sd * 5, 'sea_lantern'); T.set(cx + 1, top + 9, z + sd * 5, 'sea_lantern'); T.set(cx, top + 10, z + sd * 4, 'gold_block')
    for x in range(-2, 3):
        for q in range(3, 9 - abs(x)): T.set(cx + x, y + q, z1, AIR)
    for q in range(1, 4): T.box(cx - 4, y + 3 - q, z1 + q, cx + 4, y + 3 - q, z1 + q, 'spruce_stairs[facing=north,half=bottom]'); T.box(cx - 4, y, z1 + q, cx + 4, y + 2 - q, z1 + q, 'cobblestone')
    for sd in (-1, 1): T.box(cx + sd * 5, y + 1, z1 + 4, cx + sd * 5, y + 12, z1 + 4, 'dark_oak_log[axis=y]'); hang(T, cx + sd * 9, y + 14, z1 + 1, 'x', 3, 9, 'red'); T.set(cx + sd * 5, y + 13, z1 + 4, 'campfire[lit=true]')
    # the long fire, tables, a throne, antlers of light
    for z in range(z0 + 10, z1 - 6): T.set(cx, y + 2, z, 'cobbled_deepslate'); z % 3 == 0 and T.set(cx, y + 3, z, 'campfire[lit=true]')
    for sd in (-1, 1):
        for z in range(z0 + 9, z1 - 5): T.set(cx + sd * 6, y + 3, z, 'spruce_slab[type=top]'); T.set(cx + sd * 8, y + 3, z, 'dark_oak_stairs[facing=%s,half=bottom]' % ('east' if sd > 0 else 'west')); T.set(cx + sd * 4, y + 3, z, 'dark_oak_stairs[facing=%s,half=bottom]' % ('west' if sd > 0 else 'east')); z % 4 == 0 and T.set(cx + sd * 6, y + 4, z, rng.choice(['candle[candles=3,lit=true]', 'cake', 'lantern']))
        for z in range(z0 + 5, z1 - 2, 10): T.box(cx + sd * 11, y + 3, z, cx + sd * 11, y + 14, z, 'dark_oak_log[axis=y]')
    T.box(cx - 4, y + 3, z0 + 1, cx + 4, y + 3, z0 + 5, 'polished_deepslate'); T.box(cx - 1, y + 4, z0 + 2, cx + 1, y + 8, z0 + 2, 'dark_oak_planks'); T.set(cx, y + 4, z0 + 3, 'dark_oak_stairs[facing=north,half=bottom]'); T.set(cx, y + 9, z0 + 2, 'gold_block')
    for z in range(z0 + 8, z1 - 4, 8):
        for x in (-6, 0, 6): T.put(cx + x, y + 12, z, 'light[level=13]')


# ---- 2 the elves' great trees --------------------------------------------------------------------------------------
def giant(T, x, z, y, r, h, crown, rng, wood='oak', leaf='oak_leaves'):
    bark = wood + '_wood'
    for q in range(-4, h):
        t = max(0, q) / h; w = r * (1 - .5 * t) + r * .9 * max(0, 1 - q / 9) ** 2; cx, cz = x + 2.4 * math.sin(q / 17), z + 2.4 * math.cos(q / 13) - 2.4
        T.disc(cx, cz, w * .8, y + q, y + q, bark)
        for k in range(7): a = k * .9 + q * .035; T.disc(cx + math.cos(a) * w * .74, cz + math.sin(a) * w * .74, max(1, w * .30), y + q, y + q, bark if k % 3 else 'stripped_' + wood + '_wood' if q % 11 == 5 else bark)
    for k in range(9):
        a = k * .7 + .2
        for d in range(int(r), int(r * 2.9)): T.disc(x + math.cos(a + d * .02) * d, z + math.sin(a + d * .02) * d, max(.8, 3.2 - d * 1.1 / r), y - 2, y + int(max(0, (2.9 * r - d) * .28)), bark)
    lv = leaf + '[persistent=true,distance=1]'
    for k in range(13):
        a = k * 2.4; d = crown * (.35 + .6 * ((k * 7) % 13) / 13); up = h - 6 + (1 - d / crown) * crown * .55 + rng.uniform(-4, 4)
        for i in range(int(d)): t = i / d; T.disc(x + math.cos(a) * i, z + math.sin(a) * i, 2.2 * (1 - t) + .8, int(y + h * .72 + (up - h * .72) * t), int(y + h * .72 + (up - h * .72) * t) + 1, bark)
        blob(T, int(x + math.cos(a) * d), int(y + up), int(z + math.sin(a) * d), crown * rng.uniform(.34, .46), lv, rng, .55, .05)
    blob(T, x, int(y + h + crown * .42), z, crown * .55, lv, rng, .6, .05)


def sylva(st):
    s = Land('sylva', '실바렌', '거목의 숲마을', 176, 70, 44, 230, 33, ['moss_block', 'grass_block', 'moss_block', 'podzol', 'grass_block', 'grass_block'], 3, 40); T, rng = s.T, s.rng
    trees = [(88, 72, 8.5, 96, 40, [22, 42, 62]), (38, 118, 5.5, 66, 27, [24, 42]), (140, 116, 6, 72, 29, [22, 42]), (132, 40, 5, 60, 25, [28]), (40, 42, 5, 58, 24, [28])]
    for x, z, r, h, c, _ in trees: giant(T, x, z, 70, r, h, c, rng, 'dark_oak' if r < 5.5 else 'oak', 'azalea_leaves' if r < 5.5 else 'oak_leaves'); s.claim(x, z, r * 2.4)
    plank = ['spruce_planks', 'stripped_oak_wood', 'spruce_planks', 'oak_planks']; decks = {}
    def deck(x, z, y, inner, outer):
        T.disc(x, z, outer, y, y, lambda a, b, c: plank[int(math.hypot(a - x, c - z)) % 4], inner); T.disc(x, z, outer + .4, y + 1, y + 1, 'oak_fence', outer - .8); T.disc(x, z, outer - .8, y + 1, y + 5, AIR, inner + .3); T.disc(x, z, outer - 1, y - 1, y - 1, 'stripped_oak_wood', outer - 2.2)
        for k in range(8):
            a = k * math.pi / 4
            for d in range(int(outer - inner) + 1): T.set(round(x + math.cos(a) * (outer - 1 - d)), y - 2 - int(d * .8), round(z + math.sin(a) * (outer - 1 - d)), 'oak_wood')
            X, Z = round(x + math.cos(a) * (outer - .2)), round(z + math.sin(a) * (outer - .2)); T.box(X, y + 1, Z, X, y + 3, Z, 'stripped_oak_log[axis=y]'); T.set(X, y + 4, Z, 'pearlescent_froglight' if k % 2 else 'verdant_froglight')
    def hut(x, z, y, r, way):
        """A round house with a hood of leaves and copper."""
        T.disc(x, z, r, y, y, 'oak_planks'); T.disc(x, z, r, y + 1, y + 4, lambda a, b, c: 'stripped_birch_wood' if (a + c) % 3 else 'birch_planks', r - 1.2); T.disc(x, z, r - 1.2, y + 1, y + 5, AIR)
        for k in range(8): a = k * math.pi / 4 + .4; T.set(round(x + math.cos(a) * (r - .4)), y + 2, round(z + math.sin(a) * (r - .4)), 'yellow_stained_glass_pane')
        cone(T, x, z, r + 1.6, y + 5, int(r * 1.9), rng.choice(['waxed_oxidized_cut_copper', 'waxed_weathered_cut_copper', 'warped']), 'verdant_froglight', .8)
        dx, dz = way
        for q in (1, 2): [T.set(round(x + dx * d), y + q, round(z + dz * d), AIR) for d in np.arange(r - 1.6, r + 1.2, .5)]
        for k in range(16):
            a = k * math.pi / 8; X, Z = round(x + math.cos(a) * (r + .75)), round(z + math.sin(a) * (r + .75)); gate = math.cos(a) * dx + math.sin(a) * dz > .8
            if not gate and T.free(X, y + 1, Z): T.set(X, y + 1, Z, rng.choice(['flowering_azalea_leaves', 'azalea_leaves', 'azalea_leaves', 'oak_leaves']) + LEAF) if k % 2 else T.set(X, y + 1, Z, rng.choice(['barrel[facing=up]', 'decorated_pot[facing=north]', 'potted_flowering_azalea_bush']))
            if k % 2 == 0 and T.free(X, y + 4, Z) and not T.free(X, y + 5, Z): T.set(X, y + 4, Z, 'waxed_oxidized_copper_lantern[hanging=true]')
        T.set(x, y + 4, z, 'lantern'); T.set(x - 1, y + 1, z, 'crafting_table'); T.set(x + 1, y + 1, z + 1, 'barrel[facing=up]'); T.set(x + 1, y + 1, z - 1, rng.choice(POTS)); T.set(x, y + 4, z, 'pearlescent_froglight')
    for i, (x, z, r, h, c, ys) in enumerate(trees):
        for j, up in enumerate(ys):
            out = r + (13 if i == 0 else 10); y = 70 + up; deck(x, z, y, r * .72, out); decks[i, j] = (x, z, y, out)
            for k in range(4 if i == 0 else 2):
                a = k * math.tau / (4 if i == 0 else 2) + j * .8 + i; hut(round(x + math.cos(a) * (out - 4)), round(z + math.sin(a) * (out - 4)), y, 4, (math.cos(a + 1.57), math.sin(a + 1.57)))
            for k in range(26):
                # things to sit on and look after, and lights under the boards
                a = rng.random() * math.tau; X, Z = round(x + math.cos(a) * (out - 2.2)), round(z + math.sin(a) * (out - 2.2))
                if T.free(X, y + 1, Z) and T.free(X, y + 2, Z) and not T.free(X, y, Z) and k < 15: T.set(X, y + 1, Z, rng.choice(['potted_fern', 'potted_flowering_azalea_bush', 'barrel[facing=up]', 'flowering_azalea_leaves' + LEAF, 'azalea_leaves' + LEAF, 'beehive[facing=north]', 'decorated_pot[facing=north]', 'composter', 'oak_stairs[facing=north,half=bottom]', 'fletching_table']))
                a = k * math.tau / 26; X, Z = round(x + math.cos(a) * (out - 1.4)), round(z + math.sin(a) * (out - 1.4)); n = rng.randint(1, 5)
                if k % 2 and not T.free(X, y - 1, Z) and all(T.free(X, y - 2 - q, Z) for q in range(n + 1)): [T.set(X, y - 2 - q, Z, 'iron_chain[axis=y]') for q in range(n)]; T.set(X, y - 2 - n, Z, 'waxed_oxidized_copper_lantern[hanging=true]')
        # a winding stair from the roots to the highest deck
        q, a = 0, i * 1.1
        while q < ys[-1]:
            w = r * (1 - .5 * q / h) + r * .9 * max(0, 1 - q / 9) ** 2 + 1.2
            for e in np.arange(0, 3.2, .5): X, Z = round(x + math.cos(a) * (w + e)), round(z + math.sin(a) * (w + e)); T.set(X, 70 + int(q), Z, 'spruce_slab[type=%s]' % ('top' if q % 1 >= .5 else 'bottom')); [T.set(X, 70 + int(q) + f, Z, AIR) for f in (1, 2, 3)]
            X, Z = round(x + math.cos(a) * (w + 3.3)), round(z + math.sin(a) * (w + 3.3)); T.put(X, 71 + int(q), Z, 'oak_fence')
            q += .5; a += 1.0 / (w + 2)
    def bridge(p, q):
        (x0, z0, y0, r0), (x1, z1, y1, r1) = decks[p], decks[q]; d = math.hypot(x1 - x0, z1 - z0); ux, uz = (x1 - x0) / d, (z1 - z0) / d; a, b = r0 - .5, d - r1 + .5; n = int((b - a) * 2)
        for i in range(n + 1):
            t = i / n; k = a + (b - a) * t; y = y0 + (y1 - y0) * t - math.sin(t * math.pi) * (b - a) * .10
            for e in (-1, 0, 1): T.set(round(x0 + ux * k - uz * e), int(y), round(z0 + uz * k + ux * e), 'spruce_slab[type=%s]' % ('top' if y % 1 > .5 else 'bottom')); [T.set(round(x0 + ux * k - uz * e), int(y) + f, round(z0 + uz * k + ux * e), AIR) for f in (1, 2, 3) if 'fence' in T.get(round(x0 + ux * k - uz * e), int(y) + f, round(z0 + uz * k + ux * e))]
            for e in (-2, 2): X, Z = round(x0 + ux * k - uz * e), round(z0 + uz * k + ux * e); T.put(X, int(y) + 1, Z, 'oak_fence'); T.put(X, int(y), Z, 'spruce_slab[type=top]'); i % 14 == 7 and T.put(X, int(y) + 2, Z, 'lantern')
    for p, q in (((0, 0), (1, 0)), ((0, 0), (2, 0)), ((0, 1), (1, 1)), ((0, 1), (2, 1)), ((0, 0), (3, 0)), ((0, 0), (4, 0))): bridge(p, q)
    # ground: spring, clearing with the stone, mushrooms, vines of light
    wm = ['moss_block', 'dirt_path', 'gravel', 'dirt_path', 'mossy_cobblestone']; C = 88
    s.plaza(C, 132, 13, ['mossy_stone_bricks', 'moss_block', 'stone_bricks', 'polished_tuff']); s.stone(C, 132); s.way([(C, 175), (C, 146)], 2.6, wm); s.way([(C, 132), (96, 112), (90, 96)], 2.4, wm); s.way([(C, 132), (62, 132), (46, 126)], 2.2, wm); s.way([(C, 132), (116, 130), (132, 124)], 2.2, wm); s.way([(96, 112), (120, 84), (130, 52)], 2, wm); s.way([(82, 108), (56, 84), (44, 54)], 2, wm)
    for k in range(9):
        a = k * math.tau / 9; x, z = round(C + math.cos(a) * 12), round(132 + math.sin(a) * 12)
        if abs(x - C) > 3: T.box(x, 71, z, x, 74, z, 'mossy_stone_brick_wall'); T.set(x, 75, z, 'verdant_froglight')
    pond = s.near(64, 100, 9 + 0) & ~s.road
    for x, z in zip(*np.nonzero(pond & ~s.block)): h = s.H[x, z]; T.set(x, h, z, 'water'); T.set(x, h - 1, z, 'water'); T.set(x, h - 2, z, 'clay'); s.water[x, z] = True; rng.random() < .12 and T.set(x, h + 1, z, 'lily_pad')
    elf = style(wall=['stripped_birch_wood', 'birch_planks', 'calcite'], post='oak_log', trim='oak', roof=['waxed_oxidized_cut_copper', 'warped', 'waxed_weathered_cut_copper'], base=['mossy_cobblestone', 'mossy_stone_bricks', 'tuff_bricks'], wood='oak', floor='oak_planks', door='oak', steep=.8, stone=.1, light='lantern', chimney='mossy_stone_bricks')
    s.pack([(9, 11), (9, 9), (11, 9)], 15, lambda x, z, y, r, W, D: home(T, x, z, y, r, W, D, rng.choice([1, 2, 2]), LOOKS['sylva'], rng, sign=rng.choice([None, None, None, '약초방', '활 공방'])))
    FLOWERS[:] = ['lily_of_the_valley', 'blue_orchid', 'azure_bluet', 'allium', 'fern', 'white_tulip']; BLOOM[:] = ['flowering_azalea_leaves', 'azalea_leaves', 'oak_leaves']
    def glow(x, y, z, d, flat): T.set(x, y + 1, z, 'firefly_bush'); return True
    def hive(x, y, z, d, flat): return flat(x, z, x, z) and (T.set(x, y + 1, z, 'oak_fence'), T.set(x, y + 2, z, 'beehive[facing=%s]' % d)) is not None
    s.lamps(19, 'elf', 'green', 'leaf'); edges(T, s.road, s.H, ['mossy_cobblestone', 'moss_block', 'mossy_stone_bricks'], s.near(C, 132, 14)); strings(T, s.road, s.H, rng, 14, 6, ('light',), 'waxed_oxidized_copper_lantern')
    props(T, s.road, s.H, s.block, rng, 120, ['bench', 'bed', 'bed', 'bush', 'bush', 'logs', 'crates', 'barrel', glow, glow, hive], 'oak', 3)
    def mushroom(x, y, z):
        h = rng.randint(5, 10); r = rng.uniform(2.4, 4.2); m = rng.choice(['red_mushroom_block', 'brown_mushroom_block', 'warped_wart_block']); T.box(x, y + 1, z, x, y + h, z, 'mushroom_stem')
        for q in range(3): T.disc(x, z, r * (1 - q * .28), y + h + q, y + h + q, m, r * (1 - q * .28) - 1.6 if q == 0 else -1)
        T.set(x, y + h - 1, z, 'shroomlight')
    s.scatter(.004, mushroom, 4); s.scatter(.004, lambda x, y, z: tree(T, x, y, z, rng.randint(7, 12), rng.uniform(3, 4), rng, rng.choice(['oak', 'birch', 'dark_oak'])), 3); s.scatter(.35, lambda x, y, z: T.set(x, y + 1, z, rng.choice(['fern', 'short_grass', 'moss_carpet', 'azalea', 'lily_of_the_valley', 'blue_orchid', 'flowering_azalea', 'fern', 'short_grass'])), 0)
    for x in range(4, s.S - 4):
        for z in range(4, s.S - 4):
            if rng.random() < .022:
                y = next((q for q in range(120, 190) if 'leaves' in T.get(x, q, z) and T.free(x, q - 1, z)), None)
                if y: n = rng.randint(3, 13); [T.put(x, y - 1 - q, z, 'cave_vines_plant[berries=%s]' % ('true' if q % 3 == 1 else 'false') if q < n - 1 else 'cave_vines[age=25,berries=true]') for q in range(n)]
    folk(s, 'jungle', [('숲지기 엘라리엔', 'cleric'), ('활 장인 시리온', 'fletcher'), ('약초사 네리엘', 'librarian'), ('버섯 상인 핀', 'mason')], C, 132, 11)
    return s


# ---- 3 the oasis ---------------------------------------------------------------------------------------------------
def palm(T, x, y, z, h, rng):
    a = rng.random() * 6.28; X = Z = 0
    for q in range(1, h + 1): X, Z = math.cos(a) * (q / h) ** 2 * h * .28, math.sin(a) * (q / h) ** 2 * h * .28; T.set(round(x + X), y + q, round(z + Z), 'jungle_wood' if q % 3 else 'stripped_jungle_wood')
    X, Z = round(x + X), round(z + Z); T.set(X, y + h + 1, Z, 'jungle_leaves[persistent=true,distance=1]')
    for k in range(8):
        b = k * math.pi / 4; n = 5 if k % 2 else 4
        for d in range(1, n + 1): T.put(round(X + math.cos(b) * d), y + h + 1 - (d * d) // 8, round(Z + math.sin(b) * d), 'jungle_leaves[persistent=true,distance=1]')


def zahra(st):
    s = Land('zahra', '자하라', '사막의 오아시스 도시', 192, 68, 40, 170, 45, ['sand', 'sand', 'sand', 'smooth_sandstone', 'sand'], 4, 88, 'sandstone', 'sandstone'); T, rng, C = s.T, s.rng, 96
    sand = ['cut_sandstone', 'smooth_sandstone', 'smooth_sandstone', 'sandstone', 'smooth_sandstone']; white = ['smooth_sandstone', 'white_terracotta', 'calcite', 'white_terracotta']
    ring = np.abs(s.d - 84) < 2.6; gate = (np.abs(s.X - C) < 6) & (s.Z > C)
    for x, z in zip(*np.nonzero(ring)):
        e = s.d[x, z] - 84; a = int(math.degrees(math.atan2(z - C, x - C)) * 1.46); h = 82
        for y in range(s.H[x, z] - 3, h + 1):
            if gate[x, z] and y < 78 - abs(x - C) ** 2 // 6 and y > 68: T.set(x, y, z, AIR); continue
            T.set(x, y, z, 'orange_terracotta' if y == 79 and abs(e) > 1.6 else 'chiseled_sandstone' if y == 80 and abs(e) > 1.6 else weather(sand, x, y, z))
        if abs(e) > 1.6: T.set(x, h + 1, z, 'smooth_sandstone' if a % 3 else 'sandstone_wall'); a % 3 == 0 and T.set(x, h + 2, z, 'smooth_sandstone_slab')
    s.block |= np.abs(s.d - 84) < 5
    for deg in range(0, 360, 30):
        a = math.radians(deg + 15); x, z = int(C + math.cos(a) * 84), int(C + math.sin(a) * 84); round_tower(T, x, z, 5, 66, 24, sand, rng, 'smooth_sandstone', 0, step=6); s.claim(x, z, 8); T.set(x, 92, z, 'campfire[lit=true]')
    for sd in (-1, 1): round_tower(T, C + sd * 13, 179, 7, 66, 34, white, rng, 'waxed_oxidized_cut_copper', 12, step=7); s.claim(C + sd * 13, 179, 10); hang(T, C + sd * 13, 92, 187, 'x', 5, 16, 'orange')
    # water in the middle of it all
    lake = ((s.X - 128) / 30.) ** 2 + ((s.Z - 104) / 22.) ** 2 + noise(192, 192, 14, 3) * .25
    for x, z in zip(*np.nonzero(lake < 1)):
        k = int(min(5, (1 - lake[x, z]) * 7)); [T.set(x, y, z, 'water') for y in range(67 - k, 68)]; T.set(x, 68, z, AIR); T.set(x, 66 - k, z, 'sand' if k < 3 else 'clay'); s.water[x, z] = True; k < 2 and rng.random() < .08 and T.set(x, 68, z, 'lily_pad')
    shore = (lake >= 1) & (lake < 1.7) & (s.d < 80)
    for x, z in zip(*np.nonzero(shore)): T.set(x, 68, z, rng.choice(['grass_block', 'grass_block', 'moss_block', 'sand'])); rng.random() < .35 and T.set(x, 69, z, rng.choice(['short_grass', 'fern', 'azalea', 'pink_tulip', 'short_dry_grass']))
    s.block |= lake < 1.12
    # the palace of the sun
    py = 68; s.level(C - 44, 18, C + 24, 66, py); s.block[C - 46:C + 27, 14:70] = True; px, pz = C - 10, 42
    T.box(px - 32, py, pz - 22, px + 32, py + 2, pz + 22, 'smooth_sandstone'); T.box(px - 33, py + 3, pz - 23, px + 33, py + 3, pz + 23, 'cut_sandstone')
    for x in (px - 24, px + 24):
        T.mix(x - 8, py + 4, pz - 14, x + 8, py + 17, pz + 14, white, None); T.box(x - 7, py + 4, pz - 13, x + 7, py + 16, pz + 13, AIR); T.box(x - 9, py + 18, pz - 15, x + 9, py + 18, pz + 15, 'cut_sandstone')
        for i in range(-9, 10, 2): [T.set(x + i, py + 19, pz + j, 'smooth_sandstone_slab') for j in (-15, 15)]
        for i in range(-12, 13, 6):
            for sd in (-1, 1): lancet(T, x + sd * 8, py + 6, pz + i, 1, 7, 'z', 'cyan_stained_glass', 'orange_terracotta')
        for i in (-4, 0, 4): lancet(T, x + i, py + 6, pz + 14, 1, 7, 'x', 'cyan_stained_glass', 'orange_terracotta')
        [T.put(x + i, py + 9, pz + j, 'light[level=14]') for i in (-3, 3) for j in (-8, 0, 8)]
    dome(T, px, pz, 15, py + 3, 'waxed_oxidized_cut_copper', rng, 20, ('smooth_sandstone', 'white_terracotta', 'smooth_sandstone'), columns=16)
    for a in range(-4, 5):
        for q in range(1, arch_top(a, 4, 13) + 1): [T.set(px + a, py + 3 + q, z, AIR) for z in range(pz + 12, pz + 20)]
    for q in range(3): T.box(px - 7, py + 3 - q, pz + 23 + q, px + 7, py + 3 - q, pz + 23 + q, 'smooth_sandstone_stairs[facing=north,half=bottom]')
    for i in (-32, 32):
        for j in (-22, 22): round_tower(T, px + i, pz + j, 3.4, py + 1, 44, white, rng, 'waxed_oxidized_cut_copper', 9, step=11)
    if st and os.path.exists(st + '/setra.npz'): statue(T, st + '/setra.npz', 148, 69, 50, 0, 46, ['orange_terracotta', 'cut_sandstone', 'sandstone', 'smooth_sandstone', 'smooth_sandstone', 'white_terracotta'], rng); T.disc(148, 50, 13, 66, 68, 'cut_sandstone'); s.claim(148, 50, 17)
    wm = ['smooth_sandstone', 'smooth_sandstone', 'cut_sandstone', 'sandstone', 'smooth_sandstone']
    s.way([(C, 190), (C, 160), (92, 140), (88, 110), (86, 68)], 4, wm); s.way([(92, 140), (60, 146), (36, 124), (30, 92), (36, 62)], 2.8, wm); s.way([(92, 140), (130, 146), (158, 132), (168, 104), (164, 74)], 2.8, wm); s.way([(88, 110), (60, 108), (32, 100)], 2.6, wm); s.way([(60, 146), (62, 108), (56, 80)], 2.2, wm); s.way([(36, 124), (62, 126), (84, 124)], 1.8, wm); s.way([(100, 158), (128, 164), (142, 142)], 1.8, wm); s.way([(60, 146), (74, 164), (92, 160)], 1.8, wm); s.way([(32, 84), (58, 88), (88, 92)], 1.8, wm)
    s.plaza(92, 136, 15, ['cut_sandstone', 'smooth_sandstone', 'orange_terracotta', 'smooth_sandstone', 'cyan_terracotta']); s.stone(92, 136)
    for k in range(10):
        a = k * math.tau / 10 + .31; x, z = round(92 + math.cos(a) * 13.5), round(136 + math.sin(a) * 13.5); T.box(x, 69, z, x, 72, z, 'sandstone_wall'); T.set(x, 73, z, 'lantern')
    for i in range(7):
        for sd in (-1, 1):
            x, z = (80 if sd < 0 else 95), 74 + i * 6
            if not s.block[x - 1 if sd < 0 else x + 3, z + 2] or True: booth(T, x - 4 if sd < 0 else x + 1, 68, z, 1 if sd < 0 else 3, rng, ['orange', 'red', 'cyan', 'yellow', 'purple', 'magenta'], ('spice', 'cloth', 'pots', 'fruit', 'metal', 'books', 'spice')[(i * 2 + (sd > 0)) % 7], 'acacia'); s.block[x - 6:x + 7, z - 1:z + 6] = True
    for i in range(8):
        z = 73 + i * 6; c = rng.choice(['orange', 'red', 'cyan', 'yellow', 'purple', 'lime'])
        for x in range(79, 97): y = 77 - int(2.4 * math.sin((x - 79) / 17 * math.pi)); T.put(x, y, z, c + '_wool'); T.put(x, y, z + 1, ('white' if x % 2 else c) + '_wool')
        for x in (79, 96): T.box(x, 69, z, x, 77, z, 'stripped_acacia_log[axis=y]')
    des = style(wall=['smooth_sandstone', 'white_terracotta', 'orange_terracotta', 'yellow_terracotta', 'smooth_sandstone'], post='stripped_acacia_log', trim='acacia', base=['cut_sandstone', 'smooth_sandstone', 'sandstone'], floor='acacia_planks', wood='acacia', door='acacia', stone=.65, flat='smooth_sandstone', chimney='cut_sandstone', glass='cyan_stained_glass_pane', shutters=True)
    inside = s.d < 78; mk = lambda x, z, y, r, W, D: adobe(T, x, z, y, r, W, D, rng.choice([1, 2, 2, 3]), LOOKS['zahra'], rng, sign=rng.choice([None, None, None, '향신료', '양탄자', '찻집', '보석상']))
    s.pack([(11, 11), (13, 11)], 16, mk, ok=inside); s.pack([(9, 9), (11, 9), (9, 7)], 50, mk, ok=inside); s.pack([(11, 11), (11, 9), (9, 9), (9, 7), (7, 7)], 40, mk, 11, inside & (lake > 1.75), 0)
    BLOOM[:] = ['azalea_leaves', 'jungle_leaves']; FLOWERS[:] = ['orange_tulip', 'red_tulip', 'pink_tulip', 'short_dry_grass', 'dandelion', 'allium']
    def urns(x, y, z, d, flat): a, b = LINE[d]; return flat(x, z, x + a, z + b) and [T.set(x + a * i, y + 1, z + b * i, rng.choice(['decorated_pot[facing=north]', 'decorated_pot[facing=east]', 'terracotta', 'potted_cactus', 'red_terracotta'])) for i in (0, 1)] is not None
    def rest(x, y, z, d, flat):
        # a rug with cushions under a cloth on four poles
        p, q = STEP[d]; x0, x1 = sorted((x, x - 4 * p if p else x + 4)); z0, z1 = sorted((z, z - 4 * q if q else z + 4)); c = rng.choice(['red', 'orange', 'cyan', 'purple', 'magenta', 'yellow'])
        if not flat(x0, z0, x1, z1, 5): return False
        for i in range(x0, x1 + 1):
            for j in range(z0, z1 + 1):
                e = (i in (x0, x1)) + (j in (z0, z1)); T.set(i, y + 4, j, (c if (i + j) % 2 or e == 0 else 'white') + '_wool'); e == 2 and T.box(i, y + 1, j, i, y + 3, j, 'acacia_fence'); e < 2 and T.set(i, y + 1, j, (c if e else 'white') + '_carpet')
        X, Z = (x0 + x1) // 2, (z0 + z1) // 2; T.set(X, y + 1, Z, 'acacia_slab[type=bottom]'); T.set(X, y + 3, Z, 'lantern[hanging=true]'); T.set(X + 1, y + 1, Z, c + '_wool'); T.set(X, y + 1, Z - 1, 'white_wool'); return True
    def date(x, y, z, d, flat): return flat(x - 1, z - 1, x + 1, z + 1, 9) and (palm(T, x, y, z, rng.randint(7, 11), rng), [T.put(x + i, y + 1, z + j, 'azalea' if i * j else 'short_dry_grass') for i in (-1, 0, 1) for j in (-1, 0, 1)]) is not None
    s.lamps(23, 'sand', 'orange', 'sun'); edges(T, s.road, s.H, ['cut_sandstone', 'chiseled_sandstone', 'cut_sandstone'], s.near(92, 136, 16)); strings(T, s.road & inside, s.H, rng, 34, 7, ('light', 'flag', 'flag', 'wash'), 'lantern', ('orange', 'red', 'yellow', 'cyan', 'magenta'))
    props(T, s.road, s.H, s.block, rng, 170, ['crates', 'cart', 'bench', 'bed', urns, urns, urns, rest, rest, rest, date, date], 'acacia', 3, region=inside & (lake > 1.2))
    s.scatter(.05, lambda x, y, z: palm(T, x, 68, z, rng.randint(8, 14), rng), 3, (lake > 1.12) & (lake < 2) & inside); s.scatter(.004, lambda x, y, z: palm(T, x, y, z, rng.randint(7, 11), rng), 3, inside)
    s.scatter(.012, lambda x, y, z: T.box(x, y + 1, z, x, y + rng.randint(1, 3), z, 'cactus') if s.d[x, z] > 90 and T.get(x, y, z) == 'sand' else T.set(x, y + 1, z, 'dead_bush'), 1)
    folk(s, 'desert', [('술탄의 집사 라시드', 'cleric'), ('향신료 상인 야스민', 'farmer'), ('보석상 카림', 'toolsmith'), ('지도 장인 나디아', 'cartographer')], 92, 136, 13)
    return s


# ---- 4 the island in the sky ---------------------------------------------------------------------------------------
def aeria(st):
    S = 192; T = Town('aeria', '아에리아', S, S, 120, 306, None); T.v[:] = 0; rng = random.Random(57); G = 190; T.meta.update(area='구름 위의 하늘섬', ground=0, floats=True); X, Z = np.meshgrid(np.arange(S), np.arange(S), indexing='ij'); n1, n2 = noise(S, S, 22, 57), noise(S, S, 9, 58)
    s = Land.__new__(Land); s.T, s.S, s.G, s.rng, s.X, s.Z = T, S, G, rng, X, Z; s.H = np.full((S, S), 0); s.road, s.block, s.water = (np.zeros((S, S), bool) for _ in range(3)); s.block[:] = True; s.d = np.hypot(X - 96, Z - 96)
    def island(cx, cz, r, y, deep):
        d = np.hypot(X - cx, Z - cz) / (r * (1 + .10 * n1 + .05 * n2)); m = d < 1
        for x, z in zip(*np.nonzero(m)):
            k = d[x, z]; low = int(y - 3 - deep * max(0, 1 - k * k) ** 1.3 * (1 + .35 * n1[x, z]) - 7 * max(0, n2[x, z]) * (1 - k)); low = max(121, low)
            for q in range(low, y): T.set(x, q, z, weather(['calcite', 'stone', 'andesite', 'stone', 'tuff', 'amethyst_block'], x, q, z) if q < y - 3 else 'dirt')
            T.set(x, y, z, 'grass_block' if n2[x, z] < .45 else 'moss_block'); s.H[x, z] = y; s.block[x, z] = k > .93
    isles = [(96, 100, 64, G, 52), (30, 40, 17, G + 14, 24), (164, 44, 19, G + 22, 26), (170, 150, 14, G - 10, 20), (24, 156, 15, G - 6, 20), (96, 22, 13, G + 30, 18)]
    for q in isles: island(*q)
    def span(a, b, mats=('smooth_quartz', 'purpur_block')):
        (x0, z0, r0, y0, _), (x1, z1, r1, y1, _) = isles[a], isles[b]; d = math.hypot(x1 - x0, z1 - z0); ux, uz = (x1 - x0) / d, (z1 - z0) / d; p, q = r0 * .9, d - r1 * .85; n = int((q - p) * 2)
        for i in range(n + 1):
            t = i / n; k = p + (q - p) * t; y = y0 + (y1 - y0) * t + math.sin(t * math.pi) * 5
            for e in np.arange(-2, 2.1, .5):
                X_, Z_ = round(x0 + ux * k - uz * e), round(z0 + uz * k + ux * e); T.set(X_, int(y), Z_, 'smooth_quartz' if abs(e) < 1.6 else 'purpur_block'); T.set(X_, int(y) - 1, Z_, 'smooth_quartz_slab[type=top]'); [T.set(X_, int(y) + f, Z_, AIR) for f in (1, 2, 3) if T.get(X_, int(y) + f, Z_) in ('dirt', 'grass_block', 'moss_block')]
            for e in (-2.5, 2.5): X_, Z_ = round(x0 + ux * k - uz * e), round(z0 + uz * k + ux * e); T.put(X_, int(y) + 1, Z_, 'diorite_wall' if i % 16 else 'purpur_pillar[axis=y]'); T.put(X_, int(y), Z_, 'smooth_quartz'); i % 16 == 0 and T.put(X_, int(y) + 2, Z_, 'end_rod[facing=up]')
    for b in range(1, 6): span(0, b)
    wm = ['smooth_quartz', 'polished_diorite', 'calcite', 'polished_diorite']; s.block &= s.H > 0
    s.block |= s.H == 0; s.way([(96, 158), (96, 104)], 3, wm); s.way([(96, 104), (60, 96), (44, 66)], 2.4, wm); s.way([(96, 104), (134, 92), (150, 62)], 2.4, wm); s.way([(96, 134), (130, 140), (152, 132)], 2.4, wm); s.way([(96, 134), (58, 142), (38, 144)], 2.4, wm); s.way([(96, 100), (96, 42)], 3, wm)
    s.block |= s.H == 0
    s.plaza(96, 104, 16, ['smooth_quartz', 'purpur_block', 'polished_diorite', 'amethyst_block'], G); s.stone(96, 104)
    ring3d(T, 96, G + 26, 104, 22, math.radians(18), .5, .9, ('purpur_block', 'pearlescent_froglight')); ring3d(T, 96, G + 26, 104, 17, math.radians(-38), 1.6, .8, ('gold_block', 'sea_lantern')); ring3d(T, 96, G + 26, 104, 12, math.radians(64), 2.4, .7, ('smooth_quartz', 'pearlescent_froglight'))
    for k in range(8):
        a = k * math.pi / 4 + math.pi / 8; x, z = round(96 + math.cos(a) * 15), round(104 + math.sin(a) * 15); T.box(x, G + 1, z, x, G + 9, z, 'quartz_pillar[axis=y]'); T.set(x, G + 10, z, 'chiseled_quartz_block'); T.set(x, G + 11, z, 'end_rod[facing=up]')
    # the observatory on the high rim
    ox, oz = 96, 62; s.level(ox - 16, oz - 16, ox + 16, oz + 16, G); dome(T, ox, oz, 13, G, 'purpur', rng, 14, ('smooth_quartz', 'calcite', 'smooth_quartz')); s.claim(ox, oz, 19)
    for a in range(-3, 4):
        for q in range(1, arch_top(a, 3, 10) + 1): [T.set(ox + a, G + q, z, AIR) for z in range(oz + 11, oz + 17)]
    for q in range(26): T.disc(ox + q * .45, oz - q * .1, 2.6 - q * .03, G + 30 + int(q * .7), G + 30 + int(q * .7), 'waxed_cut_copper' if q % 6 else 'gold_block')
    for i, (x, z, r, y, _) in enumerate(isles[1:]):
        if i in (1, 4): round_tower(T, x, z, 6, y + 1, 26 if i == 1 else 34, ['smooth_quartz', 'calcite', 'calcite', 'smooth_quartz'], rng, 'purpur', 18, step=7)
        elif i == 0:
            round_tower(T, x, z, 5, y + 1, 16, ['calcite', 'smooth_quartz'], rng, 'purpur', 10)
            for k in range(5):
                a = k * math.tau / 5 + .3
                for d in range(1, 15): u, v = math.cos(a) * d, math.sin(a) * d; T.set(round(x + u), round(y + 15 + v), z + 8, 'stripped_birch_wood'); d > 3 and [T.set(round(x + u - math.sin(a) * e), round(y + 15 + v + math.cos(a) * e), z + 8, 'magenta_stained_glass' if e == 3 else 'white_wool') for e in (1, 2, 3)]
            T.box(x, y + 15, z + 4, x, y + 15, z + 8, 'stripped_birch_log[axis=z]')
        else: tree(T, x, y, z, 11, 6, rng, 'cherry')
    air = style(wall=['calcite', 'smooth_quartz', 'white_terracotta'], post='stripped_birch_log', trim='birch', roof=['purpur', 'purpur', 'warped'], base=['calcite', 'smooth_quartz', 'polished_diorite'], floor='birch_planks', wood='birch', door='birch', steep=.7, stone=.4, chimney='quartz_bricks', glass='light_blue_stained_glass_pane')
    edge = s.H == 0; edge = s.dil(edge, 3); s.block |= edge; s.block &= ~(s.road & False)
    mk = lambda x, z, y, r, W, D: home(T, x, z, y, r, W, D, rng.choice([1, 2, 2]), LOOKS['aeria'], rng, sign=rng.choice([None, None, None, '구름 찻집', '마법 상점']))
    s.pack([(11, 9), (9, 11)], 12, mk); s.pack([(9, 9), (9, 7), (7, 7)], 24, mk); s.pack([(9, 9), (9, 7), (7, 7)], 12, mk, 9)
    # water falls from the rim
    for x, z in ((40, 118), (128, 153), (158, 98), (62, 48)):
        if s.H[x, z] == 0: continue
        dx, dz = x - 96, z - 100; d = math.hypot(dx, dz); ux, uz = dx / d, dz / d; k = 0
        while 0 < round(x + ux * k) < S - 1 and 0 < round(z + uz * k) < S - 1 and s.H[round(x + ux * k), round(z + uz * k)] == G: k += .5
        for q in np.arange(-6, k + 1, .5):
            for e in (-1, 0, 1): X_, Z_ = round(x + ux * q - uz * e), round(z + uz * q + ux * e); T.set(X_, G, Z_, 'water'); T.set(X_, G + 1, Z_, AIR)
        for e in (-1, 0, 1):
            X_, Z_ = round(x + ux * (k + 1) - uz * e), round(z + uz * (k + 1) + ux * e); T.set(X_, G, Z_, 'water'); [T.set(X_, y, Z_, 'water[level=8]') for y in range(G - 1, 124, -1) if T.free(X_, y, Z_)]
    airship(T, 176, 96, G + 4, rng)
    ok = s.H > 0; BLOOM[:] = ['cherry_leaves', 'flowering_azalea_leaves']; FLOWERS[:] = ['allium', 'cornflower', 'white_tulip', 'pink_tulip', 'azure_bluet', 'lily_of_the_valley']
    def shard(x, y, z, d, flat): return flat(x - 2, z - 2, x + 2, z + 2, 8) and (crystal(T, x, y, z, rng) or True)
    def globe(x, y, z, d, flat): return flat(x - 1, z - 1, x + 1, z + 1, 5) and (T.set(x, y + 1, z, 'chiseled_quartz_block'), T.set(x, y + 2, z, 'quartz_pillar[axis=y]'), T.set(x, y + 3, z, 'amethyst_block'), T.set(x, y + 4, z, 'end_rod[facing=up]'), [T.set(x + i, y + 3, z + j, 'purpur_stairs[facing=%s,half=bottom]' % OPP[q]) for q, (i, j) in STEP.items()]) is not None
    s.lamps(19, 'sky', 'light_blue', 'moon'); edges(T, s.road & ok, s.H, ['purpur_block', 'purpur_block', 'polished_diorite'], s.near(96, 104, 17)); strings(T, s.road, s.H, rng, 16, 6, ('light', 'flag', 'flag'), 'soul_lantern', ('magenta', 'light_blue', 'white', 'pink'))
    props(T, s.road, s.H, s.block, rng, 130, ['bench', 'bench', 'bed', 'bed', 'bed', 'bush', 'tree', shard, shard, globe], 'birch', 3, region=ok)
    s.scatter(.006, lambda x, y, z: crystal(T, x, y, z, rng), 4, ok); s.scatter(.02, lambda x, y, z: tree(T, x, y, z, rng.randint(4, 6), rng.uniform(2.2, 3.2), rng, rng.choice(['cherry', 'birch', 'cherry'])), 3, ok); s.scatter(.4, lambda x, y, z: T.set(x, y + 1, z, rng.choice(['allium', 'azure_bluet', 'cornflower', 'short_grass', 'pink_petals[flower_amount=4]', 'white_tulip', 'short_grass', 'wildflowers[flower_amount=3]'])), 0, ok)
    for x in range(S):
        for z in range(S):
            if s.H[x, z] and rng.random() < .10:
                y = next((q for q in range(121, 190) if T.v[x, z, q - 120] > 1), None)
                if y and y < G - 6: [T.put(x, y - 1 - q, z, 'amethyst_cluster[facing=down]' if rng.random() < .1 else 'vine[up=true]' if False else 'hanging_roots' if q == 0 else AIR) for q in range(1)]
    folk(s, 'plains', [('하늘지기 셀레스', 'cleric'), ('비행선 선장 바론', 'cartographer'), ('마법 상인 루나', 'librarian'), ('구름 찻집 주인 미르', 'farmer')], 96, 104, 14)
    return s


def airship(T, x, z, y, rng):
    L = 50; ship(T, x, z - L // 2, y, 0, L, rng, 'white_wool', 'purple_terracotta', masts=1, stern=False); W = int(L * .125 * 2 + 3); mx = x + W // 2; by = y + 30
    T.box(max(0, x - 8), y + 5, z - L // 2, T.sx - 1, y + 60, z + L // 2, AIR) if False else None
    for dz in range(-34, 35):
        r = 10.5 * math.sqrt(max(0, 1 - (dz / 34.5) ** 2))
        for dx in range(-12, 13):
            for dy in range(-12, 13):
                d = math.hypot(dx, dy)
                if r - 1.3 < d <= r and 0 <= mx + dx < T.sx and 0 <= z + dz < T.sz: T.set(mx + dx, by + dy, z + dz, 'purple_wool' if (math.degrees(math.atan2(dy, dx)) + 360) % 45 < 12 else 'gold_block' if abs(dz) in (0, 16) else 'white_wool')
                elif d <= r and 0 <= mx + dx < T.sx and 0 <= z + dz < T.sz: T.set(mx + dx, by + dy, z + dz, AIR)
    for dz in range(-20, 21, 8):
        for sd in (-1, 1): [T.put(mx + sd * 5, q, z + dz, 'dark_oak_fence') for q in range(y + 5, by - 7)]
    T.box(mx - 1, y - 3, z + 36 if z + 36 < T.sz else z + 34, mx + 1, y + 1, z + 36 if z + 36 < T.sz else z + 34, 'dark_oak_planks')


# ---- 5 the smiths' shaft -------------------------------------------------------------------------------------------
def smith(T, cx, cz, y, sd, dark):
    """A colossal dwarf in stone: boots, belt, braided beard, horned helm, axe and round shield. Looks south."""
    T.box(cx - 11, y, cz - 8, cx + 11, y + 6, cz + 8, dark[1]); T.mix(cx - 11, y, cz - 8, cx + 11, y + 5, cz + 8, dark, None); T.box(cx - 12, y + 7, cz - 9, cx + 12, y + 7, cz + 9, 'waxed_cut_copper'); T.box(cx - 11, y + 8, cz - 8, cx + 11, y + 8, cz + 8, 'polished_blackstone_bricks')
    T.box(cx - 6, y + 3, cz + 9, cx + 6, y + 5, cz + 9, 'gold_block'); T.box(cx - 5, y + 4, cz + 9, cx + 5, y + 4, cz + 9, 'shroomlight')
    b = y + 9; body, plate, skin, hair, gold = 'polished_deepslate', 'deepslate_tiles', 'polished_tuff', 'waxed_copper_block', 'gold_block'
    X = lambda k: cx + k
    for k in (-1, 1):
        T.box(X(k * 5) - 3, b, cz - 3, X(k * 5) + 3, b + 3, cz + 5, 'blackstone'); T.box(X(k * 5) - 3, b + 4, cz - 3, X(k * 5) + 3, b + 4, cz + 3, gold); T.box(X(k * 5) - 2, b + 5, cz - 2, X(k * 5) + 2, b + 9, cz + 2, plate); T.box(X(k * 5) - 1, b + 6, cz + 3, X(k * 5) + 1, b + 8, cz + 3, body)
    T.box(cx - 8, b + 10, cz - 4, cx + 8, b + 12, cz + 4, 'blackstone'); T.box(cx - 8, b + 11, cz - 5, cx + 8, b + 11, cz + 5, gold); T.box(cx - 2, b + 10, cz + 5, cx + 2, b + 12, cz + 6, gold); T.box(cx - 1, b + 11, cz + 7, cx + 1, b + 11, cz + 7, 'shroomlight')
    for q in range(13, 23): w = 8 + (q > 15) + (q > 18); T.box(cx - w, b + q, cz - 4, cx + w, b + q, cz + 4, body if q % 3 else plate)
    for k in (-1, 1):
        T.disc(X(k * 11), cz, 4.4, b + 19, b + 23, plate); T.disc(X(k * 11), cz, 3.2, b + 24, b + 24, 'waxed_cut_copper'); T.disc(X(k * 11), cz, 4.9, b + 20, b + 20, gold); T.box(X(k * 11) - 1, b + 25, cz - 1, X(k * 11) + 1, b + 26, cz + 1, gold)
        T.box(X(k * 12) - 2, b + 12, cz - 2, X(k * 12) + 2, b + 18, cz + 3, body); T.box(X(k * 12) - 2, b + 9, cz + 1, X(k * 12) + 2, b + 11, cz + 5, 'waxed_cut_copper'); T.box(X(k * 12) - 1, b + 10, cz + 5, X(k * 12) + 1, b + 12, cz + 7, skin)
    # head, then the beard over the chest
    T.box(cx - 5, b + 23, cz - 4, cx + 5, b + 30, cz + 4, skin); T.box(cx - 1, b + 25, cz + 5, cx + 1, b + 27, cz + 6, skin)
    for k in (-1, 1): T.box(X(k * 3) - 1, b + 27, cz + 5, X(k * 3) + 1, b + 27, cz + 5, 'black_concrete'); T.box(X(k * 3) - (k > 0), b + 27, cz + 5, X(k * 3) + (k < 0), b + 27, cz + 5, 'sea_lantern'); T.box(X(k * 3) - 1, b + 28, cz + 5, X(k * 3) + 1, b + 29, cz + 6, hair); T.box(X(k * 5) - 1, b + 20, cz + 2, X(k * 5) + 1, b + 26, cz + 6, hair)
    for q in range(12): w = 5 - q * .42; T.box(round(cx - w), b + 24 - q, cz + 5, round(cx + w), b + 24 - q, cz + 7 - (q > 8), hair if q % 4 != 3 else gold)
    for k in (-1, 1): T.box(X(k * 4), b + 10, cz + 6, X(k * 4), b + 20, cz + 7, hair); T.box(X(k * 4) - 1, b + 9, cz + 5, X(k * 4) + 1, b + 10, cz + 7, gold)
    T.box(cx - 3, b + 24, cz + 6, cx + 3, b + 24, cz + 8, hair); T.box(cx - 1, b + 23, cz + 7, cx + 1, b + 23, cz + 7, 'black_concrete')
    # the helm and its horns
    T.box(cx - 6, b + 30, cz - 5, cx + 6, b + 31, cz + 5, gold); T.box(cx - 6, b + 26, cz - 5, cx + 6, b + 29, cz - 1, plate)
    for q in range(5): w = 6 - q * 1.1; T.disc(cx, cz, w + .4, b + 32 + q, b + 32 + q, plate if q % 2 else body)
    T.box(cx, b + 32, cz - 5, cx, b + 38, cz + 3, 'waxed_cut_copper'); T.box(cx - 1, b + 30, cz + 5, cx + 1, b + 33, cz + 6, gold)
    for k in (-1, 1):
        for q in range(26): t = q / 25; r = 2.1 * (1 - t) + .4; T.disc(cx + k * (6 + 7 * math.sin(t * 1.9)), cz, r, int(b + 31 + 14 * t ** 1.5), int(b + 32 + 14 * t ** 1.5), 'bone_block[axis=y]')
    # the axe stands on the outer side, the shield leans on the inner one
    ax = cx + sd * 12; T.box(ax, b, cz + 7, ax, b + 33, cz + 7, 'stripped_dark_oak_wood'); T.box(ax - 1, b, cz + 6, ax + 1, b + 1, cz + 8, gold); T.box(ax - 1, b + 32, cz + 6, ax + 1, b + 34, cz + 8, gold)
    for k in (-1, 1):
        for q in range(2, 9):
            h = 2 + q * .75; T.box(ax + k * q, round(b + 28 - h), cz + 7, ax + k * q, round(b + 28 + h * .8), cz + 7, 'waxed_cut_copper' if q > 6 else 'netherite_block' if q > 4 else 'polished_blackstone')
    hx = cx - sd * 12
    for i in range(-7, 8):
        for j in range(-7, 8):
            r = math.hypot(i, j)
            if r < 7.4: T.box(hx + i, b + 8 + j, cz + 8, hx + i, b + 8 + j, cz + 8 + (r < 2.6), gold if r > 6.3 or r < 1.6 else 'waxed_cut_copper' if r < 2.6 else 'polished_blackstone' if abs(abs(i) - abs(j)) > 1 else 'gold_block')

def karak(st):
    S = 176; s = Land('karak', '카라크둠', '심연의 대장간', S, 74, 4, 150, 69, ['stone', 'grass_block', 'andesite', 'cobblestone', 'coarse_dirt', 'stone'], 4, 74); T, rng, C = s.T, s.rng, 88; G = 74
    dark = ['cobbled_deepslate', 'deepslate_bricks', 'deepslate_bricks', 'deepslate_tiles', 'polished_deepslate']; black = ['blackstone', 'polished_blackstone_bricks', 'polished_blackstone_bricks', 'polished_blackstone']
    levels = [(74, 58), (62, 50), (50, 43), (38, 36), (24, 29)]; bottom = 10; d = np.hypot(s.X - C, s.Z - C); ang = np.arctan2(s.Z - C, s.X - C)
    for x, z in zip(*np.nonzero(d < 66)):
        k = d[x, z]
        for y in range(5, 75): T.set(x, y, z, weather(dark, x, y, z))
        for i, (y, r) in enumerate(levels):
            low = levels[i + 1][0] if i + 1 < len(levels) else bottom
            if k < r - 6: [T.set(x, q, z, AIR) for q in range(low + 1, y + 1)]
        if k < 23: T.set(x, bottom, z, 'lava'); T.set(x, bottom - 1, z, 'lava'); T.set(x, bottom - 2, z, 'magma_block')
    for i, (y, r) in enumerate(levels):
        T.disc(C, C, r + .5 if i else 60, y, y, lambda a, b, c: 'polished_deepslate' if int(math.hypot(a - C, c - C)) % 3 else 'polished_blackstone_bricks', r - 6.4); T.disc(C, C, r - 5.2, y + 1, y + 1, 'polished_deepslate_wall', r - 6.4)
        for k in range(24):
            a = k * math.tau / 24; X, Z = round(C + math.cos(a) * (r - 5.6)), round(C + math.sin(a) * (r - 5.6)); T.set(X, y + 1, Z, 'polished_blackstone_bricks'); T.set(X, y + 2, Z, 'lantern' if k % 2 else 'polished_blackstone_wall')
        # facades cut into the rock below each walk
        if i == 0: continue
        up = levels[i - 1][0]; n = max(8, int(r * math.tau / 15))
        for x, z in zip(*np.nonzero((d < r + .5) & (d >= r - 5.6))): [T.set(x, q, z, AIR) for q in range(y + 1, up - 1)]
        for k in range(n):
            a = k * math.tau / n + i * .2
            for w in np.arange(-6.5, 6.6, .5):
                for depth in np.arange(0, 7.5, .5):
                    b = a + w / r; X, Z = round(C + math.cos(b) * (r + .6 + depth)), round(C + math.sin(b) * (r + .6 + depth))
                    for q in range(1, up - y - 1):
                        arch = q <= 4 - max(0, abs(w) - 1.2) * 1.2 and abs(w) < 2.2; win = 3 <= abs(w) < 4.6 and 3 <= q <= 5; col = abs(w) >= 5.6
                        if depth < 1: m = AIR if arch else 'orange_stained_glass' if win else 'polished_blackstone_bricks' if col else 'waxed_cut_copper' if q == up - y - 3 else 'gold_block' if q == 6 and abs(w) < .6 else weather(dark, X, y + q, Z)
                        elif depth < 6.5 and abs(w) < 5.4 and q < 7: m = AIR
                        else: continue
                        T.set(X, y + q, Z, m)
            b = a; X, Z = round(C + math.cos(b) * (r + 4)), round(C + math.sin(b) * (r + 4)); T.set(X, y + 6, Z, 'lantern[hanging=true]')
            # the front of the shop: lamps on brackets, a cloth of the guild, goods by the door
            face = ('north' if math.sin(a) > 0 else 'south') if abs(math.sin(a)) > abs(math.cos(a)) else ('west' if math.cos(a) > 0 else 'east'); spot = lambda w, depth: (round(C + math.cos(a + w / r) * (r + depth)), round(C + math.sin(a + w / r) * (r + depth)))
            for w in (-2.8, 2.8): X, Z = spot(w, -.6); T.free(X, y + 5, Z) and (T.set(X, y + 5, Z, 'dark_oak_slab[type=top]'), T.put(X, y + 4, Z, 'lantern[hanging=true]'))
            for w in (-5.6, 5.6): X, Z = spot(w, -.5); p, q_ = STEP[OPP[face]]; T.free(X, y + 5, Z) and solid(T.get(X + p, y + 5, Z + q_)) and flag(T, X, y + 5, Z, face, ('orange', 'gray', 'red', 'black')[(k + i) % 4], 'anvil')
            for w in (-5.2, -4.2, 4.2, 5.2):
                X, Z = spot(w, -.9)
                if rng.random() < .6 and T.free(X, y + 1, Z) and not T.free(X, y, Z): T.set(X, y + 1, Z, rng.choice(['barrel[facing=up]', 'waxed_copper_block', 'raw_iron_block', 'coal_block', 'anvil', 'raw_gold_block', 'barrel[facing=north]', 'decorated_pot[facing=north]'])); rng.random() < .3 and T.put(X, y + 2, Z, rng.choice(['lantern', 'iron_block', 'candle[candles=3,lit=true]']))
            for w in np.arange(-2.4, 2.5, .5): X, Z = spot(w, -.6); k % 3 == 0 and T.put(X, y + 6, Z, 'waxed_cut_copper_slab[type=bottom]')
            for w, m in ((-3, 'blast_furnace[facing=north,lit=true]'), (3, 'anvil'), (-2, 'barrel[facing=up]'), (2, 'smithing_table')): b = a + w / r; T.set(round(C + math.cos(b) * (r + 5.4)), y + 1, round(C + math.sin(b) * (r + 5.4)), m)
    # one long stair winds down past every gallery
    for i in range(4):
        y0, r0 = levels[i]; y1, r1 = levels[i + 1]; a0 = math.pi / 2 + .25 + i * 1.5; n = (y0 - y1); rr = r0 - 8.4
        for q in range(n * 2 + 1):
            a = a0 + q * .5 * 1.25 / rr; y = y0 - q / 2
            for e in np.arange(-1.8, 1.9, .5): X, Z = round(C + math.cos(a) * (rr + e)), round(C + math.sin(a) * (rr + e)); T.set(X, int(math.ceil(y)), Z, 'polished_blackstone_brick_slab[type=%s]' % ('top' if q % 2 == 0 else 'bottom')); [T.set(X, int(math.ceil(y)) + f, Z, AIR) for f in (1, 2, 3)]
            X, Z = round(C + math.cos(a) * (rr - 2.4)), round(C + math.sin(a) * (rr - 2.4)); T.set(X, int(math.ceil(y)), Z, 'polished_blackstone_bricks'); T.set(X, int(math.ceil(y)) + 1, Z, 'polished_blackstone_brick_wall')
        a = a0; [T.set(round(C + math.cos(a + w) * (r0 - 5.8 - e)), y0 + 1, round(C + math.sin(a + w) * (r0 - 5.8 - e)), AIR) for w in np.arange(-.05, .06, .01) for e in np.arange(-.6, 1.2, .4)]
    # the anvil of the world, on a pillar out of the fire
    T.disc(C, C, 13, 5, 19, lambda a, b, c: weather(black, a, b, c)); T.disc(C, C, 14, 20, 20, 'polished_blackstone_bricks')
    iron = ['netherite_block', 'polished_blackstone', 'blackstone', 'netherite_block']
    for q in range(26):
        w, l = (9, 6) if q < 4 else (5 - (q - 4) * .2, 4 - (q - 4) * .1) if q < 13 else (6 + (q - 13) * .6, 5 + (q - 13) * .15); 
        for x in range(-int(w), int(w) + 1):
            for z in range(-int(l), int(l) + 1): T.set(C + x, 21 + q, C + z, weather(iron, x + 40, q, z + 40))
        if q > 17:
            for x in range(int(w), int(w) + 12 - (25 - q)): t = (x - w) / 12; [T.set(C + x, 21 + q, C + z, weather(iron, x + 40, q, z + 40)) for z in range(-int(l * (1 - t)), int(l * (1 - t)) + 1)]
    T.box(C - 10, 47, C - 4, C + 12, 47, C + 4, 'polished_deepslate'); T.box(C - 5, 47, C - 2, C + 7, 47, C + 2, 'magma_block'); T.box(C - 4, 48, C - 1, C + 6, 48, C + 1, 'shroomlight')
    for q in range(5): T.box(C - 9, 80 + q * 0, C, C - 9, 80, C, AIR)
    hx, hy = C + 1, 62; T.box(hx - 7, hy, C - 5, hx + 7, hy + 9, C + 5, 'netherite_block'); T.box(hx - 8, hy + 2, C - 6, hx + 8, hy + 3, C + 6, 'waxed_cut_copper'); T.box(hx - 8, hy + 7, C - 6, hx + 8, hy + 7, C + 6, 'gold_block'); T.box(hx - 1, hy + 10, C - 1, hx + 1, hy + 34, C + 1, 'stripped_dark_oak_wood'); T.box(hx - 2, hy + 33, C - 2, hx + 2, hy + 36, C + 2, 'gold_block')
    for k in range(4):
        a = k * math.pi / 2 + math.pi / 4
        for i in range(120): t = i / 119; X, Z = hx + math.cos(a) * (3 + 53 * t), C + math.sin(a) * (3 + 53 * t); y = hy + 34 - 22 * t - 9 * math.sin(t * math.pi); T.set(round(X), round(y), round(Z), 'waxed_oxidized_copper' if i % 5 < 3 else 'polished_blackstone'); T.set(round(X), round(y) + 1, round(Z), 'waxed_oxidized_copper' if i % 5 < 3 else 'polished_blackstone')
        X, Z = round(C + math.cos(a) * 57), round(C + math.sin(a) * 57); T.mix(X - 3, 70, Z - 3, X + 3, 84, Z + 3, dark, None); T.box(X - 4, 85, Z - 4, X + 4, 85, Z + 4, 'waxed_cut_copper'); T.box(X - 1, 86, Z - 1, X + 1, 87, Z + 1, 'shroomlight'); s.claim(X, Z, 6)
    # bridges over the fire at the third gallery
    for q in range(-37, 38):
        for e in range(-2, 3):
            if abs(q) > 11: T.set(C + e, 50 - 3 + int(3 * (abs(q) - 11) / 26), C + q, 'polished_blackstone_bricks'); abs(e) == 2 and T.set(C + e, 51 - 3 + int(3 * (abs(q) - 11) / 26), C + q, 'polished_blackstone_brick_wall' if q % 6 else 'lantern')
    for q in range(-8, 9): T.box(C - 3, 46, C + q, C + 3, 46, C + q, 'polished_blackstone_bricks') if abs(q) > 5 else None
    T.disc(C, C, 12, 47, 47, 'polished_blackstone_bricks', 9)
    for k in range(4):
        a = k * math.pi / 2 + .5
        for e in np.arange(-1.5, 1.6, .5): X, Z = round(C + math.cos(a + e / 52) * 51), round(C + math.sin(a + e / 52) * 51); [T.set(X, y, Z, 'lava[level=8]') for y in range(12, 72)]; T.set(X, 72, Z, 'lava')
        for e in np.arange(-3, 3.1, .5): X, Z = round(C + math.cos(a + e / 52) * 53), round(C + math.sin(a + e / 52) * 53); T.box(X, 70, Z, X, 76, Z, 'polished_blackstone_bricks')
    # above ground: the gate of the two smiths, houses of stone
    s.block |= d < 62; wm = ['cobbled_deepslate', 'gravel', 'polished_deepslate', 'cobblestone', 'deepslate_tiles']; s.way([(C, 175), (C, 146)], 5, wm); s.way([(20, 150), (50, 160), (C, 158), (128, 160), (156, 150)], 2.8, wm); s.way([(20, 150), (14, 100), (18, 50), (50, 16), (C, 12), (126, 16), (158, 50), (162, 100), (156, 150)], 2.8, wm)
    s.plaza(C, 156, 12, ['polished_deepslate', 'deepslate_tiles', 'waxed_cut_copper', 'polished_blackstone_bricks']); s.stone(C, 156)
    for sd in (-1, 1): s.claim(C + sd * 26, 152, 14); smith(T, C + sd * 26, 152, 70, sd, dark)
    dwarf = style(wall=['tuff_bricks', 'polished_tuff', 'stone_bricks', 'deepslate_bricks'], post='polished_blackstone', trim='dark_oak', roof=['deepslate_tile', 'waxed_cut_copper', 'waxed_exposed_cut_copper'], base=['cobbled_deepslate', 'deepslate_bricks', 'stone_bricks'], stone=1, steep=0, chimney='deepslate_bricks', glass='orange_stained_glass_pane', floor='dark_oak_planks')
    mk = lambda x, z, y, r, W, D: home(T, x, z, y, r, W, D, rng.choice([1, 1, 2]), LOOKS['karak'], rng, 'smith' if rng.random() < .5 else None, sign=rng.choice([None, None, '대장간', '맥주집', '광석상']))
    s.pack([(11, 11), (13, 9)], 12, mk); s.pack([(9, 9), (9, 7)], 24, mk); s.pack([(11, 9), (9, 9), (9, 7)], 16, mk, 9); BLOOM[:] = ['spruce_leaves']
    def heap(x, y, z, d, flat): return flat(x - 2, z - 2, x + 2, z + 2, 4) and (oreheap(T, x, y, z, rng) or True)
    def flue(x, y, z, d, flat): return flat(x - 2, z - 2, x + 2, z + 2, 9) and (stack(T, x, y, z, rng.randint(10, 17), rng), oreheap(T, x + 2, y, z + 2, rng)) is not None
    def ingots(x, y, z, d, flat): a, b = LINE[d]; return flat(x, z, x + a, z + b) and (T.set(x, y + 1, z, 'waxed_copper_block'), T.set(x + a, y + 1, z + b, 'iron_block'), T.set(x, y + 2, z, rng.choice(['gold_block', 'waxed_cut_copper_slab[type=bottom]', 'raw_gold_block', 'lantern']))) is not None
    def anvil(x, y, z, d, flat): a, b = LINE[d]; return flat(x, z, x + 2 * a, z + 2 * b) and (T.set(x, y + 1, z, 'anvil[facing=%s]' % d), T.set(x + a, y + 1, z + b, 'water_cauldron[level=3]'), T.set(x + 2 * a, y + 1, z + 2 * b, 'smithing_table')) is not None
    s.lamps(19, 'deep', 'orange', 'anvil'); edges(T, s.road, s.H, ['polished_deepslate', 'deepslate_bricks', 'polished_deepslate'], s.near(C, 156, 13)); strings(T, s.road, s.H, rng, 18, 6, ('light', 'light', 'flag'), 'lantern', ('orange', 'gray', 'black'))
    props(T, s.road, s.H, s.block, rng, 150, ['crates', 'cart', 'cart', 'barrel', 'logs', 'bench', heap, heap, flue, flue, ingots, ingots, anvil], 'dark_oak', 3)
    s.scatter(.006, lambda x, y, z: blob(T, x, y, z, rng.uniform(1.4, 3), rng.choice(['cobblestone', 'cobbled_deepslate', 'andesite']), rng), 3); s.scatter(.006, lambda x, y, z: pine(T, x, y, z, rng.randint(8, 13), rng), 3)
    folk(s, 'taiga', [('대장로 두린', 'cleric'), ('명장 그림발드', 'weaponsmith'), ('갑옷 장인 헬가', 'armorer'), ('광부 볼린', 'mason')], C, 156, 11)
    return s


# ---- 6 blossoms and hot springs ------------------------------------------------------------------------------------
def torii(T, x, y, z, r, w=4, h=9, m='red_concrete'):
    f = Frame(T, x - w - 2, y, z, r, 2 * w + 5, 1); c = w + 2
    for u in (c - w, c + w): f.box(u, 1, 0, u, h, 0, m); f.set(u, 1, 0, 'polished_blackstone')
    f.box(c - w - 1, h - 2, 0, c + w + 1, h - 2, 0, m); f.box(c - w - 2, h + 1, 0, c + w + 2, h + 1, 0, 'polished_blackstone'); f.box(c - w - 2, h, 0, c + w + 2, h, 0, m); f.set(c, h - 1, 0, 'gold_block')
    for u in (c - w - 2, c + w + 2): f.set(u, h + 2, 0, 'polished_blackstone_slab')


def pagoda(T, cx, cz, y, tiers, half, rng):
    T.box(cx - half - 4, y, cz - half - 4, cx + half + 4, y + 1, cz + half + 4, 'stone_bricks'); T.box(cx - half - 4, y + 2, cz - half - 4, cx + half + 4, y + 2, cz + half + 4, 'polished_andesite'); b = y + 2
    for i in range(tiers):
        h, w = 8 - (i > 2), half - i
        for x in range(cx - w, cx + w + 1):
            for z in range(cz - w, cz + w + 1):
                e = abs(x - cx) == w or abs(z - cz) == w; post = e and ((x - cx) % 4 == 0 and abs(z - cz) == w or (z - cz) % 4 == 0 and abs(x - cx) == w)
                T.set(x, b, z, 'spruce_planks'); [T.set(x, b + q, z, ('stripped_mangrove_log[axis=y]' if post else 'red_concrete' if q in (1, h - 1) else 'white_concrete' if q in (2, h - 2) else 'orange_stained_glass_pane' if abs((x - cx) if abs(z - cz) == w else (z - cz)) % 4 == 2 else 'white_concrete') if e else AIR) for q in range(1, h)]
        for a, c in ((0, 1), (1, 0), (0, -1), (-1, 0)): [T.set(cx + a * w + (0 if a else k), b + q, cz + c * w + (0 if c else k), AIR) for q in (1, 2, 3) for k in (-1, 0, 1)] if i == 0 else None
        T.box(cx - 1, b + h - 1, cz - 1, cx + 1, b + h - 1, cz + 1, 'shroomlight'); [T.set(cx - w + 1, b + q, cz - w + 1, 'ladder[facing=south]') for q in range(1, h + 3)] if i < tiers - 1 else None
        top = pyramid(T, cx - w, cz - w, cx + w, cz + w, b + h, 'dark_prismarine', 'gold_block', 3, 5 if i < tiers - 1 else 99, tip=None); b = b + h + 3
        for k in range(-w, w + 1): [T.put(X, b - 1, Z, 'red_concrete') for X, Z in ((cx + k, cz + w), (cx + k, cz - w), (cx + w, cz + k), (cx - w, cz + k))] if i < tiers - 1 else None
    for q in range(12): T.disc(cx, cz, 1.6 if q % 3 == 1 and q < 9 else .5, top + q, top + q, 'gold_block')
    T.set(cx, top + 12, cz, 'end_rod[facing=up]')


def hanabi(st):
    s = Land('hanabi', '하나비라', '벚꽃 온천마을', 176, 70, 44, 180, 81, ['grass_block', 'grass_block', 'grass_block', 'moss_block', 'grass_block'], 4, 66); T, rng, C = s.T, s.rng, 88; wm = ['stone_bricks', 'gravel', 'andesite', 'gravel', 'smooth_stone', 'polished_andesite']
    # a hill for the pagoda
    hill = np.clip(1.25 - np.hypot((s.X - C) / 46., (s.Z - 34) / 34.), 0, .55) / .55
    for x, z in zip(*np.nonzero(hill > 0)):
        h = 70 + int(round(16 * hill[x, z] ** 1.2)); 
        for y in range(70, h): T.set(x, y, z, 'dirt' if y > h - 3 else 'stone')
        T.set(x, h, z, 'grass_block'); s.H[x, z] = max(h, 70)
    s.block |= (hill > 0) & (hill < 1)
    # the brook
    P = [(-4, 96), (30, 104), (60, 96), (88, 110), (118, 100), (150, 112), (180, 104)]; Q = [np.array(p, float) for p in P]; brook = np.zeros_like(s.road)
    for i in range(1, len(Q) - 2):
        for t in np.linspace(0, 1, 60): a, b, c, e = Q[i - 1:i + 3]; p = .5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - e) * t * t + (3 * b - a - 3 * c + e) * t ** 3); brook |= s.near(p[0], p[1], 4.6)
    for q in (P[0], P[1], P[-2], P[-1]): pass
    brook |= (np.abs(s.Z - (96 + s.X * .27)) < 4.6) & (s.X < 32); brook |= (np.abs(s.Z - (112 - (s.X - 150) * .27)) < 4.6) & (s.X > 148); inner = ~s.dil(~brook, 1)
    for x, z in zip(*np.nonzero(s.dil(brook, 1))): s.level(x, z, x, z, 70); T.set(x, 70, z, rng.choice(['stone', 'cobblestone', 'mossy_cobblestone', 'andesite', 'gravel']))
    for x, z in zip(*np.nonzero(inner)): T.set(x, 70, z, AIR); T.set(x, 69, z, 'water'); T.set(x, 68, z, 'water'); T.set(x, 67, z, rng.choice(['gravel', 'sand', 'mossy_cobblestone'])); s.water[x, z] = True
    s.block |= s.dil(brook, 2)
    def arch(x, zc, half, w):
        for q in range(-half, half + 1):
            y = 70 + int(round(4.2 * math.cos(q / half * math.pi / 2)))
            for e in range(-w, w + 1): T.set(x + e, y, zc + q, 'red_concrete' if abs(e) == w else 'mangrove_planks' if (q + half) % 5 else 'stripped_mangrove_wood'); [T.set(x + e, y + f, zc + q, AIR) for f in (1, 2, 3)]
            for e in (-w, w): T.set(x + e, y + 1, zc + q, 'mangrove_fence' if q % 5 else 'red_concrete'); q % 5 == 0 and T.set(x + e, y + 2, zc + q, 'lantern')
    s.way([(C, 175), (C, 122)], 3.4, wm); s.way([(C, 98), (C, 82)], 3.4, wm); s.way([(C, 128), (46, 130), (20, 134)], 2.6, wm); s.way([(C, 128), (130, 130), (156, 134)], 2.6, wm); s.way([(C, 152), (52, 156), (28, 150)], 2.4, wm); s.way([(C, 152), (124, 156), (150, 150)], 2.4, wm); s.way([(C, 84), (50, 80), (24, 74), (18, 44)], 2.6, wm); s.way([(C, 84), (126, 80), (152, 74), (158, 44)], 2.6, wm)
    arch(C, 108, 10, 4); arch(42, 100, 9, 3); arch(134, 104, 9, 3)
    s.plaza(C, 134, 13, ['smooth_stone', 'polished_andesite', 'stone_bricks', 'pink_concrete']); s.stone(C, 134)
    for k in range(12):
        z = 81 - k * 3; y = int(s.H[C, z])
        if k < 9: torii(T, C, y, z, 0)
    for z in range(82, 45, -1):
        y = int(s.H[C, z]); up = int(s.H[C, z - 1]) > y
        for e in range(-3, 4): T.set(C + e, y, z, 'stone_bricks'); up and T.set(C + e, y + 1, z, 'stone_brick_stairs[facing=north,half=bottom]'); s.block[C + e, z] = True
        if z % 6 == 0:
            for e in (-6, 6): h = int(s.H[C + e, z]); T.box(C + e, h + 1, z, C + e, h + 2, z, 'stone_brick_wall'); T.set(C + e, h + 3, z, 'shroomlight'); T.set(C + e, h + 4, z, 'stone_brick_slab')
    pagoda(T, C, 32, 86, 5, 11, rng); s.claim(C, 32, 22)
    # the baths
    for bx, bz, br in ((132, 152 - 90, 9), (146, 52, 7), (44, 60, 8), (30, 54, 6), (120, 50, 6)):
        y = int(s.H[bx, bz]); s.level(bx - br - 3, bz - br - 3, bx + br + 3, bz + br + 3, 70, br + 3.4); y = 70; T.disc(bx, bz, br + 1.6, y, y + 1, lambda a, b, c: weather(['mossy_cobblestone', 'stone', 'andesite', 'cobblestone', 'tuff'], a, b, c), br); T.disc(bx, bz, br, y - 1, y, 'water'); T.disc(bx, bz, br, y + 1, y + 1, AIR); T.disc(bx, bz, br, y - 2, y - 2, lambda a, b, c: 'magma_block' if (a * 3 + c * 5) % 11 == 0 else 'smooth_basalt' if (a + c) % 3 else 'calcite'); s.claim(bx, bz, br + 3)
        for k in range(5): a = k * math.tau / 5 + bx; X, Z = round(bx + math.cos(a) * (br + 2.2)), round(bz + math.sin(a) * (br + 2.2)); T.set(X, y + 1, Z, 'campfire[lit=true,signal_fire=true]'); T.set(X, y, Z, 'hay_block') if False else None; [T.put(X + i, y + 1, Z + j, 'mossy_cobblestone') for i, j in ((1, 0), (-1, 0), (0, 1), (0, -1)) if math.hypot(X + i - bx, Z + j - bz) > br + 1.4]
    # the great inn
    def ryokan(x, z, y, r, W, D): machiya(T, x, z, y, r, W, D, 3, LOOKS['hanabi'], rng, 'inn', '온천 여관')
    s.pack([(21, 15), (19, 13)], 2, ryokan); s.pack([(11, 9), (13, 9), (11, 11)], 14, lambda x, z, y, r, W, D: machiya(T, x, z, y, r, W, D, rng.choice([1, 2, 2]), LOOKS['hanabi'], rng, None, rng.choice([None, None, '찻집', '떡집', '비단가게', '술도가'])), gap=2); s.pack([(9, 9), (9, 7)], 24, lambda x, z, y, r, W, D: machiya(T, x, z, y, r, W, D, rng.choice([1, 1, 2]), LOOKS['hanabi'], rng), gap=2); s.pack([(11, 9), (9, 9), (9, 7)], 12, lambda x, z, y, r, W, D: machiya(T, x, z, y, r, W, D, rng.choice([1, 2]), LOOKS['hanabi'], rng), 9, gap=2)
    BLOOM[:] = ['cherry_leaves', 'flowering_azalea_leaves', 'azalea_leaves']; FLOWERS[:] = ['pink_tulip', 'white_tulip', 'allium', 'azure_bluet', 'lily_of_the_valley', 'poppy']
    def stonelight(x, y, z, d, flat): return flat(x - 1, z - 1, x + 1, z + 1, 5) and (toro(T, x, y, z, rng.random() < .5) or True)
    def garden(x, y, z, d, flat):
        # raked gravel, a stone or two and a small tree behind a low fence
        p, q = STEP[d]; x0, x1 = sorted((x, x - 5 * p if p else x + 6)); z0, z1 = sorted((z, z - 5 * q if q else z + 6))
        if not flat(x0, z0, x1, z1, 6): return False
        for i in range(x0, x1 + 1):
            for j in range(z0, z1 + 1): e = i in (x0, x1) or j in (z0, z1); T.set(i, y, j, 'polished_andesite' if e else 'moss_block' if math.hypot(i - x0 - 2, j - z0 - 2) < 1.7 else 'white_concrete_powder' if (i + j) % 3 == 0 and False else 'calcite' if (i if p else j) % 2 else 'diorite'); e and rng.random() < .9 and T.put(i, y + 1, j, 'bamboo_fence')
        tree(T, x0 + 2, y, z0 + 2, 4, 2.3, rng, 'cherry'); T.put(x1 - 1, y + 1, z1 - 1, 'mossy_cobblestone'); T.put(x1 - 2, y + 1, z1 - 1, 'cobblestone_slab[type=bottom]'); toro(T, x1 - 1, y, z0 + 1, True); return True
    def carp(x, y, z, d, flat): p, q = STEP[d]; cx, cz = x - 4 * p, z - 4 * q; return flat(cx - 4, cz - 4, cx + 4, cz + 4, 3) and (pond(T, s.H, cx, y, cz, 3.1, rng), toro(T, cx + 4, y, cz + 3, True)) is not None
    way_ = s.near(C, 134, 14); s.lamps(23, 'bath', 'pink', 'bloom'); edges(T, s.road, s.H, ['polished_andesite', 'stone_bricks', 'polished_andesite'], way_); strings(T, s.road, s.H, rng, 22, 6, ('light', 'light', 'flag'), 'lantern', ('pink', 'white', 'red'))
    props(T, s.road, s.H, s.block, rng, 150, ['bench', 'bed', 'bush', 'bush', 'barrel', stonelight, stonelight, stonelight, garden, garden, garden, carp, carp], 'spruce', 4)
    s.block &= ~((hill > 0) & (hill < 1)); s.block |= s.near(C, 32, 20) | (np.abs(s.X - C) < 8) & (s.Z > 30) & (s.Z < 84)
    s.scatter(.03, lambda x, y, z: tree(T, x, y, z, rng.randint(5, 9), rng.uniform(3, 4.6), rng, 'cherry'), 4); s.scatter(.002, lambda x, y, z: [T.box(x + a, y + 1, z + b, x + a, y + rng.randint(7, 13), z + b, 'bamboo[age=1,leaves=small,stage=0]') for a in (-1, 0, 1) for b in (-1, 0, 1) if rng.random() < .7 and T.free(x + a, int(s.H[x + a, z + b]) + 1, z + b) and s.H[x + a, z + b] == y], 2); s.scatter(.5, lambda x, y, z: T.set(x, y + 1, z, rng.choice(['pink_petals[flower_amount=4]', 'pink_petals[flower_amount=3]', 'pink_petals[flower_amount=2]', 'short_grass', 'azalea', 'pink_tulip'])), 0)
    folk(s, 'plains', [('촌장 하루카', 'cleric'), ('여관 주인 사쿠라', 'butcher'), ('검 장인 무라세', 'weaponsmith'), ('차 상인 렌', 'farmer')], C, 134, 11)
    return s


def folk(s, kind, merchants, x, z, r):
    """Who lives here. The first of them is the elder; trades are filled in by the game."""
    y = s.G + 1
    for i, (n, job) in enumerate(merchants):
        a = math.pi * (.15 + .7 * i / (len(merchants) - 1)) + math.pi; X, Z = round(x + math.cos(a) * (r - 3)), round(z + math.sin(a) * (r - 3)); person(s.T, X, y, Z, math.degrees(math.atan2(-(x - X), z - Z)), n, job, kind, 'gold' if i == 0 else 'aqua', still=True, tags=('afElder' if i == 0 else 'afTrade', 'af_' + job))
    spots = [(int(a), int(b)) for a, b in zip(*np.nonzero(s.road))]; s.rng.shuffle(spots); jobs = ['mason', 'shepherd', 'fisherman', 'leatherworker', 'librarian', 'none', 'none', 'cleric']; n = 0
    for a, b in spots:
        if n >= 14: break
        h = int(s.H[a, b])
        if h and s.T.free(a, h + 1, b) and s.T.free(a, h + 2, b) and not s.T.free(a, h, b) and s.T.get(a, h, b) not in ('water', 'lava'): person(s.T, a, h + 1, b, s.rng.randint(-180, 180), None, s.rng.choice(jobs), kind); n += 1


if __name__ == '__main__':
    t0 = time.time(); key, out = sys.argv[1:3]; s = {'frost': frost, 'sylva': sylva, 'zahra': zahra, 'aeria': aeria, 'karak': karak, 'hanabi': hanabi}[key](sys.argv[4] if len(sys.argv) > 4 else None); print('built %.1fs' % (time.time() - t0))
    if len(sys.argv) > 3 and sys.argv[3] != '-': map_(s.T, sys.argv[3])
    s.finish(); s.T.join(); s.T.save(os.path.join(out, key + '.town')); print('done %.1fs' % (time.time() - t0))