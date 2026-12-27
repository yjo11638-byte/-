"""blender -b --factory-startup -P art/gaze.py -- <blend folder> <out folder> <names> [views=front,face,back] [clip=idle:0] [w=640]
Quick lit pictures of finished bosses, each one alone in the dark."""
import bpy, math, os, sys
from mathutils import Vector as V
argv = sys.argv[sys.argv.index('--') + 1:]
FROM, OUT, NAMES = argv[:3]
OPT = dict(a.split('=') for a in argv[3:])
W = int(OPT.get('w', 640))
VIEWS = {'front': (-26, .50, 1.0, .04), 'face': (-20, .0, .36, .0), 'back': (152, .50, 1.0, .10), 'side': (-84, .50, 1.0, .04), 'low': (-20, .46, .92, -.30)}
os.makedirs(OUT, exist_ok=True)
for name in NAMES.split(','):
    bpy.ops.wm.read_factory_settings(use_empty=True)
    sc = bpy.context.scene
    with bpy.data.libraries.load(os.path.join(FROM, name + '.blend'), link=False) as (src, dst):
        dst.objects = [n for n in src.objects if n == name or n == 'Rig']
        dst.actions = src.actions
    rig = next(o for o in dst.objects if o.type == 'ARMATURE')
    body = next(o for o in dst.objects if o.type == 'MESH')
    for o in (rig, body):
        sc.collection.objects.link(o)
    clip, frame = OPT.get('clip', 'menace:0').split(':')
    act = next((q for q in bpy.data.actions if q.name.split('_', 1)[1].startswith(clip)), None) or next(q for q in bpy.data.actions if q.name.split('_', 1)[1].startswith('idle'))
    rig.animation_data.action = act
    sc.frame_set(int(frame))
    for m in body.data.materials:
        if m.name.split('.')[0].endswith('_glow'):
            m.node_tree.nodes['Principled BSDF'].inputs['Emission Strength'].default_value = 1.5
    dg = bpy.context.evaluated_depsgraph_get()
    e = body.evaluated_get(dg)
    me = e.to_mesh()
    pts = [e.matrix_world @ v.co for v in me.vertices]
    e.to_mesh_clear()
    lo, hi = [V((f(p[i] for p in pts) for i in range(3))) for f in (min, max)]
    head = rig.matrix_world @ rig.pose.bones['head'].head if 'head' in rig.pose.bones else V((0, 0, hi.z * .8))
    w = bpy.data.worlds.new('w')
    sc.world = w
    w.use_nodes = True
    t = w.node_tree
    bg = t.nodes['Background']
    env = t.nodes.new('ShaderNodeTexEnvironment')
    env.image = bpy.data.images.load(os.path.join(bpy.utils.resource_path('LOCAL'), 'datafiles', 'studiolights', 'world', 'studio.exr'))
    t.links.new(env.outputs[0], bg.inputs[0])
    bg.inputs[1].default_value = .55
    dark = t.nodes.new('ShaderNodeBackground')
    dark.inputs[0].default_value = (.020, .023, .034, 1)
    mixn, path = t.nodes.new('ShaderNodeMixShader'), t.nodes.new('ShaderNodeLightPath')
    t.links.new(path.outputs['Is Camera Ray'], mixn.inputs[0])
    t.links.new(bg.outputs[0], mixn.inputs[1])
    t.links.new(dark.outputs[0], mixn.inputs[2])
    t.links.new(mixn.outputs[0], next(n for n in t.nodes if n.type == 'OUTPUT_WORLD').inputs[0])
    for turn, col, power in (((52, 0, -34), (1, .87, .72), 3.4), ((-58, 0, 28), (.50, .68, 1), 4.6), ((-50, 0, -40), (.65, .75, 1), 2.4)):
        l = bpy.data.lights.new('sun', 'SUN')
        l.energy, l.color, l.angle = power, col, .05
        o = bpy.data.objects.new('sun', l)
        o.rotation_euler = [math.radians(q) for q in turn]
        sc.collection.objects.link(o)
    g = bpy.data.node_groups.new('bloom', 'CompositorNodeTree')
    g.interface.new_socket('Image', in_out='OUTPUT', socket_type='NodeSocketColor')
    a, b, c = [g.nodes.new(k) for k in ('CompositorNodeRLayers', 'CompositorNodeGlare', 'NodeGroupOutput')]
    for key, val in (('Type', 'Bloom'), ('Quality', 'High'), ('Threshold', 1.0), ('Strength', .45), ('Size', .55)):
        b.inputs[key].default_value = val
    g.links.new(a.outputs['Image'], b.inputs['Image'])
    g.links.new(b.outputs['Image'], c.inputs[0])
    sc.compositing_node_group = g
    sc.render.engine = 'BLENDER_EEVEE'
    sc.eevee.taa_render_samples = 24
    sc.view_settings.view_transform = 'AgX'
    sc.view_settings.look = 'AgX - Medium High Contrast'
    sc.view_settings.exposure = .35
    sc.render.resolution_x, sc.render.resolution_y = W, int(W * 1.15)
    if 'flat' in OPT:
        sc.view_settings.view_transform = 'Standard'
    cam = bpy.data.objects.new('cam', bpy.data.cameras.new('cam'))
    cam.data.lens = 60
    sc.collection.objects.link(cam)
    sc.camera = cam
    size = max(hi.z - min(0, lo.z), (hi.x - lo.x) * 1.10)
    for v in OPT.get('views', 'front').split(','):
        ang, at, far, up = VIEWS[v]
        a_ = math.radians(ang)
        aim = V(((lo.x + hi.x) / 2, 0, hi.z * at)) if at else head + V((0, 0, .10))
        d = size * 2.0 * far if at else float(OPT.get('near', 1.45))
        cam.location = aim + V((math.sin(a_) * d, -math.cos(a_) * d, up * d))
        cam.rotation_euler = (aim - cam.location).to_track_quat('-Z', 'Y').to_euler()
        sc.render.filepath = os.path.join(OUT, f'{name}_{v}.png')
        bpy.ops.render.render(write_still=True)
print('LOOKED', NAMES)