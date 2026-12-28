"""relics.bin for the game: every relic in full and as a light version for small or far copies.
int relics, then per relic: char[32] name, int first, int count (full), int first, int count (light)
int vertices, then 32 bytes each: float[3] place, short[4] normal and openness, byte[4] material, heat, piece, 0, short[4] pivot / 4
int indices, then unsigned int each. Little endian.
"""
import bpy, struct
import numpy as np
from mathutils import Vector
from mathutils.bvhtree import BVHTree
from math import *
N=28; RAYS=[]
for i in range(N):
    z=sqrt(1-(i+.5)/N); r=sqrt(1-z*z); a=i*2.399963; RAYS.append((r*cos(a),r*sin(a),z))
def pieces(relic,light):
    dg=bpy.context.evaluated_depsgraph_get()
    if light:
        for o in relic.objects:
            n=sum(len(p.vertices)-2 for p in o.evaluated_get(dg).data.polygons); size=max(o.dimensions)
            if n>40: m=o.modifiers.new('light','DECIMATE'); m.ratio=max(.10,min(1.,(30+n*.13)/n))
        dg=bpy.context.evaluated_depsgraph_get()
    for k,o in enumerate(relic.objects):
        if light and max(o.dimensions)<.055: continue
        e=o.evaluated_get(dg); me=e.to_mesh(); me.calc_loop_triangles()
        nt=len(me.loop_triangles); co=np.empty(len(me.vertices)*3,np.float32); me.vertices.foreach_get('co',co); co=co.reshape(-1,3)
        lt=np.empty(nt*3,np.int32); me.loop_triangles.foreach_get('loops',lt); vt=np.empty(nt*3,np.int32); me.loop_triangles.foreach_get('vertices',vt)
        cn=np.empty(len(me.loops)*3,np.float32); me.corner_normals.foreach_get('vector',cn); cn=cn.reshape(-1,3)
        mi=np.empty(nt,np.int32); me.loop_triangles.foreach_get('material_index',mi)
        yield k,co[vt],cn[lt],np.repeat(mi,3),np.array(o['pivot'],np.float32),float(o['heat'])
        e.to_mesh_clear()
    if light:
        for o in relic.objects:
            for m in [m for m in o.modifiers if m.name.startswith('light')]: o.modifiers.remove(m)
def bake(relic,light):
    P,Q,M,K,V,H=[],[],[],[],[],[]
    for k,p,n,m,v,h in pieces(relic,light):
        c=len(p); P.append(p); Q.append(n); M.append(m); K.append(np.full(c,(k*97+31)%251)); V.append(np.tile(v,(c,1))); H.append(np.full(c,int(h*255)))
    P=np.concatenate(P); Q=np.concatenate(Q); M=np.concatenate(M); K=np.concatenate(K); V=np.concatenate(V); H=np.concatenate(H)
    a=P[0::3]; b=P[1::3]; c=P[2::3]; ok=np.linalg.norm(np.cross(b-a,c-a),axis=1)>1e-9; ok=np.repeat(ok,3); P,Q,M,K,V,H=(x[ok] for x in (P,Q,M,K,V,H))
    # A thinned mesh may lose the normal of a corner. The face knows it.
    g=np.repeat(np.cross(P[1::3]-P[0::3],P[2::3]-P[0::3]),3,axis=0); g/=np.maximum(1e-12,np.linalg.norm(g,axis=1))[:,None]; lost=~(np.linalg.norm(np.nan_to_num(Q),axis=1)>.5); Q[lost]=g[lost]; print('EXPORT',relic.name,'normals restored',int(lost.sum()))
    key=np.concatenate([np.round(P*4000),np.round(Q*400),M[:,None],K[:,None]],1).astype(np.int32); _,first,inv=np.unique(key,axis=0,return_index=True,return_inverse=True)
    order=np.argsort(first); rank=np.empty_like(order); rank[order]=np.arange(len(order)); first=first[order]; idx=rank[inv.reshape(-1)]
    tree=BVHTree.FromPolygons([tuple(p) for p in P],[(i,i+1,i+2) for i in range(0,len(P),3)]); far=.55; open_=np.ones(len(first))
    for j,f in enumerate(first):
        n=Vector(Q[f]).normalized(); t=n.orthogonal().normalized(); u=n.cross(t); o=Vector(P[f])+n*.006; s=0.
        for x,y,z in RAYS:
            d=tree.ray_cast(o,t*x+u*y+n*z,far)[3]
            if d is not None: s+=1-d/far
        open_[j]=max(0.,1-s/N*1.25)
    out=np.zeros(len(first),np.dtype([('p','<f4',3),('n','<i2',4),('m','u1',4),('v','<i2',4)])); out['p']=P[first]; nn=Q[first]; nn=nn/np.maximum(1e-6,np.linalg.norm(nn,axis=1))[:,None]
    out['n'][:,:3]=np.round(nn*32767); out['n'][:,3]=np.round(open_*32767); out['m'][:,0]=M[first]; out['m'][:,1]=H[first]; out['m'][:,2]=K[first]; out['v'][:,:3]=np.round(np.clip(V[first]/4,-1,1)*32767)
    return out,idx.astype(np.uint32)
def export(relics,target):
    head=[]; VS=[]; IS=[]; nv=ni=0
    for r in relics:
        row=[r.name]
        for light in (False,True):
            v,i=bake(r,light); VS.append(v); IS.append(i+nv); row+=[ni,len(i)]; nv+=len(v); ni+=len(i)
        head.append(row); print('EXPORT',r.name,'full',row[2]//3,'light',row[4]//3)
    data=struct.pack('<i',len(head))+b''.join(struct.pack('<32s4i',n.encode(),*x) for n,*x in head)+struct.pack('<i',nv)+np.concatenate(VS).tobytes()+struct.pack('<i',ni)+np.concatenate(IS).astype('<u4').tobytes()
    target.write_bytes(data); print('EXPORT',target.name,len(data),'bytes',nv,'vertices',ni//3,'triangles')
