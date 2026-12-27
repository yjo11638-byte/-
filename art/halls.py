"""Boss courts big enough for giants. Rewrites structure files in place.

    python halls.py <data/aetherfall folder>

keep, spire, citadel : a round court of 33 blocks is hung on the old building by a jigsaw,
                       the lair marker moves out of the small room into its middle
castle               : the middle yard becomes the king's court
jungle               : the floor of the empty hall above is opened, the throne room is 24 high
"""
import gzip, json, math, os, random, struct, sys

ROOT = sys.argv[1]
VERSION = 4903


# ---- the file format, every value keeps its type as (type, value) ----
def read(path):
    d = gzip.open(path, 'rb').read(); p = [0]
    def num(f):
        v = struct.unpack_from('>' + f, d, p[0])[0]; p[0] += struct.calcsize('>' + f); return v
    def text():
        n = num('H'); v = d[p[0]:p[0] + n].decode('utf-8'); p[0] += n; return v
    def val(t):
        if t in (1, 2, 3, 4, 5, 6): return t, num('bhiqfd'[t - 1])
        if t == 7: n = num('i'); v = d[p[0]:p[0] + n]; p[0] += n; return t, v
        if t == 8: return t, text()
        if t == 9:
            k = num('b'); return t, [val(k) for _ in range(num('i'))]
        if t == 10:
            o = {}
            while True:
                k = num('b')
                if k == 0: return t, o
                n = text(); o[n] = val(k)
        n = num('i'); f = 'i' if t == 11 else 'q'; v = struct.unpack_from('>%d%s' % (n, f), d, p[0]); p[0] += n * (4 if t == 11 else 8); return t, v
    num('b'); text(); return val(10)


def write(path, tag):
    out = bytearray()
    def text(v): b = v.encode('utf-8'); out.extend(struct.pack('>H', len(b)) + b)
    def put(t, v):
        if t in (1, 2, 3, 4, 5, 6): out.extend(struct.pack('>' + 'bhiqfd'[t - 1], v))
        elif t == 7: out.extend(struct.pack('>i', len(v)) + v)
        elif t == 8: text(v)
        elif t == 9:
            out.extend(struct.pack('>bi', v[0][0] if v else 0, len(v)))
            for k, w in v: put(k, w)
        elif t == 10:
            for n, (k, w) in v.items(): out.extend(struct.pack('>b', k)); text(n); put(k, w)
            out.append(0)
        else: out.extend(struct.pack('>i', len(v)) + struct.pack('>%d%s' % (len(v), 'i' if t == 11 else 'q'), *v))
    out.append(10); text(''); put(*tag)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'wb') as f:
        with gzip.GzipFile(filename='', mode='wb', fileobj=f, mtime=0) as g: g.write(bytes(out))


S = lambda v: (8, v)
def wrap(v):
    if isinstance(v, tuple): return v
    if isinstance(v, str): return S(v)
    if isinstance(v, bool): return 1, int(v)
    if isinstance(v, int): return 3, v
    if isinstance(v, float): return 6, v
    if isinstance(v, dict): return 10, {k: wrap(w) for k, w in v.items()}
    return 9, [wrap(w) for w in v]


class Piece:
    """Blocks by place. A state is 'name' or 'name[key=value,...]'."""
    def __init__(self, size):
        self.size, self.grid, self.mobs = size, {}, []

    @staticmethod
    def load(name):
        t = read(os.path.join(ROOT, 'structure', name + '.nbt'))[1]; me = Piece([v for _, v in t['size'][1]])
        pal = []
        for _, b in t['palette'][1]:
            q = b.get('Properties'); pal.append(b['Name'][1] + ('[' + ','.join(f'{k}={v[1]}' for k, v in q[1].items()) + ']' if q and q[1] else ''))
        for _, b in t['blocks'][1]: me.grid[tuple(v for _, v in b['pos'][1])] = (pal[b['state'][1]], b.get('nbt'))
        me.mobs = [e for _, e in t.get('entities', (9, []))[1]]
        return me

    def save(self, name):
        pal, blocks = {}, []
        for pos in sorted(self.grid, key=lambda q: (q[1], q[2], q[0])):
            state, extra = self.grid[pos]; k = pal.setdefault(state, len(pal))
            b = {'pos': wrap(list(pos)), 'state': (3, k)}
            if extra: b['nbt'] = extra
            blocks.append((10, b))
        def entry(state):
            n, _, q = state.partition('['); o = {'Name': S(n if ':' in n else 'minecraft:' + n)}
            if q: o['Properties'] = (10, {k: S(v) for k, v in (w.split('=') for w in q[:-1].split(','))})
            return 10, o
        write(os.path.join(ROOT, 'structure', name + '.nbt'), (10, {'size': wrap(list(self.size)), 'palette': (9, [entry(q) for q in pal]), 'blocks': (9, blocks), 'entities': (9, [(10, e) for e in self.mobs]), 'DataVersion': (3, VERSION)}))

    def put(self, x, y, z, state, extra=None):
        if 0 <= x < self.size[0] and 0 <= y < self.size[1] and 0 <= z < self.size[2]: self.grid[(x, y, z)] = (state, extra)

    def jigsaw(self, pos, turn, pool, name, target, final):
        self.grid[pos] = ('minecraft:jigsaw[orientation=%s]' % turn, wrap({'id': 'minecraft:jigsaw', 'joint': 'aligned', 'name': name, 'target': target, 'pool': pool, 'final_state': final, 'selection_priority': 10, 'placement_priority': 10}))

    def chest(self, x, y, z, facing, loot):
        self.put(x, y, z, f'minecraft:chest[facing={facing},type=single,waterlogged=false]', wrap({'id': 'minecraft:chest', 'LootTable': loot}))

    def marker(self, x, y, z, *tags):
        self.mobs.append({'pos': wrap([float(x), float(y), float(z)]), 'blockPos': wrap([int(x), int(y), int(z)]), 'nbt': wrap({'id': 'minecraft:marker', 'Tags': list(tags), 'Pos': [float(x), float(y), float(z)]})})

    def tags(self, e): return [v for _, v in e['nbt'][1].get('Tags', (9, []))[1]]
    def lair(self):
        """Takes the lair marker out and returns its place."""
        for e in self.mobs:
            if 'afLair' in self.tags(e): self.mobs.remove(e); return [v for _, v in e['pos'][1]]


AIR = 'minecraft:cave_air'

# floor, floor2 = the two stones, dark = rings and rays, heart = the middle, post / cap = pillars, wall = stubs, fire = light on a post
LOOK = {
    'keep': dict(floor=('cobblestone', 'stone_bricks', 'coarse_dirt'), dark='polished_andesite', heart='magma_block', post='stripped_dark_oak_log[axis=y]', foot='stone_bricks', cap='dark_oak_log[axis=y]', beam='stripped_dark_oak_log', wall='cobblestone', fire='campfire[lit=true,signal_fire=false,waterlogged=false,facing=north]', stand='stone_bricks', bone=True, height=16),
    'spire': dict(floor=('smooth_quartz', 'deepslate_tiles', 'smooth_quartz'), dark='deepslate_tiles', heart='amethyst_block', post='quartz_pillar[axis=y]', foot='chiseled_deepslate', cap='amethyst_block', beam='quartz_pillar', wall='deepslate_tiles', fire='sea_lantern', stand='quartz_pillar[axis=y]', height=11),
    'citadel': dict(floor=('warped_planks', 'dark_prismarine', 'warped_nylium'), dark='dark_prismarine', heart='crying_obsidian', post='warped_stem[axis=y]', foot='chiseled_polished_blackstone', cap='shroomlight', beam='stripped_warped_stem', wall='dark_prismarine', fire='shroomlight', stand='dark_prismarine', height=11),
    'castle': dict(floor=('stone_bricks', 'deepslate_bricks', 'gravel'), dark='polished_deepslate', heart='gold_block', post='deepslate_bricks', foot='polished_deepslate', cap='chiseled_deepslate', beam='deepslate_bricks', wall='stone_bricks', fire='soul_campfire[lit=true,signal_fire=false,waterlogged=false,facing=north]', stand='polished_deepslate', height=16),
}


def ground(p, cx, cz, R, look, rnd, only=None):
    """A round paved floor: rings, eight rays and a heart, worn at the edge."""
    q = LOOK[look]
    for x in range(p.size[0]):
        for z in range(p.size[2]):
            dx, dz = x - cx, z - cz; r = math.hypot(dx, dz)
            if r > R + .3: continue
            a = (math.degrees(math.atan2(dz, dx)) + 360) % 45; ray = min(a, 45 - a) * math.pi / 180 * r
            if r < 1.6: s = q['heart']
            elif r < 3.1 or abs(r - .62 * R) < .55 or abs(r - R) < .9: s = q['dark']
            elif ray < .62 and r < .62 * R: s = q['dark']
            else: s = q['floor'][0 if r < .62 * R else 1]
            if r > .5 * R and rnd.random() < .10 + .25 * (r / R) ** 4: s = q['floor'][2]
            if s == 'magma_block' and rnd.random() < .3: s = q['dark']
            p.put(x, 0, z, 'minecraft:' + s)


def ring(p, cx, cz, R, look, rnd, gates=4, top=None):
    """Pillars around the floor, some broken, some still joined by a beam; low ruined wall between them; fires inside."""
    q = LOOK[look]; H = top or q['height'] - 1; n = 16; spots = []
    for k in range(n):
        a = 2 * math.pi * (k + .5) / n; spots.append((round(cx + R * math.cos(a)), round(cz + R * math.sin(a)), a))
    tall = [H - 1 if k % 4 in (0, 3) else rnd.randint(3, max(4, H // 2)) for k in range(n)]
    for k, (x, z, a) in enumerate(spots):
        h = tall[k]
        for y in range(1, h + 1): p.put(x, y, z, 'minecraft:' + (q['foot'] if y == 1 else q['cap'] if y == h and h == H - 1 else q['post']))
    # four gates stand between pillars 15/0, 3/4, 7/8 and 11/12; the beams run over them
    for k in range(3, n, 4):
        (x0, z0, _), (x1, z1, _) = spots[k], spots[(k + 1) % n]
        m = max(abs(x1 - x0), abs(z1 - z0)); axis = 'x' if abs(x1 - x0) >= abs(z1 - z0) else 'z'
        for i in range(m + 1):
            p.put(round(x0 + (x1 - x0) * i / m), H, round(z0 + (z1 - z0) * i / m), 'minecraft:' + q['beam'] + ('' if 'bricks' in q['beam'] else f'[axis={axis}]'))
    for k in range(n):
        if k % 4 == 3: continue
        (x0, z0, _), (x1, z1, _) = spots[k], spots[(k + 1) % n]; m = max(abs(x1 - x0), abs(z1 - z0))
        for i in range(1, m):
            for y in range(1, 1 + rnd.choice((0, 1, 1, 2, 3))): p.put(round(x0 + (x1 - x0) * i / m), y, round(z0 + (z1 - z0) * i / m), 'minecraft:' + q['wall'])
    for k in range(8):
        a = 2 * math.pi * (k + .5) / 8; x, z = round(cx + (R - 2.4) * math.cos(a)), round(cz + (R - 2.4) * math.sin(a))
        p.put(x, 1, z, 'minecraft:' + q['stand']); p.put(x, 2, z, 'minecraft:' + q['fire'])


def court(name, old, seat, turn, edge):
    """seat = where the jigsaw sits in the old piece and which way it looks."""
    q = LOOK[name]; rnd = random.Random(name); H = q['height']; p = Piece([33, H, 33]); c = 16; R = 15
    for x in range(33):
        for z in range(33):
            if math.hypot(x - c, z - c) <= 16.4:
                for y in range(1, H): p.put(x, y, z, AIR)
    ground(p, c, c, R + .6, name, rnd); ring(p, c, c, R - .4, name, rnd)
    for x in (c - 1, c, c + 1):
        for z in (30, 31, 32): p.put(x, 0, z, 'minecraft:' + q['dark'])
    if q.get('bone'):  # what the butcher left behind
        for _ in range(9):
            a, r = rnd.random() * 2 * math.pi, rnd.uniform(11.2, 12.6); x, z = round(c + r * math.cos(a)), round(c + r * math.sin(a))
            if p.grid.get((x, 1, z), (AIR,))[0] == AIR: p.put(x, 1, z, 'minecraft:bone_block[axis=%s]' % rnd.choice('xyz'))
    p.jigsaw((c, 0, 32), 'south_up', 'minecraft:empty', f'aetherfall:{name}_court', 'minecraft:empty', 'minecraft:' + q['dark'])
    p.marker(c + .5, 1, c + .5, 'afWorld', 'afLair', 'af_' + name); p.save(f'{name}/court')
    for f in old:
        o = Piece.load(f'{name}/{f}'); o.lair()
        o.jigsaw(seat, turn, f'aetherfall:{name}/court', 'minecraft:empty', f'aetherfall:{name}_court', 'minecraft:' + q['dark']); o.save(f'{name}/{f}')
    pool = {'fallback': 'minecraft:empty', 'elements': [{'weight': 1, 'element': {'element_type': 'minecraft:legacy_single_pool_element', 'location': f'aetherfall:{name}/court', 'processors': f'aetherfall:{name}', 'projection': 'rigid'}}]}
    with open(os.path.join(ROOT, 'worldgen', 'template_pool', name, 'court.json'), 'w', encoding='utf-8', newline='\n') as f: json.dump(pool, f, indent=2); f.write('\n')


def castle():
    old = Piece.load('castle/center_tower'); rnd = random.Random('castle'); p = Piece([27, 16, 27]); c = 13; R = 12.4
    for pos, b in old.grid.items():
        if pos[1] == 0: p.grid[pos] = b
    for x in range(27):
        for z in range(27):
            for y in range(1, 16): p.put(x, y, z, AIR)
    keep = {pos: b for pos, b in p.grid.items() if 'jigsaw' in b[0]}
    ground(p, c, c, R, 'castle', rnd); ring(p, c, c, R - .3, 'castle', rnd, top=12); p.grid.update(keep)
    for x, z, f in ((2, 2, 'south'), (24, 2, 'south'), (2, 24, 'north'), (24, 24, 'north')):
        p.chest(x, 1, z, f, 'aetherfall:chests/castle'); p.marker(x + (1.5 if x < 13 else -.5), 1, z + (1.5 if z < 13 else -.5), 'afWorld', 'afMob', 'af_castle')
        for i, j, h in ((-1, -1, 3), (0, -1, 2), (-1, 0, 2), (1, -1, 1), (-1, 1, 1)):
            for y in range(1, h + 1): p.put(x + i if x < 13 else x - i, y, z + j if z < 13 else z - j, 'minecraft:stone_bricks')
    p.marker(c + .5, 1, c + .5, 'afWorld', 'afLair', 'af_castle'); p.save('castle/center_court')
    f = os.path.join(ROOT, 'worldgen', 'template_pool', 'castle', 'start_pool.json'); j = json.load(open(f, encoding='utf-8')); e = j['elements'][0]; e['weight'] = 1; e['element']['location'] = 'aetherfall:castle/center_court'; j['elements'] = [e]
    with open(f, 'w', encoding='utf-8', newline='\n') as g: json.dump(j, g, indent=2); g.write('\n')


def jungle():
    p = Piece.load('jungle/t_1_1'); cx, cz = 14.5, 14.5; gone = 0
    for (x, y, z), (s, extra) in list(p.grid.items()):
        r = math.hypot(x + .5 - cx - .5, z + .5 - cz)
        if 21 <= y <= 26 and r < 8.7 and 'air' not in s:
            if extra: p.put(x, 13, z, s, extra) if 'chest' in s else None
            p.grid[(x, y, z)] = (AIR, None); gone += 1
        elif y == 21 and 8.7 <= r < 9.9 and 'air' not in s: p.grid[(x, y, z)] = ('minecraft:chiseled_stone_bricks', None)
    for e in p.mobs:  # whoever stood on the upper floor now stands on the lower one
        x, y, z = [v for _, v in e['pos'][1]]
        if y >= 21 and math.hypot(x - cx, z - cz) < 9: e['pos'] = wrap([x, 13., z]); e['blockPos'] = wrap([int(x), 13, int(z)])
    p.save('jungle/t_1_1'); print('jungle: opened', gone, 'blocks')


court('keep', ('piglin_manor_1', 'piglin_manor_2'), (0, 0, 11), 'west_up', 0)
court('spire', ('citadel_base',), (7, 0, 0), 'north_up', 0)
court('citadel', ('citadel_base',), (7, 0, 0), 'north_up', 0)
castle()
if '--jungle' in sys.argv: jungle()
print('done')