# read by lumenar.py: everything that stands in its streets, once the houses are there
fountain(T, CX, 72, 392, 6, rng); block |= np.hypot(X - CX, Z - 392) < 9
for q in (-1, 1):
    # beds and benches along the great avenue
    for z in range(268, 470, 6):
        x = CX + q * 8; y = int(H[x, z]); k = z // 6 % 3
        if stairway[x, z - 2:z + 5].any() or abs(z - sz) < 30 or abs(z - 392) < 11 or len(set(H[x, z - 2:z + 5].tolist())) > 1: continue
        if k == 0: bed(T, x, y, z, 'z', 4, rng, 'dark_oak_trapdoor', True)
        elif k == 1: bench(T, x, y, z, 'west' if q > 0 else 'east', 'dark_oak')
# the square of the stone: beds, benches and flags between the pillars
for k in range(12):
    a = k * math.pi / 6; x, z = round(sx + math.cos(a) * 21), round(sz + math.sin(a) * 21)
    if k % 3: bed(T, x - 1, 66, z, 'x', 3, rng, 'dark_oak_trapdoor') if abs(math.sin(a)) > .7 else bed(T, x, 66, z - 1, 'z', 3, rng, 'dark_oak_trapdoor')
    b = a + math.pi / 12; x, z = round(sx + math.cos(b) * 23), round(sz + math.sin(b) * 23)
    for d, (p, q) in STEP.items():
        if p * math.cos(b) + q * math.sin(b) < -.6: flag(T, x + p, 70, z + q, d, 'blue' if k % 2 else 'white', 'star' if k % 2 else 'sea')
# the quay: goods waiting for the ships, booths of the fishers, lamps on the edge
for i, x in enumerate(range(100, 540, 13)):
    if any(abs(x - p) < 9 for p in (150, 222, CX, 418, 490, 184, 262, 378, 452, 520)): continue
    k = i % 4
    if fits(T, x - 1, 66, 463, x + 1, 467): crates(T, x, 66, 466, rng, 9) if k in (0, 2) else cart(T, x - 1, 66, 463, rng.choice((0, 2)), rng) if k == 1 else (crates(T, x, 66, 466, rng, 4), T.put(x + 2, 67, 467, 'barrel[facing=up]'))
for x in range(97, 548, 17):
    if T.free(x, 67, 468) and T.free(x - 1, 70, 468) and T.free(x + 1, 70, 468) and min(abs(x - p) for p in (150, 222, CX, 418, 490)) > 5: post(T, x, 66, 468, rng, 'port', 'x', 'white', 'sea')
for i, (x, r_) in enumerate(((112, 2), (134, 2), (200, 2), (240, 2), (400, 2), (434, 2), (470, 2), (506, 2))):
    if fits(T, x - 1, 66, 446, x + 5, 451, 5): booth(T, x, 66, 446, 0, rng, ['blue', 'light_blue', 'white', 'cyan'], ('fish', 'fruit', 'fish', 'pots')[i % 4])
# lights and washing over the streets, things beside them, ivy on the walls
city = (L > 0) & (L < 6) & ~stairway
print('  strings', strings(T, city & road & ~main & (r < 228), H, rng, 170, 7, ('light', 'light', 'light', 'wash', 'flag')), strings(T, city & ~road & ~block, H, rng, 60, 5, ('wash', 'wash', 'light')))
props(T, road & ~stairway, H, block, rng, 620, ['bench', 'bed', 'bed', 'crates', 'cart', 'logs', 'tree', 'tree', 'barrel', 'barrel', 'bush', 'bush'], region=(L > 0) & (L < 6) & (d1 < -4) | (L == 5))
print('  ivy', creep(T, 80, 60, 560, 470, rng, .0035))
for k, m_ in ((1, ['stone_bricks', 'stone_bricks', 'andesite']), (5, ['polished_andesite', 'stone_bricks']), (2, ['polished_andesite', 'polished_andesite', 'andesite']), (3, ['polished_deepslate', 'polished_andesite', 'polished_andesite'])): edges(T, road, H, m_, stairway | (L != k) | main | (np.hypot(X - sx, Z - sz) < 26))
for x, z, w_ in ((CX - 13, 418, [('north', '대성당'), ('east', '선착장'), ('west', '어시장')]), (CX + 13, 404, [('north', '별의 전당'), ('east', '길드'), ('west', '장터')])):
    if T.free(x, H[x, z] + 1, z): signpost(T, x, int(H[x, z]), z, w_, rng)