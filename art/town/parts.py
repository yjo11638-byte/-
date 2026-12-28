"""Houses, ships, trees, towers and street furniture for every town."""
import math, random
from kit import *

POTS = ['potted_poppy', 'potted_blue_orchid', 'potted_allium', 'potted_azure_bluet', 'potted_red_tulip', 'potted_cornflower', 'potted_fern', 'potted_oxeye_daisy']


def style(**k):
    s = dict(base=['cobblestone', 'cobblestone', 'stone_bricks', 'andesite', 'mossy_cobblestone'], wall=['calcite'], post='dark_oak_log', trim='dark_oak', roof=['dark_oak'], ridge=None, floor='spruce_planks', door='dark_oak', wood='spruce',
             glass='glass_pane', chimney='bricks', light='lantern', steep=0.35, stone=0.3, shutters=True)
    s.update(k); return s


def pick(rng, q): return q if isinstance(q, str) else rng.choice(q)
def stairs(m): return m + '_stairs'
def slab(m): return m + '_slab'
WHOLE = {'brick': 'bricks', 'stone_brick': 'stone_bricks', 'deepslate_tile': 'deepslate_tiles', 'deepslate_brick': 'deepslate_bricks', 'nether_brick': 'nether_bricks', 'red_nether_brick': 'red_nether_bricks', 'mud_brick': 'mud_bricks', 'tuff_brick': 'tuff_bricks', 'polished_blackstone_brick': 'polished_blackstone_bricks',
         'prismarine_brick': 'prismarine_bricks', 'quartz': 'quartz_block', 'resin_brick': 'resin_bricks', 'end_stone_brick': 'end_stone_bricks', 'mossy_stone_brick': 'mossy_stone_bricks', 'purpur': 'purpur_block', 'cinnabar_brick': 'cinnabar_bricks', 'sulfur_brick': 'sulfur_bricks'}
WOODS = ('oak', 'spruce', 'birch', 'jungle', 'acacia', 'dark_oak', 'mangrove', 'cherry', 'pale_oak', 'bamboo', 'crimson', 'warped')
def whole(m): return m + '_planks' if m in WOODS else WHOLE.get(m, m)
def sign_text(*rows):
    rows = list(rows) + [''] * (4 - len(rows))
    side = {'messages': rows, 'color': 'black', 'has_glowing_text': False}
    return {'id': 'minecraft:hanging_sign', 'front_text': side, 'back_text': side, 'is_waxed': True}


def roof(f, u0, u1, w0, w1, y, along, m, trim, wall, rng, steep=False, window=None, eave=1):
    """A gable roof. along 'w': the gable looks at the street; along 'u': the eaves do. Gives the height of the ridge."""
    if along == 'w': S = lambda a, h, b, s: f.set(a, h, b, s); lo, hi = 'east', 'west'; a0, a1, b0, b1 = u0, u1, w0, w1; toward = ('south', 'north')
    else: S = lambda a, h, b, s: f.set(b, h, a, s); lo, hi = 'south', 'north'; a0, a1, b0, b1 = w0, w1, u0, u1; toward = ('east', 'west')
    l, r, h = a0 - eave, a1 + eave, y; full = whole(m); k = 0
    while l <= r:
        for b in range(b0 - eave, b1 + eave + 1):
            end = b in (b0 - eave, b1 + eave)
            if l == r: S(l, h, b, slab(m) if not steep else full); continue
            if steep and k:
                S(l, h, b, full); S(r, h, b, full); S(l, h + 1, b, f'{stairs(m)}[facing={lo},half=bottom]'); S(r, h + 1, b, f'{stairs(m)}[facing={hi},half=bottom]')
            else: S(l, h, b, f'{stairs(m)}[facing={lo},half=bottom]'); S(r, h, b, f'{stairs(m)}[facing={hi},half=bottom]')
            if end and r - l > 2:
                S(l + 1, h, b, f'{stairs(trim)}[facing={hi},half=top]'); S(r - 1, h, b, f'{stairs(trim)}[facing={lo},half=top]')
        tall = 2 if steep and k else 1
        for q in range(tall):
            for a in range(l + 1, r):
                S(a, h + q, b0, wall); S(a, h + q, b1, wall)
                for b in range(b0 + 1, b1): S(a, h + q, b, AIR)
        h += tall; l += 1; r -= 1; k += 1
    mid = (a0 + a1) // 2
    if a1 - a0 >= 6:
        for b, out in ((b0, -1), (b1, 1)):
            S(mid, y + 1, b, window or 'glass_pane'); S(mid, y + 2, b, window or 'glass_pane')
            if a1 - a0 >= 10:
                for q in (mid - 2, mid + 2): S(q, y + 1, b, window or 'glass_pane')
    return h


def furnish(f, u0, u1, w0, w1, y, what, rng, wood='spruce'):
    """Things along the walls of a room; the middle stays free to walk."""
    def side(u, w):
        return 'south' if w == w0 else 'north' if w == w1 else 'east' if u == u0 else 'west'
    spots = [(u, w) for u in range(u0, u1 + 1) for w in range(w0, w1 + 1) if u in (u0, u1) or w in (w0, w1)]; rng.shuffle(spots)
    def near_door(u, w):
        return any('door' in f.get(u + a, y, w + b) for a, b in ((0, -1), (0, 1), (1, 0), (-1, 0), (0, -2), (0, 2)))
    def ok(u, w): return f.free(u, y, w) and not near_door(u, w) and not f.free(u, y - 1, w) and 'stairs' not in f.get(u, y + 1, w)
    sets = {'home': ['crafting_table', 'furnace', 'barrel', 'barrel', 'bookshelf', 'cauldron', 'pot', 'smoker', 'loom', 'chest'], 'bed': ['bed', 'bed', 'chest', 'bookshelf', 'pot', 'barrel'], 'shop': ['barrel', 'barrel', 'decorated_pot', 'chest', 'bookshelf', 'cartography_table', 'pot', 'loom'],
            'smith': ['anvil', 'blast_furnace', 'blast_furnace', 'grindstone', 'smithing_table', 'barrel', 'cauldron', 'chest'], 'study': ['bookshelf', 'bookshelf', 'bookshelf', 'lectern', 'cartography_table', 'enchanting_table', 'brewing_stand', 'pot', 'chest'],
            'inn': ['barrel', 'barrel', 'smoker', 'cauldron', 'barrel', 'bookshelf', 'pot'], 'store': ['barrel', 'barrel', 'barrel', 'hay_block', 'chest', 'composter', 'bone_block', 'barrel'], 'chapel': ['bookshelf', 'lectern', 'candles', 'candles', 'pot']}[what]
    area = (u1 - u0 + 1) * (w1 - w0 + 1); want = min(len(spots) // 2, 3 + area // 9)
    for u, w in spots:
        if want <= 0: break
        if not ok(u, w): continue
        d = side(u, w); q = rng.choice(sets); want -= 1
        if q == 'bed':
            dx, dz = STEP[d]
            if ok(u + dx, w + dz):
                back = DIRS[(DIRS.index(d) + 2) % 4]; c = rng.choice(['blue', 'white', 'cyan', 'red', 'yellow'])
                f.set(u, y, w, f'{c}_bed[facing={back},part=head,occupied=false]'); f.set(u + dx, y, w + dz, f'{c}_bed[facing={back},part=foot,occupied=false]')
        elif q == 'pot': f.set(u, y, w, rng.choice(POTS))
        elif q == 'candles': f.set(u, y, w, 'white_candle[candles=%d,lit=true]' % rng.randint(2, 4))
        elif q in ('furnace', 'smoker', 'blast_furnace'): f.set(u, y, w, f'{q}[facing={d},lit=false]')
        elif q in ('chest', 'loom', 'lectern', 'decorated_pot'): f.set(u, y, w, f'{q}[facing={d}]')
        elif q == 'anvil': f.set(u, y, w, f'anvil[facing={DIRS[(DIRS.index(d) + 1) % 4]}]')
        elif q == 'grindstone': f.set(u, y, w, f'grindstone[face=floor,facing={d}]')
        elif q == 'barrel':
            f.set(u, y, w, f'barrel[facing={rng.choice(["up", d])}]')
            if rng.random() < .3 and f.free(u, y + 1, w): f.set(u, y + 1, w, rng.choice(POTS + ['lantern', 'barrel[facing=up]']))
        elif q == 'bookshelf':
            f.set(u, y, w, q)
            if f.free(u, y + 1, w): f.set(u, y + 1, w, q)
        else: f.set(u, y, w, q)
    if u1 - u0 >= 4 and w1 - w0 >= 4:
        for _ in range(3 if what == 'inn' else 1):
            u, w = rng.randint(u0 + 1, u1 - 1), rng.randint(w0 + 1, w1 - 1)
            if ok(u, w) and what in ('home', 'inn', 'shop', 'study'):
                f.set(u, y, w, f'{wood}_fence'); f.set(u, y + 1, w, rng.choice(['white_carpet', 'brown_carpet', 'light_gray_carpet']))
                for d in ('east', 'west'):
                    a = u + (1 if d == 'east' else -1)
                    if ok(a, w): f.set(a, y, w, f'{stairs(wood)}[facing={d},half=bottom]')


def house(T, x, z, y, r, W, D, floors, st, rng, what=None, sign=None):
    """A lived-in house. The lot is W by D; eaves and upper floors reach out one or two blocks more."""
    f = Frame(T, x, y, z, r, W, D); wall = pick(rng, st['wall']); m = pick(rng, st['roof']); trim = st['trim']; post = st['post']; wood = st['wood']; glass = st['glass']
    stone = rng.random() < st['stone']; what = what or rng.choice(['home', 'home', 'home', 'shop', 'study', 'store'])
    base = st['base']; hs = [5] + [4] * (floors - 1); b = 0; oh = 0 if stone or floors < 2 else 1; sp = 4 if W % 4 in (1, 3) else 3
    f.box(0, -2, 0, W - 1, -1, D - 1, 'cobblestone')
    door = W // 2 if W % 2 else W // 2 - 1
    if W >= 9 and rng.random() < .5: door = rng.choice([2, W - 3])
    for i, h in enumerate(hs):
        o = oh if i else 0; u0, u1, w0, w1 = -o, W - 1 + o, -o, D - 1 + o
        f.box(u0, b, w0, u1, b, w1, st['floor'])
        f.box(u0 + 1, b + 1, w0 + 1, u1 - 1, b + h - 1, w1 - 1, AIR)
        for u in range(u0, u1 + 1):
            for w in range(w0, w1 + 1):
                if not (u in (u0, u1) or w in (w0, w1)): continue
                corner = u in (u0, u1) and w in (w0, w1); line = u - u0 if w in (w0, w1) else w - w0; length = (u1 - u0) if w in (w0, w1) else (w1 - w0)
                is_post = corner or (line % sp == 0 and length - line >= 2)
                if i and not stone: f.set(u, b, w, f'{post}[axis={"x" if w in (w0, w1) and not corner else "z"}]')
                for q in range(1, h):
                    if i == 0 or stone: f.set(u, b + q, w, (post + '[axis=y]') if corner and not stone else rng.choice(base))
                    else: f.set(u, b + q, w, (post + '[axis=y]') if is_post else wall)
        # windows in the bays, with shutters and flowers
        for face in range(4):
            n = W if face % 2 == 0 else D; span = (u1 - u0) if face % 2 == 0 else (w1 - w0)
            for k in range(2, span - 1, sp if not (i == 0) else max(4, sp)):
                c = k if sp == 4 else k
                if face == 0: u, w, du, dw, d = u0 + c, w0, 0, -1, 'north'
                elif face == 2: u, w, du, dw, d = u0 + c, w1, 0, 1, 'south'
                elif face == 1: u, w, du, dw, d = u1, w0 + c, 1, 0, 'east'
                else: u, w, du, dw, d = u0, w0 + c, -1, 0, 'west'
                if i == 0 and face == 0 and abs(u - door) < 2: continue
                if 'log' in f.get(u, b + 2, w) or 'log' in f.get(u, b + 2, w).split('[')[0]: continue
                f.set(u, b + 2, w, glass); f.set(u, b + 3, w, glass) if h > 4 or stone else None
                if i and st['shutters'] and h == 4:
                    for q in (-1, 1):
                        a, e = (u + q, w) if face % 2 == 0 else (u, w + q)
                        if f.free(a + du, b + 2, e + dw): f.put(a + du, b + 2, e + dw, f'{wood}_trapdoor[facing={d},half=bottom,open=true]')
                    if rng.random() < .4 and f.free(u + du, b + 1, w + dw):
                        f.put(u + du, b + 1, w + dw, f'{wood}_trapdoor[facing={d},half=top,open=false]'); f.put(u + du, b + 2, w + dw, rng.choice(POTS))
        # the way up
        if i < floors - 1 and W >= 9 and D >= 7:
            ww = D - 2
            for q in range(h):
                f.set(2 + q, b + 1 + q, ww, f'{stairs(wood)}[facing=east,half=bottom]'); f.box(2 + q, b + 1, ww, 2 + q, b + q, ww, whole(wood)) if q else None
        room = what if i == 0 else rng.choice(['bed', 'bed', 'study' if what == 'study' else 'home', 'store'])
        furnish(f, u0 + 1, u1 - 1, w0 + 1, w1 - (2 if W >= 9 and D >= 7 and floors > 1 else 1), b + 1, room, rng, wood)
        b += h
    # openings for the stairs, cut after the floors are laid
    if W >= 9 and D >= 7:
        b = 0
        for i, h in enumerate(hs[:-1]):
            for q in range(max(0, h - 4), h):
                f.set(2 + q, b + h, D - 2, AIR if q < h - 1 else f'{stairs(wood)}[facing=east,half=bottom]')
                for e in (1, 2, 3):
                    if q >= 0 and not f.free(2 + q, b + h + e, D - 2) and 'stairs' not in f.get(2 + q, b + h + e, D - 2): f.set(2 + q, b + h + e, D - 2, AIR)
            b += h
    elif floors > 1:
        b = 0
        for h in hs[:-1]:
            for q in range(1, h + 1): f.set(1, b + q, D - 2, 'ladder[facing=north]')
            b += h
    b = sum(hs); o = oh; u0, u1, w0, w1 = -o, W - 1 + o, -o, D - 1 + o
    f.box(u0, b, w0, u1, b, w1, st['floor'])
    # lamps, door, step
    y0 = 0
    for h in hs:
        f.put(W // 2, y0 + h - 1, D // 2, 'lantern[hanging=true]'); y0 += h
    f.set(door, 1, 0, f"{st['door']}_door[facing=south,half=lower,hinge=left,open=false]"); f.set(door, 2, 0, f"{st['door']}_door[facing=south,half=upper,hinge=left,open=false]")
    f.put(door, 3, -1, f'{slab(wood)}[type=top]' if not oh else AIR)
    if oh:
        for u in range(0, W, max(3, sp)): f.put(u, 4, -1, f'{stairs(trim)}[facing=south,half=top]')
        f.put(door + 1 if door + 1 < W else door - 1, 4, -1, f"{st['light']}[hanging=true]")
    else: f.put(door + 1, 2, -1, f'wall_torch[facing=north]')
    if sign:
        a = door - 1 if door > 0 else door + 1
        f.set(a, 3, -1, f"{st['wood']}_planks" if False else AIR); f.thing(a, 3, -1, f'{wood}_wall_hanging_sign[facing=east]', sign_text('', sign))
    along = 'w' if W <= D + 2 and rng.random() < .72 else 'u'
    if st.get('flat'):
        top = b + 1
        for u in range(u0, u1 + 1):
            for w in range(w0, w1 + 1):
                if u in (u0, u1) or w in (w0, w1): f.set(u, b + 1, w, wall if not stone else rng.choice(base)); (u + w) % 2 == 0 and f.set(u, b + 2, w, slab(st['flat']))
                elif rng.random() < .04: f.set(u, b + 1, w, rng.choice(['barrel[facing=up]', 'hay_block', 'composter'] + POTS))
    else:
        steep = rng.random() < st['steep'] and min(u1 - u0, w1 - w0) <= 11
        top = roof(f, u0, u1, w0, w1, b, along, m, trim, wall if not stone else rng.choice(base), rng, steep, glass)
        # dormers on long eaves
        if along == 'u' and W >= 9:
            for c in range(2, W - 2, 5):
                g = b + 1
                for a in range(-1, 2):
                    for q in range(3): f.set(c + a, g + q, w0 + 1, glass if a == 0 and q < 2 else wall)
                    for d in range(2, 6):
                        for q in range(3):
                            if a == 0 or True: f.set(c + a, g + q, w0 + d, AIR) if abs(a) < 1 and 'stairs' in f.get(c + a, g + q, w0 + d) else None
                for d in range(0, 5):
                    f.set(c - 2, g + 2, w0 + d, f'{stairs(m)}[facing=east,half=bottom]'); f.set(c + 2, g + 2, w0 + d, f'{stairs(m)}[facing=west,half=bottom]')
                    f.set(c - 1, g + 3, w0 + d, f'{stairs(m)}[facing=east,half=bottom]'); f.set(c + 1, g + 3, w0 + d, f'{stairs(m)}[facing=west,half=bottom]'); f.set(c, g + 4, w0 + d, slab(m)); f.set(c, g + 3, w0 + d, whole(m))
        if rng.random() < .75:
            u, w = rng.choice([1, W - 2]), rng.randint(2, max(2, D - 4))
            f.box(u, b + 1, w, u, top + 1, w, st['chimney'])
            f.put(u, top + 2, w, 'campfire[lit=true,facing=north,signal_fire=false]' if rng.random() < .5 else 'brick_wall' if st['chimney'] == 'bricks' else 'cobblestone_wall')
    return f, top


# ---- green ---------------------------------------------------------------------------------------------------------
def blob(T, cx, cy, cz, r, state, rng, flat=.72, gaps=.08):
    R = int(r + 1)
    for dx in range(-R, R + 1):
        for dz in range(-R, R + 1):
            for dy in range(-R, R + 1):
                d = math.sqrt(dx * dx + dz * dz + (dy / flat) ** 2)
                if d <= r - rng.random() * .9 and rng.random() > gaps: T.put(cx + dx, cy + dy, cz + dz, state)


def tree(T, x, y, z, h, r, rng, wood='oak', leaf=None):
    """y is the ground block; the trunk starts above it."""
    leaf = leaf or wood + '_leaves'; leaf = leaf + '[persistent=true,distance=1]'
    for q in range(1, h + 1): T.set(x, y + q, z, wood + '_log[axis=y]')
    if h > 7:
        for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            T.put(x + a, y + 1, z + b, wood + '_wood')
            if rng.random() < .5: T.put(x + a, y + 2, z + b, wood + '_wood')
    blob(T, x, y + h, z, r, leaf, rng)
    for _ in range(2 + h // 3):
        a = rng.random() * 6.28; d = r * .75; q = rng.uniform(-r * .5, r * .3)
        bx, by, bz = x + math.cos(a) * d, y + h + q, z + math.sin(a) * d
        for k in range(int(d)): T.set(int(x + math.cos(a) * k), int(y + h - 2 + (q + 2) * k / d), int(z + math.sin(a) * k), wood + '_wood')
        blob(T, int(bx), int(by), int(bz), r * .62, leaf, rng)


def cypress(T, x, y, z, h, rng, leaf='azalea_leaves', wood='spruce'):
    leaf = rng.choice([leaf, 'spruce_leaves', 'spruce_leaves']) + '[persistent=true,distance=1]'
    T.set(x, y + 1, z, wood + '_log[axis=y]')
    for q in range(2, h + 3):
        t = (q - 1) / (h + 2); r = 0 if t > .84 else 1.05 if t > .55 or q == 2 else 1.5 if .12 < t < .42 else 1.05
        for a in range(-1, 2):
            for b in range(-1, 2):
                if math.hypot(a, b) <= r and (a or b or t > .7): T.put(x + a, y + q, z + b, leaf)
        if t <= .7: T.set(x, y + q, z, wood + '_log[axis=y]')

def pine(T, x, y, z, h, rng, snow=False):
    leaf = 'spruce_leaves[persistent=true,distance=1]'
    for q in range(1, h): T.set(x, y + q, z, 'spruce_log[axis=y]')
    for q in range(3, h + 2):
        t = 1 - (q - 3) / (h - 1.0); r = (t * h * .30 + .4) * (1 if q % 3 else .62)
        for a in range(-7, 8):
            for b in range(-7, 8):
                if math.hypot(a, b) <= r: T.put(x + a, y + q, z + b, leaf)
    if snow:
        for a in range(-7, 8):
            for b in range(-7, 8):
                for q in range(h + 3, 2, -1):
                    if 'leaves' in T.get(x + a, y + q, z + b):
                        T.put(x + a, y + q + 1, z + b, 'snow[layers=%d]' % rng.randint(1, 3)); break


# ---- streets -------------------------------------------------------------------------------------------------------
def lamp(T, x, y, z, rng, tall=4, post='dark_oak_fence', foot='polished_andesite', light='lantern'):
    T.set(x, y + 1, z, foot)
    for q in range(2, tall + 1): T.set(x, y + q, z, post)
    T.set(x, y + tall + 1, z, whole('dark_oak') if 'dark_oak' in post else foot)
    for a, b in ((1, 0), (-1, 0)):
        T.put(x + a, y + tall + 1, z + b, 'dark_oak_trapdoor[facing=%s,half=top,open=false]' % ('east' if a > 0 else 'west')); T.put(x + a, y + tall, z + b, light + '[hanging=true]')


def stall(T, x, y, z, r, rng, colors, goods=None):
    f = Frame(T, x, y, z, r, 5, 4); c = rng.choice(colors)
    for u in (0, 4):
        for w in (0, 3): f.box(u, 1, w, u, 3, w, 'spruce_fence')
    for u in range(-1, 6):
        for w in range(-1, 4):
            col = c if u % 2 else 'white'
            f.put(u, 4 if w >= 1 else 3 if w == -1 else 4, w, col + '_wool' if w in (0, 1, 2, 3) else col + '_carpet' if False else col + '_wool')
    goods = goods or rng.choice([['melon', 'pumpkin', 'hay_block'], ['barrel[facing=up]', 'decorated_pot'], ['bookshelf', 'cartography_table'], ['blue_wool', 'red_wool', 'yellow_wool'], ['composter', 'melon'], ['honeycomb_block', 'barrel[facing=up]'], ['copper_block', 'iron_block', 'anvil'], ['dried_kelp_block', 'barrel[facing=up]']])
    for u in range(1, 4): f.set(u, 1, 0, rng.choice(['barrel[facing=up]', 'spruce_planks', 'spruce_slab[type=top]']))
    for u in range(1, 4): rng.random() < .8 and f.set(u, 2, 0, rng.choice(POTS + ['turtle_egg[eggs=3]', 'cake', 'lantern', 'candle[candles=3,lit=true]']))
    for u in range(0, 5): rng.random() < .75 and f.put(u, 1, 3, rng.choice(goods))
    f.put(2, 3, 2, 'lantern[hanging=true]')


def round_tower(T, cx, cz, r, y0, h, mats, rng, roof_m='deepslate_tile', roof_h=None, crown=True, windows=True, inside='spruce_planks', step=6):
    """A round tower with floors, windows, a crown and a pointed roof."""
    ids = np.array([T.id(q) for q in mats], np.uint16); g = np.random.default_rng(rng.randint(0, 1 << 30)); R = int(r + 3)
    for dx in range(-R, R + 1):
        for dz in range(-R, R + 1):
            d = math.hypot(dx, dz); x, z = cx + dx, cz + dz
            if not (0 <= x < T.sx and 0 <= z < T.sz): continue
            col = T.v[x, z]
            if d <= r + .3:
                a, b = y0 - T.y0, y0 + h - T.y0
                if d > r - 1.2: q = np.arange(y0, y0 + h + 1); col[a:b + 1] = weathered(ids, np.full(h + 1, x), q, np.full(h + 1, z)); col[a:b + 1][(q - y0) % 13 == 12] = ids[-1] if d > r - .5 else col[a:b + 1][(q - y0) % 13 == 12]
                else:
                    col[a:b + 1] = AIR
                    for q in range(0, h + 1, step): col[a + q] = T.id(inside)
            if crown and r + .3 < d <= r + 1.4:
                T.set(x, y0 + h - 1, z, mats[0]); T.set(x, y0 + h, z, mats[0]); T.set(x, y0 + h + 1, z, mats[0])
                if (int(math.degrees(math.atan2(dz, dx)) + 360) // 14) % 2: T.set(x, y0 + h + 2, z, mats[0])
    for q in range(step * 2, h - 5, step * 2):
        T.disc(cx, cz, r + 1.2, y0 + q, y0 + q, mats[-1], r + .3)
    if crown: T.disc(cx, cz, r + 1.3, y0 + h - 2, y0 + h - 2, lambda x, y, z: mats[0] if (x + z) % 2 else AIR, r + .3)
    if windows:
        for q in range(3, h - 3, step):
            for k in range(6 if r > 5 else 4):
                a = k * 2 * math.pi / (6 if r > 5 else 4) + q * .37; x, z = round(cx + math.cos(a) * r), round(cz + math.sin(a) * r)
                for e in range(2): T.set(x, y0 + q + e, z, 'glass_pane')
    for q in range(step - 1, h, step): T.put(cx, y0 + q, cz, 'lantern[hanging=true]')
    for q in range(1, h): T.set(cx + int(r - 1.6), y0 + q, cz, 'ladder[facing=west]')
    if roof_h is None: roof_h = int(r * 2.6)
    if roof_h: cone(T, cx, cz, r + 1.6, y0 + h + 1, roof_h, roof_m)
    return y0 + h + roof_h


def cone(T, cx, cz, r, y, h, m, tip='gold_block', bend=.86):
    """A pointed round roof; outside steps are stairs so that it looks smooth from the ground."""
    full, st = whole(m), stairs(m)
    for q in range(h + 1):
        a = r * (1 - q / h) ** bend; nxt = r * max(0, 1 - (q + 1) / h) ** bend; R = int(a + 1)
        for dx in range(-R, R + 1):
            for dz in range(-R, R + 1):
                d = math.hypot(dx, dz)
                if d <= a + .2 and d > nxt - 1.4:
                    if d > nxt + .2:
                        way = ('west' if dx > 0 else 'east') if abs(dx) > abs(dz) else ('north' if dz > 0 else 'south')
                        T.set(cx + dx, y + q, cz + dz, f'{st}[facing={way},half=bottom]')
                    else: T.set(cx + dx, y + q, cz + dz, full)
    if tip:
        for q in range(3): T.set(cx, y + h + 1 + q, cz, tip if q == 0 else 'end_rod[facing=up]' if q == 1 else AIR)


def spire(T, cx, cz, half, y, h, m, tip=True, trim=None):
    """A square pointed roof, half blocks to each side of the middle."""
    full, st = whole(m), stairs(m)
    prev = None
    for q in range(h):
        a = int(round(half * (1 - q / h)))
        nxt = int(round(half * (1 - (q + 1) / h)))
        for dx in range(-a, a + 1):
            for dz in range(-a, a + 1):
                e = max(abs(dx), abs(dz))
                if e == a:
                    if nxt < a: T.set(cx + dx, y + q, cz + dz, f"{st}[facing={('west' if dx > 0 else 'east') if abs(dx) > abs(dz) else ('north' if dz > 0 else 'south')},half=bottom]")
                    else: T.set(cx + dx, y + q, cz + dz, trim if trim and abs(dx) == abs(dz) else full)
                elif e < a: T.set(cx + dx, y + q, cz + dz, AIR if e < a - 1 else full)
    if tip: T.set(cx, y + h, cz, 'gold_block'); T.set(cx, y + h + 1, cz, 'end_rod[facing=up]')


def person(T, x, y, z, yaw, name, job, town='plains', color='white', trades=None, still=False, tags=()):
    """A villager. Merchants stand still behind their goods, the others walk about."""
    n = {'id': 'minecraft:villager', 'VillagerData': {'type': 'minecraft:' + town, 'profession': 'minecraft:' + job, 'level': 5 if trades else 1}, 'PersistenceRequired': True, 'Tags': ['afTown'] + list(tags), 'Xp': 1}
    if name: n['CustomName'] = {'text': name, 'color': color}
    if trades: n['Offers'] = {'Recipes': trades}
    if still: n['NoAI'] = True; n['Invulnerable'] = True; n['Silent'] = False
    T.mob(x + .5, y, z + .5, yaw, n)


# ---- ships ----------------------------------------------------------------------------------------------------------
def ship(T, x, z, y, r, L, rng, sail='white_wool', stripe='blue_terracotta', hull='dark_oak_planks', masts=3, stern=True):
    """y is the water surface. The bow looks along the front of its frame; L is its length."""
    B = L * .125; W = int(B * 2 + 3); f = Frame(T, x, y, z, r, W, L); mid = W // 2; deck = max(3, int(L * .075)); keel = max(3, int(L * .07)); rows = {}
    def beam(t): return B * (min(1, (t / .38)) ** .62 if t < .38 else 1 - .28 * ((t - .38) / .62) ** 2)
    def edge(t): return deck + int(round(4.2 * max(0, .32 - t) / .32 * L / 60)) + (int(round(2 * max(0, t - .7) / .3)))
    for w in range(L):
        t = w / (L - 1); b = beam(t); top = edge(t)
        for q in range(-keel, top + 1):
            half = b * min(1, max(0, (q + keel + .6) / (keel + deck * .4))) ** .5; lean = 0 if t > .06 else 0
            if q < 0 and t < .10 * (-q / keel): continue
            for u in range(-int(half + 1), int(half + 1) + 1):
                if abs(u) > half + .3: continue
                shell = abs(u) > half - .9 or q == -keel or w in (0, L - 1) or beam(max(0, t - 1 / L)) < abs(u) + .2
                m = hull if q < top - 2 else 'stripped_dark_oak_log[axis=z]' if q == top - 2 else stripe if q == top - 1 else 'gold_block' if (w % 7 == 3 and abs(u) > half - .9 and False) else 'spruce_planks'
                if q < 0: m = 'spruce_planks'
                f.set(mid + u, q, w, m if shell else ('spruce_planks' if q == top - 1 else AIR))
        half = b
        rows[w] = (int(half + .3), top)
        for s in (-1, 1): f.put(mid + s * int(half + .3), top + 1, w, 'dark_oak_fence' if w % 5 else 'stripped_dark_oak_log[axis=y]')
        if w % 6 == 3:
            for s in (-1, 1):
                if deck > 4 and .2 < t < .85: f.set(mid + s * int(half + .3), 1, w, 'dark_oak_trapdoor[facing=%s,half=bottom,open=true]' % ('east' if s > 0 else 'west'))
    if stern and L > 40:
        a = int(L * .74); hb, top = rows[a]
        for lvl, (from_, tall) in enumerate(((a, 4), (int(L * .86), 4))):
            h0 = rows[L - 1][1] + lvl * 4
            for w in range(from_, L):
                hw = rows[w][0]
                for u in range(-hw, hw + 1):
                    f.set(mid + u, h0 + tall, w, 'spruce_planks')
                    side = abs(u) == hw or w == from_ or w == L - 1
                    for q in range(1, tall):
                        f.set(mid + u, h0 + q, w, AIR if not side else ('yellow_stained_glass_pane' if q == 2 and (w % 3 == 1 if abs(u) == hw else u % 3 == 0) else stripe if q == 3 else 'dark_oak_planks'))
                    if side: f.put(mid + u, h0 + tall + 1, w, 'dark_oak_fence')
            f.set(mid, h0 + 1, from_, 'dark_oak_door[facing=south,half=lower,hinge=left,open=false]'); f.set(mid, h0 + 2, from_, 'dark_oak_door[facing=south,half=upper,hinge=left,open=false]'); f.put(mid, h0 + 3, (from_ + L) // 2, 'lantern[hanging=true]')
            for q in range(1, tall + 1): f.set(mid + hb - 2, h0 + q, from_ - 1, 'ladder[facing=north]'); f.set(mid + hb - 2, h0 + tall, from_, AIR) if q == 1 else None
        hw = rows[L - 1][0]
        for u in (-hw + 1, 0, hw - 1): f.set(mid + u, rows[L - 1][1] + 6, L, 'gold_block' if u == 0 else 'lantern'); f.set(mid + u, rows[L - 1][1] + 5, L, 'dark_oak_planks')
        for u in range(-hw, hw + 1): f.set(mid + u, rows[L - 1][1] + 1, L, 'gold_block' if u % 2 == 0 else 'dark_oak_planks')
    spots = {1: [.48], 2: [.30, .66], 3: [.24, .50, .78]}[masts]; talls = {1: [.62], 2: [.62, .55], 3: [.62, .78, .56]}[masts]
    for t, tall in zip(spots, talls):
        w = int(L * t); h = int(L * tall); y0 = rows[w][1]
        for q in range(-1, h): f.set(mid, y0 + q, w, 'stripped_spruce_log[axis=y]')
        yards = [int(h * .24), int(h * .58), int(h * .86)] if L > 40 else [int(h * .3), int(h * .85)]
        wide = [B * 1.9, B * 1.55, B * 1.05] if L > 40 else [B * 1.7, B * 1.1]
        for i, (q, hw) in enumerate(zip(yards, wide)):
            hw = int(hw)
            for u in range(-hw, hw + 1): f.set(mid + u, y0 + q, w - 1, 'stripped_dark_oak_log[axis=x]')
            if i + 1 < len(yards):
                tall_ = yards[i + 1] - q
                for e in range(1, tall_):
                    k = e / tall_; hh = int(hw + (wide[i + 1] - hw) * k); out = int(round(math.sin(math.pi * min(1, k * 1.05)) * max(1.6, tall_ * .22)))
                    for u in range(-hh, hh + 1):
                        belly = int(round(out * (1 - (u / (hh + 1.5)) ** 2) ** .5)); f.put(mid + u, y0 + q + e, w - 1 - belly, sail if not (i == 1 and abs(u) + abs(e - tall_ / 2) < tall_ * .22) else 'blue_wool' if sail == 'white_wool' else 'white_wool')
        for a in range(-2, 3):
            for b in range(-2, 3):
                if max(abs(a), abs(b)) == 2: f.put(mid + a, y0 + int(h * .90), w + b, 'dark_oak_trapdoor[facing=north,half=bottom,open=false]') ; f.put(mid + a, y0 + int(h * .90) + 1, w + b, 'dark_oak_fence')
        for q in range(4): f.put(mid, y0 + h + q, w, 'dark_oak_fence')
        for q in range(1, 6): f.put(mid, y0 + h + 2, w + q, 'blue_wool'); q < 4 and f.put(mid, y0 + h + 3, w + q, 'light_blue_wool')
        hb = rows[w][0]
        for s in (-1, 1):
            for off in (2, 5):
                n = int(h * .8)
                for q in range(1, n):
                    k = q / n; f.put(mid + int(round(s * hb * (1 - k))), y0 + q + 1, w + int(round(off * (1 - k))), 'spruce_fence')
    y0 = rows[0][1]
    for q in range(int(L * .22)): f.set(mid, y0 + 1 + q // 2, -q, 'stripped_dark_oak_log[axis=z]')
    f.set(mid, y0, -1, 'gold_block'); f.set(mid, y0 - 1, -1, 'gold_block')
    w = int(L * .5); f.put(mid + 2, rows[w][1] + 1, w - 6, 'barrel[facing=up]'); f.put(mid - 2, rows[w][1] + 1, w - 5, 'barrel[facing=up]'); f.put(mid - 2, rows[w][1] + 2, w - 5, 'lantern'); f.put(mid + 2, rows[w][1] + 1, w + 5, 'lantern')
    return f


def boat(T, x, z, y, r, rng, sail=True):
    f = Frame(T, x, y, z, r, 5, 11); c = rng.choice(['white_wool', 'red_wool', 'cyan_wool', 'orange_wool', 'light_blue_wool'])
    for w in range(11):
        h = 0 if w in (0,) else 1 if w in (1, 10) else 2
        for u in range(-h, h + 1):
            f.set(2 + u, -1, w, 'spruce_planks'); f.set(2 + u, 0, w, 'spruce_planks' if abs(u) == h or w in (0, 10) else AIR)
            if abs(u) == h: f.set(2 + u, 1, w, 'spruce_trapdoor[facing=north,half=bottom,open=false]')
    if sail:
        for q in range(0, 11): f.set(2, q, 4, 'stripped_spruce_log[axis=y]')
        for q in range(3, 11):
            for w in range(5, 5 + max(1, (11 - q) * 2 // 3 + 1)): f.put(2, q, w, c)
    f.put(2, 0, 8, 'barrel[facing=up]'); f.put(2, 1, 8, 'lantern')


def crane(T, x, y, z, r, rng):
    """A harbour crane: a braced tower with a hut, a treadwheel and a long arm over the water."""
    f = Frame(T, x, y, z, r, 5, 5); log, beam = 'spruce_log', 'stripped_dark_oak_log'
    for u in (0, 4):
        for w in (0, 4):
            f.box(u, 1, w, u, 9, w, log + '[axis=y]'); f.set(u, 1, w, 'stone_bricks'); f.set(u, 5, w, 'stripped_spruce_log[axis=y]')
    for k in (1, 2, 3):
        for e in (0, 4): f.set(k, 5, e, beam + '[axis=x]'); f.set(e, 5, k, beam + '[axis=z]')
        for q, a in ((6 + (k - 1), 0), (8 - (k - 1), 4)): f.put(k, q, a, 'spruce_stairs[facing=%s,half=bottom]' % ('east' if a == 0 else 'west')); f.put(a, q, k, 'spruce_stairs[facing=%s,half=bottom]' % ('south' if a == 0 else 'north'))
    f.box(-1, 10, -1, 5, 10, 5, 'spruce_planks')
    for u in range(-1, 6):
        for w in range(-1, 6):
            if u in (-1, 5) or w in (-1, 5): f.put(u, 9, w, 'dark_oak_stairs[facing=%s,half=top]' % ('east' if u == -1 else 'west' if u == 5 else 'south' if w == -1 else 'north')); (w != -1 or abs(u - 2) > 1) and f.put(u, 11, w, 'dark_oak_fence')
    for u in (0, 4):
        for w in (1, 4): f.box(u, 11, w, u, 13, w, 'stripped_spruce_log[axis=y]')
    for u in range(-1, 6): f.put(u, 14, 0, 'dark_oak_stairs[facing=south,half=bottom]'); f.put(u, 15, 1, 'dark_oak_stairs[facing=south,half=bottom]'); f.put(u, 16, 2, 'dark_oak_slab[type=bottom]'); f.put(u, 15, 2, 'dark_oak_planks'); f.put(u, 15, 3, 'dark_oak_stairs[facing=north,half=bottom]'); f.put(u, 14, 4, 'dark_oak_stairs[facing=north,half=bottom]'); f.put(u, 14, 5, 'dark_oak_slab[type=top]')
    for a in range(-2, 3):
        for b in range(-2, 3):
            if 1.6 < math.hypot(a, b) < 2.7: f.put(-2, 9 + a, 2 + b, 'spruce_planks')
    f.set(-2, 9, 2, 'dark_oak_log[axis=x]'); f.set(-1, 9, 2, 'dark_oak_log[axis=x]'); [f.put(-2, 9 + a, 2 + b, 'spruce_fence') for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))]
    for q in range(15): f.set(2, 11 + q * 3 // 5, 1 - q, beam + '[axis=z]'); q % 4 == 2 and f.put(2, 12 + q * 3 // 5, 1 - q, 'dark_oak_fence')
    top = 11 + 14 * 3 // 5; [f.put(2, q, -12, 'iron_chain[axis=y]') for q in range(9, top + 1)]; f.put(2, 11, 2, 'lantern'); f.set(2, 8, -12, 'dark_oak_planks')
    for u in (1, 2, 3):
        for w in (-13, -12, -11): f.set(u, 6, w, 'spruce_slab[type=top]'); f.set(u, 7, w, rng.choice(['barrel[facing=up]', 'barrel[facing=north]', 'hay_block', 'spruce_planks']) if (u, w) != (2, -12) else 'barrel[facing=up]')
    for q in range(1, 11): f.set(1, q, 3, 'ladder[facing=north]') if False else None

def plinth(T, x, y, z):
    """Nobody walks through the summoning stone; its shape is drawn by the game."""
    for q in range(8): T.box(x - 3, y + q, z - 3, x + 3, y + q, z + 3, 'air')
    T.disc(x, z, 2.4, y, y, 'barrier')
    for a in (-2, 2):
        for b in (-2, 2): T.box(x + a, y, z + b, x + a, y + 4, z + b, 'barrier')
    T.set(x, y + 4, z, 'light[level=15]')
