"""Turns a boss model into a cloud of points a statue can be cut from. blender -b boss.blend -P shape.py -- out.npz [pose]"""
import bpy, sys
import numpy as np
args = sys.argv[sys.argv.index('--') + 1:]; pose = args[1] if len(args) > 1 else 'menace'
rig = next(o for o in bpy.data.objects if o.type == 'ARMATURE'); body = max((o for o in bpy.data.objects if o.type == 'MESH'), key=lambda o: len(o.data.vertices))
act = next((a for a in bpy.data.actions if a.name.endswith(pose)), None)
if act:
    rig.animation_data_create(); rig.animation_data.action = act
    if hasattr(rig.animation_data, 'action_slot') and act.slots: rig.animation_data.action_slot = act.slots[0]
    bpy.context.scene.frame_set(int(act.frame_range[0]) + int(args[2]) if len(args) > 2 else int(sum(act.frame_range) / 2))
e = body.evaluated_get(bpy.context.evaluated_depsgraph_get()); m = e.to_mesh(); m.calc_loop_triangles(); M = np.array(body.matrix_world)
v = np.zeros(len(m.vertices) * 3); m.vertices.foreach_get('co', v); v = v.reshape(-1, 3) @ M[:3, :3].T + M[:3, 3]
t = np.zeros(len(m.loop_triangles) * 3, int); m.loop_triangles.foreach_get('vertices', t); t = t.reshape(-1, 3)
v = np.stack((v[:, 0], v[:, 2], -v[:, 1]), 1); v[:, 1] -= v[:, 1].min()
A, B, C = v[t[:, 0]], v[t[:, 1]], v[t[:, 2]]; n = np.cross(B - A, C - A); size = np.linalg.norm(n, axis=1); n /= size[:, None] + 1e-12
g = np.random.default_rng(0); many = np.maximum(1, np.ceil(size / 2 * 3200)).astype(int); i = np.repeat(np.arange(len(t)), many); p, q = g.random(len(i)), g.random(len(i)); k = p + q > 1; p[k], q[k] = 1 - p[k], 1 - q[k]
at = A[i] + (B - A)[i] * p[:, None] + (C - A)[i] * q[:, None]; light = np.array([-.35, .75, .55]); light /= np.linalg.norm(light)
np.savez_compressed(args[0], at=at.astype(np.float32), shade=(n[i] @ light * .5 + .5).astype(np.float32), high=v[:, 1].max())
print('SHAPE', body.name, act.name if act else '-', len(at), 'high %.1f' % v[:, 1].max(), 'wide', np.ptp(v, 0).round(1))