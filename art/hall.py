"""blender -b --factory-startup -P art/hall.py -- <folder with the boss .blend files> <out.blend or -> [shot=<folder>] [only=a+b] [views=+전신+얼굴] [size=1280x800]
Every boss on a stage of its own and all of them side by side, at their real size in blocks, with a player for scale."""
import bpy, math, os, sys
from mathutils import Vector as V, Matrix
FROM, TO, *more = sys.argv[sys.argv.index('--') + 1:]
OPT = dict(q.split('=', 1) for q in more)
SHOT, ONLY = OPT.get('shot'), [q for q in OPT.get('only', '').split('+') if q]
ROWS = (
    (0.0, 0.0, (('neria', '균열의 사냥꾼 네리아', 6.8), ('kaan', '밀림의 수호자 카안', 7.6), ('valgar', '강철맹세 발가르', 7.6), ('sentinel', '타락한 파수꾼', 8.6), ('hakuren', '벚꽃 검귀 하쿠렌', 7.4), ('seraphine', '별을 잃은 세라핀', 7.2))),
    (17.0, 13.0, (('stag_lord', '별의 수호령 엘드린', 8.8), ('morgas', '망각의 군주 모르가스', 8.6), ('aldric', '망국의 왕 알드릭', 8.6), ('malakai', '검은 주교 말라카이', 8.8), ('iskaria', '얼음 여왕 이스카리아', 8.6), ('setra', '태양왕 세트라', 9.0))),
    (36.0, 30.5, (('prism_lord', '수정 심장 프리즈마', 8.8), ('bron', '투신 브론', 9.4), ('ignis', '재앙의 군주 이그니스', 10.2), ('fallen_lord', '추락한 하늘 아스테리온', 13.0), ('tyrant_lord', '용암 폭군 바르칸', 10.6), ('empress_lord', '달서리 여제 셀레네', 9.8), ('eye_lord', '심연의 눈 오르보스', 9.0))),
)
TURN = {'neria': -17, 'kaan': -17, 'stag_lord': -40}                                     # from which side it looks best, all others from their open left
# close-ups: distance, and the height of the face where there is no head bone (both in heights of the boss)
FACE = {'prism_lord': (.80, .945), 'eye_lord': (1.25, None), 'kaan': (.80, None), 'stag_lord': (.86, None), 'neria': (.66, None), 'tyrant_lord': (.72, None)}
# light of each stage: accent, haze behind, what stands around, floor
THEME = {
    'sentinel': ('#3fd0b0', '#2c4640', 'columns rocks arches', 'stone'), 'valgar': ('#ff6a30', '#5a2616', 'swords rocks', 'stone'),
    'seraphine': ('#7aa0ff', '#22346e', 'columns arches', 'stone'), 'morgas': ('#3effc8', '#12443e', 'graves candles arches', 'water'),
    'neria': ('#a070ff', '#3a2a66', 'trees', 'stone'), 'aldric': ('#ffb050', '#5c3a1a', 'arches swords', 'stone'),
    'setra': ('#ffc050', '#6e4818', 'columns rocks', 'stone'), 'iskaria': ('#70d0ff', '#235078', 'ice', 'water'),
    'kaan': ('#70ff90', '#1d4c2c', 'trees rocks', 'stone'), 'malakai': ('#b070ff', '#3a1a58', 'arches candles', 'stone'),
    'bron': ('#ff9040', '#5c3216', 'swords rocks columns', 'stone'), 'hakuren': ('#ff5080', '#581a2c', 'trees swords', 'water'),
    'ignis': ('#ff5a10', '#641d08', 'rocks swords', 'lava'), 'stag_lord': ('#60d0ff', '#1d405c', 'trees', 'water'),
    'prism_lord': ('#b080ff', '#402870', 'crystal', 'water'), 'tyrant_lord': ('#ff5008', '#5e1a06', 'basalt rocks', 'lava'),
    'eye_lord': ('#30ffd8', '#0f4c46', 'columns rocks', 'water'), 'empress_lord': ('#a0b8ff', '#2a366c', 'arches ice', 'water'),
    'fallen_lord': ('#ffc860', '#4e3c1c', 'arches swords columns', 'stone'),
}
bpy.ops.wm.read_factory_settings(use_empty=True)
sc = bpy.context.scene
font = bpy.data.fonts.load(r'C:\Windows\Fonts\malgunbd.ttf')


def plain(name, color, rough=.7, metal=0, glow=0):
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    b = m.node_tree.nodes['Principled BSDF']
    b.inputs['Base Color'].default_value = (*color, 1)
    b.inputs['Roughness'].default_value, b.inputs['Metallic'].default_value = rough, metal
    if glow:
        b.inputs['Emission Color'].default_value = (*color, 1)
        b.inputs['Emission Strength'].default_value = glow
    return m


def cube(col, name, lo, hi, mat):
    me = bpy.data.meshes.new(name)
    a, b = V(lo), V(hi)
    p = [(x, y, z) for z in (a.z, b.z) for y in (a.y, b.y) for x in (a.x, b.x)]
    me.from_pydata(p, [], [(0, 2, 3, 1), (4, 5, 7, 6), (0, 1, 5, 4), (2, 6, 7, 3), (0, 4, 6, 2), (1, 3, 7, 5)])
    me.materials.append(mat)
    o = bpy.data.objects.new(name, me)
    col.objects.link(o)
    return o


def words(col, text, at, size, mat):
    c = bpy.data.curves.new(text, 'FONT')
    c.body, c.font, c.size, c.align_x, c.extrude = text, font, size, 'CENTER', .012
    c.materials.append(mat)
    o = bpy.data.objects.new(text, c)
    o.location, o.rotation_euler = at, (math.radians(90), 0, 0)
    col.objects.link(o)


import random


def hexa(h):
    c = [int(h[i:i + 2], 16) / 255 for i in (1, 3, 5)]
    return tuple(q / 12.92 if q <= .04045 else ((q + .055) / 1.055) ** 2.4 for q in c)


def poly(col, name, verts, faces, mat, at=(0, 0, 0), smooth=False):
    me = bpy.data.meshes.new(name)
    me.from_pydata([tuple(v) for v in verts], [], faces)
    me.materials.append(mat)
    if smooth:
        me.polygons.foreach_set('use_smooth', [True] * len(me.polygons))
    o = bpy.data.objects.new(name, me)
    o.location = at
    col.objects.link(o)
    return o


def shaft(vs, fs, a, b, r0, r1, n=6, spin=0):
    """A prism or a spike between two points, added to a growing mesh."""
    a, b = V(a), V(b)
    d = (b - a).normalized()
    x = d.orthogonal().normalized()
    y = d.cross(x)
    k = len(vs)
    for p, r in ((a, r0), (b, r1)):
        for i in range(n):
            t = math.tau * i / n + spin
            vs.append(p + x * math.cos(t) * r + y * math.sin(t) * r)
    fs += [(k + i, k + (i + 1) % n, k + n + (i + 1) % n, k + n + i) for i in range(n)] + [tuple(range(k + n - 1, k - 1, -1)), tuple(range(k + n, k + 2 * n))]


def lines(col, name, runs, mat, at, bevel=1.0, sides=3):
    """Polylines with a radius per point: trees and arches."""
    c = bpy.data.curves.new(name, 'CURVE')
    c.dimensions, c.bevel_depth, c.bevel_resolution, c.use_fill_caps = '3D', bevel, sides, True
    for run in runs:
        sp = c.splines.new('POLY')
        sp.points.add(len(run) - 1)
        for p, (q, r) in zip(sp.points, run):
            p.co, p.radius = (*q, 1), r
    c.materials.append(mat)
    o = bpy.data.objects.new(name, c)
    o.location = at
    col.objects.link(o)
    return o


FLOORS = {}


def floor_mat(kind, accent):
    key = kind + accent
    if key in FLOORS:
        return FLOORS[key]
    m = bpy.data.materials.new('바닥 ' + kind)
    m.use_nodes = True
    t = m.node_tree
    b = t.nodes['Principled BSDF']
    N = lambda q, **kw: (lambda n: [setattr(n, a, v) for a, v in kw.items()] and n or n)(t.nodes.new('ShaderNode' + q))
    co = N('TexCoord')
    noise, crack = N('TexNoise'), N('TexVoronoi', feature='DISTANCE_TO_EDGE')
    noise.inputs['Scale'].default_value, noise.inputs['Detail'].default_value = .9, 9
    crack.inputs['Scale'].default_value = .42
    warp = N('VectorMath', operation='MULTIPLY_ADD')
    warp.inputs[1].default_value = (1.6, 1.6, 1.6)
    t.links.new(co.outputs['Object'], noise.inputs['Vector'])
    t.links.new(noise.outputs['Color'], warp.inputs[0])
    t.links.new(co.outputs['Object'], warp.inputs[2])
    t.links.new(warp.outputs[0], crack.inputs['Vector'])
    ramp = N('ValToRGB')
    ramp.color_ramp.elements[0].color, ramp.color_ramp.elements[1].color = (.002, .002, .0024, 1), (.018, .0175, .017, 1)
    ramp.color_ramp.elements[0].position, ramp.color_ramp.elements[1].position = .30, .78
    t.links.new(noise.outputs[0], ramp.inputs[0])
    t.links.new(ramp.outputs[0], b.inputs['Base Color'])
    line = N('MapRange')
    line.inputs['From Max'].default_value = .045
    t.links.new(crack.outputs[0], line.inputs[0])
    add = N('Math', operation='MULTIPLY_ADD')
    add.inputs[1].default_value = .55 if kind != 'water' else .0
    t.links.new(line.outputs[0], add.inputs[0])
    t.links.new(noise.outputs[0], add.inputs[2])
    bump = N('Bump')
    bump.inputs['Distance'].default_value = .22 if kind != 'water' else .05
    t.links.new(add.outputs[0], bump.inputs['Height'])
    t.links.new(bump.outputs[0], b.inputs['Normal'])
    b.inputs['Roughness'].default_value = {'water': .34, 'stone': .62, 'lava': .8}[kind]
    b.inputs['Specular IOR Level'].default_value = .22
    if kind == 'lava':
        hot = N('MapRange')
        hot.inputs['From Max'].default_value, hot.inputs['To Min'].default_value, hot.inputs['To Max'].default_value = .055, 1, 0
        t.links.new(crack.outputs[0], hot.inputs[0])
        sq = N('Math', operation='POWER')
        sq.inputs[1].default_value = 2.2
        t.links.new(hot.outputs[0], sq.inputs[0])
        st = N('Math', operation='MULTIPLY')
        st.inputs[1].default_value = 3.2
        t.links.new(sq.outputs[0], st.inputs[0])
        b.inputs['Emission Color'].default_value = (*hexa(accent), 1)
        t.links.new(st.outputs[0], b.inputs['Emission Strength'])
    FLOORS[key] = m
    return m


def haze(name, color, power, mode):
    """Mist that is only a picture: thin near the edges, thick near the ground, or a glow behind the boss."""
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    m.surface_render_method = 'BLENDED'
    t = m.node_tree
    t.nodes.clear()
    N = lambda q, **kw: (lambda n: [setattr(n, a, v) for a, v in kw.items()] and n or n)(t.nodes.new('ShaderNode' + q))
    out, mix_, clear, em = N('OutputMaterial'), N('MixShader'), N('BsdfTransparent'), N('Emission')
    em.inputs[0].default_value, em.inputs[1].default_value = (*hexa(color), 1), power
    co, sep = N('TexCoord'), N('SeparateXYZ')
    t.links.new(co.outputs['Generated'], sep.inputs[0])

    def f(op, a, b_):
        n = N('Math', operation=op)
        for i, q in enumerate((a, b_)):
            if isinstance(q, (int, float)):
                n.inputs[i].default_value = q
            else:
                t.links.new(q, n.inputs[i])
        return n.outputs[0]
    x, z = sep.outputs[0], sep.outputs[2]
    dx = f('MULTIPLY', f('SUBTRACT', x, .5), 2)
    no = N('TexNoise')
    no.inputs['Scale'].default_value, no.inputs['Detail'].default_value = .16, 6
    t.links.new(co.outputs['Object'], no.inputs['Vector'])
    cloud = f('MULTIPLY', no.outputs[0], 1.5)
    if mode == 'glow':
        dz = f('MULTIPLY', f('SUBTRACT', z, .36), 1.75)
        r = f('SQRT', f('ADD', f('MULTIPLY', dx, dx), f('MULTIPLY', dz, dz)), 0)
        k = f('POWER', f('MAXIMUM', f('SUBTRACT', 1, r), 0), 1.6)
    else:
        side = f('MAXIMUM', f('SUBTRACT', 1, f('MULTIPLY', dx, dx)), 0)
        k = f('MULTIPLY', side, f('POWER', f('MAXIMUM', f('SUBTRACT', 1, z), 0), 2.6))
    a = N('Math', operation='MULTIPLY', use_clamp=True)
    t.links.new(k, a.inputs[0])
    t.links.new(cloud, a.inputs[1])
    t.links.new(a.outputs[0], mix_.inputs[0])
    t.links.new(clear.outputs[0], mix_.inputs[1])
    t.links.new(em.outputs[0], mix_.inputs[2])
    t.links.new(mix_.outputs[0], out.inputs[0])
    return m


def card(col, name, x, y, z, w, h, mat, at):
    return poly(col, name, [(x - w / 2, y, z), (x + w / 2, y, z), (x + w / 2, y, z + h), (x - w / 2, y, z + h)], [(0, 1, 2, 3)], mat, at)


def around(rnd, near, far, clear=38):
    """A spot around the boss, never between it and the one who looks."""
    while True:
        a = rnd.uniform(0, 360)
        if abs((a - 270 + 180) % 360 - 180) > clear:
            r = rnd.uniform(near, far)
            return V((math.cos(math.radians(a)) * r, math.sin(math.radians(a)) * r, 0)), a


def stage_for(key, label, tall, at, reach):
    accent, back, props, ground = THEME[key]
    rnd = random.Random(key)
    col = bpy.data.collections.new(label + ' 무대')
    sc.collection.children.link(col)
    n = 72
    rim = [(math.cos(math.tau * i / n) * 46, math.sin(math.tau * i / n) * 46, 0) for i in range(n)]
    poly(col, '땅', rim, [tuple(range(n))], floor_mat(ground, accent), at)
    for i in range(3):                                     # broken steps under the boss
        r = tall * .62 + reach * .10 - i * .55
        vs, fs = [], []
        shaft(vs, fs, (0, 0, -.6), (0, 0, .001 + .0 * i), r, r - .1, 40)
    dark = plain('그림자 돌', (.022, .022, .026), .85)
    pale = plain('낡은 돌', (.075, .072, .068), .85)
    near = tall * .62 + 1.5
    for what in props.split():
        vs, fs = [], []
        if what == 'arches':                               # a ruined nave behind the boss
            runs = []
            for x in (-2, -1, 0, 1, 2):
                h, w = tall * (2.05 - .22 * abs(x)), tall * .40
                cx, y = x * tall * 1.02, tall * 1.55 + abs(x) * 1.5
                for f, r in ((1.0, .055), (.80, .026)):
                    w_, sp = w * f, h * .56
                    pts = [((cx - w_, y, 0), r * tall), ((cx - w_, y, sp), r * tall)]
                    arc = [(cx + w_ - 2 * w_ * math.cos(t), sp + 2 * w_ * math.sin(t)) for t in [math.radians(60) * i / 9 for i in range(10)]]
                    pts += [((px, y, pz), r * tall * .9) for px, pz in arc]
                    cut = 7 if (x == 2 and f == 1.0) else 0          # one of them has fallen
                    runs.append(pts[:len(pts) - cut] if cut else pts)
                    other = [((2 * cx - q[0][0], y, q[0][2]), q[1]) for q in pts]
                    runs.append(other[:3] if cut else other)
                    if f == 1.0:
                        for s_ in (-1, 1):
                            runs.append([((cx + s_ * w, y - .1, 0), .10 * tall), ((cx + s_ * w, y - .1, .05 * tall), .10 * tall)])
                            runs.append([((cx + s_ * w, y - .1, sp - .03 * tall), .085 * tall), ((cx + s_ * w, y - .1, sp + .02 * tall), .085 * tall)])
            lines(col, '회랑', runs, dark, at)
        elif what == 'columns':
            for i in range(9):
                p, _ = around(rnd, near * 1.15, tall * 1.7, 46)
                h, r = rnd.uniform(.25, 1.25) * tall, tall * .075
                ribs = 20
                k = len(vs)
                top = [rnd.uniform(-.5, .5) * r * 2 for _ in range(ribs)]
                for z in (0, 1):
                    for q in range(ribs):
                        t = math.tau * q / ribs
                        e = r * (1 if q % 2 else .90) * (1 - .12 * z)
                        vs.append(p + V((math.cos(t) * e, math.sin(t) * e, z * (h + top[q]))))
                fs += [(k + q, k + (q + 1) % ribs, k + ribs + (q + 1) % ribs, k + ribs + q) for q in range(ribs)] + [tuple(range(k + ribs, k + 2 * ribs))]
                shaft(vs, fs, p, p + V((0, 0, tall * .05)), r * 1.5, r * 1.35, 8, .39)
            poly(col, '기둥', vs, fs, pale, at)
        elif what in ('rocks', 'graves'):
            for i in range(34 if what == 'rocks' else 26):
                p, a = around(rnd, near * .95, tall * 2.0)
                if what == 'graves':
                    h, w, lean = rnd.uniform(1.2, 2.4), rnd.uniform(.40, .62), V((rnd.uniform(-.25, .25), rnd.uniform(-.2, .3), 0))
                    k = len(vs)
                    face_ = [(-w, 0), (w, 0), (w, h * .7), (w * .6, h * .92), (0, h), (-w * .6, h * .92), (-w, h * .7)]
                    for y in (-.13, .13):
                        vs += [p + V((x, y, z)) + lean * z * .5 for x, z in face_]
                    fs += [tuple(range(k, k + 7)), tuple(range(k + 13, k + 6, -1))] + [(k + q, k + 7 + q, k + 7 + (q + 1) % 7, k + (q + 1) % 7) for q in range(7)]
                else:
                    r = rnd.uniform(.25, 1.0) * (1.6 if i % 6 == 0 else 1)
                    d = V((rnd.uniform(-.4, .4), rnd.uniform(-.4, .4), 1)).normalized()
                    shaft(vs, fs, p - d * r * .4, p + d * r * .35, r, r * rnd.uniform(.72, .95), 6, rnd.random())
                    shaft(vs, fs, p + d * r * .35, p + d * r * .8, r * .80, r * .30, 6, rnd.random())
            poly(col, '바위' if what == 'rocks' else '묘비', vs, fs, pale, at)
        elif what == 'swords':                             # those who came before
            for i in range(40):
                p, _ = around(rnd, near * .85, tall * 1.7, 30)
                d = V((rnd.uniform(-.35, .35), rnd.uniform(-.35, .35), 1)).normalized()
                l, w = rnd.uniform(1.3, 2.3), V((1, rnd.uniform(-1, 1), 0)).normalized()
                w = (w - d * w.dot(d)).normalized()
                t = d.cross(w)
                k = len(vs)
                vs += [p + w * .075 - d * .2, p + t * .02 - d * .2, p - w * .075 - d * .2, p - t * .02 - d * .2, p + w * .09 + d * l * .74, p + t * .025 + d * l * .74, p - w * .09 + d * l * .74, p - t * .025 + d * l * .74]
                fs += [(k + q, k + (q + 1) % 4, k + 4 + (q + 1) % 4, k + 4 + q) for q in range(4)]
                shaft(vs, fs, p + d * l * .74 - w * .30, p + d * l * .74 + w * .30, .040, .040, 6)
                shaft(vs, fs, p + d * l * .74, p + d * l, .034, .030, 6)
                shaft(vs, fs, p + d * l * .99, p + d * l * 1.05, .06, .05, 6)
            poly(col, '꽂힌 검', vs, fs, plain('녹슨 쇠', (.10, .085, .075), .48, .85), at)
        elif what in ('ice', 'crystal', 'basalt'):
            for i in range(46):
                p, a = around(rnd, near * 1.0, tall * 1.9, 40)
                out = V((p.x, p.y, 0)).normalized()
                for q in range(3 if what != 'basalt' else 4):
                    d = (out * rnd.uniform(-.1, .55) + V((rnd.uniform(-.25, .25), rnd.uniform(-.25, .25), 1))).normalized() if what != 'basalt' else V((0, 0, 1))
                    r = rnd.uniform(.16, .42) if what != 'basalt' else .55
                    h = rnd.uniform(.12, .46) * tall * (1 if q else 1.3)
                    o = p + V((rnd.uniform(-.7, .7), rnd.uniform(-.7, .7), -.2))
                    if what == 'basalt':
                        shaft(vs, fs, o, o + d * h * .8, r, r * .96, 6)
                    else:
                        shaft(vs, fs, o, o + d * h * .7, r, r * .9, 6)
                        shaft(vs, fs, o + d * h * .7, o + d * h, r * .9, .01, 6)
            look_ = {'ice': ((.05, .15, .23), .10, 0), 'crystal': ((.07, .03, .17), .10, 0), 'basalt': ((.020, .019, .021), .75, 0)}[what]
            poly(col, '결정', vs, fs, plain('결정 ' + what, *look_), at)
        elif what == 'candles':
            fv, ff = [], []
            for i in range(90):
                p, _ = around(rnd, near * .80, tall * 1.25, 24)
                h, r = rnd.uniform(.15, .85), rnd.uniform(.05, .10)
                shaft(vs, fs, p, p + V((0, 0, h)), r * 1.15, r, 8)
                shaft(fv, ff, p + V((0, 0, h + .02)), p + V((0, 0, h + .10)), .030, .036, 6)
                shaft(fv, ff, p + V((0, 0, h + .10)), p + V((.01, 0, h + .28)), .036, .002, 6)
            poly(col, '초', vs, fs, plain('밀랍', (.42, .36, .26), .6), at)
            poly(col, '촛불', fv, ff, plain('촛불 ' + key, hexa(accent), .5, 0, 3.0), at)
        elif what == 'trees':                              # a dead forest
            runs = []

            def grow_(p, d, l, r, deep):
                pts = [(p, r)]
                for q in range(4):
                    d = (d + V((rnd.uniform(-.28, .28), rnd.uniform(-.28, .28), rnd.uniform(-.08, .16)))).normalized()
                    p = p + d * l / 4
                    r *= .86
                    pts.append((p, r))
                    if deep and q:
                        s_ = (d + V((rnd.uniform(-1, 1), rnd.uniform(-1, 1), rnd.uniform(-.1, .5)))).normalized()
                        grow_(p, s_, l * rnd.uniform(.45, .68), r * .62, deep - 1)
                runs.append([((q.x, q.y, q.z), e) for q, e in pts] + [((p + d * l * .12).to_tuple(), .004)])
            for i in range(13):
                p, _ = around(rnd, tall * 1.05, tall * 2.3, 48)
                grow_(p, V((rnd.uniform(-.1, .1), rnd.uniform(-.1, .1), 1)), tall * rnd.uniform(.7, 1.2), tall * .045, 3)
            lines(col, '죽은 숲', runs, dark, at, 1.0, 1)
    # mist, sparks and light
    card(col, '뒤 안개빛', 0, tall * 2.5, -1, tall * 6.4, tall * 3.9, haze('안개빛 ' + key, back, 1.55, 'glow'), at)
    low = haze('낮은 안개 ' + key, back, .75, 'low')
    for i, (y, h, w) in enumerate(((tall * 1.95, .85, 6), (tall * 1.20, .55, 5), (tall * .72, .30, 4), (-tall * .62, .13, 3.4))):
        card(col, '안개', (-1) ** i * tall * .2, y, -.05, tall * w, tall * h, low, at)
    vs, fs = [], []
    for i in range(150):
        a, r = rnd.uniform(0, math.tau), rnd.uniform(.35, 1.5) * tall
        p = V((math.cos(a) * r, math.sin(a) * r * .8 + tall * .15, rnd.uniform(.02, 1.5) * tall))
        e = rnd.uniform(.012, .038)
        k = len(vs)
        vs += [p + V(q) * e for q in ((1, 0, 0), (0, 1, 0), (-1, 0, 0), (0, -1, 0), (0, 0, 1.6), (0, 0, -1.6))]
        fs += [(k + a_, k + b_, k + c_) for a_, b_, c_ in ((0, 1, 4), (1, 2, 4), (2, 3, 4), (3, 0, 4), (1, 0, 5), (2, 1, 5), (3, 2, 5), (0, 3, 5))]
    poly(col, '불티', vs, fs, plain('불티 ' + key, hexa(accent), .5, 0, 5.0), at)

    def lamp(name, where, aim_, color, power, size, kind='AREA'):
        l = bpy.data.lights.new(name, kind)
        l.color, l.energy = color, power * tall ** 2
        if kind == 'AREA':
            l.shape, l.size = 'DISK', size * tall
        else:
            l.shadow_soft_size = size * tall
        o = bpy.data.objects.new(name, l)
        o.location = V(at) + V(where) * tall
        o.rotation_euler = (V(aim_) * tall - V(where) * tall).to_track_quat('-Z', 'Y').to_euler()
        col.objects.link(o)
    acc = hexa(accent)
    mild = tuple(.35 + .65 * q for q in acc)
    lamp('주 조명', (-.85, -1.15, 1.75), (0, 0, .62), (1, .90, .80), 24, .50)
    lamp('뒤 왼쪽', (-1.15, 1.05, 1.25), (0, 0, .60), mild, 44, .55)
    lamp('뒤 오른쪽', (1.20, .95, 1.05), (0, 0, .55), acc, 52, .55)
    lamp('아래 빛', (.45, -.95, .10), (0, 0, .55), mild, 5, .45)
    # the one who has to fight it
    p = V((tall * .43, -tall * .40, 0))
    for name, lo, hi, m in BODY:
        o = cube(col, '플레이어 ' + name, lo, hi, m)
        o.location, o.rotation_euler = V(at) + p, (0, 0, math.radians(214))
    turn = Matrix.Translation(V(at)) @ Matrix.Rotation(math.radians(TURN.get(key, 14)), 4, 'Z') @ Matrix.Translation(-V(at))
    bpy.context.view_layer.update()
    for o in col.objects:                                  # the stage faces the one who looks
        o.matrix_world = turn @ o.matrix_world
    return col

stage = bpy.data.collections.new('무대')                    # what is only there when all of them stand together
sc.collection.children.link(stage)
stone, gold = plain('돌', (.010, .010, .012), .95), plain('이름표', (1, .78, .42), .4, 0, 1.6)
who, coat = plain('플레이어', (.03, .15, .30), .8), plain('플레이어 옷', (.030, .036, .050), .8)
skin = plain('플레이어 얼굴', (.26, .16, .11), .8)
steel = plain('플레이어 검', (.7, .75, .8), .3, .9)
# 1.8 blocks tall, sword drawn
BODY = (('왼다리', (-.25, -.16, 0), (-.01, .10, .72), coat), ('오른다리', (.01, -.06, 0), (.25, .20, .72), coat), ('몸', (-.25, -.125, .72), (.25, .125, 1.42), who),
        ('왼팔', (-.50, -.12, .74), (-.26, .12, 1.42), who), ('오른팔', (.26, -.42, 1.12), (.50, .12, 1.38), who), ('머리', (-.24, -.24, 1.42), (.24, .24, 1.88), skin),
        ('검', (.35, -.47, 1.05), (.41, -.40, 2.15), steel), ('검 손잡이', (.24, -.49, 1.38), (.52, -.38, 1.44), coat))
gap, total = 1.2, 0
for depth, high, row in ROWS:
    got = []
    for key, label, tall in row:
        path = os.path.join(FROM, key + '.blend')
        if (ONLY and key not in ONLY) or not os.path.exists(path):
            print('MISSING', key)
            continue
        with bpy.data.libraries.load(path, link=False) as (src, dst):
            dst.objects = [n for n in src.objects if n == key or n == 'Rig']
        col = bpy.data.collections.new(label)
        sc.collection.children.link(col)
        rig = next(o for o in dst.objects if o.type == 'ARMATURE')
        body = next(o for o in dst.objects if o.type == 'MESH')
        for o in (rig, body):
            col.objects.link(o)
        rig.name, body.name = label + ' 뼈대', label
        k = tall / 2
        rig.scale = (k, k, k)
        bpy.context.view_layer.update()
        dg = bpy.context.evaluated_depsgraph_get()
        e = body.evaluated_get(dg)
        me = e.to_mesh()
        pts = [e.matrix_world @ v.co for v in me.vertices]
        lo, hi = [V((f(p[i] for p in pts) for i in range(3))) for f in (min, max)]
        head = rig.matrix_world @ rig.pose.bones['head'].head if 'head' in rig.pose.bones else V((0, 0, tall * .72))
        e.to_mesh_clear()
        got.append((key, label, tall, rig, body, lo, hi, col, head))
        print(f'{key}: {hi.x - lo.x:.1f} wide, {hi.z - lo.z:.1f} high, floor {lo.z:.2f}, {len(pts)} points', flush=True)
    if not got:
        continue
    wide = sum(g[6].x - g[5].x for g in got) + gap * (len(got) - 1)
    total = max(total, wide)
    x = -wide / 2
    for key, label, tall, rig, body, lo, hi, col, head in got:
        c = x - lo.x
        up = 0                                             # feet on the ground, only a heavy blade may bite into it
        rig.location = (c, depth, high)
        x += hi.x - lo.x + gap
        words(stage, label, (c, depth - 5.9, high + .2), .95, gold)
        accent, back = THEME[key][:2]                      # its own light at its back, so it stands out from the wall
        card(stage, '뒤 안개빛 ' + label, 0, 5.2, -.4, max(tall * 2.4, (hi.x - lo.x) * 1.25), hi.z * 1.22, haze('뒷빛 ' + key, back, 1.25, 'glow'), (c + (lo.x + hi.x) / 2, depth, high))
        l = bpy.data.lights.new('등불 ' + label, 'POINT')
        l.energy, l.color, l.shadow_soft_size, l.use_shadow = tall * tall * 26, hexa(accent), 1.2, False
        o = bpy.data.objects.new('등불 ' + label, l)
        o.location = (c + tall * .42, depth + 3.4, high + tall * .92)
        stage.objects.link(o)
        own = stage_for(key, label, tall, (c, depth, high), max(hi.x, -lo.x))
        side = TURN.get(key, 14)
        size = max(hi.z * 1.05, (hi.x - lo.x) * .66)
        for kind, lens, far, eye, turn, look in (('', 30, 1.38, 1.45, side, .385), ('전신 ', 55, 2.75, size * .40, side, .455), ('얼굴 ', 60, 0, 0, side - 2, 0)):
            cam = bpy.data.objects.new('카메라 ' + kind + label, bpy.data.cameras.new('카메라 ' + kind + label))
            cam.data.lens, cam.data.clip_end = lens, 600
            t = math.radians(turn)
            if kind == '얼굴 ':
                near, face = FACE.get(key, (.50, None))
                aim = V((c, depth, high)) + (V((0, 0, tall * face)) if face else head + V((0, 0, tall * (-.035 if key == 'stag_lord' else .045))))
                d = tall * near
                cam.location = aim + V((math.sin(t) * d, -math.cos(t) * d, -d * .12))
            else:
                aim = V((c + (lo.x + hi.x) * .5, depth, high + size * look))
                cam.location = V((aim.x + math.sin(t) * size * far, depth - math.cos(t) * size * far, high + eye))
            cam.rotation_euler = (aim - cam.location).to_track_quat('-Z', 'Y').to_euler()
            own.objects.link(cam)
            cam['boss'], cam['aim'], cam['view'] = key, list(aim), kind.strip()
            cam.hide_set(True)
        rig.hide_set(True)
    if high:
        cube(stage, '단', (-110, depth - 6.4, -.5), (110, depth + 14, high), stone)
    poly(stage, '단 바닥', [(-110, depth - 6.4, .012), (110, depth - 6.4, .012), (110, depth + 14, .012), (-110, depth + 14, .012)], [(0, 1, 2, 3)], floor_mat('stone', '#8090b0'), (0, 0, high))
for name, lo, hi, m in BODY:
    o = cube(stage, '플레이어 ' + name, lo, hi, m)
    o.location, o.rotation_euler = (7.2, -8.4, 0), (0, 0, math.radians(180))
words(stage, '플레이어 크기', (7.2, -9.6, .06), .55, gold)
poly(stage, '앞마당', [(-110, -90, 0), (110, -90, 0), (110, -6.4, 0), (-110, -6.4, 0)], [(0, 1, 2, 3)], floor_mat('stone', '#8090b0'))

# light for the whole crowd: a studio for the metal to mirror, a warm key and a cold light from behind
w = bpy.data.worlds.new('하늘')
sc.world = w
w.use_nodes = True
t = w.node_tree
bg = t.nodes['Background']
env = t.nodes.new('ShaderNodeTexEnvironment')
env.image = bpy.data.images.load(os.path.join(bpy.utils.resource_path('LOCAL'), 'datafiles', 'studiolights', 'world', 'studio.exr'))
env.image.pack()
t.links.new(env.outputs[0], bg.inputs[0])
bg.name = '반사'
bg.inputs[1].default_value = .55
dark = t.nodes.new('ShaderNodeBackground')
dark.inputs[0].default_value = (.006, .007, .012, 1)
mixn, path = t.nodes.new('ShaderNodeMixShader'), t.nodes.new('ShaderNodeLightPath')
t.links.new(path.outputs['Is Camera Ray'], mixn.inputs[0])
t.links.new(bg.outputs[0], mixn.inputs[1])
t.links.new(dark.outputs[0], mixn.inputs[2])
t.links.new(mixn.outputs[0], next(n for n in t.nodes if n.type == 'OUTPUT_WORLD').inputs[0])
for name, turn, col, power in (('햇빛', (52, 0, -34), (1, .87, .72), 3.4), ('뒷빛', (-58, 0, 28), (.50, .68, 1), 3.2)):
    l = bpy.data.lights.new(name, 'SUN')
    l.energy, l.color, l.angle = power, col, .05
    o = bpy.data.objects.new(name, l)
    o.rotation_euler = [math.radians(q) for q in turn]
    stage.objects.link(o)

cam = bpy.data.objects.new('카메라 전체', bpy.data.cameras.new('카메라 전체'))
cam.data.lens, cam.data.clip_end = 40, 600
aim = V((0, 15, 25.5))
cam.location = (0, -total * .93, 20)
cam.rotation_euler = (aim - cam.location).to_track_quat('-Z', 'Y').to_euler()
stage.objects.link(cam)
cam['aim'] = list(aim)
sc.camera = cam
for m in bpy.data.materials:                              # strong enough to shine, not so strong that the colour burns out
    if m.name.split('.')[0].endswith('_glow'):
        m.node_tree.nodes['Principled BSDF'].inputs['Emission Strength'].default_value = 1.5
g = bpy.data.node_groups.new('번짐', 'CompositorNodeTree')  # a soft bloom around everything that glows
g.interface.new_socket('Image', in_out='OUTPUT', socket_type='NodeSocketColor')
a, b, c = [g.nodes.new(k) for k in ('CompositorNodeRLayers', 'CompositorNodeGlare', 'NodeGroupOutput')]
for key, val in (('Type', 'Bloom'), ('Quality', 'High'), ('Threshold', 1.0), ('Strength', .40), ('Size', .55), ('Saturation', 1.0)):
    if key in b.inputs:
        b.inputs[key].default_value = val
g.links.new(a.outputs['Image'], b.inputs['Image'])
g.links.new(b.outputs['Image'], c.inputs[0])
sc.compositing_node_group = g
sc.render.engine = 'BLENDER_EEVEE'
sc.render.resolution_x, sc.render.resolution_y = 1920, 1080
sc.view_settings.view_transform = 'AgX'
sc.view_settings.look = 'AgX - Medium High Contrast'
sc.view_settings.exposure = .35
sc.frame_start, sc.frame_end = 0, 95
sc.eevee.taa_render_samples = 32
layers = bpy.context.view_layer.layer_collection.children
for q in layers:                                           # opens with everyone in sight and no private stage
    q.hide_viewport = q.name.endswith(' 무대')
bpy.data.orphans_purge(do_recursive=True)
bpy.data.use_autopack = False                             # the font stays on this computer, it is not copied into the file
if TO != '-':
    bpy.ops.wm.save_as_mainfile(filepath=TO, compress=True, relative_remap=False)
    print('SAVED', TO, round(os.path.getsize(TO) / 1e6, 1), 'MB', flush=True)


def only(label):
    for q in layers:
        q.hide_viewport = False
        q.exclude = (q.name.endswith(' 무대') if label is None else q.name not in (label, label + ' 무대'))
    w.node_tree.nodes['반사'].inputs[1].default_value = .55 if label is None else .30


if SHOT:
    os.makedirs(SHOT, exist_ok=True)
    if not ONLY:
        only(None)
        sc.render.filepath = os.path.join(SHOT, 'all.png')
        bpy.ops.render.render(write_still=True)
    W, H = [int(q) for q in OPT.get('size', '1280x800').split('x')]
    sc.render.resolution_x, sc.render.resolution_y = W, H
    for o in [o for o in bpy.data.objects if o.type == 'CAMERA' and o.get('boss') and o['view'] in OPT.get('views', '').split('+')]:
        only(next(l for _, _, r in ROWS for k, l, _ in r if k == o['boss']))
        sc.camera = o
        sc.render.filepath = os.path.join(SHOT, o['boss'] + {'': '_low', '전신': '_full', '얼굴': '_face'}[o['view']] + '.png')
        bpy.ops.render.render(write_still=True)
    print('SHOT', len(ONLY) or 'all', flush=True)