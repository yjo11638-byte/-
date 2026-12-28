"""Houses of far countries: terraces of clay for the desert, deep eaves and paper windows for the hot springs, and what stands in the streets there."""
from dress import *

CLAY = [(['smooth_sandstone', 'smooth_sandstone', 'sandstone', 'smooth_sandstone'], 'cut_sandstone', 'smooth_sandstone'), (['calcite', 'white_terracotta', 'calcite', 'calcite'], 'cut_sandstone', 'smooth_sandstone'), (['packed_mud', 'packed_mud', 'mud_bricks', 'packed_mud'], 'mud_bricks', 'mud_brick'), (['white_terracotta', 'white_terracotta', 'white_terracotta', 'smooth_sandstone'], 'chiseled_sandstone', 'smooth_sandstone'), (['orange_terracotta', 'terracotta', 'orange_terracotta', 'orange_terracotta'], 'cut_sandstone', 'smooth_sandstone'), (['smooth_red_sandstone', 'smooth_red_sandstone', 'red_sandstone'], 'cut_red_sandstone', 'smooth_red_sandstone')]
TILE = ['cyan_glazed_terracotta[facing=north]', 'light_blue_glazed_terracotta[facing=north]', 'blue_glazed_terracotta[facing=north]', 'orange_glazed_terracotta[facing=north]', 'yellow_glazed_terracotta[facing=north]']


class Adobe(Home):
    """Boxes of clay on top of each other; every step back leaves a terrace."""
    def __init__(s, T, x, z, y, r, W, D, floors, st, rng, what=None, sign=None, kind=None):
        s.T, s.W, s.D, s.st, s.rng, s.n = T, W, D, st, rng, floors; f = s.f = Frame(T, x, y, z, r, W, D); s.what = what or rng.choice(['home', 'home', 'home', 'store', 'study']); s.sign = sign; s.trim = s.wood = 'acacia'; s.glass = st['glass']; s.keep = set(); s.jet = 0; s.stone = True; s.kind = 'clay'
        s.mud, s.trimstone, s.cap = rng.choice(CLAY); s.tile = rng.choice(TILE); s.hs = [5] + [5] * (floors - 1); s.B = sum(s.hs); s.P = []; s.rects = []; rect = [0, W - 1, 0, D - 1]
        for i in range(floors):
            s.rects.append(tuple(rect)); k = rng.choice(['front', 'left', 'right', 'corner']); cut = 3 if min(rect[1] - rect[0], rect[3] - rect[2]) > 7 else 2
            if k in ('front', 'corner'): rect[2] += cut
            if k in ('left', 'corner'): rect[0] += cut
            if k == 'right': rect[1] -= cut
            if rect[1] - rect[0] < 4 or rect[3] - rect[2] < 4: s.n = floors = i + 1; s.hs = s.hs[:floors]; s.B = sum(s.hs); break
        s.door = None; b = 0
        for u in range(W):
            for w in range(D): f.set(u, -1, w, 'sandstone'); f.set(u, -2, w, 'sandstone')
        for i, (u0, u1, w0, w1) in enumerate(s.rects):
            h = s.hs[i]; P = {(u, w) for u in range(u0, u1 + 1) for w in range(w0, w1 + 1)}; s.P.append(P)
            for u, w in P:
                edge = u in (u0, u1) or w in (w0, w1); f.set(u, b, w, 'acacia_planks' if i else 'cut_sandstone')
                for q in range(1, h): f.set(u, b + q, w, (s.trimstone if (u in (u0, u1) and w in (w0, w1) and q % 2) or q == 1 and i == 0 else s.pick(s.mud, u, b + q, w)) if edge else AIR)
                f.set(u, b + h, w, s.trimstone if edge else 'smooth_sandstone')
            s.face(i, b, h, u0, u1, w0, w1); b += h
        s.roofs(); s.hearth = None; s.steps_up(); s.gate(); s.furnish(); s.sun()
    def face(s, i, b, h, u0, u1, w0, w1):
        f, rng = s.f, s.rng; band = rng.random() < .6
        for d, run in s.runs(s.P[i]):
            (du, dw), (au, aw) = STEP[d], LINE[d]; n = len(run)
            for k, (u, w) in enumerate(run):
                if k % 2 == 0 and 0 < k < n - 1: f.put(u + du, b + h - 1, w + dw, f"stripped_acacia_log[axis={'z' if dw else 'x'}]")
                if band and d == 'north' and 0 < k < n - 1: f.set(u, b + h - 1, w, s.tile)
            spots = [round((k + .5) * n / max(1, n // 4)) for k in range(max(1, n // 4))]
            if d == 'north' and i == 0: c = spots[len(spots) // 2]; c = min(max(c, 2), n - 3); s.door = run[c]
            for c in spots:
                if not 0 < c < n - 1: continue
                u, w = run[c]
                if i == 0 and s.door and d == 'north' and abs(u - s.door[0]) < 3 or d != 'north' and rng.random() < .35: continue
                k = rng.choice(['arch', 'screen', 'screen', 'slit']) if i or d == 'north' else 'slit'
                if k == 'slit': f.set(u, b + 3, w, s.glass)
                elif k == 'arch' and c + 1 < n - 1:
                    a = run[c + 1]; [f.set(q[0], b + e, q[1], s.glass) for q in (run[c], a) for e in (2, 3)]
                    for q, y in zip((run[c], a), {(1, 0): ('west', 'east'), (0, 1): ('north', 'south')}[(au, aw)]): f.set(q[0], b + 3, q[1], f'{stairs(s.cap)}[facing={y},half=top]'); f.put(q[0] + du, b + 1, q[1] + dw, f'{slab(s.cap)}[type=top]'); rng.random() < .5 and f.put(q[0] + du, b + 2, q[1] + dw, rng.choice(s.st['pots']))
                else:
                    # a screened bay of turned wood
                    f.set(u, b + 2, w, s.glass); f.set(u, b + 3, w, s.glass)
                    if d == 'north' and f.free(u + du, b + 2, w + dw) and i: f.put(u + du, b + 1, w + dw, 'acacia_stairs[facing=south,half=top]'); f.put(u + du, b + 2, w + dw, 'acacia_fence'); f.put(u + du, b + 3, w + dw, 'acacia_fence'); f.put(u + du, b + 4, w + dw, 'acacia_slab[type=bottom]')
                    else: [f.put(u + du, b + e, w + dw, f'acacia_trapdoor[facing={d},half=bottom,open=true]') for e in (2, 3)]
    def roofs(s):
        f, rng, b = s.f, s.rng, 0; lofts = []
        for i, (u0, u1, w0, w1) in enumerate(s.rects):
            b += s.hs[i]; up = s.P[i + 1] if i + 1 < len(s.P) else set(); flat = s.P[i] - up
            for u, w in flat:
                if u in (u0, u1) or w in (w0, w1):
                    f.set(u, b + 1, w, s.pick(s.mud, u, b + 1, w)); (u + w) % 3 and f.set(u, b + 2, w, f'{slab(s.cap)}[type=bottom]'); u in (u0, u1) and w in (w0, w1) and f.set(u, b + 2, w, s.trimstone)
            lofts.append((b, sorted(q for q in flat if q[0] not in (u0, u1) and q[1] not in (w0, w1))));
        s.lofts = lofts; b, inner = lofts[-1]; u0, u1, w0, w1 = s.rects[-1]; mu, mw = (u0 + u1) // 2, (w0 + w1) // 2; half = min(u1 - u0, w1 - w0) // 2; k = rng.random(); s.crown = None
        if k < .34 and half >= 2:
            # a dome on a drum
            R = half - .2; mat = rng.choice([['waxed_oxidized_cut_copper'], ['calcite', 'calcite', 'smooth_quartz'], ['cyan_terracotta', 'prismarine_bricks', 'cyan_terracotta'], ['smooth_sandstone']]); s.crown = 'dome'
            for q in range(0, int(R * 1.35) + 3):
                rad = R if q < 2 else R * math.sqrt(max(0, 1 - ((q - 1) / (R * 1.35 + 1)) ** 2))
                for u in range(u0, u1 + 1):
                    for w in range(w0, w1 + 1):
                        e = math.hypot(u - mu, w - mw)
                        if e <= rad + .3: f.set(u, b + 1 + q, w, (s.pick(mat, u, q, w) if q > 1 else s.tile if q == 1 else s.pick(s.mud, u, b + q, w)) if e > rad - 1.1 or q > R * 1.35 else AIR)
            f.put(mu, b + int(R * 1.35) + 4, mw, 'gold_block'); f.put(mu, b + int(R * 1.35) + 5, mw, 'lightning_rod[facing=up]')
        elif k < .58 and half >= 3:
            # a tower that catches the wind
            cu, cw = rng.choice([u0 + 1, u1 - 3]), w1 - 3; s.crown = 'wind'
            for q in range(1, 8):
                for a in range(3):
                    for c in range(3):
                        rim = a != 1 or c != 1; mid = a == 1 or c == 1; f.set(cu + a, b + q, cw + c, ('acacia_fence' if 3 < q < 7 and mid else s.trimstone if q in (3, 7) else s.pick(s.mud, cu + a, b + q, cw + c)) if rim else AIR)
            for a in range(-1, 4):
                for c in range(-1, 4): f.put(cu + a, b + 8, cw + c, f'{slab(s.cap)}[type=bottom]')
            f.set(cu + 1, b + 8, cw + 1, s.trimstone)
    def steps_up(s):
        f = s.f; b = 0; s.climbs = False; spots = {}
        for i, h in enumerate(s.hs[:-1]):
            q = [(u, w) for u, w in s.P[i + 1] if all((u + a, w + c) in s.P[i + 1] and (u + a, w + c) in s.P[i] for a in (-1, 0, 1) for c in (-1, 0, 1))]; back = max(w for _, w in q); us = [u for u, w in q if w == back]; u = max(us) if i % 2 == 0 else min(us)
            for e in range(1, h + 1): f.set(u, b + e, back, 'ladder[facing=north]'); f.set(u, b + e, back + 1, s.trimstone) if not solid(f.get(u, b + e, back + 1)) else None
            s.keep |= {(u, back), (u, back - 1)}; b += h
    def gate(s):
        f, rng, st = s.f, s.rng, s.st; u, w = s.door; c = rng.choice(st['awn'])
        for a in (-2, -1, 0, 1, 2):
            for q in range(1, 5):
                if 0 < u + a < s.W - 1: f.set(u + a, q, w, s.tile if (abs(a) == 1 and q < 4) or q == 4 and abs(a) < 2 else s.trimstone if abs(a) == 2 else f.get(u + a, q, w))
        f.set(u, 1, w, 'acacia_door[facing=south,half=lower,hinge=left,open=false]'); f.set(u, 2, w, 'acacia_door[facing=south,half=upper,hinge=left,open=false]'); f.set(u, 3, w, s.glass); s.keep |= {(u, w + 1), (u, w + 2)}
        if rng.random() < .62 or s.what in SHOPS:
            for a in range(-2, 3): m = (c if a % 2 else 'white') + '_wool'; f.put(u + a, 4, w - 1, m); f.put(u + a, 3, w - 2, m)
            for a in (-2, 2): f.free(u + a, 1, w - 2) and [f.put(u + a, q, w - 2, 'acacia_fence') for q in (1, 2)]
            f.put(u + 1, 3, w - 1, st['light'] + '[hanging=true]')
        else: f.put(u - 1, 3, w - 1, 'acacia_fence') if False else f.put(u + 2, 3, w - 1, f'wall_torch[facing=north]')
        if s.sign: x, z = s.f.at(u - 2, w - 1); s.T.free(x, f.y + 2, z) and f.thing(u - 2, 2, w - 1, 'acacia_wall_sign[facing=north]', {**sign_text('', s.sign), 'id': 'minecraft:sign'})
        for a in range(0, s.W):
            if abs(a - u) > 2 and rng.random() < .42 and f.free(a, 1, w - 1) and not f.free(a, 0, w - 1): f.set(a, 1, w - 1, rng.choice(['decorated_pot[facing=north]', 'decorated_pot[facing=north]', 'barrel[facing=up]', 'terracotta', 'potted_cactus', 'acacia_stairs[facing=south,half=bottom]', 'red_terracotta', 'hay_block']))
    def sun(s):
        """Rugs, cushions, pots and shade on the terraces."""
        f, rng = s.f, s.rng
        for i, (b, inner) in enumerate(s.lofts):
            free = [q for q in inner if f.free(q[0], b + 1, q[1])]
            if len(free) < 4: continue
            c = rng.choice(['red', 'orange', 'cyan', 'purple', 'yellow', 'magenta'])
            if len(free) > 11 and rng.random() < .6:
                us, ws = [q[0] for q in free], [q[1] for q in free]; u0, u1, w0, w1 = min(us), max(us), min(ws), max(ws); u1 = min(u1, u0 + 4); w1 = min(w1, w0 + 3)
                for u in (u0, u1):
                    for w in (w0, w1): [f.put(u, b + e, w, 'acacia_fence') for e in (1, 2, 3)]
                for u in range(u0, u1 + 1):
                    for w in range(w0, w1 + 1): f.put(u, b + 4, w, ((c if (u - u0) % 2 else 'white') + '_wool')); (u, w) in free and u not in (u0, u1) and f.put(u, b + 1, w, (c if (u + w) % 2 else 'white') + '_carpet')
            for q in free:
                if f.free(q[0], b + 1, q[1]) and rng.random() < .16: f.set(q[0], b + 1, q[1], rng.choice(['decorated_pot[facing=north]', 'potted_cactus', 'barrel[facing=up]', 'acacia_stairs[facing=south,half=bottom]', 'hay_block', c + '_wool', 'azalea', 'lantern']))


def adobe(T, x, z, y, r, W, D, floors, st, rng, what=None, sign=None, **k): return Adobe(T, x, z, y, r, W, D, floors, st, rng, what, sign)


class Machiya(Home):
    """A town house of dark wood and paper: a veranda under its own roof, lattices, a cloth over the door, lanterns."""
    def __init__(s, T, x, z, y, r, W, D, floors, st, rng, what=None, sign=None, **k):
        super().__init__(T, x, z, y, r, W, D, floors, st, rng, what, sign, k.get('kind') if k.get('kind') in ('eaves', 'gable') else None, yard=False); f = s.f; u, w = s.door; tile = s.pick(s.rf, 0, 0, 0)
        if floors > 1:
            for d, run in s.runs(s.P[0]):
                (du, dw), (au, aw) = STEP[d], LINE[d]
                if d == 'south': continue
                for k, (a, c) in enumerate(run):
                    f.put(a + du, 5, c + dw, f'{stairs(s.pick(s.rf, a, 5, c))}[facing={OPP[d]},half=bottom]'); f.put(a + du, 4, c + dw, f'{s.trim}_stairs[facing={OPP[d]},half=top]') if k % 3 == 0 else None
                    if d == 'north': f.put(a, 4, c - 2, f'{slab(s.pick(s.rf, a, 4, c))}[type=top]')
                if d == 'north': [(f.put(a, 5, -1, f'{stairs(tile)}[facing=south,half=bottom]'), f.put(a, 4, -2, f'{slab(tile)}[type=top]')) for a in (-1, W)]
        for a in range(W):
            if f.free(a, 1, -1) and solid(f.get(a, 0, -1)): f.set(a, 0, -1, whole(s.wood) if a % 2 else f'stripped_{s.wood}_wood')
            if abs(a - u) > 1 and 'pane' in f.get(a, 2, 0): rng.random() < .7 and [f.put(a, e, -1, f'{s.trim}_fence' if (a % 2) else f'{s.trim}_trapdoor[facing=north,half=bottom,open=true]') for e in (1, 2, 3)]
        c = rng.choice(['red', 'blue', 'purple', 'white', 'pink', 'black'])
        for a in (-1, 1): flag(T, *s.place(u + a, 3, -1), turned('x[facing=north]', r)[9:-1], c, 'bloom') if f.free(u + a, 3, -1) else None
        for a in (-2, 2):
            if f.free(u + a, 3, -1) and 0 <= u + a < W: f.set(u + a, 3, -1, 'ochre_froglight[axis=y]'); f.put(u + a, 2, -1, f'{s.trim}_trapdoor[facing=north,half=top,open=false]'); f.put(u + a, 4, -1, f'{slab(s.trim)}[type=bottom]')
        for a in range(W):
            if abs(a - u) > 2 and f.free(a, 1, -1) and rng.random() < .3: f.set(a, 1, -1, rng.choice(['potted_bamboo', 'potted_cherry_sapling', 'barrel[facing=up]', 'decorated_pot[facing=north]', 'azalea', f'{stairs(s.wood)}[facing=south,half=bottom]']))
    def place(s, u, y, w): x, z = s.f.at(u, w); return x, s.f.y + y, z


def machiya(T, x, z, y, r, W, D, floors, st, rng, what=None, sign=None, **k): return Machiya(T, x, z, y, r, W, D, floors, st, rng, what, sign, **k)


# ---- things of one town only ------------------------------------------------------------------------------------------------
def toro(T, x, y, z, moss=False):
    """A stone lantern."""
    m = 'mossy_stone_brick' if moss else 'stone_brick'; T.set(x, y + 1, z, whole(m)); T.set(x, y + 2, z, m + '_wall'); T.set(x, y + 3, z, 'shroomlight'); T.set(x, y + 4, z, slab(m) + '[type=bottom]')
    for d, (a, b) in STEP.items(): T.put(x + a, y + 3, z + b, f'dark_oak_trapdoor[facing={d},half=bottom,open=true]')


def runestone(T, x, y, z, rng):
    h = rng.randint(3, 5); T.disc(x, z, 1.5, y, y, 'cobbled_deepslate')
    for q in range(1, h + 1): T.set(x, y + q, z, 'chiseled_deepslate' if q == h - 1 else 'polished_deepslate'); q < h - 1 and T.put(x + 1, y + q, z, 'polished_deepslate')
    T.set(x, y + h + 1, z, 'polished_deepslate_slab[type=bottom]'); T.put(x - 1, y + 1, z, 'soul_lantern'); T.put(x + 1, y + h - 1, z, 'polished_deepslate_stairs[facing=west,half=bottom]')


def rack(T, x, y, z, along, rng, hide=('brown', 'white', 'orange')):
    """Hides or fish drying on a frame."""
    a, b = (1, 0) if along == 'x' else (0, 1)
    for k in (0, 4): [T.set(x + a * k, y + q, z + b * k, 'spruce_fence') for q in (1, 2, 3)]
    for k in range(5): T.set(x + a * k, y + 4, z + b * k, f'stripped_spruce_log[axis={along}]')
    c = rng.choice(hide); [T.set(x + a * k, y + q, z + b * k, c + '_stained_glass_pane') for k in (1, 2, 3) for q in (2, 3)]


def sled(T, x, y, z, rng):
    for k in range(3): T.set(x + k, y + 1, z, 'spruce_slab[type=top]' if k else 'spruce_stairs[facing=west,half=bottom]'); T.put(x + k, y + 1, z + 1, 'spruce_trapdoor[facing=south,half=bottom,open=true]'); T.put(x + k, y + 1, z - 1, 'spruce_trapdoor[facing=north,half=bottom,open=true]')
    T.set(x + 1, y + 2, z, 'barrel[facing=up]'); T.set(x + 2, y + 2, z, rng.choice(['white_wool', 'hay_block', 'barrel[facing=east]']))


def crystal(T, x, y, z, rng, mats=('amethyst_block', 'amethyst_block', 'purple_stained_glass', 'pearlescent_froglight')):
    """A tuft of crystals leaning apart."""
    for k in range(rng.randint(3, 5)):
        a = rng.random() * 6.28; l = rng.uniform(.1, .45); h = rng.randint(3, 8)
        for q in range(h):
            X, Z = round(x + math.cos(a) * (l * q + .6)), round(z + math.sin(a) * (l * q + .6)); T.set(X, y + 1 + q, Z, rng.choice(mats)); q < 2 and T.set(X, y + q, Z, 'amethyst_block')


def oreheap(T, x, y, z, rng):
    for a in range(-2, 3):
        for b in range(-2, 3):
            h = 3 - max(abs(a), abs(b)) - (rng.random() < .4)
            for q in range(1, h + 1): T.put(x + a, y + q, z + b, rng.choice(['raw_iron_block', 'raw_copper_block', 'deepslate_gold_ore', 'coal_block', 'raw_copper_block', 'deepslate_iron_ore', 'deepslate_copper_ore', 'cobbled_deepslate']))


def stack(T, x, y, z, h, rng):
    """A smoking chimney of brick and copper."""
    for q in range(1, h + 1):
        T.disc(x, z, 1.45 if q < h * .6 else 1.05, y + q, y + q, 'waxed_cut_copper' if q % 7 == 0 else lambda a, b, c: weather(['deepslate_bricks', 'polished_blackstone_bricks', 'cracked_deepslate_bricks'], a, b, c))
    T.set(x, y + h + 1, z, 'campfire[lit=true,signal_fire=true]'); [T.put(x + a, y + h + 1, z + b, f'waxed_copper_trapdoor[facing={d},half=bottom,open=true]') for d, (a, b) in STEP.items()]


def pond(T, H, x, y, z, r, rng, edge=('mossy_cobblestone', 'stone', 'andesite', 'cobblestone')):
    for a in range(-int(r) - 2, int(r) + 3):
        for b in range(-int(r) - 2, int(r) + 3):
            d = math.hypot(a, b * 1.2) + math.sin(a * .9 + b * .6) * .7
            if d < r: T.set(x + a, y, z + b, 'water'); T.set(x + a, y - 1, z + b, 'water' if d < r - 1.4 else 'clay'); T.set(x + a, y - 2, z + b, 'sand'); rng.random() < .1 and T.set(x + a, y + 1, z + b, 'lily_pad')
            elif d < r + 1.2: T.set(x + a, y, z + b, weather(list(edge), x + a, y, z + b)); rng.random() < .35 and T.put(x + a, y + 1, z + b, rng.choice(['mossy_cobblestone', 'stone_button[face=floor,facing=north]', 'fern', 'moss_carpet', 'cobblestone_slab[type=bottom]']))
