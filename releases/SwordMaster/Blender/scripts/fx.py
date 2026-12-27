"""Energy blade, crystals, rocks, spatial shards and slash meshes.

FX meshes carry a point attribute 'param' (three floats). The runtime shaders read it instead of a UV map.
"""
from forge import *
import bmesh, random

def with_param(ob, values):
    a = ob.data.attributes.new('param', 'FLOAT_VECTOR', 'POINT')
    a.data.foreach_set('vector', np.asarray(values, float).ravel()); return ob

def aura_blade(col):
    """Unit length along +Y. Not a scaled sword: a hull, a separate core and three counter-twisted currents."""
    def profile(s, k):
        body = (1 - .30 * s) * math.sqrt(max(0, 1 - max(0, (s - .80) / .20) ** 1.8))
        return k * body * (1 + .16 * math.exp(-(s / .05) ** 2)) + .0006
    def hull(kx, kz, n, segs, layer, mat, wave=0.):
        rings = []; prm = []
        for s in np.linspace(0, 1, n):
            w, h = profile(s, kx), profile(s, kz); r = []
            for j in range(segs):
                a = 2 * math.pi * j / segs; c, d = math.cos(a), math.sin(a)
                # diamond section with razor edges, softened toward the flats
                m = (abs(c) ** 1.25 + abs(d) ** 1.25) ** (-1 / 1.25)
                ripple = 1 + wave * math.sin(s * 40 + 3 * a) * (1 - s)
                r.append((w * c * m * ripple, s, h * d * m)); prm.append((s, j / segs, layer))
            rings.append(r)
        return loft(rings, mat), prm
    outer, a = hull(.034, .0110, 90, 28, 0, 'energy', .05)
    core, b = hull(.0135, .0048, 70, 16, 1, 'energycore')
    part = group(outer, core); prm = a + b
    for q in range(3):
        rings = []; n = 170
        for i in range(n):
            s = .01 + .93 * i / (n - 1); t = s * (5.5 + q) * 2 * math.pi * (1 if q % 2 else -1) + q * 2.1
            R = profile(s, .047 + .006 * q); d = np.array([math.cos(t), 0, .55 * math.sin(t)])
            wdt = .0095 * (1 - s) ** .5 + .001; c = R * d + (0, s, 0)
            tang = np.array([0, 1, 0]); side = np.cross(d, tang)
            rings.append([c + tang * wdt, c + side * wdt * .16, c - tang * wdt, c - side * wdt * .16])
            prm += [(s, e / 4, 2 + q) for e in range(4)]
        part.add(loft(rings, 'energy'))
    return with_param(make_object('aura_blade', part, col, 60, sm_group='aura_blade'), prm)

def crystals(col):
    for i, (n, r, h) in enumerate(((6, .34, 1.0), (5, .26, 1.0), (7, .42, .8), (4, .30, 1.0))):
        make_object('crystal_%d' % i, gem((0, 0, 0), (0, 0, 1), r, h, 'crystal', None, n, h * (.45 + .15 * i)), col, 0, sm_group='crystal_%d' % i)

def rocks(col, count=15):
    for i in range(count):
        rnd = random.Random(911 + i * 17); bm = bmesh.new()
        bmesh.ops.create_icosphere(bm, subdivisions=3, radius=1)
        stretch = [rnd.uniform(.62, 1.15) for _ in range(3)]
        cuts = [(unit([rnd.gauss(0, 1) for _ in range(3)]), rnd.uniform(.42, .86)) for _ in range(rnd.randint(7, 13))]
        for v in bm.verts:
            p = np.array(v.co)
            for n, d in cuts:            # chisel the ball with random planes
                e = p @ n - d
                if e > 0: p -= n * e * .97
            p += unit(p) * .035 * math.sin(p[0] * 9 + i) * math.sin(p[1] * 11 + 2 * i) * math.sin(p[2] * 8)
            v.co = p * stretch
        me = bpy.data.meshes.new('rock_%02d' % i); bm.to_mesh(me); bm.free()
        me.materials.append(material('rock')); ob = bpy.data.objects.new('rock_%02d' % i, me); col.objects.link(ob)
        me.polygons.foreach_set('use_smooth', [True] * len(me.polygons)); me.set_sharp_from_angle(angle=math.radians(17))
        ob['sm_group'] = 'rock_%02d' % i; ob.location = (i % 5 * 3, 0, -(i // 5) * 3); ob['sm_local'] = 1

def shards(col, count=6):
    """Broken space: flat, faceted, glass-like splinters."""
    for i in range(count):
        rnd = random.Random(70 + i); n = rnd.randint(4, 6); a0 = rnd.random() * 6
        pts = [(rnd.uniform(.35, 1.0) * math.cos(a0 + j * 2 * math.pi / n), rnd.uniform(.5, 1.35) * math.sin(a0 + j * 2 * math.pi / n)) for j in range(n)]
        c = (rnd.uniform(-.12, .12), rnd.uniform(-.12, .12)); th = .05 + .03 * rnd.random()
        V = [(x, y, 0) for x, y in pts] + [(c[0] + x * .55, c[1] + y * .55, th) for x, y in pts] + [(c[0] + x * .6, c[1] + y * .6, -th * .7) for x, y in pts]
        F = []
        for j in range(n):
            k = (j + 1) % n; F += [(j, k, n + k, n + j), (k, j, 2 * n + j, 2 * n + k)]
        F += [tuple(range(n, 2 * n)), tuple(range(2 * n, 3 * n))[::-1]]
        ob = make_object('shard_%d' % i, Part(V, F, 'crystal'), col, 0, sm_group='shard_%d' % i, sm_local=1); ob.location = (i * 3, 0, -9)

def slashes(col):
    """Crescent for thrown sword light, and the flat fan that marks the world cut."""
    n, m = 120, 10; rings = []; prm = []
    for i in range(n + 1):
        u = i / n; a = (u - .5) * math.radians(196); w = .30 * math.sin(math.pi * u) ** .85 + .002; r = []
        for j in range(m):
            t = 2 * math.pi * j / m; k = math.cos(t); rad = 1 - w * (.5 - .5 * k)
            lens = .030 * math.sin(t) * math.sin(math.pi * u)
            r.append((rad * math.sin(a), -rad * math.cos(a), lens)); prm.append((u, .5 + .5 * k, math.sin(t)))
        rings.append(r)
    with_param(make_object('crescent', loft(rings, 'energy'), col, 60, sm_group='crescent'), prm)
    V = []; F = []; prm = []; nu, nv = 96, 40
    for i in range(nu + 1):
        a = (i / nu - .5) * math.radians(150)
        for j in range(nv + 1):
            r = .006 + .994 * (j / nv) ** 1.7; V.append((r * math.sin(a), -r * math.cos(a), 0)); prm.append((i / nu, j / nv, r))
    for i in range(nu):
        for j in range(nv):
            q = i * (nv + 1) + j; F.append((q, q + nv + 1, q + nv + 2, q + 1))
    with_param(make_object('cut_fan', Part(V, F, 'energy'), col, 0, sm_group='cut_fan'), prm)
