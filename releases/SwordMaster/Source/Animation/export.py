"""blender -b --python export.py -- [models] [anim]
Reads the finished .blend files and writes what the mod loads: Assets/Models/models.bin and Assets/Animations/anim.bin.
Game space is Y up, facing +Z, left = +X, one unit = one block.
"""
import sys, os, math, struct, time
HERE = os.path.dirname(os.path.abspath(__file__)); ROOT = os.path.dirname(os.path.dirname(HERE)); sys.path.insert(0, os.path.join(ROOT, 'Blender', 'scripts'))
import bpy, numpy as np
from mathutils import Matrix, Vector
from mathutils.bvhtree import BVHTree
from skeleton import BONES
NAMES = list(BONES); INDEX = {n: i for i, n in enumerate(NAMES)}
C = Matrix(((1, 0, 0, 0), (0, 0, 1, 0), (0, -1, 0, 0), (0, 0, 0, 1))); Ci = C.inverted(); C3 = np.array(C.to_3x3())
def utf(s): b = s.encode(); return struct.pack('>H', len(b)) + b
def smart(o): return {k: o[k] for k in o.keys()}

def ao(verts, normals, tree, reach, rays=28):
    rng = np.random.default_rng(1); u = (np.arange(rays) + .5) / rays; ph = np.arange(rays) * 2.39996; r = np.sqrt(u); loc = np.stack([r * np.cos(ph), r * np.sin(ph), np.sqrt(1 - u)], 1); out = np.ones(len(verts))
    for i, (p, n) in enumerate(zip(verts, normals)):
        a = (0, 0, 1) if abs(n[2]) < .9 else (1, 0, 0); x = np.cross(a, n); l = np.linalg.norm(x)
        if l < 1e-6: continue
        x /= l; y = np.cross(n, x); D = loc[:, :1] * x + loc[:, 1:2] * y + loc[:, 2:] * n; o = Vector(p + n * .0025); occ = 0.
        for d in D:
            h = tree.ray_cast(o, Vector(d), reach)
            if h[0] is not None: occ += 1 - .8 * h[3] / reach
        out[i] = 1 - occ / rays
    return out

def grab(ob, tree_reach, ratio=1., sword=False):
    """Evaluated mesh of an object as packed vertices + indices."""
    for m in ob.modifiers:
        if m.type == 'ARMATURE': m.show_viewport = m.show_render = False
    dec = None
    if ratio < 1: dec = ob.modifiers.new('lod', 'DECIMATE'); dec.ratio = ratio
    bpy.context.view_layer.update(); e = ob.evaluated_get(bpy.context.evaluated_depsgraph_get()); me = e.to_mesh(); me.calc_loop_triangles()
    n = len(me.vertices); P = np.empty(n * 3); me.vertices.foreach_get('co', P); P = P.reshape(-1, 3)
    nl = len(me.loops); lv = np.empty(nl, int); me.loops.foreach_get('vertex_index', lv); N = np.empty(nl * 3); me.corner_normals.foreach_get('vector', N); N = N.reshape(-1, 3)
    nt = len(me.loop_triangles); T = np.empty(nt * 3, int); me.loop_triangles.foreach_get('loops', T); mi = np.empty(nt, int); me.loop_triangles.foreach_get('material_index', mi)
    mats = []
    for s in ob.material_slots:
        m = s.material; mats.append([*[int(round(min(1, max(0, c)) ** (1 / 2.2) * 255)) for c in list(m['sm_rgb'])[:3]], int(m['sm_metal'] * 255), int(m['sm_rough'] * 255), int(min(1, m['sm_emit']) * 255), int(m['sm_id'])])
    mats = np.array(mats or [[128, 128, 128, 0, 128, 0, 0]]); lm = np.zeros(nl, int); lm[T.reshape(-1, 3)] = mi[:, None]
    Nq = np.round(N * 32767).astype(np.int64); key = np.stack([lv, Nq[:, 0] // 48, Nq[:, 1] // 48, Nq[:, 2] // 48, lm], 1); _, first, inv = np.unique(key, axis=0, return_index=True, return_inverse=True); inv = inv.ravel()
    vi = lv[first]; pos = P[vi]; nrm = N[first]; mat = mats[lm[first]]
    par = me.attributes.get('param'); col = mat[:, :3].copy(); occ = np.full(len(vi), 255)
    if par is not None:
        q = np.empty(n * 3); par.data.foreach_get('vector', q); q = q.reshape(-1, 3)[vi]; col = np.clip(np.stack([q[:, 0] * 255, q[:, 1] * 255, (q[:, 2] * 40 if ob['sm_group'] == 'aura_blade' else q[:, 2] * 127 + 128)], 1), 0, 255).round().astype(int)
    elif tree_reach:
        cape = {g.index for g in ob.vertex_groups if g.name.startswith('Cape')}; own = np.array([bool(v.groups) and max(v.groups, key=lambda g: g.weight).group in cape for v in me.vertices]) if cape else np.zeros(n, bool)
        V = [Vector(p) for p in P]; faces = [tuple(int(lv[k]) for k in t) for t in T.reshape(-1, 3)]; tree = BVHTree.FromPolygons(V, [f for f in faces if not own[f[0]]]); occ = np.clip(ao(pos, nrm, tree, tree_reach) * 255, 0, 255).round().astype(int)
    B = np.zeros((len(vi), 4), int); W = np.zeros((len(vi), 4), int)
    if ob.vertex_groups:
        gi = [INDEX.get(g.name, 0) for g in ob.vertex_groups]; Bv = np.zeros((n, 4), int); Wv = np.zeros((n, 4), int)
        for v in me.vertices:
            g = sorted(((q.weight, gi[q.group]) for q in v.groups if q.weight > .004), reverse=True)[:4]; s = sum(q[0] for q in g) or 1; w = [int(round(q[0] / s * 255)) for q in g]
            if w: w[0] += 255 - sum(w)
            for k, q in enumerate(g): Bv[v.index, k] = q[1]; Wv[v.index, k] = w[k]
        B = Bv[vi]; W = Wv[vi]
    e.to_mesh_clear()
    if dec: ob.modifiers.remove(dec)
    pos = pos @ C3.T; nrm = nrm @ C3.T      # rigid props use the same axis change as the rig
    dt = np.dtype([('p', '<f4', 3), ('n', '<i2', 4), ('c', 'u1', 4), ('m', 'u1', 4), ('b', 'u1', 4), ('w', 'u1', 4)]); out = np.zeros(len(vi), dt)
    out['p'] = pos; out['n'][:, :3] = np.round(nrm * 32767); out['c'][:, :3] = col; out['c'][:, 3] = occ; out['m'] = mat[:, 3:7]; out['b'] = B; out['w'] = W
    idx = inv[T].astype('<u4'); r = np.linalg.norm(pos, axis=1).max(); print('MESH %-14s %6d v %6d t  r %.2f' % (ob['sm_group'] + ('~%.2f' % ratio if ratio < 1 else ''), len(vi), nt, r)); return out, idx, float(r)

def models():
    groups = []; bl = os.path.join(ROOT, 'Blender')
    def load(f): bpy.ops.wm.open_mainfile(filepath=os.path.join(bl, f)); return {o['sm_group']: o for o in bpy.data.objects if o.type == 'MESH' and 'sm_group' in o}
    def local(o): o.parent = None; o.matrix_world = Matrix.Identity(4); o.hide_set(False); o.hide_viewport = False; return o
    O = load('SwordMaster.blend')
    for t in (1, 2, 3):
        k = local(O['knight_%d' % t]); groups.append(('knight_%d' % t, *grab(k, .22))); groups.append(('knight_%d.1' % t, *grab(k, .22, .26))); groups.append(('knight_%d.2' % t, *grab(k, .22, .06)))
        for n in ('sword', 'scabbard'):
            q = local(O['rig_%s_%d' % (n, t)]); groups.append(('%s_%d' % (n, t), *grab(q, .10))); groups.append(('%s_%d.1' % (n, t), *grab(q, .10, .22)))
    O = load('AuraBlade.blend')
    for n in sorted(O): groups.append((n, *grab(local(O[n]), 0)))
    O = load('WorldCut.blend')
    for n in sorted(O): groups.append((n, *grab(local(O[n]), .6 if n.startswith('rock') else 0)))
    head = b'SMM1' + struct.pack('>i', len(groups)); vb = b''; ib = b''; nv = ni = 0; V = []; I = []
    for n, v, i, r in groups: head += utf(n) + struct.pack('>iiiif', nv, len(v), ni, len(i), r); nv += len(v); ni += len(i); V.append(v.tobytes()); I.append(i.tobytes())
    out = os.path.join(ROOT, 'Assets', 'Models'); os.makedirs(out, exist_ok=True)
    with open(os.path.join(out, 'models.bin'), 'wb') as f: f.write(head + struct.pack('>ii', nv, ni) + b''.join(V) + b''.join(I))
    print('MODELS', len(groups), 'groups', nv, 'vertices', ni // 3, 'triangles')

def anim():
    bpy.ops.wm.open_mainfile(filepath=os.path.join(ROOT, 'Blender', 'AnimationRig.blend')); s = bpy.context.scene; ob = next(o for o in bpy.data.objects if o.type == 'ARMATURE')
    for o in list(bpy.data.objects):
        if o.type == 'MESH': bpy.data.objects.remove(o)
    R = {n: C @ ob.data.bones[n].matrix_local @ Ci for n in NAMES}; parents = [INDEX[BONES[n][0]] if BONES[n][0] else -1 for n in NAMES]
    out = b'SMA1' + struct.pack('>i', len(NAMES))
    for n, p in zip(NAMES, parents): out += utf(n) + struct.pack('>h', p) + struct.pack('>12f', *[R[n][i][j] for i in range(3) for j in range(4)])
    acts = [a for a in bpy.data.actions if 'sm_clip' in a.keys()]; order = ['idle', 'walk', 'run', 'air', 'atk1', 'atk2', 'atk3', 'atk4', 'atk5', 'dash', 'aura', 'draw', 'ult']; acts.sort(key=lambda a: order.index(a['sm_clip'])); out += struct.pack('>i', len(acts)); H = INDEX['Hand.R']; S = INDEX['Sword']; K = INDEX['Scabbard']; PB = ob.pose.bones
    for a in acts:
        ob.animation_data.action = a; ob.animation_data.action_slot = a.slots[0]; n = a['sm_frames'] + 1; out += utf(a['sm_clip']) + struct.pack('>ii', n, a['sm_loop']); prev = {}; blob = []; ext = []
        for f in range(n):
            s.frame_set(f); M = [C @ PB[q].matrix @ Ci for q in NAMES]; L = [(M[p].inverted() @ m) if p >= 0 else m for p, m in zip(parents, M)]
            L[S] = M[H].inverted() @ M[S]; L.append(M[K].inverted() @ M[S])       # the sword is stored against the hand and against the scabbard
            for i, m in enumerate(L):
                q = m.to_quaternion(); t = m.translation
                if i in prev and prev[i].dot(q) < 0: q = -q
                prev[i] = q; blob.append(struct.pack('>4h3f', *[int(round(max(-1, min(1, c)) * 32767)) for c in (q.x, q.y, q.z, q.w)], *t))
            u = PB['AuraController']; ext.append(struct.pack('>5f', u['seated'], u['slide'], *u.location))
        out += b''.join(blob) + b''.join(ext); print('ANIM', a['sm_clip'], n)
    d = os.path.join(ROOT, 'Assets', 'Animations'); os.makedirs(d, exist_ok=True); open(os.path.join(d, 'anim.bin'), 'wb').write(out); print('ANIMBIN', len(out))

if __name__ == '__main__':
    a = sys.argv[sys.argv.index('--') + 1:] if '--' in sys.argv else []; t = time.time()
    if not a or 'models' in a: models()
    if not a or 'anim' in a: anim()
    print('EXPORTED %.1fs' % (time.time() - t))
