"""The fields of the nineteen giants. python arenas.py <boss|all> <town folder> <statue folder> [data folder] [preview folder]"""
import json, os, sys; sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import time
import field
from field import *

STONE = ['stone_bricks', 'andesite', 'stone_bricks', 'mossy_stone_bricks', 'cracked_stone_bricks']
OLD = ['mossy_stone_bricks', 'stone_bricks', 'mossy_cobblestone', 'cracked_stone_bricks', 'stone_bricks', 'andesite']
DEEP = ['deepslate_bricks', 'deepslate_tiles', 'cracked_deepslate_bricks', 'polished_deepslate', 'deepslate_bricks']
BLACK = ['polished_blackstone_bricks', 'blackstone', 'cracked_polished_blackstone_bricks', 'polished_blackstone', 'gilded_blackstone', 'polished_blackstone_bricks']
ROCK = ['stone', 'andesite', 'stone', 'cobblestone', 'tuff']
DARKROCK = ['deepslate', 'tuff', 'cobbled_deepslate', 'deepslate', 'blackstone']
GREYS = ['deepslate_tiles', 'polished_deepslate', 'cobbled_deepslate', 'tuff', 'andesite', 'stone', 'polished_andesite']
PALES = ['tuff', 'andesite', 'stone', 'polished_andesite', 'diorite', 'polished_diorite', 'calcite']


def sentinel(F):
    """A round temple older than the kingdom, its dome long fallen in."""
    F.island(74, ROCK, ['moss_block', 'grass_block', 'moss_block', 'coarse_dirt'], 52, 7, soil='dirt'); m = F.inside(4)
    F.top(m, OLD); F.top(m & F.patches(.24), ['moss_block', 'mossy_cobblestone']); F.top(F.disc(45, 48), 'chiseled_stone_bricks'); F.top(F.disc(30, 31.5) | F.disc(12, 13.2), 'polished_andesite'); F.top(F.rays(8, .8, 13, 45, 22.5), 'polished_andesite'); F.top(F.star(8, 3, 29.5, .6), 'oxidized_cut_copper'); F.top(F.disc(0, 5), 'oxidized_copper'); F.top(F.disc(2, 3), 'sea_lantern')
    F.ruin_ring(55, 20, 2.6, 24, OLD, 'chiseled_stone_bricks', skip=(90, 270), gap=13, whole=.62, arches=.8, rise=5); F.ruin_ring(68, 24, 1.9, 13, OLD, 'chiseled_stone_bricks', skip=(90, 270), gap=16, whole=.4, arches=.5, rise=3)
    # the ribs of the dome
    for i, part in enumerate((1, .62, .8, .42, .9, .3, .72, .55)):
        a = 45 * i + 22.5; x, z = F.at(a, 61); F.column(x, z, 3.6, 26, OLD, 'chiseled_stone_bricks'); e = F.at(a, 9); P = bez((x, G + 26, z), (x + (e[0] - x) * .12, G + 58, z + (e[1] - z) * .12), (*(e[0],), G + 62, e[1]), n=150); F.tube(P[:int(150 * part)], (2.9, 1.7), OLD)
    P = [(C + math.cos(t) * 10, G + 62, C + math.sin(t) * 10) for t in np.arange(0, 6.28 * .7, .04)]; F.tube(P, 1.8, ['oxidized_cut_copper', 'weathered_cut_copper'])
    F.colossus('sentinel', C, G + 9, C - 68, 0, 40, GREYS, OLD, 11)
    for k, (deg, r, d) in enumerate(((28, 63, 70), (150, 62, 200), (205, 66, 20), (335, 64, 120), (60, 72, 10))): F.drum(*F.at(deg, r), d, 13, 2.4, OLD)
    F.rubble(52, 72, 60, ['mossy_cobblestone', 'cobblestone', 'moss_block'])
    for deg in (15, 48, 130, 168, 215, 318): F.bigtree(*F.at(deg, 77), F.rng.randint(17, 26), ['oak_wood'], 'oak_wood', 'oak_leaves[persistent=true,distance=1]', 8, 6, r=1.9, blob=5)
    for i in range(12): F.fire(*F.at(i * 30 + 15, 51), 4, 'chiseled_stone_bricks', soul=True, wide=0)
    F.floating(9, 80, 92, 96, 130, ROCK, 'moss_block', (2, 5)); F.portal(OLD, 'sea_lantern')


def valgar(F):
    """The court of the iron keep: walls all around, the swords of everyone who came before."""
    F.half = (50, 50); F.island(94, DARKROCK, ['coarse_dirt', 'gravel', 'cobbled_deepslate', 'podzol'], 50, 5); m = F.inside(2); q = np.maximum(abs(F.dx), abs(F.dz))
    F.top(m, ['cobbled_deepslate', 'deepslate_tiles', 'gravel', 'deepslate_bricks', 'cobblestone', 'coarse_dirt']); F.top((q >= 42) & (q < 44), 'polished_deepslate'); F.top(m & (abs(F.dx) <= 5), DEEP); F.top(m & (abs(abs(F.dx) - 6) < .6), 'polished_blackstone'); F.top(F.disc(0, 20), DEEP); F.top(F.disc(18.4, 20) | F.disc(8, 9), 'polished_blackstone'); F.top(F.rays(4, .9, 9, 18.5, 45), 'iron_block'); F.top(F.disc(0, 3), 'iron_block')
    wall = (q >= 52) & (q < 59); F.fill(wall, G - 6, G + 24, DEEP); F.fill((q >= 51) & (q < 60), G + 23, G + 25, 'polished_deepslate'); F.fill((q >= 51) & (q < 52) & ((F.X + F.Z) // 3 % 2 == 0), G + 26, G + 27, DEEP); F.fill((q >= 59) & (q < 60) & ((F.X + F.Z) // 3 % 2 == 0), G + 26, G + 27, DEEP)
    for k in range(-40, 41, 16):
        for e in (-1, 1):
            F.fill((abs(F.dx - e * 51) <= 1.6) & (abs(F.dz - k) <= 1.6), G, G + 20, 'polished_deepslate'); F.fire(C + e * 49, C + k, 5, 'polished_blackstone_wall[east=none,north=none,south=none,up=true,west=none,waterlogged=false]', wide=0)
            if k > -40: F.cloth(C + e * 50.4, G + 21, C + k - 8, 0 if e < 0 else 180, 3, 13, 'red_wool', 'black_wool', 'light_gray_wool')
    for x, z in ((-56, -56), (56, -56), (-56, 56), (56, 56)): F.tower(C + x, C + z, 10, 42, DEEP, 'deepslate_tile', 20, windows='orange_stained_glass'); F.T.set(C + x, G + 66, C + z, 'polished_deepslate')
    # the keep itself, and the lord of it in stone before the gate
    F.fill((abs(F.dx) <= 34) & (F.dz <= -58) & (F.dz >= -84), G - 6, G + 44, DEEP); F.fill((abs(F.dx) <= 36) & (F.dz <= -57) & (F.dz >= -86), G + 44, G + 46, 'polished_deepslate'); F.fill((abs(F.dx) <= 36) & (F.dz <= -57) & (F.dz >= -86) & ((F.X + F.Z) // 3 % 2 == 0) & ((abs(F.dx) > 34) | (F.dz > -59)), G + 47, G + 49, DEEP)
    for x in (-26, 26): F.tower(C + x, C - 60, 8, 58, DEEP, 'deepslate_tile', 22, windows='orange_stained_glass')
    for x in (-15, 0, 15): lancet(F.T, C + x, G + 27, C - 57, 2, 11, 'x', 'orange_stained_glass', 'polished_blackstone', 2)
    F.colossus('valgar', C, G + 8, C - 56, 0, 34, GREYS, DEEP, 9)
    for i in range(34):
        a, b = F.rng.choice((-1, 1)), F.rng.uniform(-46, 46); x, z = (a * F.rng.uniform(52.5, 56), b) if i % 2 else (F.rng.uniform(-44, 44), 88); F.sword(C + x, C + z, F.rng.uniform(5, 9), (F.rng.uniform(-.3, .3), F.rng.uniform(-.3, .3)), 'iron_block', turn=F.rng.uniform(0, 180), y=G + 25 if i % 2 else G)
    for x, z, h, l in ((-47, -44, 24, (.12, -.2)), (46, -46, 30, (-.18, -.12)), (-48, 46, 19, (.2, .15)), (47, 45, 22, (-.14, .2))): F.sword(C + x * 1.05, C + z * 1.05, h, l, ['iron_block', 'light_gray_concrete', 'iron_block'], turn=45 if x * z > 0 else 135)
    F.glow(15); F.portal(DEEP, 'shroomlight', 50, h=20)


def seraphine(F):
    """The roof of the star tower, far above the clouds."""
    T = F.T; pale = ['calcite', 'smooth_quartz', 'polished_diorite', 'quartz_bricks']; blue = ['blue_concrete', 'blue_concrete', 'lapis_block', 'blue_wool', 'blue_concrete']
    for y in range(24, G): r = 30 + 16 * max(0, (y - 82) / 18) ** 1.6 + (2 if y % 14 < 2 else 0); m = F.D <= r; F.fill(m & (F.D > r - 4), y, y, pale if y % 14 > 1 else 'chiseled_quartz_block')
    for y in range(28, 80, 14):
        for k in range(16): x, z = F.at(k * 22.5, 30); T.box(round(x), y, round(z), round(x), y + 6, round(z), 'light_blue_stained_glass')
    F.fill(F.D < 50.5, G - 3, G, pale); F.fill(F.disc(48.5, 51), G - 6, G + 1, 'smooth_quartz')
    m = F.inside(); F.top(m, blue); F.top(F.disc(44, 45.4) | F.disc(28, 29.2) | F.disc(14, 15), 'gold_block'); F.top(F.disc(45.4, 48.5), 'smooth_quartz'); F.top(F.star(12, 5, 43.6, .55), 'smooth_quartz'); F.top(F.star(8, 3, 27.6, .5, 0), 'light_blue_concrete'); F.top(F.disc(0, 7), 'smooth_quartz'); F.top(F.star(4, 1, 7, .6) & (F.D < 7.2) | F.disc(5.6, 7), 'gold_block'); F.top(F.disc(0, 2), 'sea_lantern')
    for i in range(70): x, z = F.at(F.rng.uniform(0, 360), 43 * math.sqrt(F.rng.random())); T.set(round(x), G, round(z), 'sea_lantern' if i % 2 else 'pearlescent_froglight[axis=y]')
    # slender pillars with captured stars
    for i in range(12):
        a = i * 30 + 15; x, z = F.at(a, 53); F.fill(np.hypot(F.X - x, F.Z - z) < 4, G - 14, G, pale); F.shard(x, G - 14, z, (0, -1, 0), 12, 3.6, pale, blunt=0); F.column(x, z, 1.7, 20, 'quartz_pillar[axis=y]', 'chiseled_quartz_block'); F.ball(x, G + 27, z, 3, ['light_blue_stained_glass', 'blue_stained_glass'], hole=2); F.ball(x, G + 27, z, 1.4, 'sea_lantern')
    # the broken needle of the tower in the north
    F.fill(np.hypot(F.dx, F.dz + 66) < 13, G - 30, G, pale); F.shard(C, G - 30, C - 66, (0, -1, 0), 34, 13, pale, blunt=0); F.tower(C, C - 66, 10, 38, pale, windows='light_blue_stained_glass', crown=True); F.tower(C, C - 66, 6.5, 62, pale, windows='blue_stained_glass', crown=False)
    n = noise(S, S, 3, 11); F.fill(np.hypot(F.dx, F.dz + 66) < 6.6, G + 62, np.round(G + 66 + n * 7), pale); F.colossus('seraphine', C, G + 5, C - 54.5, 0, 26, PALES, ['smooth_quartz'], 6)
    ring3d(T, C, G + 34, C, 76, .5, .3, 1.6, ['gold_block', 'sea_lantern']); ring3d(T, C, G + 34, C, 84, -.36, 1.4, 1.3, ['waxed_oxidized_cut_copper', 'pearlescent_froglight[axis=y]']); ring3d(T, C, G + 34, C, 68, 1.0, 2.5, 1.0, ['light_blue_concrete', 'gold_block'])
    for i in range(18): x, z = F.at(F.rng.uniform(0, 360), F.rng.uniform(62, 88)); F.shard(x, G + F.rng.uniform(-22, 34), z, F.g.normal(0, 1, 3), F.rng.uniform(5, 12), F.rng.uniform(1.4, 2.8), ['light_blue_stained_glass', 'blue_stained_glass', 'purple_stained_glass'], 'sea_lantern')
    F.glow(10); F.portal(['smooth_quartz', 'quartz_bricks'], 'sea_lantern', 47)


def morgas(F):
    """The graveyard of the giants, inside the ribs of the last of them."""
    bone = ['bone_block[axis=y]', 'bone_block[axis=x]', 'bone_block[axis=y]', 'calcite', 'bone_block[axis=z]']; F.island(88, ['soul_soil', 'deepslate', 'tuff', 'soul_soil', 'deepslate'], ['soul_soil', 'podzol[snowy=false]', 'coarse_dirt', 'soul_soil', 'gravel'], 52, 6); m = F.inside(6)
    F.top(m, ['soul_soil', 'gravel', 'coarse_dirt', 'tuff', 'soul_soil', 'cobbled_deepslate']); F.top(F.disc(40, 43) | F.disc(20, 21.4), ['cobbled_deepslate', 'deepslate_tiles', 'bone_block[axis=x]']); F.top(F.rays(12, .8, 21, 40), ['bone_block[axis=x]', 'cobbled_deepslate', 'soul_soil']); F.top(m & F.cracks(26, .035), 'sculk'); F.top(F.disc(0, 6), DEEP); F.top(F.disc(4.4, 6), 'verdant_froglight[axis=y]')
    # ribs, spine and skull
    P = bez((C, G + 44, C + 52), (C, G + 60, C + 10), (C, G + 58, C - 34), (C, G + 26, C - 60), n=170); F.tube(P, (2.2, 3.8), bone)
    for i in range(0, 168, 7): p = P[i]; F.ball(*p, 4.6, bone, flat=.7); F.shard(*p, (0, 1, .15), 8, 2, bone, blunt=0)
    for i in range(9):
        p = P[12 + i * 16]
        for e in (-1, 1): w = 53 + 7 * math.sin(i / 8 * math.pi); F.tube(bez(p, (p[0] + e * w * .75, p[1] + 5, p[2] + 2), (C + e * (w + 12), G + 24, p[2] + 6), (C + e * (w + 1), G - 5, p[2] + 9), n=110), (2.9, 1.7), bone)
    y, z = G + 17, C - 70; F.ball(C, y + 4, z, 17, bone, flat=.92); F.ball(C, y - 7, z + 8, 11, bone, flat=.8)
    for e in (-1, 1): F.ball(C + e * 7, y + 4, z + 14, 5.2, AIR); F.ball(C + e * 7, y + 4, z + 9, 3.6, 'verdant_froglight[axis=y]'); F.tube(bez((C + e * 13, y + 10, z), (C + e * 32, y + 20, z + 4), (C + e * 30, y + 38, z + 20), n=60), (4, .8), bone)
    F.shard(C, y - 6, z + 19, (0, 1, -.2), 8, 2.4, AIR, blunt=0)
    for k in range(-4, 5): F.shard(C + k * 2.1, y - 10, z + 17.5, (0, -1, .1), 6, 1.1, 'bone_block[axis=y]', blunt=0)
    for i in range(70):
        deg = F.rng.uniform(0, 360)
        if abs((deg - 90 + 180) % 360 - 180) < 14 or abs((deg - 270 + 180) % 360 - 180) < 20: continue
        x, z = F.at(deg, F.rng.uniform(52, 84)); h = F.rng.randint(3, 9); w = F.rng.randint(1, 2); m2 = (abs(F.X - round(x)) <= w) & (abs(F.Z - round(z)) <= 0); F.fill(m2, G + 1, G + h, ['cobbled_deepslate', 'tuff_bricks', 'mossy_cobblestone', 'deepslate_bricks']); F.fill((F.X == round(x)) & (F.Z == round(z)), G + h, G + h + 2, 'tuff_brick_wall')
        if i % 4 == 0: F.T.put(round(x), G + 1, round(z) + 1, 'soul_lantern[hanging=false,waterlogged=false]')
    for deg in (20, 62, 118, 160, 212, 328): F.bigtree(*F.at(deg, 74), F.rng.randint(18, 28), ['pale_oak_wood', 'stripped_pale_oak_wood'], 'pale_oak_wood', None, 13, 9, r=2.4)
    for i in range(10): F.fire(*F.at(i * 36 + 18, 50.5), 5, 'bone_block[axis=y]', True, wide=0)
    F.glow(14); F.portal(['tuff_bricks', 'deepslate_bricks', 'cobbled_deepslate'], 'verdant_froglight[axis=y]')


def neria(F):
    """A citadel torn apart by the rift that hangs above it."""
    T = F.T; dark = ['obsidian', 'polished_blackstone_bricks', 'crying_obsidian', 'polished_blackstone', 'blackstone', 'polished_blackstone_bricks']; F.island(70, ['blackstone', 'obsidian', 'blackstone', 'basalt[axis=y]', 'end_stone'], ['end_stone', 'blackstone', 'end_stone', 'purpur_block'], 46, 9); m = F.inside(4)
    F.top(m, ['polished_blackstone_bricks', 'polished_blackstone', 'cracked_polished_blackstone_bricks', 'blackstone', 'polished_blackstone_bricks']); F.top(F.disc(43, 46), 'purpur_block'); F.top(F.disc(24, 25.3) | F.disc(9, 10), 'purpur_pillar[axis=x]'); F.top(m & F.cracks(30, .05, 1), 'crying_obsidian'); F.top(m & F.cracks(30, .018, 1), 'pearlescent_froglight[axis=y]'); F.top(F.star(6, 2, 24, .6), 'purpur_block')
    # walls that drift away from where they stood
    for i in range(18):
        deg = i * 20 + 10
        if abs((deg - 90 + 180) % 360 - 180) < 16: continue
        r = 54 + (i % 3) * 7; up = (i % 3) * 5 + F.rng.randint(0, 4); h = F.rng.randint(16, 34); a = abs((F.A - deg + 180) % 360 - 180) < 7.5; k = a & F.disc(r, r + 4.5); n = noise(S, S, 5, 200 + i); F.fill(k, np.round(G - 8 + up - abs(n) * 9), np.round(G + up + h + n * 8), dark); X, Z = F.at(deg, r + 1)
        if i % 2: T.box(round(X) - 1, G + up + 9, round(Z) - 1, round(X) + 1, G + up + 15, round(Z) + 1, 'purple_stained_glass')
    for deg, r, h in ((225, 66, 52), (315, 66, 60), (180, 70, 40), (0, 70, 46)): x, z = F.at(deg, r); F.fill(np.hypot(F.X - x, F.Z - z) < 10, G - 16, G, dark); F.shard(x, G - 16, z, (0, -1, 0), 24, 10, dark, blunt=0); F.tower(x, z, 7, h, dark, 'purpur', 20, windows='magenta_stained_glass')
    # the rift itself
    for y in range(-16, 62):
        w = 5.2 * max(0, 1 - abs(y - 22) / 40) ** .7; c = 2.8 * math.sin(y * .23) + 1.6 * math.sin(y * .61); z = C - 70
        for x in np.arange(-w - 2, w + 2.1, 1):
            q = abs(x) / (w + .01); X = round(C + c * 2 + x)
            if q < .45: T.set(X, G + y, z, 'pearlescent_froglight[axis=y]')
            elif q < 1: T.set(X, G + y, z, 'magenta_stained_glass'); T.set(X, G + y, z - 1, 'crying_obsidian')
            else: T.set(X, G + y, z, 'crying_obsidian'); T.put(X, G + y, z + 1, 'purple_stained_glass')
    for i in range(46): a = F.rng.uniform(0, 6.28); r = F.rng.uniform(9, 30); F.shard(C + math.cos(a) * r, G + 22 + math.sin(a) * r * .9, C - 70 + F.rng.uniform(-6, 6), (math.cos(a), math.sin(a), 0), F.rng.uniform(4, 11), F.rng.uniform(1, 2.4), F.rng.choice((dark, ['purple_stained_glass', 'magenta_stained_glass'])))
    F.colossus('neria', C - 40, G + 4, C - 49, -40, 30, ['obsidian', 'blackstone', 'polished_blackstone', 'gray_concrete', 'purpur_block', 'purpur_pillar[axis=y]'], ['polished_blackstone_bricks'], 7); F.colossus('neria', C + 40, G + 4, C - 49, 40, 30, ['obsidian', 'blackstone', 'polished_blackstone', 'gray_concrete', 'purpur_block', 'purpur_pillar[axis=y]'], ['polished_blackstone_bricks'], 7)
    for deg in (30, 140, 200, 345): F.bigtree(*F.at(deg, 60), F.rng.randint(15, 22), ['pale_oak_wood', 'stripped_pale_oak_wood'], 'pale_oak_wood', None, 11, 8, r=2)
    for i in range(12): x, z = F.at(i * 30 + 15, 49.5); F.shard(x, G, z, (math.cos(math.radians(i * 30 + 15)) * .4, 1, math.sin(math.radians(i * 30 + 15)) * .4), 8, 1.6, ['purple_stained_glass', 'magenta_stained_glass'], 'pearlescent_froglight[axis=y]')
    F.floating(16, 74, 92, 70, 150, ['blackstone', 'end_stone', 'obsidian'], 'end_stone', (2, 7)); F.glow(14); F.portal(dark, 'pearlescent_froglight[axis=y]')


def window(T, x, y, z, half, h, axis, glass, frame=None):
    """Deep in its wall, with a single pane, so that the light still comes in."""
    lancet(T, x, y, z, half, h, axis, AIR, frame, 4); a = z + 2 if axis == 'x' else z; lancet(T, x if axis == 'x' else x + 2, y, a, half, h, axis, glass, None, 1)


def hall(F, hx, hz, high, wall, rib, floor_, glass, roof, aisle=13, bay=13, trim='gold_block', lamp_='glowstone'):
    """A vaulted hall far bigger than any king would need: nave, aisles, windows, ribs."""
    T = F.T; F.half = (hx, hz); X, Z = abs(F.dx), abs(F.dz); W, L = hx + aisle, hz + 6; body = (X <= W + 3) & (Z <= L + 3); F.fill(body, G - 10, G - 1, wall); F.fill(body, G, G, floor_); F.fill((X <= W) & (Z <= L), G + 1, G + high + 30, AIR)
    vault = lambda q, half, base, rise: base + rise * np.clip(1 - (q / (half + .001)) ** 2.0, 0, 1) ** .62
    up = vault(X, hx + 3, G + high * .58, high * .42); aup = vault(abs(X - hx - 3 - aisle / 2 + 1), aisle / 2 + 1.5, G + high * .34, high * .16)
    F.fill((X <= hx + 3) & (Z <= L + 3), np.round(up), np.round(up) + 3, wall); F.fill((X > hx + 1) & (X <= hx + 4) & (Z <= L + 3), np.round(aup), np.round(G + high * .60), wall); F.fill((X > hx + 3) & (X <= W + 3) & (Z <= L + 3), np.round(aup), np.round(aup) + 3, wall)
    F.fill((X > W) & (X <= W + 3) & (Z <= L + 3), G - 4, G + round(high * .42), wall); F.fill((Z > L) & (Z <= L + 3) & (X <= W + 3), G - 4, np.where(X <= hx + 3, np.round(up) + 3, np.round(aup) + 3), wall)
    n = int(hz * 2 / bay); zs = [round(C - hz + bay * (i + .5) + (hz * 2 - n * bay) / 2) for i in range(n)]
    for z in zs:
        r = abs(F.Z - z) <= 1.2; F.fill(r & (X <= hx + 3), np.round(up) - 2, np.round(up) - 1, rib); F.fill(r & (X > hx + 3) & (X <= W), np.round(aup) - 2, np.round(aup) - 1, rib)
        for e in (-1, 1):
            F.column(C + e * (hx + 3), z, 2.4, int(high * .58), rib if isinstance(rib, list) else [rib], trim, crown=True); F.fill((abs(F.X - C - e * (W + 1)) <= 3) & (abs(F.Z - z) <= 1.6), G - 4, G + round(high * .42), rib)
            window(T, C + e * (W + 1) - (3 if e < 0 else 0), G + 5, z + bay // 2, 3, int(high * .27), 'z', glass); window(T, C + e * (hx + 3) - (2 if e < 0 else 1), G + round(high * .47), z + bay // 2, 1, int(high * .10), 'z', glass)
            F.fill((abs(F.X - C - e * (W + 5)) <= 2.2) & (abs(F.Z - z) <= 1.6), G - 10, G + round(high * .5), wall); F.arch((C + e * (W + 5), z), (C + e * (hx + 4), z), G + high * .44, high * .16, 2, wall, 1.2, part=.72)
    for e in (-1, 1):                                                                            # the two ends
        for x, y, w, h in ((14, 12, 3, 22), (23, 10, 3, 19), (32, 8, 2, 15), (hx + 9, 5, 2, 10)):
            for z in (C - L - 4, C + L): window(T, C + e * x, G + y, z, w, h, 'x', glass, rib if isinstance(rib, str) else trim)
    for x, h in ((-11, 24), (0, 30), (11, 24)): window(T, C + x, G + 18, C + L, 3, h - 8, 'x', glass, rib if isinstance(rib, str) else trim)
    r = np.round(up) + 4; F.fill((X <= hx + 6) & (Z <= L + 5), r - 1, r + np.round(np.clip((hx + 6 - X) * .62, 0, 99)), roof); F.fill((X > hx + 2) & (X <= W + 5) & (Z <= L + 5), np.round(G + high * .5), np.round(G + high * .5 + (W + 5 - X) * .8), roof)
    return zs


def aldric(F):
    """The throne hall of the fallen kingdom."""
    F.island(95, ROCK, ['grass_block', 'coarse_dirt', 'grass_block', 'stone'], 48, 4, soil='dirt'); wall = ['stone_bricks', 'polished_andesite', 'stone_bricks', 'andesite', 'stone_bricks']; T = F.T
    zs = hall(F, 40, 54, 56, wall, 'polished_diorite', 'polished_andesite', lambda d, q: 'yellow_stained_glass' if d == 0 else 'orange_stained_glass' if q % 5 == 4 else ('red' if (q // 3 + abs(d)) % 2 else 'white') + '_stained_glass', ['deepslate_tiles', 'deepslate_bricks', 'deepslate_tiles'], trim='gold_block'); m = F.inside(12)
    F.top(m, ['polished_andesite', 'stone_bricks', 'polished_andesite', 'cracked_stone_bricks']); F.top(m & ((F.X - C) % 13 == 0) | m & ((F.Z - C) % 13 == 0), 'polished_diorite'); X = abs(F.dx); F.top(m & (X <= 6), ['red_wool', 'red_concrete', 'red_wool', 'red_terracotta']); F.top(m & (X > 6) & (X <= 7), 'gold_block'); F.top(F.disc(0, 17), 'polished_blackstone'); F.top(F.disc(15.4, 17) | F.disc(6, 7), 'gold_block'); F.top(F.star(8, 3, 15, .7), 'gold_block'); F.top(F.disc(0, 4), 'red_concrete')
    for i, z in enumerate(zs):
        for e in (-1, 1): F.cloth(C + e * 39.2, G + 30, z, 0 if e < 0 else 180, 3, 15, 'red_wool' if i % 2 else 'black_wool', 'gold_block', 'yellow_wool'); F.fire(C + e * 43, z + 6, 4, 'polished_blackstone', wide=0); F.colossus('aldric' if i % 2 else 'valgar', C + e * 48, G + 2, z + 6, 90 * e, 13, PALES, ['polished_andesite'], 3)
    for z in zs[1:-1:2]:
        for q in range(8): T.set(C, G + 53 - q, z, 'iron_chain[axis=y]')
        for t in np.arange(0, 6.29, .1): T.set(round(C + math.cos(t) * 7), G + 44, round(z + math.sin(t) * 7), 'gold_block')
        for k in range(12): T.set(round(C + math.cos(k * .5236) * 7), G + 45, round(z + math.sin(k * .5236) * 7), 'glowstone')
        for k in range(4): F.tube(bez((C, G + 46, z), (C + math.cos(k * 1.571) * 4, G + 45.5, z + math.sin(k * 1.571) * 4), (C + math.cos(k * 1.571) * 7, G + 44, z + math.sin(k * 1.571) * 7), n=14), .4, 'iron_chain[axis=y]')
    # throne
    for k in range(5): F.fill((X <= 24 - k * 2) & (F.dz <= -55 + (4 - k) * 0 - k) & (F.dz >= -62), G + 1 + k, G + 1 + k, 'polished_blackstone' if k % 2 else 'polished_diorite')
    F.colossus('aldric', C, G + 6, C - 57, 0, 33, ['polished_blackstone', 'gray_concrete', 'polished_andesite', 'raw_gold_block', 'gold_block', 'yellow_terracotta', 'gold_block'], None); rose(T, C, G + 40, C - 60, 9, 'polished_diorite')
    for e in (-1, 1): F.sword(C + e * 17, C - 56, 26, (e * .1, 0), ['iron_block', 'light_gray_concrete'], 'gold_block', turn=0, y=G + 4)
    F.glow(15)


def setra(F):
    """The court of the sun, open to the sky at noon."""
    sand = ['smooth_sandstone', 'sandstone', 'cut_sandstone', 'smooth_sandstone', 'chiseled_sandstone']; T = F.T; F.island(94, ['sandstone', 'smooth_sandstone', 'terracotta', 'sandstone', 'red_sandstone'], ['sand', 'sand', 'red_sand', 'sand'], 48, 4); m = F.inside(3)
    F.top(m, ['smooth_sandstone', 'cut_sandstone', 'sandstone', 'smooth_sandstone']); F.top(F.disc(47, 50), 'gold_block'); F.top(F.rays(24, 1.1, 22, 46), 'orange_terracotta'); F.top(F.rays(12, 1.7, 22, 46), 'red_terracotta'); F.top(F.disc(20, 22) | F.disc(34, 35), 'gold_block'); F.top(F.disc(0, 20), 'yellow_terracotta'); F.top(F.star(12, 5, 19.5, .7), 'gold_block'); F.top(F.disc(0, 6), 'orange_concrete'); F.top(F.disc(0, 3), 'ochre_froglight[axis=y]')
    k = (F.A < 62) | (F.A > 118); a, H = F.tiers(55, 5, 6, 4, sand, 'cut_sandstone', m=k); F.fill(k & F.disc(85, 90), G - 6, G + 32, sand); F.fill(k & F.disc(84, 91) & ((F.A // 6).astype(int) % 2 == 0), G + 33, G + 35, 'gold_block')
    for i in range(12):
        deg = i * 30 + 15; x, z = F.at(deg, 53)
        for q in range(34): w = 2.3 - q * .035; F.fill((abs(F.X - x) <= w) & (abs(F.Z - z) <= w), G + 1 + q, G + 1 + q, 'gold_block' if q % 11 == 10 else sand)
        F.shard(x, G + 34, z, (0, 1, 0), 5, 2.2, 'gold_block', blunt=0); F.fire(*F.at(deg + 15, 52), 3, 'cut_sandstone', wide=0) if i != 2 else None
    # the great sun
    y, z = G + 44, C - 78; F.fill((abs(F.dx) <= 26) & (F.dz <= -74) & (F.dz >= -90), G - 4, G + 26, sand); F.fill((abs(F.dx) <= 27) & (F.dz <= -73) & (F.dz >= -91), G + 26, G + 28, 'gold_block')
    for x in range(-34, 35):
        for q in range(-34, 35):
            d = math.hypot(x, q); b = math.degrees(math.atan2(q, x)) % 30; ray = 21 < d < 34 - abs(b - 15) * 1.15
            if d <= 17 or 18.6 <= d <= 20.4 or ray:
                for e in range(2): T.set(C + x, y + q, z - e, 'ochre_froglight[axis=y]' if d < 11 else 'shroomlight' if d <= 13 else 'gold_block' if d <= 21 else 'raw_gold_block' if d < 27 else 'gold_block')
    for e in (-1, 1): F.colossus('setra', C + e * 34, G + 9, C - 60, e * 26, 42, ['terracotta', 'orange_terracotta', 'smooth_red_sandstone', 'sandstone', 'smooth_sandstone', 'smooth_sandstone', 'end_stone_bricks'], sand, 11)
    for i in range(6): x, z = F.at(i * 60 + 32, 52.5)
    F.portal(['cut_sandstone', 'smooth_sandstone', 'chiseled_sandstone'], 'ochre_froglight[axis=y]', h=20)


def iskaria(F):
    """The frozen court of the ice palace."""
    ice = ['packed_ice', 'blue_ice', 'packed_ice', 'light_blue_concrete']; T = F.T; F.island(90, ['packed_ice', 'snow_block', 'blue_ice', 'stone', 'packed_ice'], ['snow_block', 'snow_block', 'powder_snow', 'snow_block'], 54, 8); F.top(F.disc(49, 96) & (T.v[:, :, G - T.y0] == T.id('powder_snow')), 'snow_block'); m = F.inside(3)
    F.fill(m, G - 1, G - 1, ['blue_ice', 'packed_ice', 'blue_ice']); F.top(m, ['light_blue_stained_glass', 'light_blue_stained_glass', 'white_stained_glass']); F.top(m & F.patches(.26, 12), 'snow_block'); F.top(F.disc(45, 48), 'snow_block'); F.top(F.star(6, 2, 40, .7) | F.star(6, 1, 40, .5) | F.disc(24, 25), 'white_concrete'); F.top(F.rays(6, .7, 0, 44, 30), 'white_concrete')
    for r in (14, 26, 37):
        for i in range(6):
            a = math.radians(i * 60 + 30); x, z = C + math.cos(a) * r, C + math.sin(a) * r
            for e in (-1, 1): b = a + e * .8; F.top(F.stroke(x - C, z - C, x - C + math.cos(b) * 9, z - C + math.sin(b) * 9, .55), 'white_concrete')
    F.top(F.disc(0, 3), 'sea_lantern'); F.fill(F.star(6, 2, 40, .3) & (F.sectors(48) % 6 == 0), G - 1, G - 1, 'sea_lantern')
    for i in range(44):
        deg = F.rng.uniform(0, 360)
        if min(abs((deg - k + 180) % 360 - 180) for k in (90, 270)) < 15: continue
        r = F.rng.uniform(54, 80); x, z = F.at(deg, r); a = math.radians(deg); t = F.rng.uniform(-.1, .75); F.shard(x, G - 3, z, (math.cos(a) * t + F.rng.uniform(-.2, .2), 1, math.sin(a) * t + F.rng.uniform(-.2, .2)), F.rng.uniform(12, 46), F.rng.uniform(2.2, 5.6), F.rng.choice((ice, ['light_blue_stained_glass', 'packed_ice'], ['blue_ice', 'packed_ice'])), blunt=.5)
    # the palace
    wall = ['snow_block', 'white_concrete', 'packed_ice', 'calcite']; F.fill((abs(F.dx) <= 30) & (F.dz <= -66) & (F.dz >= -90), G - 4, G + 34, wall)
    for x, z, r, h, k in ((0, -76, 11, 58, 34), (-20, -70, 7, 46, 26), (20, -70, 7, 46, 26), (-33, -76, 6, 36, 22), (33, -76, 6, 36, 22), (-44, -64, 5, 28, 18), (44, -64, 5, 28, 18)): F.tower(C + x, C + z, r, h, wall, windows='light_blue_stained_glass'); F.shard(C + x, G + h + 2, C + z, (0, 1, 0), k, r + 1.6, ice, blunt=0)
    for x in (-11, 0, 11): lancet(T, C + x, G + 8, C - 66, 3, 18, 'x', 'light_blue_stained_glass', 'blue_ice', 2)
    F.colossus('iskaria', C, G + 8, C - 58, 0, 34, ['blue_ice', 'packed_ice', 'light_blue_concrete', 'packed_ice', 'white_concrete', 'snow_block'], ['packed_ice', 'snow_block'], 9)
    for i in range(12): x, z = F.at(i * 30 + 15, 51); F.shard(x, G, z, (0, 1, 0), 9, 1.5, ['light_blue_stained_glass'], 'sea_lantern')
    for deg in (32, 58, 122, 148, 200, 340): pine(T, *[round(q) for q in (F.at(deg, 84)[0], G, F.at(deg, 84)[1])], F.rng.randint(14, 20), F.rng, True)
    F.portal(['packed_ice', 'snow_block', 'white_concrete'], 'sea_lantern')


def kaan(F):
    """The stepped temple the jungle has taken back."""
    T = F.T; st = ['mossy_stone_bricks', 'mossy_cobblestone', 'stone_bricks', 'moss_block', 'mossy_stone_bricks', 'cobblestone']; F.island(94, ROCK, ['grass_block', 'moss_block', 'podzol[snowy=false]', 'grass_block'], 48, 5, soil='dirt'); m = F.inside(3)
    F.top(m, st); F.top(F.disc(44, 48), 'chiseled_stone_bricks'); F.top(F.disc(24, 26) | F.disc(9, 10), 'polished_andesite'); F.top(F.rays(4, 3, 26, 44, 45), 'green_terracotta'); F.top(F.rays(4, 1.2, 26, 44, 45), 'gold_block'); F.top(F.sectors(24)[...] % 2 * F.disc(38, 42) > 0, 'green_terracotta'); F.top(F.star(8, 3, 23, .8), 'green_glazed_terracotta[facing=north]'); F.top(F.disc(0, 6), 'gold_block'); F.top(F.disc(0, 3), 'verdant_froglight[axis=y]')
    k = (F.A < 72) | (F.A > 108); a, H = F.tiers(52, 6, 5, 4, st, 'chiseled_stone_bricks', m=k); F.fill(a & F.patches(.35, 7), H, H, 'moss_block')
    # the pyramid
    for q in range(9): w = 40 - q * 3.6; F.fill((abs(F.dx) <= w) & (abs(F.dz + 84) <= w * .74), G + 5 * q - (6 if q == 0 else 0), G + 5 * q + 5, st); F.fill((abs(F.dx) <= w) & (abs(F.dz + 84) <= w * .74) & ((abs(F.dx) > w - 1) | (abs(F.dz + 84) > w * .74 - 1)), G + 5 * q + 5, G + 5 * q + 5, 'chiseled_stone_bricks')
    F.fill((abs(F.dx) <= 5) & (F.dz <= -54) & (F.dz >= -78), G - 2, np.round(G + np.clip((-54 - F.dz) * 1.9, 0, 45)), 'polished_andesite'); F.fill((abs(abs(F.dx) - 6.5) <= 1.2) & (F.dz <= -54) & (F.dz >= -78), G - 2, np.round(G + 2 + np.clip((-54 - F.dz) * 1.9, 0, 45)), 'gold_block')
    F.colossus('kaan', C, G + 47, C - 82, 0, 30, ['green_terracotta', 'mossy_cobblestone', 'cobblestone', 'mossy_stone_bricks', 'andesite', 'stone_bricks', 'gold_block'], None)
    for e in (-1, 1): F.colossus('kaan', C + e * 25, G + 6, C - 55, 0, 25, ['green_terracotta', 'mossy_cobblestone', 'cobblestone', 'mossy_stone_bricks', 'andesite'], st, 7)
    for deg, h in ((8, 38), (40, 30), (64, 34), (116, 34), (142, 30), (172, 38), (205, 42), (335, 42)):
        x, z = F.at(deg, F.rng.uniform(70, 84)); ends = F.bigtree(x, z, h + 16, ['jungle_wood'], 'jungle_wood', 'jungle_leaves[persistent=true,distance=1]', 17, 8, r=3.4, blob=8, flat=.5)
        for p in ends[1:]:
            for _ in range(5):
                X, Z, y = round(p[0] + F.rng.uniform(-6, 6)), round(p[2] + F.rng.uniform(-6, 6)), int(p[1]) - 3
                if T.free(X, y, Z): [T.put(X, y - q, Z, 'moss_block' if q == 0 else 'pale_moss_block' if q < 0 else 'jungle_leaves[persistent=true,distance=1]') for q in range(1, F.rng.randint(5, 15))]
    for deg in (200, 340):
        x, z = F.at(deg, 62)
        for q in range(26): F.fill(np.hypot(F.X - x, F.Z - z) < 3 - (q > 22), G + q, G + q, 'gold_block' if q % 8 == 7 else 'green_terracotta' if q % 8 in (2, 3) else 'chiseled_stone_bricks')
    for i in range(12): F.fire(*F.at(i * 30 + 15, 50), 4, 'mossy_stone_bricks', wide=0)
    F.portal(st, 'verdant_froglight[axis=y]')


def malakai(F):
    """The black cathedral, lit by a thousand candles."""
    F.island(95, DARKROCK, ['podzol[snowy=false]', 'coarse_dirt', 'cobbled_deepslate', 'gravel'], 48, 4); T = F.T; F.gl = lambda d, q: 'magenta_stained_glass' if d == 0 or q % 6 == 5 else ('purple' if (q // 3 + abs(d)) % 2 else 'red') + '_stained_glass'
    zs = hall(F, 40, 55, 62, BLACK, ['polished_basalt[axis=y]', 'polished_blackstone', 'polished_basalt[axis=y]'], 'polished_blackstone', F.gl, ['deepslate_tiles', 'cobbled_deepslate', 'deepslate_tiles'], trim='polished_blackstone'); m = F.inside(12); X = abs(F.dx)
    F.top(m, ['polished_blackstone', 'polished_blackstone_bricks', 'polished_blackstone', 'polished_deepslate']); F.top(m & ((F.X + F.Z) % 14 == 0) | m & ((F.X - F.Z) % 14 == 0), 'polished_basalt[axis=y]'); F.top(m & (X <= 5), ['purple_wool', 'purple_concrete', 'purple_wool']); F.top(m & (X > 5) & (X <= 6), 'gilded_blackstone'); F.top(F.disc(0, 20), 'black_concrete'); F.top(F.disc(18.6, 20) | F.disc(8, 9), 'crying_obsidian'); F.top(F.star(7, 3, 18, .7), 'purple_concrete'); F.top(F.star(7, 3, 18, .25), 'pearlescent_froglight[axis=y]'); F.top(F.disc(0, 4), 'crying_obsidian')
    for i, z in enumerate(zs):
        for e in (-1, 1):
            F.cloth(C + e * 39.2, G + 34, z, 0 if e < 0 else 180, 3, 17, 'black_wool', 'purple_wool', 'magenta_wool')
            for k in range(9): a, b = C + e * F.rng.randint(43, 50), z + F.rng.randint(3, 9); h = F.rng.randint(0, 2); T.box(a, G + 1, b, a, G + 1 + h, b, 'polished_blackstone'); T.set(a, G + 2 + h, b, 'purple_candle[candles=4,lit=true,waterlogged=false]' if k % 3 else 'candle[candles=4,lit=true,waterlogged=false]')
            if i % 2 == 0:
                for q in range(16): T.set(C + e * 26, G + 52 - q, z, 'iron_chain[axis=y]')
                F.ball(C + e * 26, G + 34, z, 3, ['iron_bars', 'polished_blackstone'], hole=2.1); F.ball(C + e * 26, G + 34, z, 1.3, 'pearlescent_froglight[axis=y]')
    for k in range(6): F.fill((X <= 26 - k * 2) & (F.dz <= -56 - k) & (F.dz >= -62), G + 1 + k, G + 1 + k, 'polished_blackstone' if k % 2 else 'crying_obsidian')
    F.colossus('malakai', C, G + 6, C - 59, 0, 36, ['obsidian', 'black_concrete', 'polished_blackstone', 'purple_terracotta', 'gray_concrete', 'purpur_block'], None); rose(T, C, G + 47, C - 62, 10, 'polished_blackstone')
    for e in (-1, 1):
        for q in range(3): F.shard(C + e * (12 + q * 5), G + 5, C - 57, (e * .15, 1, 0), 20 - q * 4, 1.8, ['polished_blackstone', 'obsidian'], blunt=.7); F.ball(C + e * (12 + q * 5 + 2 - q * .5), G + 27 - q * 4, C - 57, 1.6, 'pearlescent_froglight[axis=y]')
    F.glow(15)


def bron(F):
    """The colosseum: a hundred paces of sand."""
    T = F.T; st = ['smooth_sandstone', 'sandstone', 'cut_sandstone', 'polished_granite', 'sandstone', 'smooth_sandstone']; F.island(95, ['stone', 'granite', 'sandstone', 'stone'], ['coarse_dirt', 'sand', 'grass_block', 'coarse_dirt'], 46, 3); m = F.inside(4)
    F.top(m, ['sand', 'sandstone', 'sand', 'smooth_sandstone', 'sand']); F.top(m & F.patches(.10, 9, 3), 'smooth_sandstone'); F.top(m & F.patches(.012, 3, 8), 'red_sandstone'); F.top(F.disc(46, 48) | F.disc(22, 23), 'polished_granite'); F.top(F.disc(7, 8.2), 'polished_granite'); F.top(F.rays(8, .6, 8, 22, 22.5), 'polished_granite')
    F.ring_wall(53, 56, 8, ['polished_granite', 'granite', 'polished_granite', 'stone_bricks']); F.fill(F.disc(52.6, 56.4), G + 8, G + 9, 'cut_sandstone')
    a, H = F.tiers(56, 10, 2.7, 2, st, 'smooth_sandstone', base=8); F.fill(F.disc(83, 88), G - 6, G + 46, st); F.fill(F.disc(82, 89), G + 28, G + 29, 'polished_granite'); F.fill(F.disc(82, 89), G + 46, G + 47, 'polished_granite')
    for i in range(40):
        deg = i * 9 + 4.5; k = abs((F.A - deg + 180) % 360 - 180) * math.pi / 180 * 85 < 3.3; h = np.abs((F.A - deg + 180) % 360 - 180) * math.pi / 180 * 85; F.fill(k & F.disc(81, 90), G + 32, np.round(G + 41 - (h / 3.3) ** 2 * 3), AIR); F.fill(k & F.disc(84, 90), G + 6, np.round(G + 22 - (h / 3.3) ** 2 * 4), 'black_concrete')
        x, z = F.at(i * 9, 82); F.shard(x, G + 46, z, (0, 1, 0), 9, .8, 'dark_oak_log[axis=y]', blunt=.99)
        if i % 2: F.cloth(*(F.at(i * 9, 81.4)[0], G + 45, F.at(i * 9, 81.4)[1]), i * 9 + 180, 3, 11, 'red_wool' if i % 4 == 1 else 'orange_wool', 'gold_block', 'yellow_wool')
    # awnings that reach over the seats
    for i in range(20):
        deg = i * 18; w = (abs((F.A - deg + 180) % 360 - 180) < 6.6) & F.disc(66, 84); F.fill(w, np.round(G + 54 - (84 - F.D) * .28), np.round(G + 54 - (84 - F.D) * .28), 'red_wool' if i % 2 else 'white_wool')
    for deg in (0, 180, 270):
        k = abs((F.A - deg + 180) % 360 - 180) * math.pi / 180 * 54; g = (k < 6) & F.disc(52.6, 62); F.fill(g, G + 1, np.round(G + 11 - (np.minimum(k, 6) / 6) ** 2 * 5), 'black_concrete'); F.fill((k < 6) & F.disc(52.2, 53), G + 1, np.round(G + 10 - (np.minimum(k, 6) / 6) ** 2 * 5), 'iron_bars')
    F.fill((abs(F.dx) <= 13) & (F.dz <= -56) & (F.dz >= -72), G + 8, G + 16, 'polished_granite'); F.colossus('bron', C, G + 17, C - 64, 0, 36, ['brown_terracotta', 'terracotta', 'granite', 'polished_granite', 'smooth_sandstone', 'smooth_sandstone'], None)
    for e in (-1, 1):
        for q in range(3): F.sword(C + e * (18 + q * 9), C - 58 + q * 2.5, 18 - q * 3, (e * .16, 0), y=G + 9)
    for i in range(24): x, z = F.at(i * 15 + 7.5, 54.5); F.fire(x, z, 4, 'polished_granite', y=G + 8, wide=0)
    F.portal(['polished_granite', 'cut_sandstone'], 'shroomlight', h=18); F.fill((abs(F.dx) <= 7) & (F.dz > 46) & (F.dz < 60), G + 1, G + 12, AIR)


def hakuren(F):
    """A moonlit garden of cherry trees below the thousand-step pagoda."""
    T = F.T; F.island(92, ROCK, ['grass_block', 'moss_block', 'grass_block'], 48, 6, soil='dirt'); m = F.inside(3); F.top(m, ['smooth_stone', 'polished_andesite', 'smooth_stone', 'light_gray_concrete']); r = F.D + 2 * noise(S, S, 30, 4)
    F.top(m & (F.D > 26) & ((r % 3) < 1.2), 'white_concrete'); F.top(F.disc(43.5, 46), 'dark_oak_planks'); F.top(F.disc(24, 26), 'dark_oak_planks'); F.top(F.disc(0, 24), ['spruce_planks', 'stripped_spruce_wood', 'spruce_planks']); F.top(F.disc(0, 24) & (F.Z % 6 == 0), 'dark_oak_planks'); F.top(F.disc(13, 14), 'red_concrete')
    for i in range(5): a = math.radians(i * 72 - 90); F.top(np.hypot(F.dx - math.cos(a) * 6.4, F.dz - math.sin(a) * 6.4) < 4.6, 'pink_concrete')
    F.top(F.disc(0, 2.4), 'pearlescent_froglight[axis=y]')
    w = F.disc(50, 59) & ~((abs(F.dx) <= 8)); F.fill(w, G - 4, G - 4, 'sand'); F.fill(w, G - 3, G - 1, 'water'); F.fill(w, G, G, AIR); F.fill(F.disc(48.6, 50) | F.disc(59, 60.4), G - 3, G, 'polished_andesite')
    for deg in range(0, 360, 12):
        x, z = F.at(deg, 54.5)
        if w[round(x), round(z)] and deg % 24: T.set(round(x), G, round(z), 'lily_pad')
        if w[round(x), round(z)] and not deg % 24: T.set(round(x), G - 4, round(z), 'sea_lantern')
    leaves = 'cherry_leaves[persistent=true,distance=1]'
    for deg in (14, 38, 62, 118, 142, 166, 192, 214, 236, 304, 326, 348): F.bigtree(*F.at(deg, F.rng.uniform(66, 80)), F.rng.randint(18, 27), ['cherry_wood', 'dark_oak_wood', 'cherry_wood'], 'cherry_wood', leaves, 13, 8, r=2.4, blob=7.5, flat=.5, droop=1)
    for i in range(1400):
        x, z = F.at(F.rng.uniform(0, 360), F.rng.uniform(60, 90)); x, z = round(x), round(z)
        if T.free(x, G + 1, z) and T.get(x, G, z) in ('grass_block', 'moss_block'): T.set(x, G + 1, z, 'pink_petals[facing=%s,flower_amount=%d]' % (F.rng.choice(DIRS), F.rng.randint(2, 4)))
    # the pagoda
    px, pz = C, C - 74; F.fill((abs(F.dx) <= 19) & (abs(F.dz + 74) <= 14), G - 4, G + 4, 'polished_andesite')
    for f in range(7):
        w, y = 15 - f * 1.6, G + 5 + f * 11; q = np.maximum(abs(F.X - px), abs(F.Z - pz)); F.fill(q <= w - 2, y, y + 7, 'red_terracotta'); F.fill((q <= w - 1.6) & (q > w - 2.6) & ((abs(F.X - px) % 4 == 2) | (abs(F.Z - pz) % 4 == 2)), y, y + 7, 'red_concrete'); F.fill((q == np.floor(w - 2)) & (abs(F.X - px) % 4 == 0) & (abs(F.Z - pz) % 4 == 0) | (q == np.floor(w - 2)) & ((F.X + F.Z) % 4 == 0), y + 2, y + 5, 'ochre_froglight[axis=y]')
        for k in range(5): F.fill((q <= w + 4 - k * 1.6) & (q > w - k * 1.6 - 1), y + 7 + k, y + 7 + k, 'dark_prismarine' if k else 'gold_block');
        d = np.minimum(abs(F.X - px), abs(F.Z - pz)); F.fill((q <= w + 5) & (q > w + 3) & (d > w + 1), y + 8, y + 9, 'dark_prismarine')
    F.shard(px, G + 5 + 77, pz, (0, 1, 0), 16, 1.6, 'gold_block', blunt=0); F.colossus('hakuren', C, G + 7, C - 58, 0, 27, PALES, ['polished_andesite'], 7)
    # gates of red wood
    for z, h, w in ((C + 50, 22, 11), (C + 66, 18, 9), (C - 52, 16, 14)):
        for e in (-1, 1): F.fill(np.hypot(F.X - C - e * w, F.Z - z) < 1.8, G - 3, G + h, 'red_concrete'); F.fill(np.hypot(F.X - C - e * w, F.Z - z) < 2.4, G + 1, G + 2, 'black_concrete')
        for x in range(-w - 6, w + 7): y = G + h + 1 + round((abs(x) / (w + 6)) ** 3 * 2.4); F.fill((F.X == C + x) & (abs(F.Z - z) <= 1.6), y, y + 1, 'red_concrete'); F.fill((F.X == C + x) & (abs(F.Z - z) <= 2.4), y + 2, y + 2, 'black_concrete')
        F.fill((abs(F.dx) <= w + 1) & (abs(F.Z - z) <= .8), G + h - 5, G + h - 4, 'red_concrete')
    for i in range(16):
        x, z = [round(q) for q in F.at(i * 22.5 + 11.25, 47.8)]; T.box(x, G + 1, z, x, G + 3, z, 'polished_andesite'); T.set(x, G + 4, z, 'ochre_froglight[axis=y]'); T.set(x, G + 5, z, 'polished_andesite_slab[type=bottom,waterlogged=false]')
    F.glow(13)


def ignis(F):
    """The forge of the end: a black island in a sea of fire."""
    T = F.T; F.island(95, ['blackstone', 'basalt[axis=y]', 'blackstone', 'magma_block', 'netherrack'], ['blackstone', 'basalt[axis=y]', 'blackstone', 'smooth_basalt'], 46, 3); m = F.inside(2)
    F.top(m, ['polished_blackstone_bricks', 'blackstone', 'cracked_polished_blackstone_bricks', 'smooth_basalt', 'polished_blackstone_bricks']); F.top(m & F.cracks(24, .045), 'orange_concrete'); F.top(m & F.cracks(24, .02), 'shroomlight'); F.top(F.disc(49, 53), 'gilded_blackstone'); F.top(F.disc(30, 31.6) | F.disc(12, 13.2), 'polished_blackstone'); F.top(F.star(9, 4, 29.6, .8), 'red_nether_bricks'); F.top(F.disc(0, 5), 'shroomlight'); F.top(F.disc(0, 3.2), 'polished_blackstone')
    lava = F.disc(56, 74); F.fill(lava, G - 8, G - 7, 'blackstone'); F.fill(lava, G - 6, G - 3, 'lava'); F.fill(lava, G - 2, G + 60, AIR); F.fill(F.disc(53, 56), G - 8, G, BLACK)
    h = 16 + 30 * np.abs(noise(S, S, 13, 9)) + 12 * noise(S, S, 5, 10) + (F.D - 74) * .8; F.fill(F.disc(74, 96), G - 8, np.round(G + h), ['blackstone', 'basalt[axis=y]', 'smooth_basalt', 'blackstone', 'deepslate', 'magma_block'], [.3, .55, .7, .85, .96, 1])
    for deg in (20, 58, 128, 160, 204, 238, 302, 338):
        x, z = F.at(deg, 75); y = int(G + 22 + F.rng.randint(0, 9)); a = math.radians(deg)
        for q in range(y - G + 4): F.fill(np.hypot(F.X - (x - math.cos(a) * 1.2), F.Z - (z - math.sin(a) * 1.2)) < 1.8, y - q, y - q, 'lava')
    # spikes, pillars and the chains between them
    for i in range(30):
        deg = F.rng.uniform(0, 360)
        if min(abs((deg - k + 180) % 360 - 180) for k in (90, 270)) > 14: x, z = F.at(deg, F.rng.uniform(58, 72)); a = math.radians(deg); F.shard(x, G - 8, z, (-math.cos(a) * F.rng.uniform(-.1, .5), 1, -math.sin(a) * F.rng.uniform(-.1, .5)), F.rng.uniform(14, 34), F.rng.uniform(2, 4.4), ['blackstone', 'basalt[axis=y]', 'obsidian'], blunt=0)
    tops = []
    for i in range(6):
        x, z = F.at(i * 60, 62); F.column(x, z, 4.4, 44, BLACK, 'polished_blackstone', y=G - 8); F.shard(x, G + 38, z, (0, 1, 0), 12, 4, ['blackstone', 'obsidian'], blunt=0); tops.append((x, G + 32, z)); F.ball(x, G + 32, z, 3, 'shroomlight')
    for i, p in enumerate(tops):
        q = tops[(i + 1) % 6]; P = bez(p, ((p[0] + q[0]) / 2, G + 10, (p[2] + q[2]) / 2), q, n=90)
        for k in range(0, 90, 3): F.ball(*P[k], 1.6 if k % 6 else 1.1, 'iron_block' if k % 9 == 0 else 'polished_blackstone', hole=0)
    F.fill((abs(F.dx) <= 9) & (F.dz <= -50) & (F.dz >= -80), G - 8, G, BLACK); F.colossus('ignis', C, G + 8, C - 70, 0, 50, ['obsidian', 'black_concrete', 'blackstone', 'polished_blackstone', 'gray_concrete', 'red_nether_bricks', 'magma_block'], BLACK, 13)
    for e in (-1, 1): F.sword(C + e * 30, C - 64, 44, (e * .22, .05), ['polished_blackstone', 'gilded_blackstone', 'obsidian'], 'gilded_blackstone', turn=0, y=G - 6)
    for i in range(12): F.fire(*F.at(i * 30 + 15, 54.5), 4, 'polished_blackstone', wide=0)
    F.glow(15); F.portal(BLACK, 'shroomlight', h=20); F.fill((abs(F.dx) <= 10) & (F.dz > 50) & (F.dz < 70), G - 8, G, BLACK)


def stag_lord(F):
    """The glade below the first star tree."""
    T = F.T; F.island(92, ['stone', 'calcite', 'stone', 'tuff'], ['grass_block', 'moss_block', 'grass_block', 'moss_block'], 54, 7, soil='dirt'); m = F.inside(3); F.top(m, ['grass_block', 'moss_block', 'grass_block']); g = F.star(12, 5, 44, .9) | F.disc(44, 46) | F.disc(25, 26.4) | F.disc(9, 10); F.top(g, ['calcite', 'smooth_quartz', 'calcite', 'mossy_cobblestone']); F.top(F.star(12, 5, 44, .32), 'pearlescent_froglight[axis=y]'); F.top(F.disc(0, 4), 'sea_lantern')
    leaf = ['azalea_leaves[persistent=true,distance=1]', 'light_blue_stained_glass', 'cyan_stained_glass']; wood = ['pale_oak_wood', 'stripped_pale_oak_wood', 'white_concrete']
    # the star tree: a trunk like a tower and branches like antlers
    x, z = C, C - 76; F.tube(bez((x, G - 6, z), (x - 4, G + 24, z - 2), (x + 3, G + 48, z), n=90), (9.5, 5), wood)
    for i in range(12): a = i * .5236; F.tube(bez((x, G + 9, z), (x + math.cos(a) * 13, G + 5, z + math.sin(a) * 11), (x + math.cos(a) * 22, G - 3, z + math.sin(a) * 17), n=36), (4.2, 1.3), wood)
    for e in (-1, 1):
        P = bez((x + e * 2, G + 44, z), (x + e * 26, G + 56, z + 6), (x + e * 46, G + 66, z + 18), (x + e * 40, G + 92, z + 26), n=130); F.tube(P, (4.4, 1), wood)
        for k, up in ((26, 24), (48, 26), (70, 22), (92, 16)): p = P[k]; q = p + (e * 4, up, -4); F.tube(bez(p, p + (e * 9, up * .4, 0), q, n=44), (2.2, .7), wood); [F.ball(*(q + F.g.uniform(-5, 5, 3)), F.g.uniform(2.6, 5), leaf, flat=.7, soft_=True) for _ in range(5)]; F.ball(*(q + (0, 2, 0)), 1.4, 'sea_lantern')
        [F.ball(*(P[-1] + F.g.uniform(-6, 6, 3)), F.g.uniform(3, 5.4), leaf, flat=.7, soft_=True) for _ in range(6)]
    for _ in range(26): F.ball(x + F.rng.uniform(-24, 24), G + 56 + F.rng.uniform(-4, 16), z + F.rng.uniform(-8, 14), F.rng.uniform(4, 8), leaf, flat=.6, soft_=True)
    for i in range(12):
        deg = i * 30 + 15; X, Z = F.at(deg, 53); h = F.rng.randint(12, 19); a = math.radians(deg); u = -(F.X - X) * math.sin(a) + (F.Z - Z) * math.cos(a); v = (F.X - X) * math.cos(a) + (F.Z - Z) * math.sin(a); n = noise(S, S, 3, 60 + i); F.fill((abs(u) <= 3) & (abs(v) <= 1.5), G - 3, np.round(G + h - abs(u) * .8 + n * 2), ['stone', 'andesite', 'mossy_cobblestone', 'tuff']); F.fill((abs(u) <= .6) & (v <= -1) & (v >= -1.7), G + 5, G + h - 4, 'pearlescent_froglight[axis=y]')
    for deg in (12, 44, 66, 114, 136, 168, 196, 344): F.bigtree(*F.at(deg, F.rng.uniform(70, 82)), F.rng.randint(20, 30), wood, 'pale_oak_wood', leaf, 12, 8, r=2.4, blob=6.5, flat=.55)
    flowers = ['short_grass', 'fern', 'blue_orchid', 'azure_bluet', 'cornflower', 'oxeye_daisy', 'short_grass', 'allium', 'short_grass']
    for i in range(2600):
        X, Z = F.at(F.rng.uniform(0, 360), 90 * math.sqrt(F.rng.random())); X, Z = round(X), round(Z)
        if T.free(X, G + 1, Z) and T.get(X, G, Z) in ('grass_block', 'moss_block'): T.set(X, G + 1, Z, 'short_grass' if math.hypot(X - C, Z - C) < F.R + 1 else F.rng.choice(flowers))
    for i in range(20): X, Z = F.at(F.rng.uniform(0, 360), F.rng.uniform(56, 86)); F.shard(X, G - 2, Z, (F.rng.uniform(-.5, .5), 1, F.rng.uniform(-.5, .5)), F.rng.uniform(5, 12), F.rng.uniform(1, 2), ['light_blue_stained_glass', 'white_stained_glass'], 'sea_lantern')
    F.floating(12, 78, 93, 88, 140, ['stone', 'calcite'], 'grass_block', (2, 6)); F.glow(10); F.portal(['calcite', 'stone', 'mossy_cobblestone', 'smooth_quartz'], 'sea_lantern')


def prism_lord(F):
    """The heart of the crystal canyon: a geode split open."""
    T = F.T; cry = (['magenta_stained_glass', 'purple_stained_glass', 'magenta_stained_glass'], ['amethyst_block', 'purple_stained_glass', 'amethyst_block'], ['pink_stained_glass', 'magenta_stained_glass', 'white_stained_glass'], ['light_blue_stained_glass', 'purple_stained_glass', 'blue_stained_glass']); F.island(88, ['smooth_basalt', 'calcite', 'amethyst_block', 'deepslate', 'smooth_basalt'], ['calcite', 'amethyst_block', 'smooth_basalt', 'calcite'], 44, 7); m = F.inside(3)
    F.top(m, ['calcite', 'purpur_block', 'calcite', 'polished_diorite']); sec = F.sectors(12); F.top(m & (sec % 2 == 0) & (F.D > 27), ['amethyst_block', 'purple_concrete', 'amethyst_block']); F.top(F.disc(25.6, 27) | F.disc(44, 48), 'amethyst_block'); F.top(F.star(6, 1, 26, .9) | F.star(6, 2, 26, .6), 'magenta_concrete'); F.top(F.rays(12, .5, 27, 44, 0), 'pearlescent_froglight[axis=y]'); F.top(F.star(6, 1, 12, .7), 'amethyst_block'); F.top(F.disc(0, 5), 'pearlescent_froglight[axis=y]')
    # the shell of the geode rises around the floor
    sh = F.D + 5 * noise(S, S, 12, 5); H = 5 + 30 * np.clip((sh - 58) / 30, 0, 1) ** 1.4 + 6 * noise(S, S, 6, 6); k = (sh > 56) & (F.D < 92) & ~((F.A > 74) & (F.A < 106)); F.fill(k, G - 6, np.round(G + H), ['calcite', 'amethyst_block', 'smooth_basalt', 'amethyst_block', 'budding_amethyst']); F.fill(k & (F.D > 84), G - 10, np.round(G + H + 4), 'smooth_basalt')
    for i in range(64):
        deg = F.rng.uniform(0, 360); r = F.rng.uniform(53, 86)
        if abs((deg - 90 + 180) % 360 - 180) < 15: continue
        a = math.radians(deg); big = F.rng.random() ** 2; t = F.rng.uniform(-.75, .35); x, z = F.at(deg, r); way = (math.cos(a) * t + F.rng.uniform(-.25, .25), 1, math.sin(a) * t + F.rng.uniform(-.25, .25)); F.shard(x, G - 2, z, way, 9 + big * 46, 1.6 + big * 5.2, F.rng.choice(cry), 'pearlescent_froglight[axis=y]' if F.rng.random() < .55 else None)
    for i in range(26): deg = F.rng.uniform(0, 360); x, z = F.at(deg, F.rng.uniform(10, 74)); F.shard(x, G - 30 + abs(math.hypot(x - C, z - C)) * .25, z, (F.rng.uniform(-.4, .4), -1, F.rng.uniform(-.4, .4)), F.rng.uniform(12, 34), F.rng.uniform(2, 4.6), F.rng.choice(cry))
    # the great heart
    y, z = G + 40, C - 72; F.shard(C, y, z, (0, 1, 0), 26, 9, cry[0], 'pearlescent_froglight[axis=y]', blunt=.3); F.shard(C, y, z, (0, -1, 0), 34, 9, cry[0], 'pearlescent_froglight[axis=y]', blunt=.12)
    for i in range(9): a = i * .698; F.shard(C + math.cos(a) * 17, y - 4 + 5 * math.sin(i * 2), z + math.sin(a) * 9, (math.cos(a) * .3, 1, 0), F.rng.uniform(9, 17), 2.2, F.rng.choice(cry), blunt=.5)
    ring3d(T, C, y, z, 24, .35, .2, 1.1, ['amethyst_block', 'pearlescent_froglight[axis=y]']); F.floating(12, 70, 92, 112, 160, ['amethyst_block', 'calcite'], 'amethyst_block', (2, 4)); F.portal(['amethyst_block', 'calcite', 'purpur_block'], 'pearlescent_froglight[axis=y]')


def tyrant_lord(F):
    """A crater whose walls still run with fire, and a throne of cooled stone."""
    T = F.T; ash = ['basalt[axis=y]', 'blackstone', 'smooth_basalt', 'tuff', 'basalt[axis=y]']; F.island(95, ['blackstone', 'basalt[axis=y]', 'netherrack', 'magma_block', 'blackstone'], ash, 48, 3); m = F.inside(3); F.top(m, ['smooth_basalt', 'blackstone', 'gray_concrete', 'smooth_basalt', 'black_concrete']); c = m & F.cracks(20, .05); F.top(c, 'red_concrete'); F.top(m & F.cracks(20, .032), 'orange_concrete'); F.top(m & F.cracks(20, .014), 'shroomlight'); F.top(F.disc(0, 9), 'polished_basalt[axis=y]'); F.top(F.disc(7.6, 9) | F.disc(0, 2.6), 'shroomlight')
    r = F.D + 7 * noise(S, S, 16, 3) + 3 * noise(S, S, 5, 4); H = np.clip((r - 57) * 1.9, -9, 70) + 9 * noise(S, S, 8, 5) * (r > 60); south = np.clip((abs((F.A - 90 + 180) % 360 - 180) - 9) / 12, 0, 1); wall = (r > 57) & (F.D < 95); F.fill(wall, G - 8, np.round(G + np.minimum(H * south, 62)), ['blackstone', 'basalt[axis=y]', 'smooth_basalt', 'basalt[axis=y]', 'netherrack', 'magma_block'], [.28, .56, .74, .9, .96, 1])
    for deg in (12, 40, 140, 172, 208, 236, 304, 332):
        a = math.radians(deg); P = [(C + math.cos(a + .05 * math.sin(q * .5)) * q, 0, C + math.sin(a + .05 * math.sin(q * .5)) * q) for q in np.arange(56, 94, .5)]
        for x, _, z in P:
            X, Z = round(x), round(z)
            if not (0 <= X < S - 2 and 0 <= Z < S - 2): continue
            for u in range(-1, 2):
                for v in range(-1, 2):
                    col = T.v[X + u, Z + v]; y = int(np.nonzero(col > 1)[0].max()) + T.y0 if (col > 1).any() else G
                    if y >= G: T.set(X + u, y, Z + v, 'shroomlight' if (u or v) and F.rng.random() < .25 else 'lava' if y > G + 3 and not (u and v) else 'magma_block')
    # columns of basalt, stepped like an organ, and the throne in their middle
    for i in range(150):
        a = F.rng.uniform(180, 360); q = F.rng.uniform(55, 76); x, z = F.at(a, q); near = 1 - abs(a - 270) / 90; h = 6 + near ** 2 * 44 * (q - 50) / 26 + F.rng.uniform(-3, 5)
        if abs(x - C) < 12 and z > C - 66: h = min(h, 5)
        F.fill(np.maximum(abs(F.X - x) * .87 + abs(F.Z - z) * .5, abs(F.Z - z)) <= F.rng.uniform(1.8, 2.9), G - 6, round(G + h), ['polished_basalt[axis=y]', 'basalt[axis=y]', 'polished_basalt[axis=y]'])
    F.colossus('tyrant_lord', C, G + 6, C - 62, 0, 44, ['obsidian', 'blackstone', 'polished_blackstone', 'smooth_basalt', 'gray_concrete', 'red_nether_bricks', 'magma_block'], ['polished_basalt[axis=y]', 'blackstone'], 12)
    # the bones of a dragon that lost
    b = ['bone_block[axis=y]', 'tuff', 'bone_block[axis=x]', 'bone_block[axis=y]']
    for e in (-1, 1):
        P = bez((C + e * 53, G - 2, C + 44), (C + e * 74, G + 10, C + 20), (C + e * 60, G + 12, C - 20), n=80); F.tube(P, (1.4, 2.6), b)
        for k in range(8, 78, 9): p = P[k]; F.tube(bez(p, p + (-e * 1, 16, 0), p + (-e * 7, 22, 2), n=30), (1.7, .7), b)
    for i in range(12): F.fire(*F.at(i * 30 + 15, 55), 3, 'polished_basalt[axis=y]', wide=0)
    F.glow(15); F.portal(['blackstone', 'polished_basalt[axis=y]', 'basalt[axis=y]'], 'shroomlight', 54, h=19)


def eye_lord(F):
    """The bottom of the mire, where something looks back."""
    T = F.T; flesh = ['warped_wart_block', 'dark_prismarine', 'sculk', 'warped_wart_block', 'prismarine']; F.island(92, ['mud', 'deepslate', 'sculk', 'packed_mud', 'deepslate'], ['mud', 'sculk', 'moss_block', 'mud'], 50, 7); m = F.inside(3)
    F.top(m, ['mud', 'packed_mud', 'dark_prismarine', 'mud', 'mossy_cobblestone']); F.top(m & F.patches(.3, 10), 'sculk'); F.top(F.disc(44, 47), 'dark_prismarine'); F.top(m & F.cracks(25, .035), 'warped_wart_block'); F.top(m & F.cracks(25, .012), 'verdant_froglight[axis=y]')
    e = np.hypot(F.dx / 1.0, F.dz / .52); F.top((e < 27) & (e > 24.5), 'prismarine_bricks'); F.top(e <= 24.5, ['dark_prismarine', 'dark_prismarine', 'sculk']); F.top(F.disc(10, 12.6), 'sea_lantern'); F.top(F.disc(0, 10), 'cyan_concrete'); F.top(F.rays(16, .45, 4, 10), 'light_blue_concrete'); F.top((np.hypot(F.dx * 2.1, F.dz) < 7.5), 'black_concrete')
    w = (F.D > 50) & (F.D + 4 * noise(S, S, 14, 8) < 66) & (abs(F.dx) > 9); F.fill(w, G - 4, G - 4, 'mud'); F.fill(w, G - 3, G - 1, 'water'); F.fill(w, G, G, AIR)
    # the great eye
    y, z = G + 33, C - 74; F.ball(C, y, z, 21, flesh); F.ball(C, y, z + 4, 18.4, ['white_concrete', 'calcite', 'white_concrete', 'light_gray_concrete']); v = T.v
    for x in range(-20, 21):
        for q in range(-20, 21):
            d = math.hypot(x, q)
            if d > 18: continue
            Zs = np.nonzero(v[C + x, :, y + q - T.y0] > 1)[0]; Zs = Zs[Zs < C - 30]
            if not len(Zs): continue
            Zm = int(Zs.max()); a = math.degrees(math.atan2(q, x)) % 22.5
            if math.hypot(x * 2.6, q) < 9.4: T.set(C + x, y + q, Zm, 'black_concrete')
            elif d < 10.6: T.set(C + x, y + q, Zm, 'sea_lantern' if a < 5 else 'cyan_concrete' if d > 7 else 'light_blue_concrete')
            elif d < 12: T.set(C + x, y + q, Zm, 'warped_wart_block')
            elif a < 3 and d < 17: T.set(C + x, y + q, Zm, 'red_concrete')
    for i in range(40):                                                                         # lids and lashes
        t = i / 39 * math.pi; x, q = math.cos(t) * 21, math.sin(t)
        F.ball(C + x, y + q * 15 + 3, z + 13 + 5 * q, 3.4, flesh); F.ball(C + x, y - q * 15 - 2, z + 13 + 4 * q, 3.0, flesh)
        if i % 4 == 0: F.tube(bez((C + x, y + q * 16 + 4, z + 14), (C + x * 1.3, y + q * 26 + 6, z + 20), (C + x * 1.5, y + q * 27 + 10, z + 30), n=30), (1.8, .5), flesh)
    F.tube(bez((C, G - 6, z), (C - 6, G + 10, z - 6), (C, y - 14, z - 2), n=50), (16, 12), flesh)
    for i in range(22):
        deg = i * 360 / 22 + F.rng.uniform(-6, 6)
        if min(abs((deg - k + 180) % 360 - 180) for k in (90,)) < 16 or abs(deg - 270) < 18: continue
        a, r = math.radians(deg), F.rng.uniform(58, 76); x, zz = F.at(deg, r); h = F.rng.uniform(22, 52); s = F.rng.choice((-1, 1)); P = bez((x, G - 5, zz), (x + math.cos(a) * 14, G + h * .6, zz + math.sin(a) * 14), (x - math.cos(a) * 6 - s * math.sin(a) * 9, G + h * 1.15, zz - math.sin(a) * 6 + s * math.cos(a) * 9), (x - math.cos(a) * 15 + s * math.sin(a) * 6, G + h * .74, zz - math.sin(a) * 15 - s * math.cos(a) * 6), n=120); F.tube(P, (4.4, .8), flesh)
        for k in range(20, 112, 13): p = P[k]; F.ball(p[0] - math.cos(a) * 2.6 * (1 - k / 130), p[1], p[2] - math.sin(a) * 2.6 * (1 - k / 130), 1.5 * (1 - k / 190), 'verdant_froglight[axis=y]' if k % 2 else 'pearlescent_froglight[axis=y]')
    for deg in (28, 60, 120, 152, 205, 335): F.bigtree(*F.at(deg, 82), F.rng.randint(16, 24), ['mangrove_wood', 'dark_oak_wood'], 'mangrove_wood', None, 12, 8, r=2.2)
    F.glow(12); F.portal(['dark_prismarine', 'mossy_cobblestone', 'prismarine_bricks'], 'verdant_froglight[axis=y]')


def empress_lord(F):
    """The throne below the fallen crescent."""
    T = F.T; white = ['calcite', 'smooth_quartz', 'white_concrete', 'polished_diorite', 'smooth_quartz']; F.island(90, ['stone', 'packed_ice', 'calcite', 'snow_block', 'stone'], ['snow_block'], 54, 7); m = F.inside(3)
    F.top(m, white); F.top(F.disc(45, 48), 'blue_concrete'); F.top(F.disc(43.8, 45) | F.disc(28, 29), 'light_blue_concrete'); F.top(m & (F.D < 43.8) & (F.sectors(16) % 2 == 0) & (F.D > 29), ['light_gray_concrete', 'polished_diorite']); F.top(F.disc(0, 28), 'blue_concrete'); moon = (F.D < 23) & (np.hypot(F.dx - 9, F.dz) > 19); F.top(moon, 'pearlescent_froglight[axis=y]'); F.top(m & moon & ((F.X + F.Z) % 3 != 0), 'white_concrete')
    for i in range(40):
        x, z = F.at(F.rng.uniform(0, 360), 26 * math.sqrt(F.rng.random()))
        if math.hypot(x - C - 9, z - C) < 17: T.set(round(x), G, round(z), 'sea_lantern')
    # the crescent
    y, z = G + 46, C - 76
    for x in range(-42, 43):
        for q in range(-42, 43):
            a, b = math.hypot(x, q), math.hypot(x - 11, q - 9)
            if a <= 38 and b > 32:
                e = min(38 - a, b - 32); deep = 1 + int(min(3, e * .5)); rough = weather(('w', 'w', 'c', 'w', 'd'), C + x, y + q, 7)
                for k in range(-deep, deep + 1): T.set(C + x, y + q, z + k, 'pearlescent_froglight[axis=y]' if e < 1.3 else {'w': 'white_concrete', 'c': 'calcite', 'd': 'pearlescent_froglight[axis=y]'}[rough])
    for i in range(7): x = C - 30 + i * 10; F.tube([(x, q, z) for q in np.arange(y - 30 + abs(i - 3) * 2, G + 6, -1)], .6, 'iron_chain[axis=y]')
    for k in range(6): F.fill((abs(F.dx) <= 24 - k * 2.5) & (F.dz <= -55 - k * 1.6) & (F.dz >= -82), G + 1 + k * 2, G + 2 + k * 2, white if k % 2 else 'light_blue_concrete')
    F.colossus('empress_lord', C, G + 13, C - 68, 0, 36, ['light_blue_terracotta', 'light_gray_concrete', 'polished_diorite', 'calcite', 'white_concrete', 'smooth_quartz', 'snow_block'], None)
    F.ruin_ring(54, 18, 2.0, 26, 'quartz_pillar[axis=y]', 'chiseled_quartz_block', skip=(90, 270), gap=17, whole=.72, arches=.85, rise=5)
    for i in range(18):
        deg = i * 20 + 10
        if abs((deg - 90 + 180) % 360 - 180) > 12 and abs((deg - 270 + 180) % 360 - 180) > 16: x, zz = F.at(deg, 50.4); F.shard(x, G, zz, (0, 1, 0), 7, 1.3, ['light_blue_stained_glass', 'white_stained_glass'], 'sea_lantern')
    for deg in (8, 24, 40, 56, 124, 140, 156, 172, 196, 214, 326, 344):
        x, zz = F.at(deg, F.rng.uniform(66, 84)); pine(T, round(x), G, round(zz), F.rng.randint(16, 27), F.rng, True)
    for i in range(16): x, zz = F.at(F.rng.uniform(0, 360), F.rng.uniform(62, 86)); F.shard(x, G - 2, zz, (F.rng.uniform(-.3, .3), 1, F.rng.uniform(-.3, .3)), F.rng.uniform(8, 22), F.rng.uniform(1.8, 3.6), ['packed_ice', 'light_blue_stained_glass', 'blue_ice'])
    F.floating(8, 78, 93, 84, 120, ['stone', 'packed_ice', 'calcite'], 'snow_block', (2, 6)); F.glow(11); F.portal(['smooth_quartz', 'calcite', 'quartz_bricks'], 'sea_lantern')


def fallen_lord(F):
    """Where the sky came down: the broken clockwork of the heavens."""
    T = F.T; st = ['polished_deepslate', 'deepslate_tiles', 'polished_deepslate', 'deepslate_bricks']; gold = ['gold_block', 'raw_gold_block', 'gold_block']; F.island(80, ['deepslate', 'calcite', 'tuff', 'deepslate', 'raw_gold_block'], ['cobbled_deepslate', 'calcite', 'tuff', 'cobbled_deepslate'], 62, 9); F.fill(F.D < 62, G - 5, G, st); m = F.inside(4)
    F.top(m, ['black_concrete', 'black_concrete', 'polished_deepslate', 'black_concrete', 'deepslate_tiles']); F.top(F.disc(55, 60), 'smooth_quartz'); F.top(F.disc(54, 55) | F.disc(60, 62) | F.disc(38, 39.4) | F.disc(20, 21.4), 'gold_block'); F.top(F.disc(39.4, 54), ['blue_concrete', 'blue_concrete', 'blue_wool', 'lapis_block']); F.top(F.rays(12, .8, 39, 54), 'gold_block'); F.top(F.rays(60, .45, 55, 60), 'gold_block'); F.top(F.star(12, 5, 37.6, .7), 'gold_block'); F.top(F.star(12, 5, 37.6, .22), 'ochre_froglight[axis=y]'); F.top(F.star(4, 1, 19.6, .8, 0) | F.star(4, 1, 19.6, .8, 45), 'smooth_quartz'); F.top(F.disc(0, 7), 'gold_block'); F.top(F.disc(0, 5), 'ochre_froglight[axis=y]'); F.top(F.disc(0, 2.4), 'smooth_quartz')
    for i in range(12):                                                                         # twelve signs
        a = math.radians(i * 30 + 15); x, z = math.cos(a) * 46.5, math.sin(a) * 46.5; g = random.Random(i); P = [(x + g.uniform(-5, 5), z + g.uniform(-5, 5)) for _ in range(5)]
        for p, q in zip(P, P[1:]): F.top(F.stroke(*p, *q, .45), 'light_gray_concrete')
        for p in P: F.top(np.hypot(F.dx - p[0], F.dz - p[1]) < 1.1, 'sea_lantern')
    # rings of the great clock, one of them fallen
    ring3d(T, C, G + 40, C, 88, .42, .5, 2.4, ['gold_block', 'ochre_froglight[axis=y]']); ring3d(T, C, G + 40, C, 78, -.62, 1.9, 2.0, ['waxed_weathered_cut_copper', 'gold_block']); ring3d(T, C + 6, G + 58, C - 4, 60, .9, 3.4, 1.5, ['smooth_quartz', 'sea_lantern'])
    low = F.disc(0, 63); v = T.v; cut = v[:, :, G + 1 - T.y0:G + 30 - T.y0]; cut[low] = AIR
    for i in range(14):
        deg = i * 360 / 14 + 12
        if min(abs((deg - k + 180) % 360 - 180) for k in (90, 270)) < 14: continue
        x, z = F.at(deg, 67); whole = F.rng.random() < .55; h = 40 if whole else F.rng.randint(12, 28); F.column(x, z, 3.2, h, ['quartz_pillar[axis=y]', 'smooth_quartz', 'quartz_pillar[axis=y]'], 'gold_block', whole=whole)
        if whole: F.ball(x, G + h + 6, z, 3.4, 'ochre_froglight[axis=y]'); ring3d(T, round(x), G + h + 6, round(z), 6, .5 + i, i, .5, ['gold_block', 'gold_block'], .05)
        else:
            for k in range(3): F.ball(x + F.rng.uniform(-3, 3), G + h + 8 + k * 6, z + F.rng.uniform(-3, 3), F.rng.uniform(1.6, 3), ['quartz_pillar[axis=y]', 'smooth_quartz', 'gold_block'])
    F.fill(np.hypot(F.dx, F.dz + 78) < 17, G - 20, G, st); F.shard(C, G - 20, C - 78, (0, -1, 0), 32, 17, ['deepslate', 'calcite', 'raw_gold_block'], blunt=0); F.fill((abs(F.dx) <= 9) & (F.dz < -58) & (F.dz > -72), G - 4, G, st); F.colossus('fallen_lord', C, G + 9, C - 78, 0, 62, ['polished_deepslate', 'gray_concrete', 'light_gray_concrete', 'calcite', 'smooth_quartz', 'raw_gold_block', 'gold_block'], ['deepslate_tiles', 'gold_block'], 14)
    for i in range(26): x, z = F.at(F.rng.uniform(0, 360), F.rng.uniform(66, 92)); F.shard(x, G + F.rng.uniform(-30, 60), z, F.g.normal(0, 1, 3), F.rng.uniform(6, 16), F.rng.uniform(1.6, 3.6), F.rng.choice((['light_blue_stained_glass', 'blue_stained_glass'], ['white_stained_glass', 'light_blue_stained_glass'], gold)), F.rng.choice((None, 'sea_lantern')))
    F.floating(12, 82, 93, 70, 150, ['deepslate', 'calcite', 'raw_gold_block'], 'smooth_quartz', (2, 6)); F.glow(11); F.portal(['smooth_quartz', 'chiseled_quartz_block', 'quartz_bricks'], 'ochre_froglight[axis=y]', 60, h=20)


# key: build, name, floor, sky, fog, sun angle, stars, light from the sky, its colour, what drifts in the air, fence
FIELDS = {
    'sentinel': (sentinel, '무너진 하늘 신전', 48, '#8fb7b4', '#b9cfc4', 58, 0, 1, '#ffffff', ('minecraft:spore_blossom_air', .003), True),
    'valgar': (valgar, '강철의 성채 안뜰', 50, '#7a5a58', '#c98a62', 73, .1, .9, '#ffd2b0', ('minecraft:ash', .02), False),
    'seraphine': (seraphine, '별빛 첨탑의 정상', 46, '#16235a', '#3a4f9a', 140, 1, .42, '#9fb4ff', ('minecraft:end_rod', .0016), True),
    'morgas': (morgas, '거인의 갈비뼈', 48, '#17302f', '#2f5a52', 128, .6, .42, '#9fe0cf', ('minecraft:soul', .0012), True),
    'neria': (neria, '균열이 삼킨 성채', 46, '#3a2558', '#6d4796', 97, .7, .5, '#cfa8ff', ('minecraft:portal', .006), True),
    'aldric': (aldric, '망국의 옥좌', 40, '#9ab0c8', '#d8c8a4', 52, 0, 1, '#ffffff', None, False),
    'setra': (setra, '태양의 뜰', 50, '#6fb4e8', '#f2d79a', 22, 0, 1, '#ffffff', None, False),
    'iskaria': (iskaria, '얼어붙은 궁정', 48, '#a8cdf0', '#dcecfa', 66, 0, 1, '#ffffff', ('minecraft:snowflake', .006), True),
    'kaan': (kaan, '밀림의 제단', 48, '#7fbf9a', '#a8cf9a', 48, 0, 1, '#ffffff', ('minecraft:spore_blossom_air', .006), False),
    'malakai': (malakai, '검은 대성당 본당', 40, '#1c1230', '#2c1c44', 150, .6, .55, '#b090ff', None, False),
    'bron': (bron, '투신의 원형투기장', 50, '#d8a878', '#f0c890', 72, 0, 1, '#ffeccc', None, False),
    'hakuren': (hakuren, '달빛 벚꽃 정원', 46, '#3c3a78', '#a880b0', 104, .7, .5, '#d8c4ff', ('minecraft:cherry_leaves', .004), True),
    'ignis': (ignis, '종말의 용광로', 53, '#3a0c06', '#7a200c', 112, .2, .4, '#ff9a70', ('minecraft:lava', .0012), True),
    'stag_lord': (stag_lord, '첫 별나무 아래', 48, '#142a58', '#3f78a8', 134, 1, .45, '#a8d0ff', ('minecraft:end_rod', .0022), True),
    'prism_lord': (prism_lord, '갈라진 수정 심장', 48, '#48307c', '#b078c8', 95, .7, .6, '#e0b8ff', ('minecraft:end_rod', .0014), True),
    'tyrant_lord': (tyrant_lord, '꺼지지 않는 분화구', 52, '#40160a', '#8a3010', 100, .2, .45, '#ffa878', ('minecraft:white_ash', .02), True),
    'eye_lord': (eye_lord, '심연의 밑바닥', 48, '#0c2a2c', '#1f5a56', 118, .4, .42, '#90e8dc', ('minecraft:warped_spore', .014), True),
    'empress_lord': (empress_lord, '떨어진 초승달', 48, '#1c2a60', '#7088c8', 138, 1, .5, '#c4d4ff', ('minecraft:snowflake', .004), True),
    'fallen_lord': (fallen_lord, '하늘이 떨어진 자리', 60, '#5a4a78', '#f0b870', 86, .8, .75, '#ffe0b0', ('minecraft:end_rod', .002), True),
}


def sky(data):
    """The air above each field, and the dimension that holds them."""
    for key, (_, _, _, high, fog, sun, stars, bright, tint, drift, _) in FIELDS.items():
        a = {'minecraft:visual/sky_color': high, 'minecraft:visual/fog_color': fog, 'minecraft:visual/water_fog_color': fog, 'minecraft:visual/sun_angle': float(sun), 'minecraft:visual/star_angle': float(sun), 'minecraft:visual/moon_angle': float((sun + 180) % 360), 'minecraft:visual/star_brightness': float(stars),
             'minecraft:visual/sky_light_factor': float(bright), 'minecraft:visual/sky_light_color': tint, 'minecraft:visual/cloud_color': '#d0' + fog[1:], 'minecraft:visual/cloud_height': 46.0, 'minecraft:visual/sunrise_sunset_color': '#c0' + fog[1:] if 75 < sun < 108 else '#00000000'}
        if drift: a['minecraft:visual/ambient_particles'] = [{'particle': {'type': drift[0]}, 'probability': drift[1]}]
        b = {'has_precipitation': False, 'temperature': .6, 'downfall': 0.4321, 'effects': {'water_color': '#3f8fae' if key != 'eye_lord' else '#1f6a60', 'grass_color': {'stag_lord': '#5fb4a4', 'hakuren': '#7fae6a', 'kaan': '#59a83c'}.get(key, '#86a860'), 'foliage_color': {'stag_lord': '#8fd8ff', 'kaan': '#3f9a30'}.get(key, '#6a9a48')},
             'spawners': {k: [] for k in ('monster', 'creature', 'ambient', 'axolotls', 'underground_water_creature', 'water_creature', 'water_ambient', 'misc')}, 'spawn_costs': {}, 'carvers': [], 'features': [], 'attributes': a}
        json.dump(b, open(os.path.join(data, 'worldgen', 'biome', 'field_%s.json' % key), 'w', encoding='utf-8', newline='\n'), separators=(',', ':'))
    d = {'ambient_light': .10, 'attributes': {'minecraft:gameplay/bed_rule': {'can_set_spawn': 'never', 'can_sleep': 'never', 'error_message': {'text': '이곳에서는 잠들 수 없습니다'}}, 'minecraft:gameplay/nether_portal_spawns_piglin': False, 'minecraft:gameplay/respawn_anchor_works': False, 'minecraft:gameplay/can_start_raid': False, 'minecraft:gameplay/can_pillager_patrol_spawn': False,
                                                'minecraft:visual/ambient_light_color': '#34343e'}, 'coordinate_scale': 1.0, 'has_ceiling': False, 'has_ender_dragon_fight': False, 'has_skylight': True, 'height': 256, 'infiniburn': '#minecraft:infiniburn_overworld', 'logical_height': 256, 'min_y': 0, 'monster_spawn_block_light_limit': 0, 'monster_spawn_light_level': 0, 'timelines': [], 'has_fixed_time': True}
    json.dump(d, open(os.path.join(data, 'dimension_type', 'arena.json'), 'w', encoding='utf-8', newline='\n'), separators=(',', ':'), ensure_ascii=False)


if __name__ == '__main__':
    which, out, field.STATUES = sys.argv[1:4]; out = os.path.join(out, 'arena'); os.makedirs(out, exist_ok=True)
    if len(sys.argv) > 4 and sys.argv[4] != '-': sky(sys.argv[4])
    for i, (key, row) in enumerate(FIELDS.items()):
        if which not in ('all', key) and key not in which.split(','): continue
        t0 = time.time(); F = Field(key, row[1], row[2], 300 + i); row[0](F); F.finish(out, row[10])
        if len(sys.argv) > 5: map_(F.T, os.path.join(sys.argv[5], key + '.png'), None, 2)
        print('   %.1fs' % (time.time() - t0), flush=True)
