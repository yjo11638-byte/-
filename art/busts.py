"""blender -b --factory-startup -P art/busts.py -- out.png name... : single heads on a table, to judge the sculpting."""
import bpy, math, os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
OUT, *WHO = sys.argv[sys.argv.index('--') + 1:]
bpy.ops.wm.read_factory_settings(use_empty=True)
import kit
kit.RELIEF = True
from heads import *
import wear
TRY = {
    'young': lambda s: face(s, 'x_skin', 'void', 'x_glow', old=0, stern=0),
    'shut': lambda s: face(s, 'x_skin', 'void', None, old=.1, stern=0, closed=True),
    'old': lambda s: face(s, 'x_skin', 'void', 'x_glow', old=1, stern=1.4, scar=True),
    'skull': lambda s: skull(s, 'x_bone', 'x_glow', gape=10),
    'fang': lambda s: skull(s, 'x_bone', 'x_glow', gape=16, fangs=True, brow=1.4),
    'oni': lambda s: oni(s, 'x_skin', 'void', 'x_glow', 'x_bone', horns='x_bone'),
    'beast': lambda s: beast(s, 'x_skin', 'x_glow', 'x_bone'),
    'beastskull': lambda s: beast(s, 'x_bone', 'x_glow', 'x_bone', skullish=True),
    'stag': lambda s: stagskull(s, 'x_bone', 'x_glow', m=Matrix.Translation((0, 0, 1.84)) @ Matrix.Rotation(math.radians(18), 4, 'X')),
}
colors = {'x_skin': ((.42, .36, .34), .55, 0), 'x_bone': ((.50, .44, .33), .6, 0), 'bone': ((.5, .44, .33), .6, 0), 'void': ((.002, .002, .003), .9, 0), 'x_glow': ((1, .55, .15), .5, 3)}
for n in colors:
    if n not in MATS:
        paint(n, '#111111', '#777777', '#eeeeee', 'skin', 8, .2)
sc = bpy.context.scene
mats = {}
for n, (c, r, e) in colors.items():
    m = bpy.data.materials.new(n)
    b = m.node_tree.nodes['Principled BSDF'] if m.node_tree else None
    if b is None:
        m.use_nodes = True
        b = m.node_tree.nodes['Principled BSDF']
    b.inputs['Base Color'].default_value, b.inputs['Roughness'].default_value = (*c, 1), r
    if e:
        b.inputs['Emission Color'].default_value, b.inputs['Emission Strength'].default_value = (*c, 1), e
    mats[n] = m
k = 0
for w in WHO:
    s = Sculpt(dict(wear.JOINTS) if hasattr(wear, 'JOINTS') else dict(JOINTS))
    TRY[w](s)
    for turn in (0, 38):
        for bone, mat, verts, faces, smooth, uv in s.parts:
            me = bpy.data.meshes.new('p')
            me.from_pydata([tuple(v) for v in verts], [], [tuple(f) for f in faces])
            for p in me.polygons:
                p.use_smooth = True
            me.materials.append(mats.get(mat) or mats['x_bone'])
            o = bpy.data.objects.new('p', me)
            o.location, o.rotation_euler = (k * .42, 0, 0), (0, 0, math.radians(turn))
            sc.collection.objects.link(o)
        k += 1
world = bpy.data.worlds.new('w')
sc.world = world
world.use_nodes = True
world.node_tree.nodes['Background'].inputs[0].default_value = (.03, .035, .05, 1)
for turn, col, p in (((58, 0, -40), (1, .9, .78), 4.0), ((-60, 0, 30), (.55, .7, 1), 3.5), ((70, 0, 60), (.6, .7, 1), .5)):
    l = bpy.data.lights.new('l', 'SUN')
    l.energy, l.color, l.angle = p, col, .06
    o = bpy.data.objects.new('l', l)
    o.rotation_euler = [math.radians(q) for q in turn]
    sc.collection.objects.link(o)
cam = bpy.data.objects.new('c', bpy.data.cameras.new('c'))
cam.data.type, cam.data.ortho_scale = 'ORTHO', k * .42
cam.location, cam.rotation_euler = ((k - 1) * .21, -4, 1.84), (math.radians(89), 0, 0)
sc.collection.objects.link(cam)
sc.camera = cam
sc.render.engine = 'BLENDER_EEVEE'
sc.render.resolution_x, sc.render.resolution_y = min(2000, 330 * k), int(min(2000, 330 * k) / k * 1.25)
sc.eevee.taa_render_samples = 24
sc.view_settings.view_transform = 'AgX'
sc.render.filepath = OUT
bpy.ops.render.render(write_still=True)
print('DONE', k)