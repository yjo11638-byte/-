"""Turns the written keys into Blender actions, bakes foot contact and cloth into them, and writes what Blender plays back."""
from kit import *
import moves

RATE = 20
TIPS = {}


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
    if humanoid:
        for side, tips in TIPS.items():
            keep(joints, frames, tips, side)
    # put the baked parts back into the action so that the .blend shows exactly what the game plays
    if humanoid:
        for t, (rot, loc) in enumerate(frames):
            for b in ('hand.' + q for q in TIPS):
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
