"""blender -b --factory-startup -P art/build.py -- <out folder> <boss|all> [size=512] [look]
Builds a boss, bakes its paint, writes the game mesh and texture, keeps the .blend and renders a preview."""
import sys, os, time, json
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from kit import *
import kit, bosses, pose, moves, giants, giants2
from titan import TITANS, grow
from heads import dress

ART = os.path.dirname(os.path.abspath(__file__))
argv = sys.argv[sys.argv.index('--') + 1:]
OUT, WHAT = argv[0], argv[1].split(',')
OPT = dict(a.split('=') if '=' in a else (a, '1') for a in argv[2:])
GAME = OPT.get('game', os.path.join(ART, '..', 'src', 'main', 'resources', 'assets', 'aetherfall'))


def light(center, size, tint=(1, .93, .82), rim=(.45, .62, 1)):
    w = bpy.data.worlds.new('World')
    bpy.context.scene.world = w
    w.use_nodes = True
    w.node_tree.nodes['Background'].inputs[0].default_value = (.045, .055, .085, 1)
    for loc, col, power, sz in (((-1.4, -2.2, 1.6), tint, 95, 1.2), ((2.0, -1.0, .5), (.6, .7, 1), 28, 1.6), ((1.2, 2.2, 1.7), rim, 170, .9), ((-1.6, 1.9, 1.0), rim, 95, .9)):
        l = bpy.data.lights.new('l', 'AREA')
        l.energy, l.color, l.size = power * size * size / 4, col, sz * size
        o = bpy.data.objects.new('l', l)
        o.location = V(center) + V(loc) * size
        o.rotation_euler = (V(center) - o.location).to_track_quat('-Z', 'Y').to_euler()
        bpy.context.collection.objects.link(o)


def shoot(path, center, dist, angle, high, res, lens=60, clear=True):
    sc = bpy.context.scene
    cam = bpy.data.objects.get('Cam')
    if not cam:
        cam = bpy.data.objects.new('Cam', bpy.data.cameras.new('Cam'))
        bpy.context.collection.objects.link(cam)
        sc.camera = cam
    a = math.radians(angle)
    c = V(center)
    cam.location = c + V((math.sin(a) * dist, -math.cos(a) * dist, high))
    cam.rotation_euler = (c - cam.location).to_track_quat('-Z', 'Y').to_euler()
    cam.data.lens = lens
    cam.data.clip_end = 200
    sc.render.resolution_x, sc.render.resolution_y = res
    sc.render.film_transparent = clear
    sc.render.image_settings.file_format = 'PNG'
    sc.render.image_settings.color_mode = 'RGBA'
    sc.render.filepath = path
    bpy.ops.render.render(write_still=True)


for name, b in bosses.BOSSES.items():
    if WHAT != ['all'] and name not in WHAT:
        continue
    t = time.time()
    reset()
    s = Sculpt(name, b.get('joints'))
    big = TITANS.get(name)
    if big and big['wings']:
        s.joints.update(bosses.rig_with(*bosses.WINGS))
    if not big or not big['fresh']:
        b['make'](s)
    pose.TIPS = {}
    kit.RELIEF = pose.HANG = bool(big)
    if big:
        if big['build']:
            grow(s, **big['build'])
        if not hasattr(s, 'body'):
            s.body, s.capes, s.robes = {}, [], []
        big['make'](s)
        if hasattr(s, 'k') and 'chest' in s.k:
            dress(s)
        # every giant is stored two units high to the top of the head, the game stretches it to its size in blocks
        k = 2 / (big['top'] or s.j('head').z + .285 * s.k['head'])
        fresh = []
        for w, m, vs, f, sm, uv in s.parts:
            out = [v * k for v in vs]
            if callable(w):                                # the weights are taken before stretching, not looked up again
                held = {tuple(o): w(v) for o, v in zip(out, vs)}
                w = lambda v, held=held: held[tuple(v)]
            fresh.append((w, m, out, f, sm, uv))
        s.parts = fresh
        s.joints = {n: (tuple(V(p) * k), q) for n, (p, q) in s.joints.items()}
        kit.SHADE = 1.25
        dirs = [V((x, y, z)).normalized() for x in (-1, 0, 1) for y in (-1, 0, 1) for z in (-1, 0, 1) if x or y or z]
        for side in 'LR':
            arm = [v for w, _, vs, _, _, _ in s.parts if w == 'held.' + side for v in vs]
            if arm and max((v - s.j('held.' + side)).length for v in arm) > .5:
                pose.TIPS[side] = list({tuple(max(arm, key=lambda v, d=d: v.dot(d))): 0 for d in dirs})
    rig = armature(s.joints)
    size = int(OPT.get('size', 2048 if big else 512))
    ob = mesh(s, rig, size)
    print(f'  shaped {time.time() - t:.1f}s', flush=True)
    os.makedirs(os.path.join(GAME, 'textures', 'boss'), exist_ok=True)
    rig.data.pose_position = 'REST'
    if big:
        img, nor = bake_relief(ob, size, os.path.join(GAME, 'textures', 'boss', name + '.png'))
        finish_relief(ob, img, nor)
    else:
        img = bake(ob, size, os.path.join(GAME, 'textures', 'boss', name + '.png'))
        finish(ob, img)
    print(f'  baked {time.time() - t:.1f}s', flush=True)
    corners, quads = export(ob, s.joints, os.path.join(GAME, 'boss', name + '.afm'))
    zs = [v.co.z for v in ob.data.vertices]
    print(f'BUILT {name}: {corners} corners, {quads} quads, height {max(zs):.2f}, {time.time() - t:.1f}s', flush=True)
    top = max(zs)
    os.makedirs(OUT, exist_ok=True)
    kind = (big and big['clips']) or b['clips']
    clips = pose.make(rig, s.joints, kind, *((big['posture'], big['lift']) if big else ()))
    print(f'  {pose.write(clips, os.path.join(GAME, "boss", name + ".afa"))} bytes of moves, {time.time() - t:.1f}s', flush=True)
    rig.data.pose_position = 'POSE'
    if 'blend' in OPT:
        rig.animation_data.action = bpy.data.actions[kind + '_idle']
        if big and big.get('stand'):
            pose.stand(rig, s.joints, kind, big['stand'])
        img.pack()
        if big:
            nor.pack()
            if ob.get('ember'):
                bpy.data.images[ob['ember']].pack()
        light((0, 0, 1.0), max(1.6, top * .8))
        bpy.ops.wm.save_as_mainfile(filepath=os.path.join(OPT['blend'], name + '.blend'), compress=True)
    if 'strip' in OPT:                                     # moves=slam:18:24,... for a quick look at poses
        bpy.context.scene.render.engine = 'BLENDER_WORKBENCH'
        bpy.context.scene.display.shading.light = 'STUDIO'
        bpy.context.scene.display.shading.color_type = 'TEXTURE'
        for i, w in enumerate(OPT['strip'].split('+')):
            c, f = w.split(':')
            rig.animation_data.action = bpy.data.actions[kind + '_' + c]
            bpy.context.scene.frame_set(int(f))
            shoot(os.path.join(OUT, f'{name}_m{i}.png'), (0, -.2, top * .47), top * 3.4, -38, .35, (330, 424), 62)
    if 'look' in OPT:
        rig.data.pose_position = 'REST'
        sc = bpy.context.scene
        sc.cycles.samples = 20
        sc.cycles.use_denoising = True
        light((0, 0, 1.0), max(1.6, top * .8))
        for i, a in enumerate((-28, 150)):
            shoot(os.path.join(OUT, f'{name}_{i}.png'), (0, 0, top * .47), top * 2.55, a, .25, (660, 848), 62)
        shoot(os.path.join(OUT, f'{name}_2.png'), (0, 0, min(top * .8, 1.72)), 1.9, -24, .02, (660, 848), 62)
    print(f'DONE {name} {time.time() - t:.1f}s', flush=True)
