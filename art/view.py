"""blender -b --factory-startup -P art/fit.py -- <out folder> <set|all> [look] [icons] [blend=<folder>] [game=<assets>]
Builds an armour set from gear.py: game mesh, texture, item icons and a preview on a plain body."""
import sys, os, time
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from kit import *
import numpy as np
import gear

ART = os.path.dirname(os.path.abspath(__file__))
argv = sys.argv[sys.argv.index('--') + 1:]
OUT, WHAT = argv[0], argv[1].split(',')
OPT = dict(a.split('=') if '=' in a else (a, '1') for a in argv[2:])
GAME = OPT.get('game', os.path.join(ART, '..', 'src', 'main', 'resources', 'assets', 'aetherfall'))


def light(c, size, key=1.0):
    w = bpy.data.worlds.new('World')
    bpy.context.scene.world = w
    w.use_nodes = True
    w.node_tree.nodes['Background'].inputs[0].default_value = (.10, .11, .15, 1)
    for loc, col, power, sz in (((-1.4, -2.2, 1.6), (1, .95, .86), 130 * key, 1.2), ((2.0, -1.0, .5), (.6, .7, 1), 45, 1.6), ((1.2, 2.2, 1.7), (.6, .72, 1), 130, .9)):
        l = bpy.data.lights.new('l', 'AREA')
        l.energy, l.color, l.size = power * size * size / 4, col, sz * size
        o = bpy.data.objects.new('l', l)
        o.location = V(c) + V(loc) * size
        o.rotation_euler = (V(c) - o.location).to_track_quat('-Z', 'Y').to_euler()
        bpy.context.collection.objects.link(o)


def camera(path, c, dist, angle, high, res, lens=60, ortho=None):
    sc = bpy.context.scene
    cam = bpy.data.objects.get('Cam')
    if not cam:
        cam = bpy.data.objects.new('Cam', bpy.data.cameras.new('Cam'))
        bpy.context.collection.objects.link(cam)
        sc.camera = cam
    a = math.radians(angle)
    cam.location = V(c) + V((math.sin(a) * dist, -math.cos(a) * dist, high))
    cam.rotation_euler = (V(c) - cam.location).to_track_quat('-Z', 'Y').to_euler()
    cam.data.lens = lens
    cam.data.type = 'ORTHO' if ortho else 'PERSP'
    if ortho:
        cam.data.ortho_scale = ortho
    sc.render.resolution_x, sc.render.resolution_y = res
    sc.render.film_transparent = True
    sc.render.image_settings.file_format = 'PNG'
    sc.render.image_settings.color_mode = 'RGBA'
    sc.render.filepath = path
    bpy.ops.render.render(write_still=True)


def icon(source, path, px=32, outline=(.03, .03, .06)):
    """Shrinks a large picture to an item icon with a dark outline."""
    im = bpy.data.images.load(source)
    n = im.size[0]
    a = np.array(im.pixels[:], np.float32).reshape(n, n, 4)
    bpy.data.images.remove(im)
    inner = px - 2
    k = n // inner
    a = a[:k * inner, :k * inner]
    a[..., :3] *= a[..., 3:]
    s = a.reshape(inner, k, inner, k, 4).mean((1, 3))
    full = np.zeros((px, px, 4), np.float32)
    al = s[..., 3:]
    rgb_ = s[..., :3] / np.maximum(al, 1e-4)
    grey = rgb_.mean(-1, keepdims=True)
    rgb_ = np.clip(grey + (rgb_ - grey) * 1.18, 0, 1)
    rgb_ = np.clip((rgb_ - .5) * 1.12 + .54, 0, 1)
    solid = (al > .42).astype(np.float32)
    full[1:-1, 1:-1, :3] = rgb_ * solid
    full[1:-1, 1:-1, 3:] = solid
    m = full[..., 3]
    grow = np.zeros_like(m)
    for dy, dx in ((0, 1), (0, -1), (1, 0), (-1, 0)):
        grow = np.maximum(grow, np.roll(np.roll(m, dy, 0), dx, 1))
    rim = (grow > 0) & (m == 0)
    full[rim, :3] = outline
    full[rim, 3] = 1
    o = bpy.data.images.new('icon', px, px, alpha=True)
    o.alpha_mode = 'STRAIGHT'
    o.pixels = full.ravel()
    o.filepath_raw = path
    o.file_format = 'PNG'
    o.save()
    bpy.data.images.remove(o)


def only(ob, piece):
    """A copy that keeps one piece of the set."""
    c = ob.copy()
    c.data = ob.data.copy()
    c.hide_render = False
    bpy.context.collection.objects.link(c)
    keep = {g.index for g in ob.vertex_groups if g.name.startswith(piece + '.')}
    bm = bmesh.new()
    bm.from_mesh(c.data)
    d = bm.verts.layers.deform.verify()
    bmesh.ops.delete(bm, geom=[v for v in bm.verts if not any(k in keep for k in v[d].keys())], context='VERTS')
    bm.to_mesh(c.data)
    bm.free()
    return c


def body():
    s = Sculpt('body', gear.BODY)
    paint('dummy', '#2a1c16', '#8a6450', '#c79f86', 'skin', 8, .1)
    for c, z in (((0, 0, 1.75), (.5, .5, .5)), ((0, 0, 1.125), (.5, .25, .75)), ((.375, 0, 1.125), (.25, .25, .75)), ((-.375, 0, 1.125), (.25, .25, .75)), ((.11875, 0, .375), (.25, .25, .75)), ((-.11875, 0, .375), (.25, .25, .75))):
        s.box('root', 'dummy', c, z, bevel=0)
    return mesh(s, None, 128)


if __name__ == '__main__':
    for name, fn in gear.SETS.items():
        if WHAT != ['all'] and name not in WHAT:
            continue
        t = time.time()
        reset()
        s = Sculpt(name, gear.BODY)
        fn(s)
        ob = mesh(s, None, 512)
        for d in ('textures/gear', 'gear', 'textures/item'):
            os.makedirs(os.path.join(GAME, d), exist_ok=True)
        img = bake(ob, 512, os.path.join(GAME, 'textures', 'gear', name + '.png'))
        finish(ob, img)
        corners, quads = export(ob, s.joints, os.path.join(GAME, 'gear', name + '.afm'))
        print(f'BUILT {name}: {corners} corners, {quads} quads, {time.time() - t:.1f}s', flush=True)
        os.makedirs(OUT, exist_ok=True)
        sc = bpy.context.scene
        sc.cycles.samples = 16
        sc.cycles.use_denoising = True
        light((0, 0, 1), 2)
        if 'icons' in OPT:
            ob.hide_render = True
            for piece in ('helm', 'chest', 'legs', 'feet'):
                c = only(ob, piece)
                pts = [v.co for v in c.data.vertices]
                a = math.radians(-24)
                view = V((math.sin(a), -math.cos(a), .32)).normalized()
                x = V((0, 0, 1)).cross(view).normalized()
                y = view.cross(x)
                us, vs = [p.dot(x) for p in pts], [p.dot(y) for p in pts]
                mid = x * (max(us) + min(us)) / 2 + y * (max(vs) + min(vs)) / 2
                span = max(max(us) - min(us), max(vs) - min(vs)) * 1.03
                raw = os.path.join(OUT, f'{name}_{piece}_raw.png')
                camera(raw, mid, 4, -24, 4 * .32, (240, 240), ortho=span)
                icon(raw, os.path.join(GAME, 'textures', 'item', f'{name}_{piece}.png'))
                bpy.data.objects.remove(c)
            ob.hide_render = False
        if 'blend' in OPT:
            os.makedirs(OPT['blend'], exist_ok=True)
            img.pack()
            bpy.ops.wm.save_as_mainfile(filepath=os.path.join(OPT['blend'], 'gear_' + name + '.blend'), compress=True)
        if 'look' in OPT:
            body()
            for i, a in enumerate((-30, 152)):
                camera(os.path.join(OUT, f'{name}_{i}.png'), (0, 0, 1.08), 5.6, a, .5, (420, 540), 78)
        print(f'DONE {name} {time.time() - t:.1f}s', flush=True)
