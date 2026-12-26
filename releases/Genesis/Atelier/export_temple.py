"""Blender 4.5 exporter for Aion.blend.

Run this text in the Scripting workspace after editing the bind-pose meshes.
Default destination is ../Genesis/assets/temple.bin, relative to the saved .blend.
For a custom destination, pass -- --target PATH on the Blender command line.
The runtime controls joint motion, so the selected frame is ignored.
"""
from pathlib import Path
import bpy, numpy as np, io, struct, sys

def export():
    if not bpy.data.filepath:
        raise RuntimeError('Save Aion.blend before exporting.')
    path=Path(bpy.data.filepath).parent.parent/'Genesis'/'assets'/'temple.bin'
    if '--target' in sys.argv:
        path=Path(sys.argv[sys.argv.index('--target')+1]).resolve()
    if bpy.context.edit_object:
        raise RuntimeError('Exit Edit Mode before exporting.')
    originals=[o for o in bpy.context.scene.objects if 'genesis_id' in o]
    originals.sort(key=lambda o:o['genesis_order'])
    ids=[o['genesis_id'] for o in originals]
    if len(ids)!=22 or len(set(ids))!=22:
        raise RuntimeError('The renderer needs one of each of the 22 original mesh parts.')
    out=io.BytesIO()
    out.write(struct.pack('<i',len(ids)))
    triangles=0
    for i,o in enumerate(originals):
        p=originals.index(o.parent) if o.parent else -1
        if p>=i:
            raise ValueError('Invalid pivot hierarchy: '+o.name)
        pivot=np.array(o['genesis_bind'],dtype=np.float64)
        mesh=o.data
        vertices=np.zeros((len(mesh.vertices),3),dtype=np.float32)
        mesh.vertices.foreach_get('co',vertices.ravel())
        positions=vertices+pivot
        # Preserve the original diagonal on authored quads. Triangulate large ngons in Blender.
        mats=[]
        for slot in o.material_slots:
            mat=slot.material
            mats.append((*mat.diffuse_color[:3],float(mat.get('genesis_emission',0.))))
        faces=[]; colors=[]
        if any(len(poly.vertices)>4 for poly in mesh.polygons):
            mesh.calc_loop_triangles()
            for tri in mesh.loop_triangles:
                faces.append(tuple(tri.vertices))
                colors.append(mats[tri.material_index])
        else:
            for poly in mesh.polygons:
                v=poly.vertices
                for k in range(1,len(v)-1):
                    faces.append((v[0],v[k],v[k+1]))
                    colors.append(mats[poly.material_index])
        if not faces:
            raise ValueError('Mesh has no faces: '+o.name)
        xyz=positions[np.array(faces)]
        normals=np.cross(xyz[:,1]-xyz[:,0],xyz[:,2]-xyz[:,0])
        area=np.linalg.norm(normals,axis=1)
        normals/=np.maximum(1.e-10,area)[:,None]
        attrib=np.column_stack((normals,colors))
        packed=np.concatenate([xyz,np.repeat(attrib[:,None,:],3,axis=1)],axis=2)[area>1.e-10].astype('<f4')
        if not len(packed) or not np.isfinite(packed).all():
            raise ValueError('Mesh geometry is empty or not finite: '+o.name)
        triangles+=len(packed)
        out.write(struct.pack('<32si3fi',ids[i].encode('ascii'),p,*pivot,len(packed)*3))
        out.write(packed.tobytes())
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_bytes(out.getvalue())
    print(f'GENESIS / {len(ids)} parts / {triangles:,} tris / {path}')
if __name__=='__main__':
    export()
