"""Bakes one of the townspeople, writes the game's files and takes pictures."""
from folk import *
import kit

SIZE = 1024


def lamps(top):
    w = bpy.data.worlds.get('World') or bpy.data.worlds.new('World')
    bpy.context.scene.world = w
    w.use_nodes = True
    w.node_tree.nodes['Background'].inputs[0].default_value = (.42, .46, .55, 1)
    w.node_tree.nodes['Background'].inputs[1].default_value = .55
    for loc, col, power, size in (((-1.6, -2.4, 2.8), (1, .94, .84), 110, 1.0), ((2.2, -1.4, 1.4), (.72, .82, 1), 34, 1.6), ((1.0, 2.2, 2.6), (.9, .95, 1), 90, 1.0)):
        l = bpy.data.lights.new('l', 'AREA')
        l.energy, l.color, l.size = power, col, size
        o = bpy.data.objects.new('l', l)
        o.location = loc
        o.rotation_euler = (V((0, 0, top * .6)) - o.location).to_track_quat('-Z', 'Y').to_euler()
        bpy.context.collection.objects.link(o)


def shoot(path, center, dist, angle, high, res, lens=70, samples=20):
    sc = bpy.context.scene
    cam = bpy.data.objects.get('Cam')
    if not cam:
        cam = bpy.data.objects.new('Cam', bpy.data.cameras.new('Cam'))
        bpy.context.collection.objects.link(cam)
        sc.camera = cam
    a, c = math.radians(angle), V(center)
    cam.location = c + V((math.sin(a) * dist, -math.cos(a) * dist, high))
    cam.rotation_euler = (c - cam.location).to_track_quat('-Z', 'Y').to_euler()
    cam.data.lens = lens
    sc.render.resolution_x, sc.render.resolution_y = res
    sc.render.film_transparent = True
    sc.render.image_settings.file_format = 'PNG'
    sc.render.image_settings.color_mode = 'RGBA'
    sc.cycles.samples = samples
    sc.cycles.use_denoising = True
    sc.render.filepath = path
    bpy.ops.render.render(write_still=True)


def bend_arm(rig, pose):
    """The things in their hands are held up for the picture."""
    turn = {'carry': {'armU.R': (-14, -12, 0), 'armL.R': (-82, 0, 30)}, 'staff': {'armU.R': (-20, 0, 0), 'armL.R': (-70, 0, 0)}, 'hang': {'armU.R': (0, -14, 0), 'armL.R': (-8, 0, 0), 'hand.R': (8, 14, 0)}}.get(pose, {})
    rest = {b.name: b.matrix_local.to_3x3() for b in rig.data.bones}
    for b in rig.pose.bones:
        b.rotation_mode = 'QUATERNION'
        if b.name.startswith('lid'):                       # out of sight, eyes open
            b.scale = (.0001,) * 3
        e = turn.get(b.name) or {'armU.L': (0, 16, 0), 'armU.R': (0, -16, 0), 'armL.L': (-14, 0, 0), 'armL.R': (-14, 0, 0)}.get(b.name)
        if e:
            m = Euler([math.radians(x) for x in e], 'XYZ').to_matrix()
            b.rotation_quaternion = (rest[b.name].inverted() @ m @ rest[b.name]).to_quaternion()


def make(name, build, who, out, opt):
    t = time.time()
    MATS_KEEP = dict(kit.MATS)
    reset()
    kit.RELIEF, kit.SHADE = True, 0
    p = build(name)
    s = p.s
    t1 = time.time() - t
    rig = armature(s.joints)
    ob = mesh(s, rig, SIZE)
    game = opt.get('game', os.path.join(out, 'game'))
    os.makedirs(os.path.join(game, 'textures', 'boss'), exist_ok=True)
    os.makedirs(os.path.join(game, 'boss'), exist_ok=True)
    rig.data.pose_position = 'REST'
    img, nor = bake_relief(ob, SIZE, os.path.join(game, 'textures', 'boss', name + '.png'))
    finish_relief(ob, img, nor)
    corners, quads = export(ob, s.joints, os.path.join(game, 'boss', name + '.afm'))
    top = max(v.co.z for v in ob.data.vertices)
    print(f'BUILT {name}: {corners} corners, {quads} quads, height {top:.2f}, hold {p.hold or "-"}, shape {t1:.1f}s, all {time.time() - t:.1f}s', flush=True)
    rig.data.pose_position = 'POSE'
    bend_arm(rig, p.hold)
    os.makedirs(out, exist_ok=True)
    lamps(top)
    h = s.j('head')
    f = p.tall
    if 'look' in opt:
        for i, a in enumerate((-24, 156)[:int(opt['look'])]):
            shoot(os.path.join(out, f'{name}_{i}.png'), (0, -.02, .86), 5.0, a, .45, (460, 640), 84)
    if 'face' in opt:
        shoot(os.path.join(out, f'{name}_f.png'), h + V((0, -.02, .25 * f)), 2.6, -20, .10, (440, 440), 84)
    print(f'DONE {name} {time.time() - t:.1f}s', flush=True)


import time, os
