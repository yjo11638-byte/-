"""Luminar, the port where every journey begins: a city of four terraces under the star cathedral. python lumenar.py <out folder> [preview.png] [statue folder]"""
import os, sys; sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import time
from grand import *
from dress import *

out = sys.argv[1]; t0 = time.time(); rng = random.Random(11); g = np.random.default_rng(11)
S = 640; T = Town('lumenar', '루미나르', S, S, 30, 316, 62); SEA = 62
X, Z = np.meshgrid(np.arange(S), np.arange(S), indexing='ij'); CX, CZ = 320, 205
dx, dz = X - CX, Z - CZ; ang = np.arctan2(dz, dx); wob = np.where(np.abs(dx) < 30, np.abs(dx) / 30., 1)
r = np.hypot(dx * .92, dz * np.where(dz < 0, 1.33, 1)) * (1 + wob * (.030 * np.sin(3 * ang + 1) + .018 * np.sin(5 * ang + 2.3) + .010 * np.sin(9 * ang)))
n1, n2, n3 = noise(S, S, 60, 1), noise(S, S, 17, 2), noise(S, S, 130, 3)
Y = {1: 72, 2: 86, 3: 104, 4: 128, 5: 66}; R = {1: 235, 2: 165, 3: 105, 4: 60}
QUAY = 470; coast = 446 + 22 * n3[:, 300] + 9 * n1[:, 300]; coast = np.where((np.arange(S) > 92) & (np.arange(S) < 548), QUAY, coast)[:, None]
L = np.zeros((S, S), np.uint8)
L[Z >= coast] = 6; L[(Z >= 414) & (Z < QUAY) & (X > 92) & (X < 548)] = 5
for k in (1, 2, 3, 4): L[(r < R[k]) & (Z < 414)] = k
H = np.where(L == 0, np.round(68.5 + 1.8 * n1 + .7 * n2).astype(int), 0)
far = np.maximum(0, Z - coast); beach = L == 0; toward = coast - Z
H = np.where(beach & (toward < 26), np.minimum(H, 62 + (toward // 5)), H).astype(int)
floor_ = 61 - np.minimum(15, 1.5 + far * .42) + 1.4 * n2; H = np.where(L == 6, floor_.astype(int), H); H = np.where((L == 6) & (X > 92) & (X < 548), 48 + (n2 * 1.5).astype(int), H)
for k, v in Y.items(): H[L == k] = v
flat = H.copy(); top = np.zeros((S, S), np.uint16); stairway = np.zeros((S, S), bool); block = np.zeros((S, S), bool)
def dilate(m, n):
    m = m.copy()
    for _ in range(n): q = m.copy(); q[1:] |= m[:-1]; q[:-1] |= m[1:]; q[:, 1:] |= m[:, :-1]; q[:, :-1] |= m[:, 1:]; m = q
    return m

# ---- streets
main = (np.abs(dx) <= 10) & (Z > 262) & (Z < QUAY); north = (np.abs(dx) <= 5) & (Z < 165); cross = (np.abs(Z - CZ) <= 4) & (r > 58)
rr = np.hypot(dx, dz) + 1e-6; road = main | north | cross
for k, half in ((200, 3.2), (135, 3.2), (82, 2.8)): road |= (np.abs(r - k) < half) & (Z < 408)
for deg in range(0, 360, 20):
    a = math.radians(deg + 9); road |= (np.abs(np.sin(ang - a)) * rr < 1.9) & (np.cos(ang - a) > 0) & (r > 62) & (L < 5)
road |= (L == 5) & ((np.abs(Z - 443) < 4) | (Z > 458) | (np.abs(dx) < 48))
road |= (np.abs(Z - 409) < 3) & (L == 1)
road &= L > 0
road |= (np.abs(dx) <= 4) & (L == 0) & (Z < 60); road |= (np.abs(Z - CZ) <= 3) & (L == 0)
block |= road

# ---- stairs between the terraces
def steps(x0, x1, z_edge, sign, hi, lo, axis='z', mat='stone_brick', rail='stone_bricks', every=8):
    """Steps leading down from the edge of the upper terrace."""
    q, y, run = z_edge, hi, 0
    face = {('z', 1): 'north', ('z', -1): 'south', ('x', 1): 'west', ('x', -1): 'east'}[(axis, sign)]
    while y > lo:
        run += 1; q += sign; landing = run % every == 0
        if not landing: y -= 1
        for a in range(x0 - 1, x1 + 2):
            x, z = (a, q) if axis == 'z' else (q, a)
            if not (0 <= x < S and 0 <= z < S): continue
            edge = a in (x0 - 1, x1 + 1); H[x, z] = y + (1 if not landing else 0) if not edge else y + 2; stairway[x, z] = True; block[x, z] = True
            top[x, z] = T.id(rail) if edge else T.id('smooth_stone') if landing else T.id(f'{mat}_stairs[facing={face},half=bottom]')
        if landing:
            for a in (x0 - 1, x1 + 1): LAMPS.append((a, q) if axis == 'z' else (q, a))
    return q
LAMPS = []
def edge_at(x, z, ddx, ddz, level):
    while L[x, z] == level: x += ddx; z += ddz
    return x - ddx, z - ddz
for level, half in ((4, 10), (3, 10), (2, 10)):
    _, ze = edge_at(CX, 262 if level == 4 else {3: 300, 2: 360}[level], 0, 1, level); steps(CX - half, CX + half, ze, 1, Y[level], Y[level - 1], 'z', 'quartz' if level == 4 else 'stone_brick', 'smooth_quartz' if level == 4 else 'polished_andesite')
steps(CX - 22, CX + 22, 413, 1, 72, 66, 'z', 'stone_brick', 'polished_andesite', 20)
for level in (4, 3, 2):
    _, ze = edge_at(CX, {4: 170, 3: 135, 2: 90}[level], 0, -1, level); steps(CX - 5, CX + 5, ze, -1, Y[level], Y[level - 1], 'z', 'stone_brick', 'polished_andesite')
    for s in (-1, 1):
        xe, _ = edge_at(CX + s * {4: 50, 3: 100, 2: 165}[level], CZ, s, 0, level); steps(CZ - 4, CZ + 4, xe, s, Y[level], Y[level - 1], 'x', 'stone_brick', 'polished_andesite')
for s, x in ((-1, 215), (1, 425), (-1, 262), (1, 378)):
    ze = 414
    while L[x, ze] != 2 and ze > 250: ze -= 1
    steps(x - 3, x + 3, ze, 1, 86, 72, 'z', 'stone_brick', 'polished_andesite')
for x in (170, 470, 120, 520): steps(x - 3, x + 3, 413, 1, 72, 66, 'z', 'stone_brick', 'polished_andesite', 20)

# ---- fill the ground
print('plan %.1fs' % (time.time() - t0))
hh = H[:, :, None]; yy = np.arange(T.y0, T.y1)[None, None, :]
grass = np.where(L == 0, np.where(H <= 63, T.id('sand'), T.id('grass_block')), T.id('grass_block')); grass = np.where(L == 6, np.where(n2 > .2, T.id('gravel'), T.id('sand')), grass)
pave1 = np.array([T.id(q) for q in ('mossy_cobblestone', 'cobblestone', 'cobblestone', 'cobblestone', 'stone', 'andesite', 'stone_bricks')], np.uint16)
pave2 = np.array([T.id(q) for q in ('cracked_stone_bricks', 'stone_bricks', 'stone_bricks', 'stone_bricks', 'stone_bricks', 'andesite', 'polished_andesite')], np.uint16)
pave3 = np.array([T.id(q) for q in ('polished_andesite', 'diorite', 'polished_diorite', 'polished_diorite', 'polished_diorite', 'calcite')], np.uint16)
sur = grass.astype(np.uint16)
for k, p in ((1, pave1), (5, pave1), (2, pave2), (3, pave3), (4, pave3)): m = (L == k) & (road | (k >= 4)); sur[m] = weathered(p, X[m], H[m], Z[m], rough=.3)
m = (L == 0) & road; sur[m] = g.choice(np.array([T.id(q) for q in ('dirt_path', 'dirt_path', 'gravel', 'coarse_dirt', 'cobblestone')], np.uint16), m.sum())
band = main & ((np.abs(dx) == 10) | (np.abs(dx) == 3)); sur[band & ~stairway] = T.id('polished_deepslate'); sur[main & (np.abs(dx) < 3) & ~stairway] = T.id('smooth_stone'); sur[main & (np.abs(dx) < 3) & ((Z // 6) % 2 == 0) & (np.abs(dx) + np.abs(Z % 12 - 3) <= 2) & ~stairway] = T.id('polished_diorite')
sur = np.where(top > 0, top, sur)
stone, dirt, cob = T.id('stone'), T.id('dirt'), T.id('stone_bricks'); below = T.id('andesite')
for i in range(T.v.shape[2]):
    y = i + T.y0
    if y < 38: continue
    lay = T.v[:, :, i]; lay[:] = np.where(y == H, sur, np.where(y < H - 3, stone, np.where(y < H, np.where(L == 0, dirt, below), np.where((L == 6) & (y <= SEA) | (H < y) & (y <= SEA) & (L == 0), T.id('water'), AIR))))

# ---- terrace walls: masonry, piers, niches with light, parapets
def lowest(h, n):
    m = h.copy()
    for _ in range(n): q = m.copy(); q[1:] = np.minimum(q[1:], m[:-1]); q[:-1] = np.minimum(q[:-1], m[1:]); q[:, 1:] = np.minimum(q[:, 1:], m[:, :-1]); q[:, :-1] = np.minimum(q[:, :-1], m[:, 1:]); m = q
    return m
low1, low3 = lowest(H, 1), lowest(H, 3); arc = (ang * r / .96)
sets = {1: ['mossy_stone_bricks', 'stone_bricks', 'stone_bricks', 'stone_bricks', 'andesite'], 2: ['mossy_stone_bricks', 'stone_bricks', 'stone_bricks', 'stone_bricks', 'cracked_stone_bricks', 'andesite'], 3: ['stone_bricks', 'stone_bricks', 'polished_andesite', 'polished_andesite'], 4: ['polished_diorite', 'calcite', 'calcite', 'calcite', 'calcite', 'calcite'], 5: ['mossy_cobblestone', 'mossy_stone_bricks', 'stone_bricks', 'stone_bricks', 'cobblestone']}
NICHE = []
for x, z in zip(*np.nonzero((H - low3 >= 3) & (L > 0) & (L < 6))):
    k = L[x, z]; face = H[x, z] - low1[x, z] >= 3; lo = low3[x, z]; hi = H[x, z]; m = sets[k]; s = int(arc[x, z]) % 11
    if stairway[x, z]:
        for y in range(lo, hi): T.set(x, y, z, weather(m, x, y, z))
        continue
    for y in range(lo - 2, hi + 1): T.set(x, y, z, weather(m, x, y, z) if (hi - y) % 9 != 2 and y > lo + 1 else ('polished_andesite' if k < 4 or y <= lo + 1 else 'polished_diorite'))
    if not face: continue
    if hi - lo > 8:
        q = (hi - 3 - 1)
        for f in range((hi - lo - 3) // 9):
            b = hi - 9 - f * 9
            if 4 <= s <= 7 and b > lo:
                for e in range(-1, 6 if s in (5, 6) else 5): T.set(x, b + e, z, 'polished_andesite' if k < 4 else 'polished_diorite')
                if s in (5, 6): NICHE.append((x, z, b, k, (int(arc[x, z]) // 11 * 7 + f * 5) % 4))
        T.set(x, hi - 1, z, 'chiseled_stone_bricks' if k < 4 else 'chiseled_quartz_block'); T.set(x, hi - 11, z, 'polished_andesite') if hi - 11 > lo else None
    T.set(x, hi, z, 'polished_andesite' if k < 4 else 'smooth_quartz'); T.set(x, hi + 1, z, 'stone_brick_wall' if k < 4 else 'diorite_wall'); block[x, z] = True
    if s == 0 and k != 5: T.set(x, hi + 1, z, m[0]); T.set(x, hi + 2, z, 'lantern' if rng.random() < .8 else 'stone_brick_slab')
# niches sunk into the masonry, with a light, a bush or an urn in each
for x, z, b, k, q in NICHE:
    i, j, d = ((-1 if dx[x, z] > 0 else 1), 0, 'west' if dx[x, z] > 0 else 'east') if abs(dx[x, z]) > abs(dz[x, z]) else (0, (-1 if dz[x, z] > 0 else 1), 'north' if dz[x, z] > 0 else 'south')
    for e in range(5): T.set(x, b + e, z, AIR); T.set(x + i, b + e, z + j, 'polished_deepslate' if k < 4 else 'lapis_block' if e in (1, 2, 3) else 'polished_andesite')
    T.set(x, b + 4, z, ('stone_brick' if k < 4 else 'polished_diorite') + f'_stairs[facing={d},half=top]'); T.set(x, b, z, ['lantern', 'flowering_azalea_leaves[persistent=true,distance=1]', 'decorated_pot[facing=north]', 'azalea_leaves[persistent=true,distance=1]'][q])
# piers against the high walls
for k in (2, 3, 4):
    out_ = dilate(L == k, 1) & (L < k) & (L > 0) & ~stairway & ~road
    for x, z in zip(*np.nonzero(out_)):
        s = int(arc[x, z]) % 11
        if s in (0, 1):
            for y in range(H[x, z], Y[k] - 3): T.set(x, y, z, sets[k][0])
            T.set(x, Y[k] - 3, z, sets[k][0]); block[x, z] = True
for a, b in LAMPS: T.set(a, H[a, b] + 1, b, 'polished_andesite_wall' if False else 'stone_brick_wall'); T.set(a, H[a, b] + 2, b, 'lantern')
block |= dilate((H - lowest(H, 1) >= 3), 2)
print('ground %.1fs' % (time.time() - t0))

# ---- the city wall
gx, gz = np.gradient(r); d1 = (r - R[1]) / np.maximum(.3, np.hypot(gx, gz)); wallm = (np.abs(d1) <= 3) & (Z < 414)
gap = ((np.abs(dx) <= 6) & (dz < 0)) | (np.abs(Z - CZ) <= 5); wm = ['mossy_stone_bricks', 'cobblestone', 'stone_bricks', 'stone_bricks', 'stone_bricks', 'cracked_stone_bricks', 'andesite']
for x, z in zip(*np.nonzero(wallm)):
    d = d1[x, z]; s = int(arc[x, z]) % 7; lo = min(H[x, z], 68) - 3; hi = 92; arch = gap[x, z]
    for y in range(lo, hi + 1):
        if arch and 72 < y < 86 - (abs(dx[x, z] if abs(dx[x, z]) < 8 else dz[x, z]) ** 2) // 9: T.set(x, y, z, AIR); continue
        T.set(x, y, z, weather(wm, x, y, z) if abs(d) > 1.6 else 'stone')
    if d > 1.6: T.set(x, hi + 1, z, 'stone_bricks'); s < 4 and T.set(x, hi + 2, z, 'stone_bricks'); 2 <= s <= 3 and [T.set(x, y, z, 'black_stained_glass_pane') for y in (82, 83, 84)] if d > 2.3 and not arch else None
    elif d < -1.8: T.set(x, hi + 1, z, 'stone_brick_wall')
    else: T.set(x, hi, z, 'polished_andesite')
block |= dilate(wallm, 3)
outer = (d1 > 3) & (d1 <= 4) & (Z < 414) & ~gap
for x, z in zip(*np.nonzero(outer)):
    for y in range(88, 94): T.set(x, y, z, 'stone_bricks' if y > 88 else 'stone_brick_stairs[facing=%s,half=top]' % (('west' if dx[x, z] > 0 else 'east') if abs(dx[x, z]) > abs(dz[x, z]) else ('north' if dz[x, z] > 0 else 'south')))
def on_ring(a, level=235.):
    q = 60.
    while q < 330:
        x, z = int(CX + math.cos(a) * q), int(CZ + math.sin(a) * q)
        if not (0 <= x < S and 0 <= z < S) or r[x, z] >= level: break
        q += .5
    return x, z
towers = []
for deg in list(range(-172, 12, 16)) + [28, 44, 136, 152]:
    a = math.radians(deg); x, z = on_ring(a)
    if z > 408 or abs(x - CX) < 14 or abs(z - CZ) < 13: continue
    towers.append((x, z))
for (x, z) in [on_ring(math.radians(-90 + q)) for q in (-4.6, 4.6)] + [on_ring(math.radians(q)) for q in (-3.6, 3.6, 176.4, 183.6)]: towers.append((x, z))
for x, z in towers: round_tower(T, x, z, 8, 66, 38, wm, rng, 'deepslate_tile', 22); X0 = (np.hypot(X - x, Z - z) < 11); block |= X0
# the sea wall and the two towers of the harbour gate
for x in list(range(66, 284)) + list(range(357, 575)):
    if L[x, 413] != 1 or stairway[x, 414]: continue
    for z in range(411, 414):
        for y in range(73, 82): T.set(x, y, z, weather(wm, x, y, z))
        T.set(x, 82, z, 'polished_andesite')
    T.set(x, 83, 413, 'stone_bricks'); x % 5 < 3 and T.set(x, 84, 413, 'stone_bricks'); T.set(x, 83, 411, 'stone_brick_wall')
    if x % 14 in (5, 6, 7, 8): [T.set(x, y, z, AIR) for z in range(411, 414) for y in range(73, 77 if x % 14 in (5, 8) else 78)]
for x in (118, 172, 226, 414, 468, 522): round_tower(T, x + 27 if False else x, 412, 6, 66, 30, wm, rng, 'deepslate_tile', 17); block |= np.hypot(X - x, Z - 412) < 9
for s in (-1, 1): round_tower(T, CX + s * 40, 412, 11, 66, 56, ['stone_bricks', 'stone_bricks', 'stone_bricks', 'andesite', 'polished_andesite'], rng, 'dark_prismarine', 32, step=8); block |= np.hypot(X - CX - s * 40, Z - 412) < 15
for s in (-1, 1): hang(T, CX + s * 40, 114, 424, 'x', 5, 30, 'blue')
for i, x in enumerate((118, 172, 226, 414, 468, 522)): hang(T, x, 92, 419, 'x', 3, 14, ('cyan', 'blue', 'light_blue')[i % 3])
print('walls %.1fs' % (time.time() - t0))

# ---- landmarks take their ground before the houses do
def claim(cx, cz, rad): 
    global block
    block |= np.hypot(X - cx, Z - cz) < rad
def claim_box(x0, z0, x1, z1): block[x0:x1 + 1, z0:z1 + 1] = True
stats = sys.argv[3] if len(sys.argv) > 3 else None
block |= L == 4
cathedral(T, CX, 178, 254, 128, rng)
# the yard of the citadel
yard = (r > 53) & (r < 58) & (L == 4) & ~main & ~stairway & ~((np.abs(dx) < 12) & (dz > 0)) & ~((np.abs(dx) < 7) & (dz < 0)) & ~(np.abs(dz) < 6)
for x, z in zip(*np.nonzero(yard)):
    for y in range(129, 133): T.v[x, z, y - T.y0] <= 1 and T.set(x, y, z, weather(sets[4], x, y, z))
    (int(arc[x, z]) % 5 < 3) and T.put(x, 133, z, 'calcite')
for deg in range(20, 380, 40):
    x, z = on_ring(math.radians(deg), 56.)
    if abs(x - CX) > 14 and abs(z - CZ) > 9 and abs(x - CX) > 36: round_tower(T, x, z, 5, 122, 34, sets[4], rng, 'dark_prismarine', 18)
# the tower of the magi and the hall of stars on the third terrace
mx, mz = 250, 258; claim(mx, mz, 13)
for q, (rad, hgt) in enumerate(((10, 34), (8, 28), (6, 24))): round_tower(T, mx, mz, rad, 104 + [0, 34, 62][q], hgt, ['tuff_bricks', 'polished_tuff', 'tuff_bricks', 'deepslate_bricks'], rng, 'waxed_oxidized_cut_copper', 0 if q < 2 else 26, step=7)
ring3d(T, mx, 176, mz, 15, math.radians(14), .4, .7, ('amethyst_block', 'sea_lantern')); ring3d(T, mx, 154, mz, 17, math.radians(-18), 2, .7, ('waxed_oxidized_cut_copper', 'pearlescent_froglight'))
hx, hz = 390, 258; claim(hx, hz, 20); dome(T, hx, hz, 15, 104, 'waxed_oxidized_cut_copper', rng, 18)
lx, lz = 470, 243; claim(lx, lz, 25); dome(T, lx, lz, 19, 86, 'waxed_weathered_cut_copper', rng, 17, columns=20)
# park with the old tree
px, pz = 170, 246; claim(px, pz, 25)
T.disc(px, pz, 24, 86, 86, lambda x, y, z: rng.choice(['grass_block', 'moss_block', 'grass_block'])); T.disc(px, pz, 24, 86, 86, 'stone_bricks', 22.4); T.disc(px, pz, 17, 86, 86, 'gravel', 14.5)
for q in range(1, 34): T.disc(px + 2 * math.sin(q / 9), pz + 1.5 * math.cos(q / 7), 3.4 - q * .05 + 2.4 * max(0, 1 - q / 5), 86 + q, 86 + q, 'oak_wood')
for k in range(9):
    a = k * .7; [T.disc(px + math.cos(a) * d, pz + math.sin(a) * d, 1.3 - d * .04, 106 + int(d * .7) + k, 106 + int(d * .7) + k, 'oak_wood') for d in range(2, 15)]; blob(T, int(px + math.cos(a) * 14), 118 + k, int(pz + math.sin(a) * 14), 8.5, 'oak_leaves[persistent=true,distance=1]', rng, .62)
blob(T, px, 126, pz, 13, 'oak_leaves[persistent=true,distance=1]', rng, .6); blob(T, px, 133, pz, 8, 'flowering_azalea_leaves[persistent=true,distance=1]', rng, .6)
for _ in range(60):
    a, d = rng.random() * 6.28, rng.uniform(5, 21); T.put(int(px + math.cos(a) * d), 87, int(pz + math.sin(a) * d), rng.choice(['poppy', 'azure_bluet', 'cornflower', 'short_grass', 'fern', 'lily_of_the_valley']))
for k in range(8): a = k * math.pi / 4 + .3; lamp(T, int(px + math.cos(a) * 19), 86, int(pz + math.sin(a) * 19), rng)
# colonnade squares on the second and first terrace
for (qx, qz, w, d, lvl) in ((230, 389, 27, 14, 72), (410, 389, 27, 14, 72)): claim_box(qx - w, qz - d, qx + w, qz + d); T.box(qx - w, lvl, qz - d, qx + w, lvl, qz + d, 'stone_bricks'); T.mix(qx - w + 1, lvl, qz - d + 1, qx + w - 1, lvl, qz + d - 1, ['cobblestone', 'andesite', 'polished_andesite', 'stone_bricks'], g)
for i in range(5):
    for j in (0, 1): booth(T, 206 + i * 10, 72, 380 + j * 12, 0 if j else 2, rng, ['blue', 'cyan', 'red', 'yellow', 'orange', 'lime'], ('fruit', 'fish', 'cloth', 'books', 'metal', 'honey', 'pots', 'flowers', 'spice', 'fruit')[i * 2 + j])
well(T, 230, 72, 389, rng=rng); [cart(T, x, 72, z, r_, rng) for x, z, r_ in ((205, 387, 1), (250, 388, 3), (214, 386, 0))]; [crates(T, x, 72, z, rng, 7) for x, z in ((206, 398, ), (252, 399), (255, 380), (243, 390))]; board(T, 238, 72, 401, 'south', rng, words=('장터 소식', '품팔이 모집', '배 시간표'))
guild = dict(LOOKS['middle'], roof=[ROOF['teal']], plaster=[PLASTER['white']], stone=0, jetty=1, ivy=0, fancy=1.4, slopes=['bell'])
home(T, 394, 378, 72, 2, 31, 17, 3, guild, rng, 'inn', '모험가 길드', kind='eaves'); board(T, 398, 72, 397, 'south', rng); board(T, 412, 72, 397, 'south', rng, words=('용병 구함', '던전 지도', '분실물')); block[390:428, 374:400] = True
# harbour square, stone circle for the waystone
sx, sz = CX, 436; T.disc(sx, sz, 24, 66, 66, lambda x, y, z: ['polished_diorite', 'polished_andesite', 'smooth_stone', 'polished_deepslate'][int(math.hypot(x - sx, z - sz) / 3.2) % 4]); T.disc(sx, sz, 5.2, 66, 66, 'lapis_block'); T.disc(sx, sz, 4, 66, 66, 'polished_deepslate')
for k in range(8):
    a = k * math.pi / 4; [T.set(round(sx + math.cos(a) * d), 66, round(sz + math.sin(a) * d), 'gold_block' if d % 4 == 0 else 'lapis_block') for d in range(6, 23)]
for k in range(12):
    a = k * math.pi / 6 + math.pi / 12; x, z = round(sx + math.cos(a) * 23), round(sz + math.sin(a) * 23); T.box(x, 67, z, x, 70, z, 'quartz_pillar[axis=y]'); T.set(x, 71, z, 'chiseled_quartz_block'); T.set(x, 72, z, 'soul_campfire[lit=true]' if False else 'sea_lantern')
claim(sx, sz, 27)
T.meta.update(stone=[sx, 67, sz], spawn=[sx, 67, sz + 14, 180], area='여명의 항구도시')
print('landmarks %.1fs' % (time.time() - t0))

# ---- houses, street by street
styles = {1: LOOKS['old'], 2: LOOKS['middle'], 3: LOOKS['high'], 5: LOOKS['quay']}; old_styles = {1: style(wall=['calcite', 'birch_planks', 'white_terracotta', 'mushroom_stem', 'yellow_terracotta'], roof=['brick', 'brick', 'spruce', 'dark_oak', 'mangrove', 'deepslate_tile']),
          2: style(wall=['calcite', 'white_terracotta', 'diorite', 'light_gray_terracotta'], post='spruce_log', trim='spruce', roof=['dark_prismarine', 'deepslate_tile', 'brick', 'dark_prismarine'], base=['stone_bricks', 'andesite', 'polished_andesite', 'stone_bricks'], stone=.35, steep=.5),
          3: style(wall=['calcite', 'smooth_quartz'], post='stripped_dark_oak_log', trim='dark_oak', roof=['dark_prismarine', 'waxed_oxidized_cut_copper', 'dark_prismarine'], base=['calcite', 'polished_diorite', 'smooth_quartz', 'diorite'], stone=.55, steep=.6, chimney='polished_andesite'),
          5: style(wall=['spruce_planks', 'calcite', 'light_blue_terracotta', 'white_terracotta', 'cyan_terracotta'], roof=['spruce', 'deepslate_tile', 'brick', 'dark_oak'], stone=.2, steep=.2)}
def pack(sizes, tries, ok_levels, floors, step=1):
    count = 0; free = ~block & ~stairway
    near = dilate(road, 2) & free & np.isin(L, ok_levels); spots = list(zip(*np.nonzero(near))); rng.shuffle(spots)
    for (x, z) in spots[:tries]:
        if block[x, z]: continue
        way = None
        for q, (a, b) in enumerate(((0, -1), (1, 0), (0, 1), (-1, 0))):
            for d in (1, 2, 3):
                p, w = x + a * d, z + b * d
                if 0 <= p < S and 0 <= w < S and road[p, w]: way = q if way is None else way; break
        if way is None: continue
        for W, D in sizes:
            if way == 0: x0, z0 = x - W // 2, z
            elif way == 2: x0, z0 = x - W // 2, z - D + 1
            elif way == 1: x0, z0 = x - D + 1, z - W // 2
            else: x0, z0 = x, z - W // 2
            wx, wz = (W, D) if way % 2 == 0 else (D, W)
            if x0 < 4 or z0 < 4 or x0 + wx > S - 4 or z0 + wz > S - 4: continue
            pad = block[x0 - 1:x0 + wx + 1, z0 - 1:z0 + wz + 1]; lv = L[x0:x0 + wx, z0:z0 + wz]
            if (pad & ~road[x0 - 1:x0 + wx + 1, z0 - 1:z0 + wz + 1]).any() or block[x0:x0 + wx, z0:z0 + wz].any() or lv.min() != lv.max(): continue
            k = int(lv[0, 0]); fl = rng.choice(floors[k]); sg = None; what = None
            if rng.random() < .16: what, sg = rng.choice([('smith', '대장간'), ('inn', '여관'), ('shop', '잡화점'), ('books', '서점'), ('shop', '약방'), ('bakery', '빵집'), ('inn', '선술집'), ('store', '창고')])
            home(T, x0, z0, Y[k], way, W, D, fl, styles[k], rng, what, sg); block[x0 - 1:x0 + wx + 1, z0 - 1:z0 + wz + 1] = True; count += 1; break
    return count
fl = {1: [2, 2, 3], 2: [2, 3, 3], 3: [3, 3, 4], 5: [2, 2, 3]}
def fill(sizes, tries, ok_levels, floors, gap):
    """Houses behind the houses, with alleys between them."""
    count = 0; far = np.full((S, S), 99); m = road | stairway
    for d in range(60): far = np.minimum(far, np.where(m, d, 99)); m = dilate(m, 1)
    spots = [(int(q), int(w)) for q, w in zip(*np.nonzero(~block & np.isin(L, ok_levels)))]; rng.shuffle(spots)
    for x, z in spots[:tries]:
        if block[x, z]: continue
        for W, D in sizes:
            best = None
            for way in range(4):
                wx, wz = (W, D) if way % 2 == 0 else (D, W); x0, z0 = x - wx // 2, z - wz // 2
                if x0 < 4 or z0 < 4 or x0 + wx > S - 4 or z0 + wz > S - 4 or block[x0 - gap:x0 + wx + gap, z0 - gap:z0 + wz + gap].any(): continue
                lv = L[x0 - gap:x0 + wx + gap, z0 - gap:z0 + wz + gap]
                if lv.min() != lv.max(): continue
                a, b = [(x, z0 - 2), (x0 + wx + 1, z), (x, z0 + wz + 1), (x0 - 2, z)][way]; q = far[a, b]
                if best is None or q < best[0]: best = (q, way, x0, z0, wx, wz)
            if best is None: continue
            _, way, x0, z0, wx, wz = best; k = int(L[x, z]); home(T, x0, z0, Y[k], way, W, D, rng.choice(floors[k]), styles[k], rng); block[x0 - 1:x0 + wx + 1, z0 - 1:z0 + wz + 1] = True; count += 1; break
    return count
total = pack([(15, 13), (13, 15)], 1400, (1, 2, 3), fl) + pack([(13, 11), (11, 13)], 3000, (1, 2, 3, 5), fl) + pack([(11, 9), (9, 11)], 9000, (1, 2, 3, 5), fl) + pack([(9, 9), (9, 7), (7, 9)], 99999, (1, 2, 3, 5), fl) + pack([(7, 7)], 99999, (1, 2, 3, 5), {k: [2, 2, 3] for k in fl})
back = fill([(13, 11), (11, 11)], 5000, (1, 2, 3), fl, 2) + fill([(11, 9), (9, 9)], 14000, (1, 2, 3), fl, 2) + fill([(9, 7), (7, 7)], 40000, (1, 2, 3), fl, 2)
built = ~road & ~stairway & block & (L > 0) & (L < 6); alley = dilate(built, 2) & ~block & np.isin(L, (1, 2, 3)) & (H == np.where(L == 1, 72, np.where(L == 2, 86, 104)))
al = np.array([T.id(q) for q in ('grass_block', 'coarse_dirt', 'gravel', 'cobblestone', 'cobblestone', 'mossy_cobblestone', 'stone_bricks')], np.uint16)
for x, z in zip(*np.nonzero(alley)): T.v[x, z, H[x, z] - T.y0] = weathered(al, x, H[x, z], z, rough=.35)
total += back
print('houses %d %.1fs' % (total, time.time() - t0))

# ---- the harbour
wood = ['spruce_planks', 'spruce_planks', 'dark_oak_planks', 'stripped_spruce_wood']
def pier(x, w, z1):
    for z in range(QUAY, z1):
        for a in range(-w, w + 1): T.set(x + a, 65, z, rng.choice(wood)); T.set(x + a, 66, z, AIR)
        if (z - QUAY) % 7 == 3:
            for s in (-1, 1): T.box(x + s * w, 44, z, x + s * w, 66, z, 'dark_oak_log[axis=y]'); T.set(x + s * w, 67, z, 'dark_oak_fence' if (z - QUAY) % 14 == 3 else 'spruce_slab'); (z - QUAY) % 14 == 3 and T.set(x + s * w, 68, z, 'lantern')
        elif rng.random() < .06: T.set(x + rng.choice((-1, 1)) * (w - 1), 66, z, rng.choice(['barrel[facing=up]', 'hay_block', 'composter', 'barrel[facing=up]', 'spruce_planks']))
    for a in range(-w, w + 1): T.set(x + a, 66, QUAY, 'spruce_stairs[facing=north,half=bottom]')
for x, w, z1 in ((150, 3, 545), (222, 3, 558), (CX, 6, 540), (418, 3, 558), (490, 3, 545)): pier(x, w, z1)
T.disc(CX, 541, 11, 65, 65, lambda x, y, z: rng.choice(wood)); T.disc(CX, 541, 11, 44, 64, 'dark_oak_log[axis=y]', 10); T.disc(CX, 541, 11.4, 66, 66, 'dark_oak_fence', 10.3)
for a in range(-6, 7): [T.set(CX + a, 66, z, AIR) for z in range(526, 536)]
for z in range(QUAY - 1, QUAY): [T.put(x, 67, z, 'stone_brick_wall') for x in range(93, 548) if x % 9 and not any(abs(x - p) < 8 for p in (150, 222, CX, 418, 490))]
ship(T, 230, 478, 62, 0, 66, rng); ship(T, 399 - 12, 482, 62, 2, 66, rng, 'white_wool', 'red_terracotta'); ship(T, 158, 474, 62, 2, 54, rng, 'red_wool', 'black_terracotta'); ship(T, 498, 476, 62, 0, 50, rng, 'light_blue_wool', 'cyan_terracotta', masts=2); ship(T, 308, 556, 62, 0, 74, rng, 'white_wool', 'blue_terracotta')
for x, z, q in ((120, 480, 0), (132, 505, 1), (270, 490, 2), (285, 510, 0), (360, 495, 0), (372, 520, 1), (450, 490, 0), (455, 520, 2), (525, 485, 0), (530, 510, 3), (200, 575, 1), (440, 580, 3), (60, 560, 0), (585, 540, 2), (300, 620, 1)): boat(T, x, z, 63, q, rng)
for x, q in ((184, 2), (262, 2), (378, 2), (452, 2), (520, 2)): crane(T, x, 66, 460, q, rng)
for (a, b, c) in (((100, 462), (62, 585), (244, 604)), ((540, 462), (578, 585), (396, 604))): breakwater(T, a, b, c, 67, 5, rng)
for x in (244, 396):
    T.disc(x, 604, 20, 42, 60, 'stone'); T.disc(x, 604, 18, 61, 67, lambda a, b, c: weather(wm, a, b, c)); T.disc(x, 604, 17, 67, 67, 'polished_andesite'); T.disc(x, 604, 18.3, 68, 68, 'stone_brick_wall', 17); T.disc(x, 604, 13, 68, 71, lambda a, b, c: rng.choice(['stone_bricks', 'polished_andesite'])); T.disc(x, 604, 12, 72, 74, lambda a, b, c: rng.choice(['polished_andesite', 'smooth_stone']))
lighthouse(T, 552, 536, 67, rng)
if stats:
    pale = ['tuff', 'stone', 'andesite', 'polished_andesite', 'polished_diorite', 'calcite', 'calcite']
    statue(T, stats + '/aldric.npz', 244, 75, 604, 3, 92, pale, rng); statue(T, stats + '/valgar.npz', 396, 75, 604, 1, 88, pale, rng)
    for s, nme in ((-1, 'seraphine'), (1, 'hakuren')):
        x, z = CX + s * 18, 386; T.disc(x, z, 5.5, 73, 78, lambda a, b, c: rng.choice(['polished_andesite', 'stone_bricks'])); T.disc(x, z, 6.3, 73, 73, 'polished_andesite'); T.disc(x, z, 6.3, 79, 79, 'smooth_stone'); statue(T, stats + '/%s.npz' % nme, x, 80, z, 0, 27, pale, rng); claim(x, z, 8)
print('harbour %.1fs' % (time.time() - t0))

# ---- lamps, trees and grass where nothing stands
free = ~block & (L > 0) & (L < 6)
for x, z in zip(*np.nonzero(road & (L > 0) & (L < 6) & ~main & ~stairway & ~np.roll(road, 1, 0))):
    y = int(H[x, z])
    if (x * 7 + z * 13) % 37 == 0 and all(T.free(x + q, y + e, z) for q in (-1, 0, 1) for e in range(1, 7)): post(T, x, y, z, rng, 'white' if L[x, z] in (3, 4) else 'port', 'x', 'blue' if (x + z) % 2 else 'white', 'star' if (x + z) % 2 else 'sea')
for z in range(270, 466, 12):
    for s in (-1, 1):
        x = CX + s * 12
        if not stairway[x, z] and T.free(x, H[x, z] + 1, z) and abs(z - sz) > 24: T.set(x, H[x, z] + 1, z, 'grass_block'); cypress(T, x, H[x, z] + 1, z, 8, rng) if (z // 12) % 2 else (T.set(x, H[x, z] + 1, z, AIR), post(T, x, int(H[x, z]), z, rng, 'white', 'x', 'blue', 'star'))
exec(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'lumenar_street.py'), encoding='utf-8').read())
flowers = ['poppy', 'dandelion', 'azure_bluet', 'cornflower', 'oxeye_daisy', 'allium', 'short_grass', 'short_grass', 'fern', 'short_grass']
spots = list(zip(*np.nonzero(free))); rng.shuffle(spots)
for x, z in spots:
    y = H[x, z]
    if T.get(x, y, z) != 'grass_block' or not T.free(x, y + 1, z): continue
    q = rng.random()
    if q < .012 and not block[max(0, x - 3):x + 4, max(0, z - 3):z + 4].any(): tree(T, x, y, z, rng.randint(5, 8), rng.uniform(2.6, 3.6), rng, rng.choice(['oak', 'birch', 'cherry', 'oak'])); block[x - 3:x + 4, z - 3:z + 4] = True
    elif q < .016: cypress(T, x, y, z, rng.randint(6, 9), rng)
    elif q < .05: T.set(x, y + 1, z, rng.choice(['oak_leaves[persistent=true,distance=1]', 'azalea', 'flowering_azalea', 'barrel[facing=up]', 'composter']))
    elif q < .35: T.set(x, y + 1, z, rng.choice(flowers))
# fields, farms and woods outside the wall
out_ = (L == 0) & (H > 64) & ~road & (d1 > 9)
for _ in range(60):
    x, z = rng.randint(6, S - 30), rng.randint(6, 400); w, d = rng.randint(12, 22), rng.randint(10, 18)
    if not out_[x:x + w, z:z + d].all() or block[x:x + w, z:z + d].any(): continue
    y = int(np.median(H[x:x + w, z:z + d])); crop = rng.choice(['wheat[age=7]', 'wheat[age=6]', 'carrots[age=7]', 'potatoes[age=7]', 'beetroots[age=3]']); block[x - 1:x + w + 1, z - 1:z + d + 1] = True
    for a in range(x, x + w):
        for b in range(z, z + d):
            [T.set(a, q, b, AIR) for q in range(y + 1, y + 5)]; [T.set(a, q, b, 'dirt') for q in range(y - 4, y)]
            if a in (x, x + w - 1) or b in (z, z + d - 1): T.set(a, y, b, 'grass_block'); T.set(a, y + 1, b, 'oak_fence')
            elif (a - x) % 5 == 3: T.set(a, y, b, 'water')
            else: T.set(a, y, b, 'farmland[moisture=7]'); T.set(a, y + 1, b, crop)
def windmill(x, z, y, q):
    round_tower(T, x, z, 5, y + 1, 17, ['calcite', 'white_terracotta', 'calcite', 'diorite'], rng, 'spruce', 9, crown=False); s = -1 if q == 0 else 1
    for k in range(4):
        a = k * math.pi / 2 + .35
        for d in range(1, 13):
            u, v = math.cos(a) * d, math.sin(a) * d; T.set(round(x + u), round(y + 17 + v), z + s * 7, 'spruce_fence')
            if d > 2:
                for e in (1, 2, 3): T.set(round(x + u - math.sin(a) * e), round(y + 17 + v + math.cos(a) * e), z + s * 7, 'white_wool')
    T.box(x, y + 17, z + min(s * 5, s * 7), x, y + 17, z + max(s * 5, s * 7), 'spruce_log[axis=z]'); block[x - 14:x + 15, z - 10:z + 11] = True
for x, z in ((40, 110), (590, 95), (36, 300), (604, 310)): windmill(x, z, int(H[x, z]), 1)
for x, z in zip(*np.nonzero(out_ & ~block)):
    if not T.free(x, H[x, z] + 1, z) or T.get(x, H[x, z], z) != 'grass_block': continue
    q = rng.random()
    if q < .004 and 6 < x < S - 7 and 6 < z < S - 7: tree(T, x, H[x, z], z, rng.randint(5, 9), rng.uniform(2.8, 4), rng, rng.choice(['oak', 'oak', 'birch']))
    elif q < .25: T.set(x, H[x, z] + 1, z, rng.choice(flowers))
print('green %.1fs' % (time.time() - t0))
exec(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'lumenar_folk.py'), encoding='utf-8').read()) if os.path.exists(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'lumenar_folk.py')) else None
if len(sys.argv) > 2 and sys.argv[2] != '-': map_(T, sys.argv[2])
plinth(T, *T.meta['stone']); T.join(); print('joined %.1fs' % (time.time() - t0)); T.save(os.path.join(out, 'lumenar.town')); print('done %.1fs' % (time.time() - t0))