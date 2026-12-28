"""Great buildings: the star cathedral, domes, colonnades, breakwaters, statues."""
import math
import numpy as np
from kit import *
from parts import *


def arch_top(d, half, h, sharp=1.25):
    """Height of a pointed arch d blocks from its middle."""
    return int(round(h - (abs(d) / (half + .5)) ** 1.7 * (half + 1) * sharp))


def lancet(T, x, y, z, half, h, axis, glass, frame=None, deep=1):
    """A pointed window in a wall: axis 'x' runs along x."""
    for d in range(-half - 1, half + 2):
        top = arch_top(min(abs(d), half), half, h)
        for q in range(-1, h + 2):
            inside = abs(d) <= half and 0 <= q <= top
            edge = not inside and abs(d) <= half + 1 and -1 <= q <= arch_top(abs(d) - 1 if d else 0, half, h) + 1
            for e in range(deep):
                X, Z = (x + d, z + e) if axis == 'x' else (x + e, z + d)
                if inside: T.set(X, y + q, Z, glass(d, q) if callable(glass) else glass)
                elif edge and frame: T.set(X, y + q, Z, frame)


STAINED = ['blue', 'light_blue', 'cyan', 'purple', 'white', 'yellow', 'blue', 'light_blue']
def stained(d, q):
    if d == 0 or q % 5 == 4: return 'light_blue_stained_glass' if (q // 5 + abs(d)) % 2 else 'white_stained_glass'
    return STAINED[(q // 2 + abs(d) * 3) % len(STAINED)] + '_stained_glass'


def rose(T, cx, cy, z, r, frame='smooth_quartz'):
    for dx in range(-r - 1, r + 2):
        for dy in range(-r - 1, r + 2):
            d = math.hypot(dx, dy)
            if d > r + .8: continue
            a = math.degrees(math.atan2(dy, dx)) % 360; spoke = abs((a + 15) % 30 - 15) * math.pi / 180 * d < .55
            if d > r - .4: m = 'gold_block'
            elif d < 1.6: m = 'glowstone'
            elif abs(d - r * .55) < .5 or spoke: m = frame
            else: m = STAINED[(int(a // 30) + (d > r * .55) * 3) % 8] + '_stained_glass'
            T.set(cx + dx, cy + dy, z, m)


def hang(T, x, y, z, axis, wide, tall, color='blue', out=0):
    """A long cloth banner of wool, hanging down from y, with a gold star."""
    h = wide // 2
    for a in range(-h, h + 1):
        cut = tall - (abs(a) if wide > 3 else (0 if a else 2))
        for q in range(cut):
            m = 'gold_block' if q == 0 else 'yellow_wool' if (abs(a) == h and wide > 3) or (q == cut - 1) else color + '_wool'
            if wide >= 5 and abs(a) + abs(q - tall * .36) < 2.3: m = 'white_wool'
            if wide == 3 and a == 0 and abs(q - tall * .36) < 1.6: m = 'white_wool'
            X, Z = (x + a, z) if axis == 'x' else (x, z + a); T.set(X, y - q, Z, m)


def pinnacle(T, x, y, z, h, m='smooth_quartz', top='gold_block'):
    for q in range(h):
        T.set(x, y + q, z, m)
        if q < h * .45:
            for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)): T.put(x + a, y + q, z + b, m + '_stairs[facing=%s,half=bottom]' % {(1, 0): 'west', (-1, 0): 'east', (0, 1): 'north', (0, -1): 'south'}[(a, b)] if q == int(h * .45 - .01) else m)
    T.set(x, y + h, z, 'calcite' if top is None else top); T.set(x, y + h + 1, z, 'end_rod[facing=up]')


def ring3d(T, cx, cy, cz, r, tilt, turn, thick, mats, step=.012):
    """A great ring hanging in the air."""
    n = int(2 * math.pi / step); ct, st, cu, su = math.cos(tilt), math.sin(tilt), math.cos(turn), math.sin(turn)
    for i in range(n):
        a = i * step
        for e in np.arange(-thick, thick + .1, .5):
            for h in np.arange(-thick * .6, thick * .6 + .1, .5):
                p, q = math.cos(a) * (r + e), math.sin(a) * (r + e); x, y, z = p, q * st + h * ct, q * ct - h * st
                x, z = x * cu - z * su, x * su + z * cu; deg = math.degrees(a) % 30
                T.set(round(cx + x), round(cy + y), round(cz + z), mats[1] if deg < 4 else mats[0])


def cathedral(T, cx, z0, z1, y, rng):
    """The star cathedral of Luminar. Its front looks south at z1; y is the ground block."""
    g = np.random.default_rng(3); stone = ['polished_diorite', 'calcite', 'calcite', 'smooth_quartz', 'quartz_bricks']; W = [.08, .42, .2, .2, .1]
    trim, dark, rf = 'smooth_quartz', 'dark_prismarine', 'dark_prismarine'
    def wall(x0, y0, za, x1, y1, zb): T.mix(x0, y0, za, x1, y1, zb, stone, g, W)
    nave, H, aisle, AH = 14, 46, 24, 23; tz = z1 - 26
    # plinth and floor
    T.box(cx - 36, y, z0 - 6, cx + 36, y, z1 + 2, 'polished_andesite')
    for x in range(cx - 23, cx + 24):
        for z in range(z0, z1): T.set(x, y, z, 'polished_diorite' if (x // 2 + z // 2) % 2 else 'polished_deepslate' if abs(x - cx) > 3 else 'lapis_block' if abs(x - cx) == 3 else 'white_concrete')
    # aisles and nave walls
    for s in (-1, 1):
        a = cx + s * aisle; wall(min(a, a - s), y + 1, z0, max(a, a - s), y + AH, tz); n = cx + s * nave; wall(min(n, n + s), y + 1, z0, max(n, n + s), y + H, tz)
        for q in range(12):
            x = a + s - s * q; h = y + AH + 1 + q * 2 // 3
            for z in range(z0 - 1, tz + 1): T.set(x, h, z, rf + ('_slab[type=bottom]' if (q * 2) % 3 == 0 else '_slab[type=top]') if False else whole(rf)); T.set(x, h - 1, z, whole(rf)) if q % 3 else None
        T.box(min(a - s * 2, n + s * 2), y + 1, z0, max(a - s * 2, n + s * 2), y + AH - 1, tz, AIR)
        bays = list(range(z0 + 5, tz - 3, 9))
        for z in bays:
            lancet(T, a if s > 0 else a, y + 5, z, 2, 14, 'z', stained, trim); T.set(a - s, y + 5, z, AIR)
            for d in range(-2, 3):
                for q in range(0, arch_top(d, 2, 14) + 1): T.set(a - s, y + 5 + q, z + d, AIR)
            lancet(T, n, y + 27, z, 2, 15, 'z', stained, trim)
            for d in range(-2, 3):
                for q in range(0, arch_top(d, 2, 15) + 1): T.set(n + s, y + 27 + q, z + d, AIR)
            # the arcade between nave and aisle
            for d in range(-3, 4):
                for q in range(1, arch_top(d, 3, 17) + 1): T.set(n, y + q, z + d, AIR); T.set(n + s, y + q, z + d, AIR)
        for z in [q - 4 for q in bays] + [bays[-1] + 5]:
            # piers, pinnacles and flying buttresses
            b = a + s * 6; T.mix(min(b, b + s), y + 1, z - 1, max(b, b + s), y + AH + 7, z + 1, stone, g, W); T.mix(min(a + s, b), y + 1, z, max(a + s, b), y + AH - 5, z, stone, g, W)
            pinnacle(T, b, y + AH + 8, z, 9)
            for q in range(17):
                x = b - s * q; h = y + AH + 4 + int(17 * math.sin(q / 17 * math.pi / 2))
                T.set(x, h, z, trim); T.set(x, h - 1, z, trim); q % 2 == 0 and T.set(x, h + 1, z, 'quartz_slab')
            T.box(n - s, y + 1, z, n - s, y + H - 4, z, 'quartz_pillar[axis=y]'); T.set(n - s, y + 18, z, 'gold_block'); T.set(n - s * 2, y + 12, z, 'soul_lantern'); T.set(n - s * 2, y + 11, z, 'quartz_slab[type=top]')
        for z in range(z0, tz + 1): T.set(n, y + H, z, 'gold_block' if z % 9 == 4 else trim); T.set(n + s, y + H + 1, z, 'quartz_slab')
    T.box(cx - nave + 1, y + 1, z0, cx + nave - 1, y + H + 1, tz + 6, AIR)
    for z in [q - 4 for q in bays] + [bays[-1] + 5]:
        for d in range(-nave + 1, nave):
            top = y + H - 1 - int((abs(d) / nave) ** 2.2 * 12)
            T.set(cx + d, top, z, trim); T.set(cx + d, top + 1, z, trim)
        T.set(cx, y + H - 3, z, 'gold_block')
        for q in range(4, 17): T.set(cx, y + H - q, z, 'iron_chain[axis=y]')
        for a in range(-3, 4):
            for b in range(-3, 4):
                if 2.4 < math.hypot(a, b) < 3.6: T.set(cx + a, y + H - 17, z + b, 'gold_block'); (a + b) % 2 == 0 and T.set(cx + a, y + H - 16, z + b, 'white_candle[candles=4,lit=true]'); T.set(cx + a, y + H - 18, z + b, 'lantern[hanging=true]') if (a + b) % 2 else None
    # apse
    for q in range(1, H + 1):
        pass
    T.disc(cx, z0, nave + 1, y + 1, y + H, lambda x, yy, z: stone[int(g.integers(0, 3))] if z <= z0 else T.get(x, yy, z), nave - 1)
    for k in range(-3, 4):
        a = math.radians(-90 + k * 25); x, z = round(cx + math.cos(a) * nave), round(z0 + math.sin(a) * nave)
        for q in range(6, 38):
            for e in (-1, 0, 1):
                xx, zz = round(cx + math.cos(a + e * .07) * nave), round(z0 + math.sin(a + e * .07) * nave)
                if q < 36 - abs(e) * 2: T.set(xx, y + q, zz, stained(e, q))
    cone(T, cx, z0, nave + 2, y + H + 1, 22, rf)
    T.box(cx - 5, y + 1, z0 - 6, cx + 5, y + 1, z0 + 6, 'smooth_quartz'); T.box(cx - 4, y + 2, z0 - 6, cx + 4, y + 2, z0 + 3, 'smooth_quartz')
    # nave roof
    for q in range(17):
        for z in range(z0, tz + 1):
            for s in (-1, 1):
                x = cx + s * (nave + 2 - q)
                T.set(x, y + H + 1 + 2 * q, z, whole(rf)); T.set(x, y + H + 2 + 2 * q, z, f'{stairs(rf)}[facing={"west" if s > 0 else "east"},half=bottom]')
        if q in (3, 8): [T.set(cx + s * (nave + 3 - q), y + H + 1 + 2 * q, z, 'gold_block') for s in (-1, 1) for z in range(z0 + 4, tz, 9)]
    for z in range(z0, tz + 1, 3): T.set(cx, y + H + 36, z, 'gold_block' if z % 2 else 'quartz_slab')
    # the great tower over the door
    tw = 15; tc = z1 - 13
    def stage(half, y0, y1):
        for s in (-1, 1): wall(cx + s * half - (s > 0) * 2, y0, tc - half, cx + s * half + (s < 0) * 2, y1, tc + half); wall(cx - half, y0, tc + s * half - (s > 0) * 2, cx + half, y1, tc + s * half + (s < 0) * 2)
        T.box(cx - half + 3, y0, tc - half + 3, cx + half - 3, y1 - 1, tc + half - 3, AIR)
        T.box(cx - half - 1, y1, tc - half - 1, cx + half + 1, y1, tc + half + 1, trim); T.box(cx - half + 3, y1, tc - half + 3, cx + half - 3, y1, tc + half - 3, 'polished_diorite')
        for a in range(-half - 1, half + 2):
            if a % 2 == 0:
                for s in (-1, 1): T.set(cx + a, y1 + 1, tc + s * (half + 1), 'quartz_slab' if a % 4 else trim); T.set(cx + s * (half + 1), y1 + 1, tc + a, 'quartz_slab' if a % 4 else trim)
        for sx in (-1, 1):
            for sz in (-1, 1):
                x, z = cx + sx * half, tc + sz * half; T.mix(x - 1 + sx, y0, z - 1 + sz, x + 1 + sx, y1 + 2, z + 1 + sz, stone, g, W); pinnacle(T, x + sx, y1 + 3, z + sz, 13)
    y1, y2, y3, y4 = y + 62, y + 92, y + 114, y + 172
    stage(tw, y + 1, y1); stage(12, y1 + 1, y2); stage(9, y2 + 1, y3)
    # the front: a deep porch of arches, the rose above it, banners on both sides
    F = z1 + 2; wall(cx - 13, y + 1, F + 1, cx + 13, y + 25, F + 4)
    for q in range(14):
        for x in range(cx - 13 + q, cx + 14 - q): T.box(x, y + 26 + q, F + 1, x, y + 26 + q, F + 3, 'smooth_quartz' if x in (cx - 13 + q, cx + 13 - q) else 'calcite')
        for s in (-1, 1): T.set(cx + s * (13 - q), y + 27 + q, F + 4, 'gold_block' if q % 4 == 0 else 'quartz_slab')
    for d in range(-3, 4): T.set(cx + d, y + 30 + (3 - abs(d)) // 2, F + 4, 'gold_block')
    for d, half in enumerate((9, 9, 8, 7, 6, 5, 4)):
        z = F + 4 - d; high = 23 - d
        for a in range(-half - 1, half + 2):
            top = arch_top(min(abs(a), half), half, high)
            for q in range(1, top + 2):
                if abs(a) <= half and q <= top: T.set(cx + a, y + q, z, AIR)
                else: T.set(cx + a, y + q, z, ('gold_block' if q % 6 == 0 else 'smooth_quartz') if d % 2 else 'chiseled_quartz_block' if q % 6 == 0 else 'quartz_pillar[axis=y]' if abs(a) > half else 'smooth_quartz')
    for a in range(-4, 5):
        for q in range(1, arch_top(a, 4, 17) + 1):
            for z in list(range(F - 6, F - 2)) + list(range(tc - tw - 1, tc - tw + 4)): T.set(cx + a, y + q, z, AIR)
    for a in range(-4, 5): T.set(cx + a, y + arch_top(a, 4, 17), F - 2, 'light_blue_stained_glass') if abs(a) < 4 else None
    for x in range(cx - 12, cx + 13):
        for q in range(y + 30, y + 54):
            for z in range(F - 2, F): T.set(x, q, z, AIR) if math.hypot(x - cx, q - y - 42) < 10.6 else None
    rose(T, cx, y + 42, F, 11)
    for x in range(-12, 13):
        for q in range(-12, 13):
            if 11.4 < math.hypot(x, q) < 12.6: T.set(cx + x, y + 42 + q, F + 1, 'smooth_quartz' if (x + q) % 3 else 'gold_block')
    for k in range(-5, 6): lancet(T, cx + k * 2, y + 56, F, 0, 4, 'x', 'yellow_stained_glass') if k % 2 == 0 else T.box(cx + k * 2, y + 55, F + 1, cx + k * 2, y + 61, F + 1, 'quartz_pillar[axis=y]')
    for s in (-1, 1):
        hang(T, cx + s * 14, y + 52, F + 1, 'x', 3, 22, 'blue'); lancet(T, cx + s * tw, y + 34, tc, 2, 18, 'z', stained, trim); T.box(cx + s * tw - (s > 0) * 2, y + 34, tc - 2, cx + s * tw + (s < 0) * 2 - s, y + 50, tc + 2, AIR)
        for q in range(3): lancet(T, cx + s * tw, y + 8, tc - 8 + q * 8, 1, 10, 'z', stained, trim)
    for h in (y + 28, y + 54): 
        for a in range(-tw - 1, tw + 2):
            T.put(cx + a, h, F + 1, 'smooth_quartz_stairs[facing=north,half=top]'); T.put(cx - tw - 1, h, tc + a, 'smooth_quartz_stairs[facing=east,half=top]'); T.put(cx + tw + 1, h, tc + a, 'smooth_quartz_stairs[facing=west,half=top]')
    for s in (-1, 1): lancet(T, cx + s * 0 + s * 5, y1 + 6, tc + 12, 2, 17, 'x', stained, 'gold_block'); lancet(T, cx + s * 5, y1 + 6, tc - 12, 2, 17, 'x', stained, 'gold_block'); lancet(T, cx + s * 12, y1 + 6, tc - 5, 2, 17, 'z', stained, 'gold_block'); lancet(T, cx + s * 12, y1 + 6, tc + 5, 2, 17, 'z', stained, 'gold_block')
    for s in (-1, 1): lancet(T, cx, y2 + 4, tc + s * 9, 3, 14, 'x', 'yellow_stained_glass', 'gold_block'); lancet(T, cx + s * 9, y2 + 4, tc, 3, 14, 'z', 'yellow_stained_glass', 'gold_block')
    T.box(cx - 4, y2 + 3, tc - 4, cx + 4, y2 + 3, tc + 4, 'glowstone')
    spire(T, cx, tc, 9, y3 + 1, y4 - y3 - 1, rf, trim='gold_block')
    for q in range(6):
        for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)): T.set(cx + a * (q < 4), y4 - 2 + q, tc + b * (q < 4), 'sea_lantern' if q in (1, 2) else 'gold_block')
    ring3d(T, cx, y3 + 24, tc, 21, math.radians(22), .3, 1.0, ('waxed_oxidized_cut_copper', 'sea_lantern'))
    ring3d(T, cx, y3 + 24, tc, 16, math.radians(-34), 1.2, .8, ('gold_block', 'sea_lantern'))
    # round towers at the corners
    mats = ['polished_diorite', 'calcite', 'calcite', 'calcite', 'quartz_bricks', 'smooth_quartz']
    for s in (-1, 1):
        round_tower(T, cx + s * 30, z1 - 9, 8, y + 1, 78, mats, rng, rf, 34, step=9)
        round_tower(T, cx + s * 27, z0 + 1, 6, y + 1, 58, mats, rng, rf, 26, step=9)
    # altar
    T.disc(cx, z0 - 3, 4, y + 3, y + 3, 'gold_block'); T.set(cx, y + 4, z0 - 3, 'sea_lantern'); T.set(cx, y + 5, z0 - 3, 'amethyst_block'); T.set(cx, y + 6, z0 - 3, 'amethyst_cluster[facing=up]')
    for s in (-1, 1):
        for q in range(3): T.set(cx + s * (6 + q * 2), y + 1, z0 - 2 + q, 'quartz_pillar[axis=y]'); T.set(cx + s * (6 + q * 2), y + 2, z0 - 2 + q, 'white_candle[candles=4,lit=true]')
        for z in range(z0 + 14, tz - 4, 3): T.box(cx + min(s * 5, s * 10), y + 1, z, cx + max(s * 5, s * 10), y + 1, z, 'dark_oak_stairs[facing=south,half=bottom]')
    for z in range(z0 - 4, z1 - 2, 6):
        for q in (4, 12, 22, 34):
            for x in (-18, -8, 0, 8, 18): T.put(cx + x, y + q, z, 'light[level=13]') if abs(x) < 12 or q < 20 else None
    for h in (y1 + 8, y1 + 20, y2 + 10): [T.put(cx + p, h, tc + q, 'light[level=14]') for p in (-5, 5) for q in (-5, 5)]
    for z in range(z0 + 4, z1 + 2): T.set(cx, y + 1, z, 'blue_carpet'); T.set(cx - 1, y + 1, z, 'blue_carpet'); T.set(cx + 1, y + 1, z, 'blue_carpet')


def dome(T, cx, cz, r, y, m, rng, body=14, wall=('calcite', 'smooth_quartz', 'polished_diorite'), lamp_='gold_block', columns=16):
    """A round hall with columns and a dome."""
    ids = list(wall); T.disc(cx, cz, r + 3, y, y, 'polished_andesite'); T.disc(cx, cz, r, y + 1, y + body, AIR)
    T.disc(cx, cz, r, y + 1, y + body, lambda x, yy, z: rng.choice(ids), r - 1.3)
    T.disc(cx, cz, r - 1.3, y, y, lambda x, yy, z: 'polished_deepslate' if int(math.hypot(x - cx, z - cz)) % 5 == 0 else 'polished_diorite')
    for k in range(columns):
        a = k * 2 * math.pi / columns; x, z = round(cx + math.cos(a) * (r + 2.4)), round(cz + math.sin(a) * (r + 2.4)); T.box(x, y + 1, z, x, y + body - 1, z, 'quartz_pillar[axis=y]'); T.set(x, y + 1, z, 'chiseled_quartz_block')
        a += math.pi / columns; x, z = round(cx + math.cos(a) * (r - .3)), round(cz + math.sin(a) * (r - .3)); T.box(x, y + 4, z, x, y + body - 4, z, 'light_blue_stained_glass')
    T.disc(cx, cz, r + 3.4, y + body, y + body + 1, 'smooth_quartz', r - 2)
    full, st = whole(m), stairs(m); R = r + 1.5
    for q in range(int(R * .95) + 1):
        a = math.sqrt(max(0, 1 - (q / (R * .95)) ** 2)) * R; b = math.sqrt(max(0, 1 - ((q + 1) / (R * .95)) ** 2)) * R
        T.disc(cx, cz, a, y + body + 2 + q, y + body + 2 + q, full, b - 1.6)
        if q % 4 == 0 and a > 3: T.disc(cx, cz, a, y + body + 2 + q, y + body + 2 + q, lambda x, yy, z: 'gold_block' if abs(((math.degrees(math.atan2(z - cz, x - cx)) + 360) % 45) - 22.5) > 20 else T.get(x, yy, z), a - 1.2)
    top = y + body + 2 + int(R * .95)
    round_tower(T, cx, cz, 2.6, top, 6, ['smooth_quartz'], rng, m, 7, crown=False, windows=False, step=9); T.box(cx - 1, top + 1, cz - 1, cx + 1, top + 4, cz + 1, 'glowstone')
    for q in range(int(R * .6)): T.set(cx, top - 2 - q, cz, 'iron_chain[axis=y]')
    T.box(cx - 1, top - 3 - int(R * .6), cz - 1, cx + 1, top - 3 - int(R * .6), cz + 1, 'glowstone')


def bezier(p, q, r, n):
    for i in range(n + 1):
        t = i / n; yield (1 - t) ** 2 * p[0] + 2 * t * (1 - t) * q[0] + t * t * r[0], (1 - t) ** 2 * p[1] + 2 * t * (1 - t) * q[1] + t * t * r[1]


def breakwater(T, p, q, r, y, wide, rng):
    mats = ['stone_bricks', 'mossy_stone_bricks', 'stone_bricks', 'andesite', 'stone_bricks', 'polished_andesite']; pts = list(bezier(p, q, r, 260))
    for x, z in pts: T.disc(x, z, wide + 3.5, 42, 60, 'stone')
    for x, z in pts: T.disc(x, z, wide + 1.6, 61, y - 1, lambda a, b, c: weather(mats, a, b, c))
    for x, z in pts: T.disc(x, z, wide + .4, y, y, lambda a, b, c: rng.choice(mats[:1] * 4 + mats[3:]))
    for x, z in pts: T.disc(x, z, wide + 1.6, y + 1, y + 1, 'stone_brick_wall', wide + .3)
    for x, z in pts: T.disc(x, z, wide + .2, y + 1, y + 2, AIR)
    for i, (x, z) in enumerate(pts):
        if i % 20 == 10:
            for s in (-1, 1):
                a, b = pts[min(i + 1, 260)]; dx, dz = a - x, b - z; d = math.hypot(dx, dz) or 1; X, Z = round(x - dz / d * (wide + .8) * s), round(z + dx / d * (wide + .8) * s)
                T.box(X, y + 1, Z, X, y + 3, Z, 'polished_andesite'); T.set(X, y + 4, Z, 'lantern')


def lighthouse(T, x, z, y, rng):
    T.disc(x, z, 17, 44, y - 1, 'stone_bricks'); T.disc(x, z, 16, y, y, 'polished_andesite'); T.disc(x, z, 17, y + 1, y + 1, 'stone_brick_wall', 15.6)
    h = 78
    for q in range(1, h + 1):
        r = 10.5 - 4.6 * (q / h) ** .8; m = ['white_concrete', 'calcite'] if (q // 13) % 2 == 0 else ['blue_terracotta', 'blue_concrete']
        T.disc(x, z, r, y + q, y + q, lambda a, b, c: rng.choice(m), r - 1.7); T.disc(x, z, r - 1.7, y + q, y + q, 'spruce_planks' if q % 13 == 0 else AIR)
        if q % 13 == 7:
            for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)): T.set(round(x + a * (r - .3)), y + q, round(z + b * (r - .3)), 'yellow_stained_glass')
        T.set(x + 3, y + q, z, 'ladder[facing=west]') if q < h else None; T.set(x + 4, y + q, z, 'spruce_planks') if q < h else None
    for q in range(4): T.set(x, y + 1 + q, z + 10, AIR); T.set(x, y + 1 + q, z + 9, AIR); T.set(x + 1, y + 1 + q, z + 10, AIR); T.set(x + 1, y + 1 + q, z + 9, AIR)
    t = y + h; T.disc(x, z, 9, t + 1, t + 1, 'polished_andesite'); T.disc(x, z, 9.4, t + 2, t + 2, 'stone_brick_wall', 8.2)
    T.disc(x, z, 5, t + 2, t + 9, 'glass', 4); T.disc(x, z, 2.4, t + 2, t + 3, 'gold_block'); T.disc(x, z, 2, t + 4, t + 8, 'sea_lantern'); T.disc(x, z, 1, t + 4, t + 8, 'glowstone')
    for k in range(8):
        a = k * math.pi / 4; T.box(round(x + math.cos(a) * 5), t + 2, round(z + math.sin(a) * 5), round(x + math.cos(a) * 5), t + 9, round(z + math.sin(a) * 5), 'gold_block')
    T.disc(x, z, 7, t + 10, t + 10, 'polished_andesite'); cone(T, x, z, 6.5, t + 11, 11, 'dark_prismarine')


def statue(T, path, x, y, z, r, high, stones, rng):
    """A sculpted boss of old, cut in stone. path: points with shade made by shape.py."""
    q = np.load(path); P, shade = q['at'], q['shade']; k = high / q['high']
    p = P * k; ids = [T.id(s) for s in stones]; c, s = [(1, 0), (0, 1), (-1, 0), (0, -1)][r]
    X = np.round(x + p[:, 0] * c - p[:, 2] * s).astype(int); Z = np.round(z + p[:, 0] * s + p[:, 2] * c).astype(int); Y = np.round(y + p[:, 1]).astype(int)
    key = X.astype(np.int64) * 4000000 + Z * 2000 + Y; u, first, back = np.unique(key, return_index=True, return_inverse=True)
    mean = np.bincount(back.ravel(), shade) / np.bincount(back.ravel()); n = len(ids); lo = np.array([X.min(), Y.min(), Z.min()]) - 3; box = np.zeros((np.ptp(X) + 7, np.ptp(Y) + 7, np.ptp(Z) + 7), np.float32)
    ix, iy, iz = X[first] - lo[0], Y[first] - lo[1], Z[first] - lo[2]; box[ix, iy, iz] = 1
    for ax in range(3): box = sum(np.roll(box, d, ax) for d in (-2, -1, 0, 1, 2)) / 5
    deep = box[ix, iy, iz]; mean = np.clip(mean * 1.25 - .18 - (deep - np.median(deep)) * 1.6, 0, 1)
    pickd = np.clip((mean * n + np.random.default_rng(1).normal(0, .16, len(mean))).astype(int), 0, n - 1)
    X, Y, Z = X[first], Y[first], Z[first]; ok = (X >= 0) & (X < T.sx) & (Z >= 0) & (Z < T.sz) & (Y >= T.y0) & (Y < T.y1)
    T.v[X[ok], Z[ok], Y[ok] - T.y0] = np.array(ids, np.uint16)[pickd[ok]]