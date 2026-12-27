"""blender -b --python models.py -- [preview]   Builds the four modelling files from the scripts next to it."""
import sys, os, time
HERE = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, HERE)
from forge import *
import sword, fx, knight, skeleton
from mathutils import Matrix, Vector
OUT = os.path.dirname(HERE); SHOTS = os.path.join(os.path.dirname(OUT), 'Preview', 'Blender'); os.makedirs(SHOTS, exist_ok=True)
args = sys.argv[sys.argv.index('--') + 1:] if '--' in sys.argv else []

def save(name): bpy.ops.wm.save_as_mainfile(filepath=os.path.join(OUT, name), compress=True)
def shot(name, *a, **k): studio(*a, out=os.path.join(SHOTS, name), **k)
def tris(): return sum(len(p.vertices) - 2 for o in bpy.data.objects if o.type == 'MESH' for p in o.data.polygons)

def bone_frame(name):
    """Matrix that carries sword space (blade +Y, flat Z) onto a bone's rest pose."""
    _, h, t, z = skeleton.BONES[name]; y = unit(t - h); z = unit(z - y * (z @ y)); x = np.cross(y, z); M = Matrix.Identity(4)
    for i in range(3): M[i][0], M[i][1], M[i][2], M[i][3] = x[i], y[i], z[i], h[i]
    return M

def swords():
    fresh(); c = collection('Swords')
    for t in (1, 2, 3):
        o = make_object('sword_%d' % t, sword.sword(t), c, 32, sm_group='sword_%d' % t); o.location = ((t - 2) * .42, 0, 0); o['sm_local'] = 1
        s = make_object('scabbard_%d' % t, sword.scabbard(t), c, 40, sm_group='scabbard_%d' % t); s.location = ((t - 2) * .42 + .15, .155, 0); s['sm_local'] = 1
    print('swords', tris()); save('AzureSword.blend')
    if 'preview' in args:
        for o in c.objects: o.rotation_euler = (math.radians(90), 0, 0); o.location = (o.location.x, 0, o.location.y)
        shot('sword_all.png', (.06, 0, .58), 3.4, 14, 4, 70, (1100, 1100))
        shot('sword_hilt.png', (.42, 0, .06), .85, 24, 10, 70, (1100, 900))

def effects():
    fresh(); c = collection('AuraBlade'); fx.aura_blade(c); fx.crystals(c)
    for i, o in enumerate(o for o in c.objects if o.name.startswith('crystal')): o.location = (1 + i * 1.2, 0, 0); o['sm_local'] = 1
    print('aura', tris()); save('AuraBlade.blend')
    fresh(); c = collection('WorldCut'); fx.slashes(c); fx.rocks(c); fx.shards(c)
    print('cut', tris()); save('WorldCut.blend')
    if 'preview' in args: shot('rocks_shards.png', (6, 0, -4.5), 26, 12, 8, 60, (1200, 900))

def body():
    fresh(); c = collection('Knight'); import rig
    arm = rig.armature(c)
    for t in (1, 2, 3):
        o = make_object('knight_%d' % t, knight.knight(t), c, 38, sm_group='knight_%d' % t); rig.bind(o, arm)
        for n, f in (('sword_%d' % t, sword.sword), ('scabbard_%d' % t, sword.scabbard)):
            b = 'Sword' if n[1] == 'w' else 'Scabbard'; part = f(t).move(bone_frame(b)); part.W = [((b, 1.0),)] * len(part.V)
            q = make_object('rig_' + n, part, c, 34, sm_group='rig_' + n); rig.bind(q, arm)
        for q in c.objects:
            if q.name.endswith('_%d' % t) and t < 3: q.hide_render = True; q.hide_set(True)
        print('knight', t, len(o.data.polygons), 'faces')
    save('SwordMaster.blend')
    if 'preview' in args:
        for o in c.objects:
            if o.type == 'MESH': o.hide_render = not o.name.endswith('_3')
        shot('knight_front.png', (0, 0, .95), 4.6, 28, 6, 62, (900, 1200)); shot('knight_back.png', (0, 0, .95), 4.6, 205, 8, 62, (900, 1200))
        shot('knight_bust.png', (0, 0, 1.55), 1.9, 32, 4, 70, (1100, 1000))
        for t in (1, 2):
            for o in c.objects:
                if o.type == 'MESH': o.hide_render = not o.name.endswith('_%d' % t)
            shot('knight_tier%d.png' % t, (0, 0, .95), 4.6, 28, 6, 62, (900, 1200))

if __name__ == '__main__':
    t = time.time(); sel = [a for a in args if a != 'preview'] or ['swords', 'effects', 'body']
    for s in sel: globals()[s]()
    print('DONE %.1fs' % (time.time() - t))
