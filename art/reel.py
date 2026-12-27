"""blender -b --factory-startup -P art/reel.py -- <blend folder> <out folder> <names> [clips=slam:24+...] [w=300]
Every move of a boss at its telling moments on one page, and how far each one tears the surface or sinks into the ground."""
import bpy, math, os, sys
import numpy as np
from mathutils import Vector as V
argv = sys.argv[sys.argv.index('--') + 1:]
FROM, OUT, NAMES = argv[:3]
OPT = dict(a.split('=') for a in argv[3:])
W = int(OPT.get('w', 300))
CLIPS = OPT.get('clips', 'walk:8+rush:6+slam:14+slam:24+cast:24+line:24+nova:36+shoot:10+roar:20+rise:16+sweep:20+thrust:20+stomp:18+leap:30+beam:8+stun:20+fall:20+fall:46').split('+')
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
    acts = {q.name.split('.')[0].split('_', 1)[1]: q for q in bpy.data.actions}
    n = len(body.data.vertices)
    e = np.empty(len(body.data.edges) * 2, np.int32)
    body.data.edges.foreach_get('vertices', e)
    e = e.reshape(-1, 2)
    def shape():
        dg = bpy.context.evaluated_depsgraph_get()
        ev = body.evaluated_get(dg)
        me = ev.to_mesh()
        p = np.empty(n * 3, np.float32)
        me.vertices.foreach_get('co', p)
        ev.to_mesh_clear()
        return p.reshape(-1, 3)
    rig.data.pose_position = 'REST'
    bpy.context.view_layer.update()
    r = shape()
    rest = np.linalg.norm(r[e[:, 0]] - r[e[:, 1]], axis=1) + 1e-5
    rig.data.pose_position = 'POSE'
    top = r[:, 2].max()
    sc.render.engine = 'BLENDER_WORKBENCH'
    sc.display.shading.light = 'STUDIO'
    sc.display.shading.color_type = 'TEXTURE'
    sc.display.shading.show_shadows = True
    sc.render.resolution_x = sc.render.resolution_y = W
    sc.render.film_transparent = False
    w = bpy.data.worlds.new('w'); sc.world = w; w.color = (.10, .11, .14)
    sc.view_settings.view_transform = 'Standard'
    sc.view_settings.exposure = 1.0
    cam = bpy.data.objects.new('cam', bpy.data.cameras.new('cam'))
    cam.data.lens = 50
    sc.collection.objects.link(cam)
    sc.camera = cam
    page, line, why = [], [], {}
    names = [g.name for g in body.vertex_groups]
    owner = {v: body.data.materials[q.material_index].name for q in body.data.polygons for v in q.vertices}
    d = max(top, 3.0) * 2.3
    for c in CLIPS:
        k, f = c.split(':')
        if k not in acts:
            line.append(k + ' missing')
            continue
        rig.animation_data.action = acts[k]
        sc.frame_set(int(f))
        p = shape()
        now = np.linalg.norm(p[e[:, 0]] - p[e[:, 1]], axis=1)
        torn = (now > rest * 2.2) & (now - rest > .06)
        line.append('%s@%s torn %d low %.2f' % (k, f, torn.sum(), p[:, 2].min()))
        for q in np.nonzero(torn)[0]:
            v = e[q, 0]
            n_ = '%s/%s' % (owner.get(int(v), '?'), '+'.join(sorted(names[g.group] for g in body.data.vertices[int(v)].groups)))
            why[n_] = why.get(n_, 0) + 1
        aim = V((0, -.2, top * .42))
        cam.location = aim + V((-math.sin(math.radians(32)) * d, -math.cos(math.radians(32)) * d, d * .10))
        cam.rotation_euler = (aim - cam.location).to_track_quat('-Z', 'Y').to_euler()
        sc.render.filepath = os.path.join(OUT, 'one.%s.png' % name)
        bpy.ops.render.render(write_still=True)
        im = bpy.data.images.load(sc.render.filepath, check_existing=False)
        q = np.empty(W * W * 4, np.float32)
        im.pixels.foreach_get(q)
        page.append(q.reshape(W, W, 4))
        bpy.data.images.remove(im)
    os.remove(sc.render.filepath)
    cols = 6
    rows = math.ceil(len(page) / cols)
    full = np.zeros((rows * W, cols * W, 4), np.float32)
    full[..., 3] = 1
    for i, q in enumerate(page):
        y = rows - 1 - i // cols
        full[y * W:(y + 1) * W, i % cols * W:(i % cols + 1) * W] = q
    im = bpy.data.images.new('page', cols * W, rows * W)
    im.pixels.foreach_set(full.ravel())
    im.filepath_raw, im.file_format = os.path.join(OUT, name + '.png'), 'PNG'
    im.save()
    print('REEL', name, '; '.join(line), flush=True)
    print('WHY', name, sorted(((c, n) for n, c in why.items()), reverse=True)[:7], flush=True)