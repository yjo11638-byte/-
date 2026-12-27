"""blender -b --factory-startup -P art/hall.py -- <folder with the boss .blend files> <out.blend> [picture.png]
Every boss side by side at its real size in blocks, with a player for scale."""
import bpy, math, os, sys
from mathutils import Vector as V
FROM, TO, *SHOT = sys.argv[sys.argv.index('--') + 1:]
ROWS = (
    (0.0, 0.0, (('neria', '균열의 사냥꾼 네리아', 5.0), ('kaan', '밀림의 수호자 카안', 5.6), ('valgar', '강철맹세 발가르', 5.6), ('sentinel', '타락한 파수꾼', 5.2), ('hakuren', '벚꽃 검귀 하쿠렌', 5.6), ('seraphine', '별을 잃은 세라핀', 5.4))),
    (12.0, 6.8, (('iskaria', '얼음 여왕 이스카리아', 6.6), ('morgas', '망각의 군주 모르가스', 6.4), ('aldric', '망국의 왕 알드릭', 6.3), ('bron', '투신 브론', 7.2), ('malakai', '검은 주교 말라카이', 6.6), ('setra', '태양왕 세트라', 6.8))),
    (25.0, 15.6, (('stag_lord', '별의 수호령 엘드린', 6.4), ('prism_lord', '수정 심장 프리즈마', 6.6), ('ignis', '재앙의 군주 이그니스', 7.6), ('fallen_lord', '추락한 하늘 아스테리온', 9.6), ('tyrant_lord', '용암 폭군 바르칸', 7.4), ('empress_lord', '달서리 여제 셀레네', 7.2), ('eye_lord', '심연의 눈 오르보스', 6.6))),
)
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


stage = bpy.data.collections.new('무대')
sc.collection.children.link(stage)
stone, gold = plain('돌', (.011, .011, .013), .95), plain('이름표', (1, .78, .42), .4, 0, 1.6)
gap, total = 1.0, 0
for depth, high, row in ROWS:
    got = []
    for key, label, tall in row:
        path = os.path.join(FROM, key + '.blend')
        if not os.path.exists(path):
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
        e.to_mesh_clear()
        got.append((key, label, tall, rig, body, lo, hi, col))
        print(f'{key}: {hi.x - lo.x:.1f} wide, {hi.z - lo.z:.1f} high, {len(pts)} points', flush=True)
    wide = sum(g[6].x - g[5].x for g in got) + gap * (len(got) - 1)
    total = max(total, wide)
    x = -wide / 2
    for key, label, tall, rig, body, lo, hi, col in got:
        c = x - lo.x
        rig.location = (c, depth, high)
        x += hi.x - lo.x + gap
        words(col, label, (c, depth - 4.1, high + .16), .62, gold)
        cam = bpy.data.objects.new('카메라 ' + label, bpy.data.cameras.new('카메라 ' + label))
        cam.data.lens = 50
        size = max(hi.z, (hi.x - lo.x) * .80)
        aim = V((c + (lo.x + hi.x) / 2, depth, high + hi.z * .50))
        cam.location = aim + V((-size * .55, -size * 1.75, size * .06))
        cam.rotation_euler = (aim - cam.location).to_track_quat('-Z', 'Y').to_euler()
        col.objects.link(cam)
        cam['boss'], cam['aim'] = key, list(aim)
        cam.hide_set(True)
        rig.hide_set(True)
    cube(stage, '단', (-75, depth - 4.6, -.5), (75, depth + 10, high), stone)
# a player, 1.8 blocks tall, for scale
who = plain('플레이어', (.10, .36, .62), .8)
skin = plain('플레이어 얼굴', (.62, .42, .30), .8)
for name, lo, hi, m in (('다리', (-.25, -.125, 0), (.25, .125, .72), who), ('몸', (-.25, -.125, .72), (.25, .125, 1.40), who), ('팔', (-.5, -.12, .72), (.5, .12, 1.39), skin), ('머리', (-.23, -.23, 1.40), (.23, .23, 1.86), skin)):
    o = cube(stage, '플레이어 ' + name, lo, hi, m)
    o.location = (0, -6.2, -.0)
words(stage, '플레이어 크기', (0, -6.9, .06), .34, gold)
cube(stage, '앞마당', (-75, -40, -.5), (75, -4.6, 0), stone)

# light: a studio for the metal to mirror, a warm key and a cold light from behind each row
w = bpy.data.worlds.new('하늘')
sc.world = w
w.use_nodes = True
t = w.node_tree
bg = t.nodes['Background']
env = t.nodes.new('ShaderNodeTexEnvironment')
env.image = bpy.data.images.load(os.path.join(bpy.utils.resource_path('LOCAL'), 'datafiles', 'studiolights', 'world', 'studio.exr'))
env.image.pack()
t.links.new(env.outputs[0], bg.inputs[0])
bg.inputs[1].default_value = .55
dark = t.nodes.new('ShaderNodeBackground')
dark.inputs[0].default_value = (.010, .012, .020, 1)
mixn, path = t.nodes.new('ShaderNodeMixShader'), t.nodes.new('ShaderNodeLightPath')
t.links.new(path.outputs['Is Camera Ray'], mixn.inputs[0])
t.links.new(bg.outputs[0], mixn.inputs[1])
t.links.new(dark.outputs[0], mixn.inputs[2])
t.links.new(mixn.outputs[0], next(n for n in t.nodes if n.type == 'OUTPUT_WORLD').inputs[0])
for name, turn, col, power in (('햇빛', (52, 0, -34), (1, .87, .72), 3.4), ('뒷빛', (-58, 0, 28), (.50, .68, 1), 4.2)):
    l = bpy.data.lights.new(name, 'SUN')
    l.energy, l.color, l.angle = power, col, .05
    o = bpy.data.objects.new(name, l)
    o.rotation_euler = [math.radians(q) for q in turn]
    stage.objects.link(o)

cam = bpy.data.objects.new('카메라 전체', bpy.data.cameras.new('카메라 전체'))
cam.data.lens, cam.data.clip_end = 40, 500
aim = V((0, 11, 13.2))
cam.location = (0, -total * .95, 18)
cam.rotation_euler = (aim - cam.location).to_track_quat('-Z', 'Y').to_euler()
stage.objects.link(cam)
cam['aim'] = list(aim)
sc.camera = cam
for m in bpy.data.materials:                              # strong enough to shine, not so strong that the colour burns out
    if m.name.split('.')[0].endswith('_glow'):
        m.node_tree.nodes['Principled BSDF'].inputs['Emission Strength'].default_value = 1.5
try:                                                      # a soft bloom around everything that glows
    g = bpy.data.node_groups.new('번짐', 'CompositorNodeTree')
    g.interface.new_socket('Image', in_out='OUTPUT', socket_type='NodeSocketColor')
    a, b, c = [g.nodes.new(k) for k in ('CompositorNodeRLayers', 'CompositorNodeGlare', 'NodeGroupOutput')]
    print('glare', [i.name for i in b.inputs])
    for key, val in (('Type', 'Bloom'), ('Quality', 'High'), ('Threshold', 1.0), ('Strength', .45), ('Size', .55), ('Saturation', 1.0)):
        if key in b.inputs:
            b.inputs[key].default_value = val
    g.links.new(a.outputs['Image'], b.inputs['Image'])
    g.links.new(b.outputs['Image'], c.inputs[0])
    sc.compositing_node_group = g
except Exception as e:
    print('no bloom:', repr(e))
sc.render.engine = 'BLENDER_EEVEE' if 'BLENDER_EEVEE' in {e.identifier for e in bpy.types.RenderSettings.bl_rna.properties['engine'].enum_items} else 'BLENDER_EEVEE_NEXT'
sc.render.resolution_x, sc.render.resolution_y = 1920, 1080
sc.view_settings.view_transform = 'AgX'
sc.view_settings.look = 'AgX - Medium High Contrast'
sc.view_settings.exposure = .35
sc.frame_start, sc.frame_end = 0, 119
sc.eevee.taa_render_samples = 32
bpy.data.orphans_purge(do_recursive=True)
bpy.data.use_autopack = False                             # the font stays on this computer, it is not copied into the file
bpy.ops.wm.save_as_mainfile(filepath=TO, compress=True, relative_remap=False)
print('SAVED', TO, round(os.path.getsize(TO) / 1e6, 1), 'MB', flush=True)
if SHOT:
    sc.render.filepath = SHOT[0]
    bpy.ops.render.render(write_still=True)
    for o in [o for o in sc.objects if o.type == 'CAMERA' and o.get('boss') in SHOT[1:]]:
        sc.camera = o
        sc.render.resolution_x, sc.render.resolution_y = 900, 1000
        sc.render.filepath = SHOT[0][:-4] + '_' + o['boss'] + '.png'
        bpy.ops.render.render(write_still=True)