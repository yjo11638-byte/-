"""Validate the saved Blender rig, including its pivots, keyframes and embedded scripts.
blender -b Atelier/Aion.blend --python-exit-code 3 -P Atelier/verify_scene.py
"""
from pathlib import Path
import sys
import bpy
import numpy as np

HERE=Path(__file__).resolve().parent
sys.path.insert(0,str(HERE))
import motion

scene=bpy.context.scene
assert (scene.frame_start,scene.frame_end,scene.render.fps)==(1,450,30)
objects=sorted((o for o in scene.objects if 'genesis_id' in o),key=lambda o:o['genesis_order'])
assert len(objects)==67 and [o['genesis_id'] for o in objects[:50]]==motion.NAMES
assert all(o.animation_data and o.animation_data.action for o in objects[:50])
assert all(len(o.data.polygons)>0 for o in objects)
assert all(len(o.data.materials)==15 for o in objects)
assert scene.camera is not None and scene.camera.animation_data.action
for name in ['forge.py','motion.py','mirror.py','export_temple.py','fracture.py','firmament.py']:
    assert bpy.data.texts[name].as_string().strip()==(HERE/name).read_text('utf-8-sig').strip(),name
for o in objects[:50]:
    assert np.allclose(o['genesis_bind'],motion.BIND[o['genesis_id']]),o.name
    assert not o.parent or o.parent['genesis_order']<o['genesis_order']
# These are authored keys, away from the singular point and the return from it.
# Animation in the game is driven by the sampled motion, not Blender's F-curves.
residual=tilt=0.
frames=[1,16,70,91,130,148,157,169,184,193,208,232,244,262,265,367,373,388,400,427,448]
for frame in frames:
    scene.frame_set(frame)
    time=(frame-1)/30.
    track=motion.vow(time)[0]
    for o in objects[:50]:
        name=o['genesis_id']
        expected=motion.put(track[name],motion.BIND[name])
        actual=np.array(o.matrix_world.translation)
        err=np.linalg.norm(expected-actual)
        rot_err=abs(np.array(o.matrix_world.to_3x3())-track[name][0]).max()
        residual=max(residual,err)
        tilt=max(tilt,rot_err)
        assert err<.002 and rot_err<.0002,(frame,name,err,rot_err)
print(f'AION rig OK | 67 source objects, 50 joints x {len(frames)} keyed frames | max pivot error {residual:.7f} | rotation {tilt:.7f}')

