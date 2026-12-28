import bpy, math, sys
out = sys.argv[-1]
bpy.ops.wm.read_factory_settings(use_empty=True)
sc = bpy.context.scene
def metal(name, base, rough, glow=None, power=0):
    m = bpy.data.materials.new(name); m.use_nodes = True
    n = m.node_tree.nodes; b = n.get('Principled BSDF')
    b.inputs['Base Color'].default_value = (*base, 1); b.inputs['Metallic'].default_value = 1; b.inputs['Roughness'].default_value = rough
    if glow:
        b.inputs['Emission Color'].default_value = (*glow, 1); b.inputs['Emission Strength'].default_value = power
    else:
        t = n.new('ShaderNodeTexNoise'); t.inputs['Scale'].default_value = 9; t.inputs['Detail'].default_value = 8
        r = n.new('ShaderNodeMapRange'); r.inputs['To Min'].default_value = rough - .1; r.inputs['To Max'].default_value = rough + .16
        m.node_tree.links.new(t.outputs['Fac'], r.inputs['Value']); m.node_tree.links.new(r.outputs['Result'], b.inputs['Roughness'])
        p = n.new('ShaderNodeBump'); p.inputs['Strength'].default_value = .10; m.node_tree.links.new(t.outputs['Fac'], p.inputs['Height']); m.node_tree.links.new(p.outputs['Normal'], b.inputs['Normal'])
    return m
gold = metal('gold', (.95, .62, .24), .24); pale = metal('pale', (1, .86, .58), .16); star = metal('star', (.5, .8, 1), .2, (.45, .78, 1), 5)
def text(body, size, y, space, font, mat, depth, bevel):
    c = bpy.data.curves.new(body, 'FONT'); c.body = body; c.font = bpy.data.fonts.load(font); c.size = size; c.align_x = 'CENTER'; c.align_y = 'CENTER'; c.space_character = space
    c.extrude = depth; c.bevel_depth = bevel; c.bevel_resolution = 3
    o = bpy.data.objects.new(body, c); sc.collection.objects.link(o); o.location = (0, y, 0); c.materials.append(mat); return o
text('AETHERFALL', 1.5, 0, 1.12, r'C:\Windows\Fonts\palab.ttf', gold, .10, .028)
def spike(pts, z, h, mat):
    me = bpy.data.meshes.new('m'); n = len(pts)
    v = [(x, y, z) for x, y in pts] + [(sum(p[0] for p in pts) / n, sum(p[1] for p in pts) / n, z + h)] + [(sum(p[0] for p in pts) / n, sum(p[1] for p in pts) / n, z - h)]
    me.from_pydata(v, [], [(i, (i + 1) % n, n) for i in range(n)] + [((i + 1) % n, i, n + 1) for i in range(n)]); me.materials.append(mat)
    o = bpy.data.objects.new('m', me); sc.collection.objects.link(o)
def starry(x, y, a, b, mat, z=0, h=.12, k=4):
    spike([(x + (a if i % 2 == 0 else b) * math.sin(math.pi * i / k), y + (a if i % 2 == 0 else b) * math.cos(math.pi * i / k)) for i in range(2 * k)], z, h, mat)
starry(0, 1.42, .52, .10, pale, 0, .14); starry(0, 1.42, .20, .06, star, .08, .10)
for s in (-1, 1):
    spike([(s * .62, 1.42), (s * .9, 1.47), (s * 4.7, 1.425), (s * .9, 1.37)], 0, .05, gold)
    spike([(s * 1.85, -1.2), (s * 2.1, -1.165), (s * 4.7, -1.195), (s * 2.1, -1.235)], 0, .04, gold)
    starry(s * 1.6, -1.2, .12, .035, pale, 0, .06)
    starry(s * 1.35, 1.42, .15, .04, pale, .04, .07)
w = bpy.data.worlds.new('w'); sc.world = w; w.use_nodes = True; nt = w.node_tree; bg = nt.nodes['Background']
g = nt.nodes.new('ShaderNodeTexGradient'); m = nt.nodes.new('ShaderNodeMapping'); c = nt.nodes.new('ShaderNodeTexCoord'); r = nt.nodes.new('ShaderNodeValToRGB')
m.inputs['Rotation'].default_value = (0, 0, math.radians(90)); m.inputs['Location'].default_value = (.5, 0, 0); m.inputs['Scale'].default_value = (.5, .5, .5)
e = r.color_ramp.elements; e[0].color = (.02, .03, .09, 1); e[0].position = .25; e[1].color = (1, .86, .62, 1); e[1].position = .92
q = r.color_ramp.elements.new(.55); q.color = (.10, .13, .28, 1); q = r.color_ramp.elements.new(.7); q.color = (.95, .55, .22, 1)
for a, b in ((c.outputs['Generated'], m.inputs['Vector']), (m.outputs['Vector'], g.inputs['Vector']), (g.outputs['Color'], r.inputs['Fac']), (r.outputs['Color'], bg.inputs['Color'])): nt.links.new(a, b)
bg.inputs['Strength'].default_value = .9
for loc, col, pw, size in (((-5, 5, 6), (1, .85, .6), 700, 3), ((6, -2, 5), (.45, .65, 1), 420, 4), ((0, 0, 9), (1, .95, .9), 260, 6)):
    l = bpy.data.lights.new('l', 'AREA'); l.energy = pw; l.color = col; l.size = size; o = bpy.data.objects.new('l', l); sc.collection.objects.link(o); o.location = loc
    d = -o.location; o.rotation_euler = d.to_track_quat('-Z', 'Y').to_euler()
cam = bpy.data.cameras.new('c'); cam.type = 'ORTHO'; cam.ortho_scale = 11.2; o = bpy.data.objects.new('c', cam); sc.collection.objects.link(o); o.location = (0, .22, 10); sc.camera = o
sc.render.engine = 'CYCLES'; sc.cycles.samples = 96; sc.cycles.use_denoising = True
sc.render.film_transparent = True; sc.render.resolution_x = 1680; sc.render.resolution_y = 560; sc.view_settings.view_transform = 'AgX'; sc.view_settings.look = 'AgX - Punchy'
sc.render.image_settings.file_format = 'PNG'; sc.render.image_settings.color_mode = 'RGBA'; sc.render.filepath = out; bpy.ops.render.render(write_still=True); print('LOGO DONE')