"""Armature, IK controls and binding."""
from forge import *
from skeleton import BONES
from mathutils import Vector, Matrix

CONTROLS = [k + s for k in ('ctrl.hand', 'ctrl.foot', 'pole.elbow', 'pole.knee') for s in ('.L', '.R')]

def pole_angle(base, ik, pole):
    n = (ik.tail_local - base.head_local).cross(pole - base.head_local); ax = n.cross(base.tail_local - base.head_local)
    a = base.x_axis.angle(ax); return -a if base.x_axis.cross(ax).angle(base.tail_local - base.head_local) < 1 else a

def armature(col, controls=False):
    data = bpy.data.armatures.new('SwordMasterRig'); ob = bpy.data.objects.new('SwordMasterRig', data); col.objects.link(ob)
    bpy.context.view_layer.objects.active = ob; ob.select_set(True); bpy.ops.object.mode_set(mode='EDIT')
    for n, (p, h, t, z) in BONES.items():
        b = data.edit_bones.new(n); b.head, b.tail = h, t; b.align_roll(Vector(z))
        if p: b.parent = data.edit_bones[p]
        b.use_deform = n not in ('Root', 'AuraController')
    if controls:
        for s, x in (('.L', 1), ('.R', -1)):
            for c, src in (('ctrl.hand', 'Hand'), ('ctrl.foot', 'Foot')):
                _, h, t, z = BONES[src + s]; b = data.edit_bones.new(c + s); b.head, b.tail = h, t; b.align_roll(Vector(z)); b.use_deform = False
            for c, src, off in (('pole.elbow', 'Forearm', (.10 * x, .55, -.10)), ('pole.knee', 'Shin', (0, -.70, 0))):
                h = BONES[src + s][1] + np.array(off); b = data.edit_bones.new(c + s); b.head = h; b.tail = h + np.array([0, 0, .06]); b.use_deform = False
    bpy.ops.object.mode_set(mode='POSE')
    for b in ob.pose.bones: b.rotation_mode = 'QUATERNION'
    if controls:
        for s in ('.L', '.R'):
            for lo, up, end, ct, pl in (('Forearm', 'UpperArm', 'Hand', 'ctrl.hand', 'pole.elbow'), ('Shin', 'Thigh', 'Foot', 'ctrl.foot', 'pole.knee')):
                k = ob.pose.bones[lo + s].constraints.new('IK'); k.target = ob; k.subtarget = ct + s; k.pole_target = ob; k.pole_subtarget = pl + s; k.chain_count = 2
                k.use_stretch = False; k.iterations = 200; k.pole_angle = pole_angle(data.bones[up + s], data.bones[lo + s], data.bones[pl + s].head_local)
                r = ob.pose.bones[end + s].constraints.new('COPY_ROTATION'); r.target = ob; r.subtarget = ct + s
    bpy.ops.object.mode_set(mode='OBJECT'); data.display_type = 'STICK'
    return ob

def bind(mesh, arm):
    m = mesh.modifiers.new('Rig', 'ARMATURE'); m.object = arm; mesh.parent = arm
