"""Turns the written keys into Blender actions, bakes foot contact and cloth into them, and writes what Blender plays back."""
from kit import *
import moves

RATE = 20
TIPS = {}
HANG = False


def parse(text, joints):
    rot, loc = {}, {}
    for part in text.split(';'):
        w = part.split()
        if not w:
            continue
        n, v = w[0], [float(x) for x in w[1:4]]
        at = n.endswith('@')
        n = n.rstrip('@')
        pairs = [(n[:-1] + 'L', v), (n[:-1] + 'R', [v[0], -v[1], -v[2]])] if n.endswith('.*') else ([(n[:-1] + '.L', v), (n[:-1] + '.R', [v[0], -v[1], -v[2]])] if n.endswith('*') else [(n, v)])
        for b, q in pairs:
            if b in joints:
                (loc if at else rot)[b] = q
    return rot, loc


def quat(e):
    """Turn first around the upright axis of the parent, then sideways, then nod."""
    return Euler([math.radians(x) for x in e], 'XYZ').to_quaternion()


def make(rig, joints, name, posture='', lift=0):
    """posture: turns added to every pose (a hunched back, a proud chest). lift: how high a floating boss hangs."""
    stance, clips = moves.SETS[name]
    base_r, base_l = parse(stance, joints)
    add, _ = parse(posture, joints)
    rest = {b.name: b.matrix_local.to_3x3() for b in rig.data.bones}
    humanoid = 'foot.L' in joints and 'thigh.L' in joints
    rig.animation_data_create()
    out = {}
    for clip, (loop, impact, keys) in clips.items():
        poses = [(t, *parse(p, joints)) for t, p in keys]
        if add:
            base = {b: base_r.get(b, [0, 0, 0]) for b in add}
            poses = [(t, {**r, **{b: [x + y for x, y in zip(r.get(b, base[b]), v)] for b, v in add.items()}}, l) for t, r, l in poses]
        rots = sorted(set(base_r) | {b for _, r, _ in poses for b in r}, key=list(joints).index)
        locs = sorted(set(base_l) | {b for _, _, l in poses for b in l} | ({'pelvis'} if humanoid else set()), key=list(joints).index)
        act = bpy.data.actions.new(f'{name}_{clip}')
        rig.animation_data.action = act
        for b in rig.pose.bones:
            b.rotation_mode = 'QUATERNION'
            b.rotation_quaternion = (1, 0, 0, 0)
            b.location = (0, 0, 0)
        last = {}
        for t, r, l in poses:
            for b in rots:
                m = rest[b]
                q = (m.inverted() @ quat(r.get(b, base_r.get(b, (0, 0, 0)))).to_matrix() @ m).to_quaternion()
                if b in last and last[b].dot(q) < 0:
                    q.negate()
                last[b] = q
                pb = rig.pose.bones[b]
                pb.rotation_quaternion = q
                pb.keyframe_insert('rotation_quaternion', frame=t)
            for b in locs:
                pb = rig.pose.bones[b]
                pb.location = rest[b].inverted() @ V(l.get(b, base_l.get(b, (0, 0, 0))))
                pb.keyframe_insert('location', frame=t)
        length = keys[-1][0]
        act.use_fake_user = True
        out[clip] = (loop, impact, length, sample(rig, joints, rest, length, humanoid, rots, locs, lift if clip != 'fall' else 0))
    return out


def sample(rig, joints, rest, length, humanoid, rots, locs, lift=0):
    """What Blender shows on every tick, with the lower foot kept on the ground and the skirt pushed by the knees."""
    order = list(joints)
    frames = []
    floor = min(joints['foot.L'][0][2], joints['foot.R'][0][2]) if humanoid else 0
    for t in range(length + 1):
        bpy.context.scene.frame_set(t)
        rot = {b: (rest[b] @ rig.pose.bones[b].rotation_quaternion.normalized().to_matrix() @ rest[b].inverted()).to_quaternion() for b in rots}
        loc = {b: rest[b] @ rig.pose.bones[b].location for b in locs}
        if humanoid:
            low = 9
            for side in 'LR':
                m = Matrix()
                for b in ('pelvis', 'thigh.' + side, 'shin.' + side, 'foot.' + side):
                    p = joints[joints[b][1]][0] if joints[b][1] else (0, 0, 0)
                    m = m @ Matrix.Translation(V(joints[b][0]) - V(p)) @ rot.get(b, Quaternion()).to_matrix().to_4x4()
                for q in ((0, floor * .5, -floor), (0, -floor * 1.5, -floor)):
                    low = min(low, (m @ V(q)).z)
            loc['pelvis'] = loc.get('pelvis', V()) + V((0, 0, lift - low))
            fwd = min(rot[b].to_euler('XYZ').x for b in ('thigh.L', 'thigh.R'))
            back = max(rot[b].to_euler('XYZ').x for b in ('thigh.L', 'thigh.R'))
            knee = max(rot[b].to_euler('XYZ').x for b in ('shin.L', 'shin.R'))
            rot['skirtF'] = Quaternion((1, 0, 0), min(0, fwd * .92 + .04))
            rot['skirtB'] = Quaternion((1, 0, 0), max(0, back * .8, knee * .30))
            rot['skirt.L'] = rot['thigh.L'].slerp(Quaternion(), .45)
            rot['skirt.R'] = rot['thigh.R'].slerp(Quaternion(), .45)
        frames.append((rot, loc))
    if 'cape1' in joints and HANG and humanoid:
        up = []
        b = joints['cape1'][1]
        while b:
            up.append(b)
            b = joints[b][1]
        for rot, loc in frames:
            q = Quaternion()
            for b in up[::-1]:
                q = q @ rot.get(b, Quaternion())
            own = q @ rot.get('cape1', Quaternion())
            rot['cape1'] = q.inverted() @ Quaternion().slerp(own, .22)
            for b in ('cape2', 'cape3'):
                if b in rot:
                    rot[b] = Quaternion().slerp(rot[b], .22)
    if humanoid:
        for side, tips in TIPS.items():
            keep(joints, frames, tips, side)
    # put the baked parts back into the action so that the .blend shows exactly what the game plays
    if humanoid:
        for t, (rot, loc) in enumerate(frames):
            for b in ['hand.' + q for q in TIPS] + (['cape1', 'cape2', 'cape3'] if HANG else []):
                if b in rot:
                    rig.pose.bones[b].rotation_quaternion = (rest[b].inverted() @ rot[b].to_matrix() @ rest[b]).to_quaternion()
                    rig.pose.bones[b].keyframe_insert('rotation_quaternion', frame=t)
            pb = rig.pose.bones['pelvis']
            pb.location = rest['pelvis'].inverted() @ loc['pelvis']
            pb.keyframe_insert('location', frame=t)
            for b in ('skirtF', 'skirtB', 'skirt.L', 'skirt.R'):
                rig.pose.bones[b].rotation_quaternion = (rest[b].inverted() @ rot[b].to_matrix() @ rest[b]).to_quaternion()
                rig.pose.bones[b].keyframe_insert('rotation_quaternion', frame=t)
    return frames


def keep(joints, frames, tips, side='R'):
    """Turns the wrist wherever some part of the weapon would sink into the ground."""
    hand = 'hand.' + side
    chain_ = []
    n = hand
    while n:
        chain_.insert(0, n)
        n = joints[n][1]
    pts = [V(t) - V(joints[hand][0]) for t in tips]
    long = max(p.length for p in pts)
    turns = [(0, 0)] + sorted(((x, y) for x in range(-130, 131, 10) for y in range(-60, 61, 20) if x or y), key=lambda q: abs(q[0]) + abs(q[1]) * 1.3)
    need, held = [], (0, 0)
    for rot, loc in frames:
        m = Matrix()
        for b in chain_:
            p = joints[joints[b][1]][0] if joints[b][1] else (0, 0, 0)
            m = m @ Matrix.Translation(V(joints[b][0]) - V(p) + loc.get(b, V())) @ rot.get(b, Quaternion()).to_matrix().to_4x4()

        def low(turn):
            w = m @ (Quaternion((1, 0, 0), math.radians(turn[0])) @ Quaternion((0, 1, 0), math.radians(turn[1]))).to_matrix().to_4x4()
            return min((w @ p).z for p in pts)
        if low((0, 0)) >= -.03:
            held = (0, 0)
        elif low(held) < -.03 or held == (0, 0):
            near = sorted(turns, key=lambda q: abs(q[0]) + abs(q[1]) * 1.3 + (abs(q[0] - held[0]) + abs(q[1] - held[1]) if held != (0, 0) else 0))
            held = next((q for q in near if low(q) >= -.03), None) or max(turns, key=low)
        need.append(held)
    n = len(need)
    for i, (rot, loc) in enumerate(frames):
        w = [need[k] for k in range(max(0, i - 3), min(n, i + 4))]
        x, y = sum(q[0] for q in w) / len(w), sum(q[1] for q in w) / len(w)
        if abs(x) + abs(y) > .01:
            rot[hand] = rot.get(hand, Quaternion()) @ Quaternion((1, 0, 0), math.radians(x)) @ Quaternion((0, 1, 0), math.radians(y))
        elif any(need_ != (0, 0) for need_ in need):
            rot[hand] = rot.get(hand, Quaternion())

def write(clips, path):
    out = bytearray(b'AFA1') + struct.pack('>B', len(clips))
    for name, (loop, impact, length, frames) in clips.items():
        b = name.encode()
        rots = sorted({k for r, _ in frames for k in r})
        locs = sorted({k for _, l in frames for k in l})
        out += struct.pack('>B', len(b)) + b + struct.pack('>BHHBB', loop, impact, length, len(rots), len(locs))
        for k in rots:
            n = k.encode()
            out += struct.pack('>B', len(n)) + n
            last = None
            for r, _ in frames:
                q = r[k]
                g = [q.x, q.z, -q.y, q.w]          # Blender axes to game axes
                if last and sum(a * c for a, c in zip(last, g)) < 0:
                    g = [-c for c in g]
                last = g
                out += struct.pack('>4h', *[round(max(-1, min(1, c)) * 32767) for c in g])
        for k in locs:
            n = k.encode()
            out += struct.pack('>B', len(n)) + n
            for _, l in frames:
                v = gamepos(l[k])
                out += struct.pack('>3h', *[round(max(-7.9, min(7.9, c)) * 4096) for c in v])
    os.makedirs(os.path.dirname(path), exist_ok=True)
    open(path, 'wb').write(out)
    return len(out)


# ---------------------------------------------------------------- standing like someone who has never lost
def bend_(a, b, w, u, f, goal, pole):
    """Two bones reach for a point. a: where the first starts, w: turn of its parent, u and f: the two bones at rest."""
    a, goal, u, f = V(a), V(goal), V(u), V(f)
    d = goal - a
    l0, l1 = u.length, f.length
    l = max(abs(l0 - l1) * 1.02 + 1e-4, min((l0 + l1) * .998, d.length))
    d = d.normalized()
    goal = a + d * l
    x = (l0 * l0 - l1 * l1 + l * l) / (2 * l)
    h = math.sqrt(max(0, l0 * l0 - x * x))
    p = V(pole) - d * V(pole).dot(d)
    e = a + d * x + p.normalized() * h
    q0 = (w @ u).rotation_difference(e - a) @ w
    q1 = (q0 @ f).rotation_difference(goal - e) @ q0
    return q0, q1, goal


def stand(rig, joints, name, spec, length=96):
    """A breathing pose given by where hands and feet are, in units of half the boss's height."""
    j = {n: V(p) for n, (p, _) in joints.items()}
    up = {n: q for n, (_, q) in joints.items()}
    rest = {b.name: b.matrix_local.to_3x3() for b in rig.data.bones}
    rig.animation_data_create()
    act = bpy.data.actions.new(f'{name}_menace')
    act.use_fake_user = True
    rig.animation_data.action = act
    for b in rig.pose.bones:
        b.rotation_mode = 'QUATERNION'
        b.rotation_quaternion = (1, 0, 0, 0)
        b.location = (0, 0, 0)
    text, _ = parse(spec.get('body', ''), joints)
    for t in range(0, length + 1, 8):
        k = math.sin(TAU * t / length)
        c = math.cos(TAU * t / length)
        own = {b: quat(e) for b, e in text.items()}
        for b, e in (('spine', (.8 * k, 0, 0)), ('chest', (1.3 * k, 0, 0)), ('head', (-1.6 * k, 0, 0)), ('wing.L', (0, 1.8 * c, 0)), ('wing.R', (0, -1.8 * c, 0)), ('halo', (0, 1.2 * k, 0))):
            if b in joints:
                own[b] = own.get(b, Quaternion()) @ quat(e)
        if 'pelvis' not in joints:
            drift(own, joints, TAU * t / length)
        hip = V(spec.get('hip', (0, 0, -.04))) + V((0, 0, spec.get('float', .010) * k))
        world, place_ = {}, {}

        def at(b):
            if b in place_:
                return place_[b], world[b]
            if up[b] is None:
                place_[b], world[b] = j[b], own.get(b, Quaternion())
            else:
                p, w = at(up[b])
                place_[b] = p + w @ (j[b] - j[up[b]]) + (hip if b == 'pelvis' else V())
                world[b] = w @ own.get(b, Quaternion())
            return place_[b], world[b]

        def turn(b, w):
            own[b] = at(up[b])[1].inverted() @ w
            place_.pop(b, None)
            world.pop(b, None)
        for s_, f in zip(('.L', '.R'), spec.get('feet') or ()):
            a, w = at('thigh' + s_)[0], at('pelvis')[1]
            yaw = Quaternion((0, 0, 1), math.radians(f[2]))
            q0, q1, _ = bend_(a, None, w, j['shin' + s_] - j['thigh' + s_], j['foot' + s_] - j['shin' + s_], (f[0], f[1], j['foot' + s_].z), yaw @ V((0, -1, 0)))
            turn('thigh' + s_, q0)
            turn('shin' + s_, q1)
            turn('foot' + s_, yaw)
        for s_, side in (('.L', 1), ('.R', -1)):
            r = spec.get(s_[1])
            if not r:
                continue
            goal, aim, roll, pole = (list(r) + [None] * 4)[:4]
            goal = V(goal) + V((0, 0, .010 * k))
            a, w = at('armU' + s_)[0], at(up['armU' + s_])[1]
            q0, q1, _ = bend_(a, None, w, j['armL' + s_] - j['armU' + s_], j['hand' + s_] - j['armL' + s_], goal, pole or (side * .8, .9, -.5))
            turn('armU' + s_, q0)
            turn('armL' + s_, q1)
            if aim:
                d = V(aim).normalized()
                q = (q1 @ V((0, -1, 0))).rotation_difference(d) @ q1
                turn('hand' + s_, Quaternion(d, math.radians(roll or 0)) @ q)
        if 'cape1' in joints and 'thigh.L' in joints:
            turn('cape1', Quaternion().slerp(at(up['cape1'])[1], .22))
        if 'thigh.L' in joints and 'skirtF' in joints:
            fwd = min(own.get(b, Quaternion()).to_euler('XYZ').x for b in ('thigh.L', 'thigh.R'))
            back = max(own.get(b, Quaternion()).to_euler('XYZ').x for b in ('thigh.L', 'thigh.R'))
            w = at('pelvis')[1].inverted()
            own['skirtF'] = w @ Quaternion((1, 0, 0), min(0, fwd * .55))
            own['skirtB'] = w @ Quaternion((1, 0, 0), max(0, back * .35))
            for q in '.L', '.R':
                if 'skirt' + q in joints:
                    own['skirt' + q] = own.get('thigh' + q, Quaternion()).slerp(Quaternion(), .45)
        for b, q in own.items():
            if b not in rest:
                continue
            pb = rig.pose.bones[b]
            m = (rest[b].inverted() @ q.normalized().to_matrix() @ rest[b]).to_quaternion()
            if m.dot(pb.rotation_quaternion) < 0:
                m.negate()
            pb.rotation_quaternion = m
            pb.keyframe_insert('rotation_quaternion', frame=t)
        if 'pelvis' in rest:
            pb = rig.pose.bones['pelvis']
            pb.location = rest['pelvis'].inverted() @ hip
            pb.keyframe_insert('location', frame=t)
        for b in ('core', 'body'):                         # what has no legs hangs in the air
            if b in rest and 'pelvis' not in rest:
                rig.pose.bones[b].location = rest[b].inverted() @ V((0, 0, spec.get('float', .02) * 1.6 * k))
                rig.pose.bones[b].keyframe_insert('location', frame=t)
    return act


def drift(own, joints, w):
    """Bodies without legs: rings sway, shards tremble, arms reach out one after another, the eye wanders."""
    s, c = math.sin, math.cos
    for b in joints:
        n = [int(q) for q in b.lstrip('abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ.').split('_') if q.isdigit()]
        if b in ('core', 'body'):
            e = (1.1 * s(w), 0, .9 * c(w))
        elif b.startswith('ring'):
            e = {'A': (0, 0, 4.5 * s(w)), 'B': (2.6 * c(w), 0, 0)}.get(b[4:], (0, 3.0 * s(w), 0))
        elif b.startswith('shard'):
            e = (1.8 * s(w + n[0] * 1.05), 1.4 * c(w + n[0] * 1.7), 0)
        elif b.startswith('arm') and len(n) == 2:
            p, k = w + n[0] * .79 - n[1] * .75, 1.6 + 1.3 * n[1]
            e = (k * s(p), k * .7 * c(p), 0)
        elif b == 'iris':
            e = (1.4 * c(w), 0, 3.2 * s(2 * w))
        elif b in ('lidU', 'lidD'):
            e = ((-2.2 if b == 'lidU' else 1.6) * s(w), 0, 0)
        else:
            continue
        own[b] = own.get(b, Quaternion()) @ quat(e)
