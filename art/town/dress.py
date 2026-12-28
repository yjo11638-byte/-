"""What fills the streets: paving with an edge, lamps, benches, beds of flowers, carts, wells, fountains, stalls, strings of lights and washing.
y is always the ground block; things stand on y + 1."""
from homes import *

BLOOM = ['flowering_azalea_leaves', 'azalea_leaves', 'cherry_leaves']
FLOWERS = ['poppy', 'cornflower', 'allium', 'oxeye_daisy', 'azure_bluet', 'pink_tulip', 'white_tulip', 'orange_tulip', 'lily_of_the_valley']
PATTERNS = {'star': [('gradient_up', 'black'), ('rhombus', 'yellow'), ('circle', 'white')], 'sea': [('base', 'white'), ('stripe_middle', 'white'), ('triangles_bottom', 'light_blue')], 'cross': [('straight_cross', 'yellow'), ('border', 'yellow')], 'wolf': [('gradient', 'black'), ('triangle_top', 'white'), ('border', 'gray')], 'sun': [('triangles_top', 'orange'), ('circle', 'yellow'), ('border', 'orange')], 'leaf': [('flower', 'white'), ('border', 'green')], 'anvil': [('half_horizontal_bottom', 'black'), ('rhombus', 'orange'), ('border', 'black')], 'bloom': [('flower', 'white'), ('triangles_bottom', 'white')], 'moon': [('circle', 'white'), ('gradient', 'purple')]}


def flag(T, x, y, z, d, color, pattern=None):
    """A banner on a wall; d is the way it faces."""
    if not T.free(x, y, z): return
    n = {'id': 'minecraft:banner', 'patterns': [{'pattern': 'minecraft:' + p, 'color': c} for p, c in PATTERNS.get(pattern, [])]}; T.thing(x, y, z, f'{color}_wall_banner[facing={d}]', n)


def fits(T, x0, y, z0, x1, z1, tall=2):
    """Flat ground with nothing on it."""
    return all(T.free(x, y + e, z) for x in range(x0, x1 + 1) for z in range(z0, z1 + 1) for e in range(1, tall + 1)) and all(solid(T.get(x, y, z)) or T.get(x, y, z) in ('dirt_path', 'snow_block') for x in range(x0, x1 + 1) for z in range(z0, z1 + 1))


# ---- lamps ------------------------------------------------------------------------------------------------------------
def post(T, x, y, z, rng, kind='port', along='x', color='blue', pattern='star'):
    """A street lamp. along: the way its arms reach."""
    a, b = (1, 0) if along == 'x' else (0, 1); e, w = ('east', 'west') if along == 'x' else ('south', 'north')
    K = {'port': ('polished_andesite', 'stone_brick_wall', 'dark_oak_fence', 'dark_oak', 'lantern'), 'white': ('polished_diorite', 'diorite_wall', 'diorite_wall', 'dark_prismarine', 'lantern'), 'frost': ('cobbled_deepslate', 'cobbled_deepslate_wall', 'spruce_fence', 'spruce', 'lantern'), 'elf': ('mossy_cobblestone', 'mossy_cobblestone_wall', 'oak_fence', 'oak', 'waxed_oxidized_copper_lantern'), 'sand': ('cut_sandstone', 'sandstone_wall', 'acacia_fence', 'acacia', 'lantern'),
         'sky': ('smooth_quartz', 'diorite_wall', 'birch_fence', 'birch', 'soul_lantern'), 'deep': ('polished_deepslate', 'polished_deepslate_wall', 'polished_blackstone_wall', 'deepslate_tile', 'lantern'), 'bath': ('polished_andesite', 'stone_brick_wall', 'dark_oak_fence', 'dark_oak', 'lantern')}[kind]
    foot, low, up, arm, light = K; T.set(x, y + 1, z, foot); T.set(x, y + 2, z, low)
    for q in (3, 4): T.set(x, y + q, z, up)
    T.set(x, y + 5, z, whole(arm)); T.put(x, y + 6, z, f'{slab(arm)}[type=bottom]')
    for s, d in ((1, e), (-1, w)):
        T.put(x + s * a, y + 5, z + s * b, f'{stairs(arm)}[facing={OPP[d]},half=top]'); T.put(x + s * a, y + 4, z + s * b, light + '[hanging=true]')
        if arm + '_stairs' and T.free(x + 2 * s * a, y + 5, z + 2 * s * b) and kind in ('white', 'sky'): T.put(x + 2 * s * a, y + 5, z + 2 * s * b, f'{slab(arm)}[type=top]')
    for d in ((e, w) if False else (OPP[LINEOF[along][0]], LINEOF[along][0])):
        if rng.random() < .5 and pattern: p, q = STEP[d]; flag(T, x + p, y + 4, z + q, d, color, pattern) if solid(T.get(x, y + 5, z)) else None; break
LINEOF = {'x': ('south',), 'z': ('east',)}


# ---- small things ---------------------------------------------------------------------------------------------------------
def bench(T, x, y, z, d, wood='spruce', n=3):
    """d: the way someone sitting on it looks."""
    a, b = LINE[d]
    for k in range(n): T.put(x + a * k, y + 1, z + b * k, f'{stairs(wood)}[facing={OPP[d]},half=bottom]')
    for k, e in ((-1, 'west' if a else 'north'), (n, 'east' if a else 'south')): T.put(x + a * k, y + 1, z + b * k, f'{wood}_trapdoor[facing={e},half=bottom,open=true]')


def bed(T, x, y, z, along, n, rng, frame='spruce_trapdoor', tall=False):
    """A raised bed of flowers."""
    a, b = (1, 0) if along == 'x' else (0, 1); f = rng.sample(FLOWERS, 3)
    for k in range(n):
        X, Z = x + a * k, z + b * k; T.set(X, y + 1, Z, 'grass_block' if rng.random() < .8 else 'moss_block'); T.put(X, y + 2, Z, rng.choice(f + ['short_grass']) if not tall or k % 2 else rng.choice(BLOOM) + LEAF)
        for s in (1, -1): d = ('south' if s > 0 else 'north') if a else ('east' if s > 0 else 'west'); T.put(X + s * b, y + 1, Z + s * a, f'{frame}[facing={d},half=bottom,open=true]')
    for k, d in ((-1, 'west' if a else 'north'), (n, 'east' if a else 'south')): T.put(x + a * k, y + 1, z + b * k, f'{frame}[facing={d},half=bottom,open=true]')


def ringtree(T, x, y, z, rng, wood='oak', leaf=None, edge='stone_brick', h=None):
    """A tree in a low ring of stone where people sit."""
    for a in range(-1, 2):
        for b in range(-1, 2):
            if (a, b) != (0, 0): T.set(x + a, y + 1, z + b, rng.choice(['poppy', 'azure_bluet', 'short_grass', 'fern', 'oxeye_daisy'])) if False else None
            T.set(x + a, y, z + b, 'grass_block'); (a or b) and T.put(x + a, y + 1, z + b, rng.choice(['short_grass', 'azure_bluet', 'poppy', 'fern', 'cornflower']))
    for k in range(-2, 3):
        for a, b, d in ((k, -2, 'south'), (k, 2, 'north'), (-2, k, 'east'), (2, k, 'west')):
            if abs(k) < 2: T.put(x + a, y + 1, z + b, f'{stairs(edge)}[facing={d},half=bottom]')
            else: T.put(x + a, y + 1, z + b, whole(edge))
    h = h or rng.randint(6, 8); tree(T, x, y, z, h, rng.uniform(2.8, 3.8), rng, wood, leaf)


def crates(T, x, y, z, rng, n=5, wood='spruce'):
    """A heap of goods: barrels, boxes and sacks."""
    for _ in range(n):
        a, b = x + rng.randint(-1, 1), z + rng.randint(-1, 1)
        if T.free(a, y + 1, b) and not T.free(a, y, b): T.set(a, y + 1, b, rng.choice(['barrel[facing=up]', 'barrel[facing=east]', 'barrel[facing=south]', whole(wood), 'hay_block', 'composter', 'decorated_pot[facing=north]']))
        elif T.free(a, y + 2, b) and solid(T.get(a, y + 1, b)): T.set(a, y + 2, b, rng.choice(['barrel[facing=up]', 'barrel[facing=north]', 'lantern', slab(wood), 'potted_fern', 'brown_carpet']))


def cart(T, x, y, z, r, rng, wood='spruce', load=None):
    """A two-wheeled cart; the shafts point along the front of its frame."""
    f = Frame(T, x, y, z, r, 3, 5)
    if not all(f.free(u, e, w) for u in range(3) for w in range(5) for e in (1, 2)): return False
    for w in (1, 2, 3): f.set(1, 1, w, f'{slab(wood)}[type=top]')
    for w in (2,):
        for u, d in ((0, 'west'), (2, 'east')): f.set(u, 1, w, f'dark_oak_trapdoor[facing={d},half=bottom,open=true]')
    for u, d in ((0, 'west'), (2, 'east')): f.set(u, 1, 3, f'{wood}_trapdoor[facing={d},half=top,open=false]'); f.set(u, 1, 1, f'{wood}_trapdoor[facing={d},half=top,open=false]')
    f.set(1, 1, 0, f'{wood}_fence'); load = load or rng.choice(['hay_block', 'barrel[facing=up]', 'pumpkin', 'melon', 'barrel[facing=south]', 'white_wool'])
    for w in (1, 2, 3): rng.random() < .85 and f.set(1, 2, w, load)
    return True


def well(T, x, y, z, stone=('mossy_cobblestone', 'stone_bricks', 'cobblestone'), wood='spruce', roof_='brick', rng=random):
    """A roofed well, five blocks wide."""
    for a in range(-2, 3):
        for b in range(-2, 3):
            rim = max(abs(a), abs(b)) == 2; T.set(x + a, y, z + b, 'stone_bricks')
            if rim and abs(a) + abs(b) < 4: d = 'west' if a == 2 else 'east' if a == -2 else 'north' if b == 2 else 'south'; T.set(x + a, y + 1, z + b, f'cobblestone_stairs[facing={d},half=bottom]')
            elif not rim: T.set(x + a, y + 1, z + b, weather(stone, x + a, y, z + b) if a or b else 'water');
    T.set(x, y, z, 'water'); T.set(x, y - 1, z, 'water')
    for a in (-1, 1): T.box(x + a, y + 2, z, x + a, y + 4, z, wood + '_fence')
    for a in range(-1, 2): T.set(x + a, y + 5, z, f'stripped_{wood}_log[axis=x]')
    T.set(x, y + 4, z, 'iron_chain[axis=y]'); T.set(x, y + 3, z, 'water_cauldron[level=3]' if False else 'lantern[hanging=true]')
    for a in range(-2, 3): T.put(x + a, y + 5, z - 1, f'{stairs(roof_)}[facing=south,half=bottom]'); T.put(x + a, y + 5, z + 1, f'{stairs(roof_)}[facing=north,half=bottom]'); T.put(x + a, y + 6, z, f'{slab(roof_)}[type=bottom]'); T.put(x + a, y + 4, z - 2, f'{slab(roof_)}[type=top]'); T.put(x + a, y + 4, z + 2, f'{slab(roof_)}[type=top]')


def fountain(T, x, y, z, r, rng, stone='polished_diorite', dark='polished_andesite', light='sea_lantern', tiers=3, accent='lapis_block'):
    """Basins one above the other with water falling between them."""
    T.disc(x, z, r + 1.4, y, y, dark); T.disc(x, z, r, y - 1, y, stone); T.disc(x, z, r - .9, y, y + 0, accent); T.disc(x, z, r - .6, y + 1, y + 1, 'water'); T.disc(x, z, r + .4, y + 1, y + 1, stone, r - .6)
    R = int(r + 2)
    for a in range(-R, R + 1):
        for b in range(-R, R + 1):
            d = math.hypot(a, b)
            if r + .4 < d <= r + 1.4 and T.free(x + a, y + 1, z + b): w = ('west' if a > 0 else 'east') if abs(a) > abs(b) else ('north' if b > 0 else 'south'); T.set(x + a, y + 1, z + b, f'{stairs(stone)}[facing={w},half=bottom]')
    for k in range(8): a = k * math.pi / 4; T.set(round(x + math.cos(a) * (r - 1.2)), y + 1, round(z + math.sin(a) * (r - 1.2)), light) if r > 4 else None
    h = y + 1; rad = r
    for t in range(tiers):
        rad = rad * .52; up = 3 if t == 0 else 2 + (r > 5); T.disc(x, z, max(.6, rad * .45), h, h + up, dark if t % 2 == 0 else stone); h += up
        T.disc(x, z, rad + .3, h, h, stone); T.disc(x, z, rad + .6, h + 1, h + 1, slab(stone) + '[type=bottom]' if t == tiers - 1 else stone, rad - .5); T.disc(x, z, rad - .5, h + 1, h + 1, 'water')
        for k in range(8 if rad > 2 else 4):
            a = k * math.tau / (8 if rad > 2 else 4) + t * .4; X, Z = round(x + math.cos(a) * (rad + 1.1)), round(z + math.sin(a) * (rad + 1.1)); low = y + 2 if t == 0 else h - 3
            for q in range(h, low - 1, -1): T.free(X, q, Z) and T.set(X, q, Z, 'water[level=8]')
        h += 1
    T.set(x, h, z, 'gold_block'); T.set(x, h + 1, z, 'end_rod[facing=up]')


def board(T, x, y, z, d, rng, wood='spruce', words=('모험가 모집', '보스 토벌', '물품 의뢰')):
    """A notice board under a small roof."""
    a, b = LINE[d]; p, q = STEP[d]
    for k in (0, 4): T.box(x + a * k, y + 1, z + b * k, x + a * k, y + 3, z + b * k, f'{wood}_log[axis=y]')
    for k in (1, 2, 3):
        for e in (2, 3): T.set(x + a * k, y + e, z + b * k, whole(wood))
        T.thing(x + a * k + p, y + 2, z + b * k + q, f'oak_wall_sign[facing={d}]', {**sign_text('', words[k - 1]), 'id': 'minecraft:sign'})
    for k in range(-1, 6): T.put(x + a * k, y + 4, z + b * k, f'{slab("dark_oak")}[type=bottom]'); T.put(x + a * k + p, y + 4, z + b * k + q, f'{stairs("dark_oak")}[facing={OPP[d]},half=bottom]') if False else None


def signpost(T, x, y, z, words, rng, wood='spruce'):
    T.set(x, y + 1, z, 'cobblestone_wall'); [T.set(x, y + q, z, f'stripped_{wood}_log[axis=y]') for q in (2, 3, 4)]; T.set(x, y + 5, z, 'lantern')
    for (d, t), q in zip(words, (4, 3, 2, 4, 3)): a, b = STEP[d]; T.free(x + a, y + q, z + b) and T.thing(x + a, y + q, z + b, f'{wood}_wall_sign[facing={d}]', {**sign_text('', t), 'id': 'minecraft:sign'})


def booth(T, x, y, z, r, rng, colors, goods=None, wood='spruce'):
    """A market booth, five wide and four deep, with a sloping cloth and heaped goods."""
    f = Frame(T, x, y, z, r, 5, 4); c = rng.choice(colors); G = {'fruit': ['melon', 'pumpkin', 'hay_block', 'composter'], 'fish': ['dried_kelp_block', 'barrel[facing=up]', 'water_cauldron[level=3]', 'packed_ice'], 'cloth': [q + '_wool' for q in ('blue', 'red', 'yellow', 'cyan', 'white', 'magenta')], 'books': ['bookshelf', 'chiseled_bookshelf[facing=north,slot_0_occupied=true,slot_3_occupied=true]', 'cartography_table'], 'metal': ['waxed_copper_block', 'iron_block', 'anvil', 'smithing_table'], 'honey': ['honeycomb_block', 'bee_nest[facing=north]', 'barrel[facing=up]'], 'pots': ['decorated_pot[facing=north]', 'terracotta', 'decorated_pot[facing=east]', 'barrel[facing=up]'], 'flowers': ['flowering_azalea', 'azalea', 'grass_block', 'moss_block'], 'spice': ['orange_terracotta', 'red_terracotta', 'sulfur', 'cinnabar', 'barrel[facing=up]']}
    goods = G[goods or rng.choice(list(G))]
    for u in (0, 4): f.box(u, 1, 3, u, 4, 3, wood + '_fence'); f.box(u, 1, 0, u, 3, 0, wood + '_fence')
    for u in range(-1, 6):
        m = (c if u % 2 else 'white') + '_wool'; f.put(u, 5, 3, m); f.put(u, 5, 2, m); f.put(u, 4, 1, m); f.put(u, 4, 0, m); f.put(u, 3, -1, (c if u % 2 else 'white') + '_wool')
    for u in range(1, 4): f.set(u, 1, 0, rng.choice(['barrel[facing=north]', whole(wood), f'{slab(wood)}[type=top]', 'barrel[facing=up]'])); f.put(u, 2, 0, rng.choice(POTS + ['candle[candles=3,lit=true]', 'turtle_egg[eggs=3]', 'cake', 'lantern', 'sea_pickle[pickles=3,waterlogged=false]']))
    for u in range(0, 5):
        if rng.random() < .85: f.put(u, 1, 3, rng.choice(goods)); rng.random() < .5 and f.put(u, 2, 3, rng.choice(goods))
    for u in (-1, 5):
        for w in (0, 1): rng.random() < .55 and f.put(u, 1, w, rng.choice(goods + ['barrel[facing=up]']))
    f.put(2, 4, 2, 'lantern[hanging=true]'); f.put(0, 4, 2, 'iron_chain[axis=y]') if False else None


def bigwell(T, x, y, z): pass


# ---- over the streets ------------------------------------------------------------------------------------------------------
def strings(T, road, H, rng, n, high=7, kinds=('light', 'light', 'wash', 'flag'), light='lantern', colors=('red', 'yellow', 'blue', 'white', 'lime'), most=15, block=None):
    """Lights, washing and pennants from house to house."""
    S = road.shape[0]; spots = [(int(a), int(b)) for a, b in zip(*np.nonzero(road))]; rng.shuffle(spots); done = 0; used = []
    for x, z in spots[:n * 40]:
        if done >= n: break
        if any(abs(x - a) + abs(z - b) < 12 for a, b in used): continue
        y = int(H[x, z]) + high + rng.randint(-1, 1)
        for a, b, ax in rng.sample([(1, 0, 'x'), (0, 1, 'z')], 2):
            ends = []
            for s in (1, -1):
                k = 0
                while k < most and T.free(x + s * a * k, y, z + s * b * k): k += 1
                ends.append(k if k < most and solid(T.get(x + s * a * k, y, z + s * b * k)) else None)
            if None in ends or not 5 <= sum(ends) - 1 <= most: continue
            cells = [(x + a * k, z + b * k) for k in range(-ends[1] + 1, ends[0])]
            if not all(T.free(p, y - 1, q) and T.free(p, y - 2, q) for p, q in cells[1:-1]): continue
            kind = rng.choice(kinds)
            for p, q in cells: T.set(p, y, q, f'iron_chain[axis={ax}]')
            for i, (p, q) in enumerate(cells):
                if i in (0, len(cells) - 1): continue
                if kind == 'light' and i % 3 == 1: T.set(p, y - 1, q, light + '[hanging=true]')
                elif kind == 'wash' and i % 4 in (1, 2): [T.set(p, y - e, q, ['white', 'light_blue', 'pink', 'light_gray', 'yellow'][(i // 4) % 5] + '_stained_glass_pane') for e in ((1, 2) if (i // 4) % 2 else (1,))]
                elif kind == 'flag' and i % 2: T.set(p, y - 1, q, colors[i // 2 % len(colors)] + '_stained_glass_pane')
            used.append((x, z)); done += 1; break
    return done


def edges(T, road, H, mats, skip=None, y1=None):
    """A row of dressed stone where a street ends."""
    e = road.copy(); e[1:-1, 1:-1] = road[1:-1, 1:-1] & ~(road[:-2, 1:-1] & road[2:, 1:-1] & road[1:-1, :-2] & road[1:-1, 2:]); e = e & road
    if skip is not None: e &= ~skip
    for x, z in zip(*np.nonzero(e)):
        h = int(H[x, z])
        if not soft(T.get(x, h, z)) and 'stairs' not in T.get(x, h, z): T.set(x, h, z, weather(mats, x, h, z, .5))


def props(T, road, H, block, rng, n, kinds, wood='spruce', reach=2, colors=('blue', 'red', 'yellow'), region=None):
    """Things beside the ways, each where there is room for it and nobody has to walk around it."""
    S = road.shape[0]; near = road.copy()
    for _ in range(reach): q = near.copy(); q[1:] |= near[:-1]; q[:-1] |= near[1:]; q[:, 1:] |= near[:, :-1]; q[:, :-1] |= near[:, 1:]; near = q
    m = near & ~road
    if region is not None: m &= region
    spots = [(int(a), int(b)) for a, b in zip(*np.nonzero(m))]; rng.shuffle(spots); done = {}; used = np.zeros((S, S), bool)
    for x, z in spots:
        if sum(done.values()) >= n: break
        if not 6 < x < S - 7 or not 6 < z < S - 7 or used[x - 5:x + 6, z - 5:z + 6].any(): continue
        y = int(H[x, z]); d = next((q for q, (a, b) in STEP.items() if road[x + a, z + b] or road[x + 2 * a, z + 2 * b]), None)
        if d is None or not T.free(x, y + 1, z): continue
        a, b = LINE[d]; p, q = STEP[d]; k = rng.choice(kinds); ok = False; far = 2 if k in ('barrel', 'bush') else 4
        if any('_door[' in T.get(x + i, y + 1, z + j) for i in range(-far, far + 1) for j in range(-far, far + 1)): continue
        flat = lambda x0, z0, x1, z1, t=2: fits(T, min(x0, x1), y, min(z0, z1), max(x0, x1), max(z0, z1), t) and not road[min(x0, x1):max(x0, x1) + 1, min(z0, z1):max(z0, z1) + 1].any()
        if k == 'bench' and flat(x, z, x + 2 * a, z + 2 * b): bench(T, x, y, z, d, wood); ok = True
        elif k == 'bed' and flat(x - a - p, z - b - q, x + 3 * a - p, z + 3 * b - q): bed(T, x - p, y, z - q, 'x' if a else 'z', 3, rng, wood + '_trapdoor', rng.random() < .4); ok = True
        elif k == 'crates' and flat(x - 1, z - 1, x + 1, z + 1): crates(T, x, y, z, rng, rng.randint(4, 8), wood); ok = True
        elif k == 'cart' and flat(x, z, x + 4, z + 4): ok = cart(T, x, y, z, rng.randint(0, 3), rng, wood)
        elif k == 'logs' and flat(x, z, x + 2 * a - p, z + 2 * b - q, 3): [T.set(x + a * i - p * (j % 2), y + 1 + j // 2, z + b * i - q * (j % 2), f"{wood}_log[axis={'z' if a else 'x'}]") for i in range(3) for j in range(4) if j < 2 or rng.random() < .7]; ok = True
        elif k == 'tree' and flat(x - 2 - 2 * p, z - 2 - 2 * q, x + 2 - 2 * p, z + 2 - 2 * q, 8): ringtree(T, x - 2 * p, y, z - 2 * q, rng, rng.choice(['oak', 'cherry', 'birch'])); ok = True
        elif k == 'barrel': T.set(x, y + 1, z, rng.choice(['barrel[facing=up]', 'water_cauldron[level=3]', 'decorated_pot[facing=north]', 'composter'])); ok = True
        elif k == 'bush': [T.put(x + i * a, y + 1, z + i * b, rng.choice(BLOOM) + LEAF) for i in range(rng.randint(1, 3))]; ok = True
        elif callable(k): ok = k(x, y, z, d, flat)
        if ok: done[k if isinstance(k, str) else k.__name__] = done.get(k if isinstance(k, str) else k.__name__, 0) + 1; used[x, z] = True; block[max(0, x - 1):x + 2, max(0, z - 1):z + 2] = True
    print('  props', done); return done


def creep(T, x0, z0, x1, z1, rng, share, leaf=('azalea_leaves', 'flowering_azalea_leaves', 'oak_leaves'), tall=(4, 12)):
    """Ivy hanging down high walls. Looks for the top of a wall and lets the green fall from it."""
    n = 0
    for x in range(max(1, x0), min(T.sx - 1, x1)):
        for z in range(max(1, z0), min(T.sz - 1, z1)):
            if rng.random() > share: continue
            col = T.v[x, z]; k = np.flatnonzero(col > 1)
            if not len(k): continue
            top = int(k[-1]) + T.y0
            for d, (a, b) in STEP.items():
                c = T.v[x + a, z + b]; g = np.flatnonzero(c > 1); low = int(g[-1]) + T.y0 if len(g) else T.y0
                if top - low < 7 or not solid(T.get(x, top - 2, z)): continue
                m = rng.choice(leaf) + LEAF; wide = rng.randint(1, 3)
                for i in range(-wide, wide + 1):
                    X, Z = x + (i if b else 0), z + (i if a else 0); long = rng.randint(*tall) * (1 - abs(i) / (wide + 1.5))
                    for e in range(int(long)):
                        if top - 1 - e > low + 1 and T.free(X + a, top - 1 - e, Z + b) and solid(T.get(X, top - 1 - e, Z)) and rng.random() < .9: T.set(X + a, top - 1 - e, Z + b, m)
                n += 1; break
    return n
