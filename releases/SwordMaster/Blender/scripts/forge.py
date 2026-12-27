"""Shared modelling tools for the Sword Master assets (Blender 5.3).

Units: 1 Blender unit = 1 Minecraft block. The knight faces -Y, his left is +X, up is +Z.
Everything here returns a Part: plain vertices, faces, face materials and bone weights.
"""
import bpy, math
import numpy as np

# name: (linear rgb), metal, roughness, emission, shader id
MATERIALS = {
    'steel':      ((0.560, 0.585, 0.630), 1.0, 0.30, 0.0, 1),
    'darksteel':  ((0.060, 0.085, 0.150), 1.0, 0.34, 0.0, 1),
    'silver':     ((0.780, 0.810, 0.860), 1.0, 0.17, 0.0, 2),
    'blackiron':  ((0.050, 0.054, 0.066), 1.0, 0.46, 0.0, 3),
    'leather':    ((0.040, 0.028, 0.021), 0.0, 0.62, 0.0, 4),
    'brown':      ((0.115, 0.058, 0.028), 0.0, 0.66, 0.0, 4),
    'cloth':      ((0.010, 0.022, 0.070), 0.0, 0.88, 0.0, 5),
    'hem':        ((0.330, 0.390, 0.500), 0.3, 0.60, 0.0, 5),
    'mail':       ((0.050, 0.055, 0.068), 0.9, 0.50, 0.0, 6),
    'glow':       ((0.000, 0.190, 1.000), 0.0, 0.40, 1.0, 7),
    'crystal':    ((0.010, 0.140, 0.800), 0.0, 0.08, 0.5, 8),
    'blade':      ((0.700, 0.735, 0.800), 1.0, 0.13, 0.0, 9),
    'eye':        ((0.050, 0.450, 1.000), 0.0, 0.30, 1.0, 10),
    'void':       ((0.004, 0.005, 0.008), 0.0, 0.90, 0.0, 0),
    'rock':       ((0.135, 0.140, 0.155), 0.0, 0.85, 0.0, 11),
    'energy':     ((0.200, 0.700, 1.000), 0.0, 0.10, 1.0, 12),
    'energycore': ((0.780, 0.950, 1.000), 0.0, 0.10, 1.0, 13),
}
MAT_ORDER = list(MATERIALS)

def material(name):
    m = bpy.data.materials.get('SM_' + name)
    if m: return m
    rgb, metal, rough, emit, ident = MATERIALS[name]
    m = bpy.data.materials.new('SM_' + name)
    m.diffuse_color = (*rgb, 1); m.metallic = metal; m.roughness = rough
    m['sm_name'] = name; m['sm_metal'] = metal; m['sm_rough'] = rough
    m['sm_emit'] = emit; m['sm_id'] = ident; m['sm_rgb'] = rgb
    m.use_nodes = True
    nodes, links = m.node_tree.nodes, m.node_tree.links
    bsdf = next(n for n in nodes if n.type == 'BSDF_PRINCIPLED')
    bsdf.inputs['Base Color'].default_value = (*rgb, 1)
    bsdf.inputs['Metallic'].default_value = metal
    bsdf.inputs['Roughness'].default_value = rough
    if emit:
        bsdf.inputs['Emission Color'].default_value = (*rgb, 1)
        bsdf.inputs['Emission Strength'].default_value = 9 * emit
    elif ident in (1, 2, 3, 4, 9, 11):
        # hammer marks, scratches and grain, matching the runtime shader
        tex = nodes.new('ShaderNodeTexNoise'); bump = nodes.new('ShaderNodeBump')
        tex.inputs['Scale'].default_value = {1: 38, 2: 90, 3: 55, 4: 160, 9: 24, 11: 7}[ident]
        tex.inputs['Detail'].default_value = 7
        bump.inputs['Strength'].default_value = {1: .08, 2: .04, 3: .30, 4: .5, 9: .02, 11: .9}[ident]
        bump.inputs['Distance'].default_value = .004 if ident != 11 else .05
        links.new(tex.outputs[0], bump.inputs['Height'])
        links.new(bump.outputs[0], bsdf.inputs['Normal'])
    return m

class Part:
    def __init__(self, V, F, mat, w=None):
        self.V = np.asarray(V, float).reshape(-1, 3)
        self.F = [tuple(f) for f in F]
        self.M = [mat] * len(self.F) if isinstance(mat, str) else list(mat)
        # weights: list of ((bone, w), (bone, w)) per vertex
        if w is None: w = 'Root'
        if isinstance(w, str): self.W = [((w, 1.0),)] * len(self.V)
        elif callable(w): self.W = [norm_w(w(p)) for p in self.V]
        else: self.W = list(w)
    def add(self, *others):
        for o in others:
            n = len(self.V)
            self.V = np.vstack([self.V, o.V]) if n else o.V.copy()
            self.F += [tuple(i + n for i in f) for f in o.F]
            self.M += o.M; self.W += o.W
        return self
    def mirror(self):
        V = self.V * (-1, 1, 1)
        swap = lambda b: b.replace('.L', '.\0').replace('.R', '.L').replace('.\0', '.R')
        q = Part(V, [f[::-1] for f in self.F], 'steel')
        q.M = list(self.M); q.W = [tuple((swap(b), x) for b, x in ws) for ws in self.W]
        return q
    def move(self, matrix):
        self.V = self.V @ np.array(matrix.to_3x3()).T + np.array(matrix.translation)
        return self
    def scale(self, s):
        self.V = self.V * s; return self

def norm_w(ws):
    if isinstance(ws, str): return ((ws, 1.0),)
    ws = [(b, x) for b, x in ws if x > 1e-4]
    s = sum(x for _, x in ws)
    return tuple((b, x / s) for b, x in ws)

def group(*parts):
    g = Part(np.zeros((0, 3)), [], 'steel', [])
    return g.add(*parts)

def smooth(a, b, x):
    x = min(1, max(0, (x - a) / (b - a)))
    return x * x * (3 - 2 * x)

def unit(v):
    v = np.asarray(v, float); return v / max(1e-9, np.linalg.norm(v))

def loft(rings, mat, w=None, cap0=True, cap1=True, closed=True):
    """Skin consecutive rings of equal length."""
    R = [np.asarray(r, float) for r in rings]; k = len(R[0]); V = np.vstack(R); F = []
    for i in range(len(R) - 1):
        for j in range(k if closed else k - 1):
            a, b = i * k + j, i * k + (j + 1) % k
            F.append((a, b, b + k, a + k))
    if cap0: F.append(tuple(range(k))[::-1])
    if cap1: F.append(tuple(range((len(R) - 1) * k, len(R) * k)))
    return Part(V, F, mat, w)

def frames(path):
    """Parallel-transport frames along a polyline."""
    P = np.asarray(path, float); n = len(P)
    T = np.array([unit(P[min(i + 1, n - 1)] - P[max(i - 1, 0)]) for i in range(n)])
    a = np.array([0, 0, 1.]) if abs(T[0][2]) < .9 else np.array([1., 0, 0])
    u = unit(np.cross(T[0], a)); out = []
    for i in range(n):
        u = unit(u - T[i] * np.dot(u, T[i])); out.append((P[i], u, np.cross(T[i], u), T[i]))
    return out

def tube(path, radius, mat, w=None, segs=8, closed=False, flat=1.0):
    fr = frames(path); rings = []
    for i, (p, u, v, _) in enumerate(fr):
        r = radius[i] if hasattr(radius, '__len__') else radius
        rings.append([p + r * (math.cos(a) * u + flat * math.sin(a) * v)
                      for a in np.arange(segs) * 2 * math.pi / segs])
    if closed: rings.append(rings[0])
    return loft(rings, mat, w, not closed, not closed)

def shell(f, nu, nv, th, mat, w=None, trim=None, wrap=False, inner=None):
    """Curved armour plate. f(u,v) with u,v in 0..1 gives the outer surface."""
    U = np.linspace(0, 1, nu + 1); Vv = np.linspace(0, 1, nv + 1)
    P = np.array([[f(u, v) for v in Vv] for u in U])
    du = np.gradient(P, axis=0); dv = np.gradient(P, axis=1)
    if wrap:
        du[0] = du[-1] = (P[1] - P[-2]) / 2
    N = np.cross(du, dv); N /= np.maximum(1e-9, np.linalg.norm(N, axis=2))[..., None]
    c = P.reshape(-1, 3).mean(0)
    if ((P - c) * N).sum() < 0: N = -N
    flip = np.sum(np.cross(P[1, 0] - P[0, 0], P[0, 1] - P[0, 0]) * N[0, 0]) < 0
    k = nv + 1; O = P.reshape(-1, 3); I = (P - N * th).reshape(-1, 3); m = len(O)
    F = []; M = []
    def quad(a, b, c_, d, mt): F.append((a, d, c_, b) if flip else (a, b, c_, d)); M.append(mt)
    for i in range(nu):
        for j in range(nv):
            a, b, c_, d = i * k + j, (i + 1) * k + j, (i + 1) * k + j + 1, i * k + j + 1
            quad(a, b, c_, d, mat); quad(d + m, c_ + m, b + m, a + m, inner or mat)
    for i in range(nu):
        for j in (0, nv):
            a, b = i * k + j, (i + 1) * k + j
            q = (a, a + m, b + m, b) if j == 0 else (b, b + m, a + m, a)
            quad(*q, mat)
    if not wrap:
        for j in range(nv):
            for i in (0, nu):
                a, b = i * k + j, i * k + j + 1
                q = (b, b + m, a + m, a) if i == 0 else (a, a + m, b + m, b)
                quad(*q, mat)
    part = Part(np.vstack([O, I]), F, M, w)
    if trim:
        tm, r = trim; mid = P - N * th * .5
        if wrap: loops = [mid[:-1, 0], mid[:-1, -1]]
        else: loops = [np.vstack([mid[:, 0], mid[-1, 1:], mid[::-1, -1][1:], mid[0, ::-1][1:-1]])]
        for L in loops: part.add(tube(L, r, tm, w, 6, True))
    return part

def trace(f, uv, r, mat, w=None, lift=.0, segs=6, flat=1.0):
    """A raised line that follows a plate surface: engraving, vents and aura channels."""
    path = []
    for u, v in uv:
        p = np.array(f(u, v)); e = 1e-3
        n = unit(np.cross(np.array(f(u + e, v)) - p, np.array(f(u, v + e)) - p))
        path.append(p + n * lift)
    return tube(path, r, mat, w, segs, False, flat)

def ellipsoid(c, r, mat, w=None, nu=20, nv=12, axes=None):
    A = np.eye(3) if axes is None else np.asarray(axes, float)
    rings = []
    for j in range(nv + 1):
        t = math.pi * (j + .02) / (nv + .04)
        rings.append([np.asarray(c) + (r[0] * math.sin(t) * math.cos(a)) * A[0] + (r[1] * math.sin(t) * math.sin(a)) * A[1]
                      - r[2] * math.cos(t) * A[2] for a in np.arange(nu) * 2 * math.pi / nu])
    return loft(rings, mat, w)

def gem(c, axis, r, h, mat, w=None, n=8, h2=None):
    """Faceted crystal: two pyramids with a girdle."""
    axis = unit(axis); a = np.array([0, 0, 1.]) if abs(axis[2]) < .9 else np.array([1., 0, 0])
    u = unit(np.cross(axis, a)); v = np.cross(axis, u); c = np.asarray(c, float); rings = []
    h2 = h if h2 is None else h2
    for z, k in ((-h2, .10), (-h2 * .55, .72), (0, 1), (h * .35, .86), (h * .8, .38), (h, .06)):
        rings.append([c + axis * z + r * k * (math.cos(t) * u + math.sin(t) * v) for t in np.arange(n) * 2 * math.pi / n])
    return loft(rings, mat, w)

def make_object(name, part, collection=None, autosmooth=40, bevel=None, **props):
    me = bpy.data.meshes.new(name); me.from_pydata(part.V.tolist(), [], part.F); me.update()
    used = list(dict.fromkeys(part.M))
    for m in used: me.materials.append(material(m))
    me.polygons.foreach_set('material_index', [used.index(m) for m in part.M])
    ob = bpy.data.objects.new(name, me)
    (collection or bpy.context.scene.collection).objects.link(ob)
    groups = {}
    for i, ws in enumerate(part.W):
        for b, x in ws:
            g = groups.get(b) or groups.setdefault(b, ob.vertex_groups.new(name=b))
            g.add([i], x, 'REPLACE')
    if bevel:
        b = ob.modifiers.new('Bevel', 'BEVEL'); b.width = bevel; b.segments = 2; b.limit_method = 'ANGLE'
        b.angle_limit = math.radians(50); b.harden_normals = False
    if autosmooth:
        me.polygons.foreach_set('use_smooth', [True] * len(me.polygons))
        me.set_sharp_from_angle(angle=math.radians(autosmooth))
    for k, v in props.items(): ob[k] = v
    return ob

def collection(name):
    c = bpy.data.collections.get(name) or bpy.data.collections.new(name)
    if c.name not in bpy.context.scene.collection.children: bpy.context.scene.collection.children.link(c)
    return c

def fresh():
    bpy.ops.wm.read_factory_settings(use_empty=True)
    bpy.context.scene.render.fps = 60

def studio(target, dist, yaw=35, pitch=8, lens=60, size=(900, 900), out=None, engine='BLENDER_EEVEE', bg=.035):
    """Neutral render set used only for the reference stills in Preview/Blender."""
    s = bpy.context.scene; s.render.engine = engine
    s.render.resolution_x, s.render.resolution_y = size
    w = s.world or bpy.data.worlds.new('Studio'); s.world = w; w.use_nodes = True
    back = next((n for n in w.node_tree.nodes if n.type == 'BACKGROUND'), None) or w.node_tree.nodes.new('ShaderNodeBackground')
    back.inputs[0].default_value = (bg, bg * 1.15, bg * 1.6, 1); back.inputs[1].default_value = 1
    outw = next((n for n in w.node_tree.nodes if n.type == 'OUTPUT_WORLD'), None) or w.node_tree.nodes.new('ShaderNodeOutputWorld')
    w.node_tree.links.new(back.outputs[0], outw.inputs[0])
    t = np.array(target, float); a, b = math.radians(yaw), math.radians(pitch)
    from mathutils import Vector
    def look(ob, at): ob.rotation_euler = (Vector(at) - ob.location).to_track_quat('-Z', 'Y').to_euler()
    if not bpy.data.objects.get('StudioCam'):
        cam = bpy.data.objects.new('StudioCam', bpy.data.cameras.new('StudioCam')); s.collection.objects.link(cam)
        for i, (p, e, z, c) in enumerate([((-2.2, -2.6, 3.4), 260, 1.6, (1, .97, .92)), ((3.0, -1.2, 1.6), 120, 2.2, (.45, .62, 1)),
                                          ((1.2, 3.0, 2.8), 380, 1.2, (.55, .75, 1)), ((-2.6, 2.2, 1.2), 150, 1.4, (.8, .88, 1))]):
            l = bpy.data.lights.new('Key%d' % i, 'AREA'); l.energy = e; l.size = z; l.color = c
            o = bpy.data.objects.new('Key%d' % i, l); s.collection.objects.link(o); o['off'] = p
    cam = bpy.data.objects['StudioCam']; s.camera = cam; cam.data.lens = lens
    cam.location = (t[0] + dist * math.sin(a) * math.cos(b), t[1] - dist * math.cos(a) * math.cos(b), t[2] + dist * math.sin(b))
    look(cam, t)
    k = max(.35, dist / 4)
    for o in s.objects:
        if 'off' in o:
            o['e0'] = o.get('e0', o.data.energy); o.data.energy = o['e0'] * k * k      # the same light on every size of set
            o.location = (t[0] + o['off'][0] * k, t[1] + o['off'][1] * k, t[2] + (o['off'][2] - 1) * k); look(o, t); o.scale = (k, k, k)
    if out:
        s.render.filepath = out; bpy.ops.render.render(write_still=True)
