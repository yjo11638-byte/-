"""blender -b --factory-startup -P art/sheet.py -- <folder with pictures> <out.png> <tail> <cols> <cell width>: every boss with its name on one page"""
import bpy, os, sys, re, math
folder, out, tail, cols, cw = sys.argv[sys.argv.index('--') + 1:][:5]
cols, cw = int(cols), int(cw)
src = open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'hall.py'), encoding='utf8').read()
names = re.findall(r"\('(\w+)', '([^']+)', ([\d.]+)\)", src[:src.index('THEME')])
names = [n for n in names if os.path.exists(os.path.join(folder, n[0] + tail + '.png'))]
bpy.ops.wm.read_factory_settings(use_empty=True)
sc = bpy.context.scene
font = bpy.data.fonts.load(r'C:\Windows\Fonts\malgunbd.ttf')
rows = math.ceil(len(names) / cols)
def flat(name, image=None, color=None):
    m = bpy.data.materials.new(name); m.use_nodes = True; t = m.node_tree; t.nodes.clear()
    o, e = t.nodes.new('ShaderNodeOutputMaterial'), t.nodes.new('ShaderNodeEmission')
    if image:
        i = t.nodes.new('ShaderNodeTexImage'); i.image = image; t.links.new(i.outputs[0], e.inputs[0])
    else:
        e.inputs[0].default_value = (*color, 1)
    t.links.new(e.outputs[0], o.inputs[0]); return m
W, H = 1.6, .9
ink, dim = flat('ink', color=(.95, .80, .50)), flat('dim', color=(.45, .47, .52))
for i, (key, label, tall) in enumerate(names):
    last = len(names) % cols if i // cols == rows - 1 and len(names) % cols else cols
    x, y = (i % cols + (cols - last) / 2) * (W + .03), -(i // cols) * (H + .17)
    me = bpy.data.meshes.new(key); me.from_pydata([(x, y, 0), (x + W, y, 0), (x + W, y + H, 0), (x, y + H, 0)], [], [(0, 1, 2, 3)])
    me.uv_layers.new().data.foreach_set('uv', [0, 0, 1, 0, 1, 1, 0, 1])
    me.materials.append(flat(key, bpy.data.images.load(os.path.join(folder, key + tail + '.png'))))
    sc.collection.objects.link(bpy.data.objects.new(key, me))
    for text, size, dx, al, m in ((label, .070, .03, 'LEFT', ink), (f'{float(tall):.1f}블록', .055, W - .03, 'RIGHT', dim)):
        c = bpy.data.curves.new(text, 'FONT'); c.body, c.font, c.size, c.align_x = text, font, size, al; c.materials.append(m)
        o = bpy.data.objects.new(text, c); o.location = (x + dx, y - .085, .01); sc.collection.objects.link(o)
tw, th = cols * (W + .03) + .03, rows * (H + .17) + .03
cam = bpy.data.objects.new('c', bpy.data.cameras.new('c')); cam.data.type = 'ORTHO'; cam.data.ortho_scale = max(tw, th)
cam.location = (tw / 2 - .03, H + .03 - th / 2, 5); sc.collection.objects.link(cam); sc.camera = cam
w = bpy.data.worlds.new('w'); sc.world = w; w.use_nodes = True; w.node_tree.nodes['Background'].inputs[0].default_value = (.004, .0045, .006, 1)
sc.render.engine = 'BLENDER_EEVEE'; sc.eevee.taa_render_samples = 8; sc.view_settings.view_transform = 'Standard'
sc.render.resolution_x = cw * cols; sc.render.resolution_y = int(cw * cols * th / tw)
sc.render.image_settings.file_format = 'PNG' if out.endswith('png') else 'JPEG'
sc.render.filepath = out; bpy.ops.render.render(write_still=True); print('SHEET', len(names))