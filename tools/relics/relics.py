"""AETHERFALL / the relics of the mage: seals, chain, the soul that is passed on, the mantle of the overload, and what
weakness, the wound clock and the collapse are made of.
blender -b --python relics.py -- [--target relics.bin] [--blend Relics.blend] [--render FOLDER] [--only NAME,NAME]
One unit is the radius of a seal. Every relic looks along +Z, up is +Y. All shapes are built here, nothing is imported.
"""
import bpy, bmesh, sys, struct, random, os
import numpy as np
from math import *
from pathlib import Path
from mathutils import Vector, Matrix, Euler
argv=sys.argv[sys.argv.index('--')+1:] if '--' in sys.argv else []
opt=lambda k,d=None: argv[argv.index(k)+1] if k in argv else d
V=Vector; X,Y,Z=V((1,0,0)),V((0,1,0)),V((0,0,1)); rand=random.Random(2612)
OBSIDIAN,GOLD,CRYSTAL,LIGHT,STEEL,VOID,BRONZE,LAMP=range(8)
NAMES=['Obsidian','Gold','Crystal','Light','Steel','Void','Bronze','Lamp']
HUES={'rift':(.35,.80,1.),'hole':(.42,.17,1.),'arms':(1.,.55,.10),'wings':(.05,.42,1.),'gate':(1.,.30,.72),'dial':(.10,.95,.68),'dawn':(1.,.86,.55),
      'coin':(1.,.7,.3),'link':(1.,.7,.3),'soul':(1.,.62,.16),'shards':(1.,.7,.3),'mantle':(1.,.52,.10),
      'ward':(1.,.12,.24),'wardl':(1.,.12,.24),'wardr':(1.,.12,.24),'wardc':(1.,.12,.24),'clock':(.10,.95,.68),'handl':(.10,.95,.68),'hands':(.10,.95,.68),'nova':(.46,.18,1.),'mote':(.46,.18,1.)}

# ---------------------------------------------------------------- materials (for the picture; the game has its own shader)
def material(k,hue):
    m=bpy.data.materials.new(NAMES[k]); m.use_nodes=True; b=m.node_tree.nodes['Principled BSDF']; s=b.inputs
    if k==OBSIDIAN: s['Base Color'].default_value=(.010,.011,.020,1); s['Roughness'].default_value=.16; s['Coat Weight'].default_value=1.; s['Coat Roughness'].default_value=.06
    if k==GOLD: s['Base Color'].default_value=(1.,.58,.19,1); s['Metallic'].default_value=1.; s['Roughness'].default_value=.20
    if k==BRONZE: s['Base Color'].default_value=(.50,.23,.07,1); s['Metallic'].default_value=1.; s['Roughness'].default_value=.33
    if k==STEEL: s['Base Color'].default_value=(.80,.86,.95,1); s['Metallic'].default_value=1.; s['Roughness'].default_value=.14
    if k in(CRYSTAL,LAMP):
        s['Base Color'].default_value=(*hue,1); s['Roughness'].default_value=.05; s['Transmission Weight'].default_value=.55; s['IOR'].default_value=1.7
        s['Emission Color'].default_value=(*hue,1); s['Emission Strength'].default_value=.75
    if k==LIGHT: s['Emission Color'].default_value=(*(.5+.5*h for h in hue),1); s['Emission Strength'].default_value=7.
    if k==VOID: s['Base Color'].default_value=(0,0,0,1); s['Roughness'].default_value=1.; s['Specular IOR Level'].default_value=0.
    return m

# ---------------------------------------------------------------- building
class Relic:
    def __init__(s,name): s.name=name; s.objects=[]; s.mats=None
    def take(s,bm,mat,smooth=35,bevel=0,seg=2,pivot=None,heat=0.):
        """A finished piece. mat is a number, or the faces carry their own in material_index (mat=None)."""
        if mat is not None:
            for f in bm.faces: f.material_index=mat
        bmesh.ops.recalc_face_normals(bm,faces=bm.faces)
        me=bpy.data.meshes.new(s.name); bm.to_mesh(me); bm.free()
        o=bpy.data.objects.new(f'{s.name} {len(s.objects):03d}',me); bpy.context.collection.objects.link(o)
        for k in range(len(NAMES)): me.materials.append(s.mats[k])
        for p in me.polygons: p.use_smooth=smooth>0
        if bevel:
            b=o.modifiers.new('bevel','BEVEL'); b.width=bevel; b.segments=seg; b.limit_method='ANGLE'; b.angle_limit=radians(28); b.harden_normals=False
        if smooth: me.set_sharp_from_angle(angle=radians(smooth))
        c=sum((v.co for v in me.vertices),V())/max(1,len(me.vertices)); o['pivot']=tuple(pivot if pivot is not None else c); o['heat']=heat
        s.objects.append(o); return o

def polar(a,r,z=0.): return V((cos(a)*r,sin(a)*r,z))
def place(bm,m): bmesh.ops.transform(bm,matrix=m,verts=bm.verts); return bm
def rows(R,loop=True,caps=True,mats=None,flip=False):
    """A skin over rows of points. mats: the material of each strip along the section."""
    bm=bmesh.new(); vs=[[bm.verts.new(p) for p in r] for r in R]; n=len(R[0])
    for i in range(len(R)-1):
        for j in range(n if loop else n-1):
            q=[vs[i][j],vs[i][(j+1)%n],vs[i+1][(j+1)%n],vs[i+1][j]]
            try: f=bm.faces.new(q)
            except ValueError: continue
            if mats: f.material_index=mats[j%len(mats)]
    if caps and loop:
        for r in (vs[0],vs[-1]):
            try: f=bm.faces.new(r); f.material_index=mats[0] if mats else 0
            except ValueError: pass
    bmesh.ops.remove_doubles(bm,verts=bm.verts,dist=1e-5); bmesh.ops.dissolve_degenerate(bm,edges=bm.edges,dist=1e-6)
    return bm
def lathe(profile,n=96,a=0.,b=tau,mats=None):
    """profile: closed list of (radius, height). Turned around Z from a to b."""
    whole=abs(b-a-tau)<1e-6; R=[[polar(a+(b-a)*i/n,r,z) for r,z in profile] for i in range(n+1)]
    return rows(R,True,not whole,mats)
def tube(P,w,k=8,closed=False,flat=1.,up=None):
    """Round wire. w: one radius or one for every point."""
    P=[V(p) for p in P]; n=len(P); w=[w]*n if isinstance(w,(int,float)) else list(w); R=[]; h=None
    for i in range(n):
        t=(P[(i+1)%n]-P[i-1]) if closed else P[min(i+1,n-1)]-P[max(i-1,0)]; t.normalize()
        if h is None: h=t.cross(up or Z); h=t.cross(X) if h.length<.2 else h
        h=(h-t*h.dot(t)).normalized(); g=t.cross(h)
        R.append([P[i]+(h*cos(a)+g*sin(a)*flat)*w[i] for a in [tau*j/k for j in range(k)]])
    if closed: R.append(R[0])
    return rows(R,True,not closed)
def plate(P,thick,mat,bevel=0.,dome=0.,z=0.,steps=3):
    """A flat outline as a cushion: the rim stands, the middle rises by dome."""
    bm=bmesh.new(); f=bm.faces.new([bm.verts.new((p[0],p[1],z)) for p in P]); f.normal_update()
    if f.normal.z<0: f.normal_flip()
    e=bmesh.ops.extrude_face_region(bm,geom=[f]); top=[g for g in e['geom'] if isinstance(g,bmesh.types.BMFace)]
    bmesh.ops.translate(bm,verts=list({v for g in top for v in g.verts}),vec=(0,0,thick))
    if dome:
        size=sqrt(abs(sum(P[i][0]*P[(i+1)%len(P)][1]-P[(i+1)%len(P)][0]*P[i][1] for i in range(len(P))))/2)
        for i in range(steps):
            bmesh.ops.inset_region(bm,faces=top,thickness=size*.075,depth=dome*(.5,.3,.2)[i],use_even_offset=False)
    for g in bm.faces: g.material_index=mat
    return bm
def gem(rx,ry,h,sides=8,table=.55,mat=CRYSTAL):
    """Cut stone, its table looks along +Z."""
    ring=lambda f,z,o=0: [V((cos(tau*(i+o)/sides)*rx*f,sin(tau*(i+o)/sides)*ry*f,z)) for i in range(sides)]
    bm=bmesh.new()
    for r in (ring(table,h),ring(.86,h*.55,.5),ring(1.,0.),ring(.55,-h*.7,.5)):
        for p in r: bm.verts.new(p)
    bmesh.ops.convex_hull(bm,input=bm.verts); bmesh.ops.delete(bm,geom=[v for v in bm.verts if not v.link_faces],context='VERTS')
    for f in bm.faces: f.material_index=mat
    return bm
def spike(l,w,d,mat=CRYSTAL,back=.18,edge=None):
    """Four-sided star ray along +X with a raised ridge."""
    p=[V((-l*back,0,0)),V((l*.14,w,0)),V((l,0,0)),V((l*.14,-w,0)),V((l*.12,0,d)),V((l*.12,0,-d))]
    bm=bmesh.new(); v=[bm.verts.new(q) for q in p]
    for i in range(4):
        a,b=v[i],v[(i+1)%4]
        for c in (v[4],v[5]): f=bm.faces.new((a,b,c)); f.material_index=mat if edge is None or i in(0,3) else edge
    return bm
def turned(bm,angle=0.,at=(0,0,0),tilt=0.,scale=1.):
    return place(bm,Matrix.Translation(V(at))@Matrix.Rotation(angle,4,'Z')@Matrix.Rotation(tilt,4,'Y')@Matrix.Scale(scale,4))
def setting(r,x,y,z,s,ang=0.,mat=CRYSTAL,ratio=1.,heat=.35):
    """A stone in a gold bezel with a beaded edge."""
    m=Matrix.Translation(V((x,y,z)))@Matrix.Rotation(ang,4,'Z')@Matrix.Diagonal((1,ratio,1,1))
    pv=V((x,y,z))
    r.take(place(lathe([(s*.94,-s*.4),(s*1.30,-s*.35),(s*1.34,s*.10),(s*1.18,s*.34),(s*.98,s*.30)],28),m),GOLD,40,pivot=pv)
    r.take(place(gem(s,s,s*.62),m),CRYSTAL if mat is None else mat,0,pivot=pv,heat=heat)
def sword(r,l,w,m,pv,hue_edge=True):
    """A star-forged sword along +X: hollow-ground blade, crescent guard, wrapped grip, stone in the pommel."""
    u=[0,.05,.16,.55,.80,.92,.98,1.]; wd=[.70,1.,.80,.90,.74,.46,.16,.0]; b0=l*.17
    R=[]
    for t,k in zip(u,wd):
        x=b0+(l-b0)*t; h=w*k; d=w*.42*min(1,k*1.5)+.0005
        R.append([V((x,h,0)),V((x,h*.60,d*.52)),V((x,h*.20,d*.34)),V((x,0,d*.30)),V((x,-h*.20,d*.34)),V((x,-h*.60,d*.52)),V((x,-h,0)),V((x,-h*.60,-d*.52)),V((x,0,-d*.4)),V((x,h*.60,-d*.52))])
    r.take(place(rows(R,True,True,[CRYSTAL,STEEL,OBSIDIAN,OBSIDIAN,STEEL,CRYSTAL,CRYSTAL,STEEL,STEEL,CRYSTAL]),m),None,24,pivot=pv,heat=.30)
    for s in (-1,1):                                                   # guard: two horns that lean toward the tip
        P=[V((b0+w*.05+w*1.5*(k**2.4),s*(w*.2+w*1.75*k),0)) for k in [i/9 for i in range(10)]]
        r.take(place(tube(P,[w*.30*(1-k*.88) for k in [i/9 for i in range(10)]],8,flat=.8),m),GOLD,50,pivot=pv)
    r.take(place(tube([V((l*.055,0,0)),V((b0*.55,0,0)),V((b0,0,0))],[w*.20,w*.24,w*.20],8),m),OBSIDIAN,60,pivot=pv)
    for i in range(5): r.take(place(place(lathe([(w*.20,-w*.06),(w*.30,0),(w*.20,w*.06)],14),Matrix.Translation(V((l*.075+(b0-l*.09)*i/4,0,0)))@Matrix.Rotation(pi/2,4,'Y')),m),GOLD,50,pivot=pv)
    r.take(place(place(gem(w*.46,w*.46,w*.42),Matrix.Translation(V((b0+w*.25,0,w*.20)))),m),CRYSTAL,0,pivot=pv,heat=.6)
    r.take(place(place(gem(w*.36,w*.36,w*.45,6),Matrix.Translation(V((l*.028,0,0)))),m),GOLD,0,pivot=pv)
def feather(r,P,w,pv,twist=.25,edge=CRYSTAL,core=OBSIDIAN,heat=.30,n=16):
    """One quill: cambered vane with a gold shaft and a lit edge. P: four Bezier points."""
    P=[V(p) for p in P]; bez=lambda t: P[0]*(1-t)**3+P[1]*3*t*(1-t)**2+P[2]*3*t*t*(1-t)+P[3]*t**3
    R=[]; S=[]; sw=[]
    for i in range(n+1):
        t=i/n; p=bez(t); d=(bez(min(1,t+.01))-bez(max(0,t-.01))).normalized(); h=Z.cross(d).normalized(); a=twist*(t-.3); h=h*cos(a)+Z*sin(a); g=d.cross(h)
        k=w*(max(.0,sin(pi*min(1,.10+.90*t**.72)))**.72); up=k*1.0; lo=k*.62
        R.append([p+h*up,p+h*up*.62+g*k*.20,p+g*k*.30,p-h*lo*.62+g*k*.18,p-h*lo,p-h*lo*.5-g*k*.10,p-g*k*.14,p+h*up*.5-g*k*.10])
        S.append(p+g*(k*.30+.004)); sw.append(max(.004,w*.105*(1-t*.86)))
    r.take(rows(R,True,True,[edge,core,core,edge,edge,core,core,edge]),None,30,pivot=pv,heat=heat)
    r.take(tube(S,sw,7),GOLD,60,pivot=pv)
def rail(r,rad,z,w,mat=GOLD,n=112,a=0.,b=tau,pv=V(),flat=1.):
    whole=abs(b-a-tau)<1e-6; P=[polar(a+(b-a)*i/n,rad,z) for i in range(n if whole else n+1)]
    return r.take(tube(P,w,8,whole,flat),mat,60,pivot=pv)
def beads(r,rad,z,n,s,mat=GOLD,pv=V(),off=0.):
    bm=bmesh.new()
    for i in range(n): bmesh.ops.create_icosphere(bm,subdivisions=1,radius=s,matrix=Matrix.Translation(polar(tau*(i+off)/n,rad,z)))
    return r.take(bm,mat,80,pivot=pv)
ROMAN=['XII','I','II','III','IIII','V','VI','VII','VIII','IX','X','XI']
def numeral(r,text,a,rad,z,h,pv):
    """Engraver's numerals of cut bars, their feet toward the hub."""
    w=dict(I=.42,V=.92,X=.92); full=sum(w[c] for c in text)*h*.62; x=-full/2; m=Matrix.Rotation(a-pi/2,4,'Z')@Matrix.Translation(V((0,rad,z))); q=h/2
    def bar(x0,y0,x1,y1,t):
        d=V((x1-x0,y1-y0,0)); n=V((-d.y,d.x,0)).normalized()*t; P=[V((x0,y0,0))+n,V((x0,y0,0))-n,V((x1,y1,0))-n,V((x1,y1,0))+n]; r.take(place(plate(P,h*.16,GOLD),m),GOLD,20,bevel=h*.022,seg=1,pivot=pv)
    for c in text:
        k=w[c]*h*.62; l,g=x+k*.16,x+k*.84
        if c=='I': bar(x+k/2,-q,x+k/2,q,h*.075)
        if c=='V': bar(l,q,x+k/2,-q,h*.085); bar(g,q,x+k/2,-q,h*.040)
        if c=='X': bar(l,q,g,-q,h*.085); bar(g,q,l,-q,h*.040)
        x+=k
    for y in (-q,q): bar(-full/2,y,full/2,y,h*.030)
def gear(r,x,y,z,rad,teeth,thick,spokes=5,mat=BRONZE,turn=0.):
    m=Matrix.Translation(V((x,y,z)))@Matrix.Rotation(turn,4,'Z'); pv=V((x,y,z)); h=thick/2
    r.take(place(lathe([(rad*.74,-h),(rad*.90,-h),(rad*.90,h),(rad*.74,h)],teeth*2),m),mat,30,bevel=thick*.14,pivot=pv)
    bm=bmesh.new()
    for i in range(teeth):
        a=tau*i/teeth; q=[(rad*.89,-.38),(rad*1.05,-.20),(rad*1.05,.20),(rad*.89,.38)]; s=tau/teeth*.62; lo=[bm.verts.new(polar(a+o*s,ra,-h*.92)) for ra,o in q]; hi=[bm.verts.new(polar(a+o*s,ra,h*.92)) for ra,o in q]
        bm.faces.new(lo[::-1]); bm.faces.new(hi)
        for j in range(4): bm.faces.new((lo[j],lo[(j+1)%4],hi[(j+1)%4],hi[j]))
    r.take(place(bm,m),mat,20,bevel=thick*.12,seg=1,pivot=pv)
    for i in range(spokes):
        a=tau*i/spokes; r.take(place(tube([polar(a,rad*.16),polar(a+.10,rad*.45),polar(a,rad*.77)],[rad*.075,rad*.05,rad*.075],6),m),mat,50,pivot=pv)
    r.take(place(lathe([(0.001,-h*1.2),(rad*.24,-h*1.2),(rad*.24,h*.9),(rad*.13,h*1.9),(0.001,h*1.9)],24),m),GOLD,35,pivot=pv)

# ---------------------------------------------------------------- the relics
def rift(r):
    """1  The cut: a crescent glaive with a torn inner edge."""
    turn=Matrix.Rotation(radians(33),4,'Z'); rad=2.05; n=44; c=V((0,-rad+.10,0))
    def arc(rad,span,w,z,thick,mats,heat,pw=.80,lean=.0,cuts=0):
        R=[]
        for i in range(n+1):
            u=2*i/n-1; a=pi/2-u*span; e=V((cos(a),sin(a),0)); k=w*max(0.,1-abs(u)**2.3)**pw+.0008; p=c+e*rad+V((0,0,z+lean*u))
            inner=k*(.86+(.30*max(0.,cos(u*cuts*pi))**6 if cuts else 0.)*(1-u*u)); h=thick*k/w
            R.append([p+e*k,p+e*k*.50+Z*h*.55,p+e*k*.06+Z*h,p-e*inner*.58+Z*h*.62,p-e*inner,p-e*inner*.58-Z*h*.62,p+e*k*.06-Z*h,p+e*k*.50-Z*h*.55])
        r.take(place(rows(R,True,True,mats),turn),None,26,pivot=V(),heat=heat); return R
    R=arc(rad,.80,.36,0.,.115,[CRYSTAL,STEEL,OBSIDIAN,BRONZE,BRONZE,OBSIDIAN,STEEL,CRYSTAL],.55,cuts=5)
    for j,w in ((1,.017),(3,.013)): r.take(place(tube([q[j]+Z*.006 for q in R[2:-2]],[w*(.35+.65*sin(pi*i/(n-4))) for i in range(n-3)],7),turn),GOLD,60,pivot=V())
    for s in (-1,1):                                                    # two slivers of the same cut, out of step
        arc(rad+s*.40,.52-.06*s,.085,-.16*s,.04,[CRYSTAL]*8,.9,1.,.12)
    P=[c+polar(pi/2-u*.30,rad-.02) for u in (-1,-.5,0,.5,1)]
    for i,p in enumerate(P): q=turn@p; s=(.045,.062,.092,.062,.045)[i]; setting(r,q.x,q.y,.115,s,radians(33),ratio=1.5)
def hole(r):
    """2  The singularity: a black sun in its disc, held by a gimbal."""
    bm=bmesh.new(); bmesh.ops.create_uvsphere(bm,u_segments=48,v_segments=28,radius=.40); r.take(bm,VOID,80,pivot=V())
    r.take(tube([polar(tau*i/72,.445) for i in range(72)],.021,8,True),LIGHT,80,pivot=V(),heat=1.)
    m=Matrix.Rotation(radians(17),4,'Z')@Matrix.Rotation(radians(-69),4,'X')
    band=[(.54,.63,CRYSTAL,.9),(.66,.70,GOLD,0),(.73,.86,CRYSTAL,.55),(.89,.93,GOLD,0),(.96,1.13,OBSIDIAN,0),(1.15,1.19,GOLD,0),(1.22,1.27,CRYSTAL,.3)]
    for i,(a,b,k,h) in enumerate(band): t=.016+.010*(k==GOLD); r.take(place(lathe([(a,-t*.4),((a+b)/2,-t),(b,-t*.4),(b,t*.4),((a+b)/2,t),(a,t*.4)],120),m),k,32,pivot=V(),heat=h)
    for i in range(24): a=tau*i/24; r.take(place(place(gem(.026,.044,.03,6),Matrix.Translation(polar(a,1.045,.024))@Matrix.Rotation(a-pi/2,4,'Z')),m),CRYSTAL if i%3 else GOLD,0,pivot=V(),heat=.7)
    for i in range(34):                                                 # what is being pulled in
        a=rand.random()*tau; d=1.34+rand.random()*.30; s=.022+.040*rand.random(); bm=bmesh.new(); bmesh.ops.create_icosphere(bm,subdivisions=1,radius=s)
        for v in bm.verts: v.co*=.6+.7*rand.random()
        q=m@polar(a,d,(rand.random()-.5)*.09); r.take(turned(bm,a,q),(CRYSTAL,GOLD,OBSIDIAN)[i%3],0,pivot=q,heat=.5)
    g=Matrix.Rotation(radians(-24),4,'Z')@Matrix.Rotation(radians(27),4,'Y')
    r.take(place(lathe([(.86,-.035),(.95,-.035),(.975,0),(.95,.035),(.86,.035),(.84,0)],110),g),GOLD,38,pivot=V())
    r.take(place(lathe([(.885,-.040),(.925,-.040),(.925,.040),(.885,.040)],110),g),OBSIDIAN,38,pivot=V())
    for i in range(4): q=g@polar(tau*i/4+.4,.985); setting(r,q.x,q.y,q.z,.045)
def arms(r):
    """3  The armoury: eight swords drawn from one star."""
    for i in range(8):
        a=pi/2+tau*i/8; big=i%2==0; m=Matrix.Rotation(a,4,'Z')@Matrix.Translation(V((.33,0,.03 if big else -.06))); sword(r,1.55 if big else 1.08,.158 if big else .112,m,polar(a,.95 if big else .75))
    r.take(lathe([(.30,-.05),(.43,-.05),(.45,0),(.43,.05),(.30,.05),(.28,0)],96),OBSIDIAN,38,pivot=V())
    for q,w in ((.285,.020),(.445,.024)): rail(r,q,.03,w)
    beads(r,.365,.055,32,.018)
    for i in range(8): r.take(turned(spike(.27,.052,.05,GOLD if i%2 else CRYSTAL),pi/8+tau*i/8,(0,0,.06)),None,0,pivot=V(),heat=.6)
    setting(r,0,0,.09,.105,pi/8,heat=.9)
def wings(r):
    """4  The step: the wings that remain where nobody stands any more."""
    for s in (-1,1):
        f=lambda P: [V((s*x,y,z)) for x,y,z in P]
        for j in range(7):
            k=j/6; tip=V((1.78-.92*k**1.25,.98-1.42*k,-.10-.10*k)); P=[(.17,.05-.10*k,.02),(.62-.10*k,.42-.46*k,.10-.05*k),(1.12-.36*k,.86-1.02*k,.02),tuple(tip)]; feather(r,f(P),.120-.020*k,V((s*(.75-.2*k),.35-.6*k,0)),.35*s,heat=.40)
        for j in range(5):
            k=j/4; P=[(.15,.03-.09*k,.07),(.40,.24-.32*k,.15),(.62-.12*k,.48-.60*k,.12),(.98-.36*k,.60-.88*k,.06)]; feather(r,f(P),.085-.018*k,V((s*(.5-.1*k),.2-.4*k,0)),.35*s,GOLD,BRONZE,.0,12)
        P=[V((s*x,y,.10)) for x,y in ((.08,-.30),(.15,-.12),(.17,.08),(.25,.27),(.44,.42),(.70,.55))]; r.take(tube(P,[.018,.044,.060,.050,.034,.006],8),GOLD,60,pivot=V((s*.3,.1,0)))
        for x,y,q in ((.20,.13,.050),(.33,.335,.038),(.145,-.05,.036)): setting(r,s*x,y,.145,q)
    r.take(turned(spike(.62,.080,.07,CRYSTAL,.55),-pi/2,(0,.10,.07)),None,0,pivot=V(),heat=.8)
    r.take(turned(spike(.40,.085,.07,GOLD,.3),pi/2,(0,.08,.05)),None,0,pivot=V())
    setting(r,0,.07,.13,.082,heat=1.)
def gate(r):
    """5  The gate: a moulded ring with six keystones."""
    prof=[(1.015,-.075),(1.215,-.075),(1.245,-.030),(1.225,.040),(1.185,.052),(1.150,.022),(1.080,.022),(1.045,.052),(1.005,.040),(.985,-.030)]
    r.take(lathe(prof,144,mats=[OBSIDIAN,BRONZE,GOLD,GOLD,OBSIDIAN,OBSIDIAN,OBSIDIAN,GOLD,GOLD,BRONZE]),None,34,pivot=V())
    r.take(lathe([(1.092,.020),(1.138,.020),(1.130,.036),(1.100,.036)],144),CRYSTAL,34,pivot=V(),heat=1.)
    r.take(lathe([(.925,-.02),(.945,-.02),(.945,.02),(.925,.02)],120),GOLD,34,pivot=V())
    for i in range(36): r.take(turned(spike(.075,.013,.012,GOLD if i%3 else CRYSTAL,.2),tau*i/36+pi,polar(tau*i/36,.925)),None,0,pivot=V(),heat=.6)
    for i in range(48):
        if i%8 not in(0,1,7): r.take(turned(gem(.021,.036,.022,4,.5,GOLD),tau*i/48,polar(pi/2+tau*i/48,1.212,.030)),GOLD,0,pivot=V())
    for i in range(6):
        a=pi/2+tau*i/6; m=Matrix.Rotation(a-pi/2,4,'Z'); pv=polar(a,1.16)
        P=[(-.060,.905),(-.105,1.00),(-.150,1.22),(-.075,1.355),(0,1.475),(.075,1.355),(.150,1.22),(.105,1.00),(.060,.905)]
        r.take(place(plate(P,.13,OBSIDIAN,dome=.055,z=-.05),m),OBSIDIAN,28,bevel=.012,pivot=pv); r.take(place(tube([V((x,y,.082)) for x,y in P],.0175,7,True),m),GOLD,60,pivot=pv)
        r.take(place(turned(spike(.44,.062,.060,CRYSTAL,.30,CRYSTAL),pi/2,(0,1.44,.02)),m),None,0,pivot=pv,heat=.6)
        for s in (-1,1):
            r.take(place(turned(spike(.34,.040,.036,GOLD,.20),pi/2-s*radians(24),(s*.135,1.22,.0)),m),None,0,pivot=pv)
            r.take(place(turned(spike(.22,.030,.028,BRONZE,.20),pi/2-s*radians(52),(s*.150,1.18,.0)),m),None,0,pivot=pv)
        q=m@V((0,1.14,.135)); setting(r,q.x,q.y,q.z,.064,a-pi/2,ratio=1.75,heat=.8)
def dial(r):
    """6  The hour: a dial with its works, struck still."""
    prof=[(.600,-.055),(.905,-.055),(.930,0),(.910,.045),(.875,.045),(.857,.012),(.655,.012),(.637,.045),(.602,.045),(.578,0)]
    r.take(lathe(prof,132,mats=[OBSIDIAN,GOLD,GOLD,GOLD,OBSIDIAN,OBSIDIAN,OBSIDIAN,GOLD,GOLD,GOLD]),None,34,pivot=V())
    for i in range(12):
        a=pi/2-tau*i/12; big=i%3==0; pv=polar(a,.757)
        numeral(r,ROMAN[i],a,.745,.012,.135,pv)
        if big: r.take(turned(spike(.42,.058,.050,CRYSTAL,.22,GOLD),a,polar(a,.93)),None,0,pivot=pv,heat=.8); setting(r,*polar(a,.925,.03),.036,a-pi/2,heat=.9)
        else: r.take(turned(spike(.13,.026,.024,GOLD,.3),a,polar(a,.925)),None,0,pivot=pv)
    for i in range(60):
        if i%5: r.take(turned(gem(.017,.0055,.012,4,.6,GOLD),pi/2-tau*i/60,polar(pi/2-tau*i/60,.838,.016)),GOLD,0,pivot=V())
    gear(r,-.245,.225,-.10,.275,18,.050,5,BRONZE,.1); gear(r,.270,.045,-.07,.205,14,.046,4,GOLD,.25); gear(r,-.045,-.275,-.11,.235,16,.046,6,BRONZE,.0)
    rail(r,.47,-.045,.008,BRONZE)
    for a,l,w in ((radians(58),.80,.036),(radians(150),.55,.048)):           # hands with an open moon
        m=Matrix.Rotation(a,4,'Z')@Matrix.Translation(V((0,0,.085))); R=[]
        r.take(place(tube([V((-.14,0,0)),V((0,0,0)),V((l*.60,0,0))],[w*.5,w*.85,w*.45],6,flat=.55),m),GOLD,40,pivot=V())
        r.take(place(tube([V((l*.68,0,0))+polar(tau*i/28,w*2.0) for i in range(28)],w*.42,7,True),m),GOLD,60,pivot=V())
        r.take(place(turned(spike(l*.30,w*.95,w*.7,CRYSTAL,.1),0,(l*.76,0,0)),m),None,0,pivot=V(),heat=1.)
        r.take(place(turned(gem(w*1.1,w*1.1,.02,8),0,(-.17,0,0)),m),GOLD,0,pivot=V())
    setting(r,0,0,.105,.060,heat=1.)
def dawn(r):
    """7  The beginning: an eclipse with a star behind it."""
    for i in range(8):
        big=i%2==0; r.take(turned(spike(2.15 if big else 1.25,.215 if big else .150,.13,CRYSTAL if big else GOLD,.0),pi/2+tau*i/8,polar(pi/2+tau*i/8,.10,-.05)),None,0,pivot=V(),heat=.8)
    for i in range(4):                                                  # the ridge of every great ray
        a=pi/2+tau*i/4; r.take(tube([polar(a,.36,.072),polar(a,.52,.078),polar(a,1.3,.005),polar(a,2.24,-.05)],[.020,.026,.017,.004],6),GOLD,60,pivot=V())
    for i in range(24):
        a=tau*(i+.5)/24; l=.30+.12*(i%2); P=[polar(a,.50),polar(a+.05,.50+l*.5),polar(a+.17,.50+l)]; r.take(tube(P,[.040,.030,.002],6),GOLD if i%2 else BRONZE,60,pivot=V())
    r.take(lathe([(.42,-.05),(.54,-.05),(.565,0),(.54,.05),(.455,.05),(.42,.015)],110,mats=[OBSIDIAN,GOLD,GOLD,GOLD,OBSIDIAN,OBSIDIAN]),None,36,pivot=V())
    bm=bmesh.new(); bmesh.ops.create_uvsphere(bm,u_segments=48,v_segments=24,radius=.415); place(bm,Matrix.Diagonal((1,1,.42,1))); r.take(bm,VOID,80,pivot=V())
    r.take(tube([polar(tau*i/72,.418,.03) for i in range(72)],.016,8,True),LIGHT,80,pivot=V(),heat=1.)
    for s in (-1,1): r.take(tube([V((x*.34,s*.115*(1-x*x)**.9,.150+.03*(1-x*x))) for x in [i/12*2-1 for i in range(13)]],[.004+.016*(1-(i/6-1)**2) for i in range(13)],7),GOLD,60,pivot=V())
    r.take(turned(gem(.055,.105,.06,8),0,(0,0,.165)),CRYSTAL,0,pivot=V(),heat=1.)
def coin(r):
    """The blank of a seal."""
    r.take(lathe([(.001,-.10),(.90,-.10),(1.0,-.045),(1.01,.02),(.965,.075),(.905,.075),(.880,.030),(.80,.004),(.40,-.022),(.001,-.028)],96,mats=[BRONZE,BRONZE,GOLD,GOLD,GOLD,GOLD,OBSIDIAN,OBSIDIAN,OBSIDIAN,OBSIDIAN]),None,36,pivot=V())
    beads(r,.845,.040,40,.021); r.take(lathe([(.755,.006),(.785,.010),(.785,.030),(.755,.026)],96),CRYSTAL,36,pivot=V(),heat=1.)
    for i in range(3): r.take(turned(spike(.20,.060,.05,GOLD,.35),pi/2+tau*i/3,polar(pi/2+tau*i/3,1.0)),None,0,pivot=V())
def link(r):
    """One link of the chain between two seals, along X, one unit from joint to joint."""
    P=[V((.36+.30*cos(a),.30*sin(a),0)) if cos(a)>0 else V((-.36+.30*cos(a),.30*sin(a),0)) for a in [tau*(i+.5)/20 for i in range(20)]]
    r.take(tube(P,.098,8,True),GOLD,60,pivot=V()); r.take(gem(.15,.11,.13,6),CRYSTAL,0,pivot=V(),heat=1.)
def soul(r):
    """What is passed on: a shard in a claw, it flies along +X."""
    r.take(spike(1.25,.20,.17,CRYSTAL,.55),None,0,pivot=V(),heat=.9)
    for i in range(3):
        m=Matrix.Rotation(tau*i/3+pi/2,4,'X'); r.take(place(tube([V((-1.05,.05,0)),V((-.62,.20,0)),V((-.10,.265,0)),V((.42,.155,0))],[.008,.050,.056,.004],7),m),GOLD,60,pivot=V())
        r.take(place(plate([(-.72,.19),(-1.32,.62),(-.98,.60),(-.12,.27),(-.30,.21)],.028,OBSIDIAN,z=-.014),m),OBSIDIAN,20,bevel=.006,pivot=V()); r.take(place(tube([V((-.72,.19,0)),V((-1.32,.62,0)),V((-.98,.60,0)),V((-.12,.27,0))],.015,6),m),GOLD,60,pivot=V())
def shards(r):
    """What flies apart."""
    for i in range(46):
        z=1-2*(i+.5)/46; a=i*2.39996; d=V((sqrt(1-z*z)*cos(a),sqrt(1-z*z)*sin(a),z*.55)).normalized(); p=d*(.55+.45*rand.random()); s=.05+.10*rand.random()**2
        bm=gem(s*(.45+.4*rand.random()),s*1.35,s*.5,5,.4) if i%3 else spike(s*2.6,s*.45,s*.4,GOLD,.5)
        place(bm,Matrix.Translation(p)@d.to_track_quat('Y','Z').to_matrix().to_4x4()@Matrix.Rotation(rand.random()*tau,4,'Y')); r.take(bm,CRYSTAL if i%3 else GOLD,0,pivot=p,heat=.6)
def mantle(r):
    """What the guardian left on the caster: a broken halo with its rays and six blades at the shoulders."""
    a,b=radians(-38),radians(218)
    r.take(lathe([(.585,-.030),(.700,-.030),(.718,0),(.700,.034),(.672,.034),(.655,.010),(.628,.010),(.612,.034),(.585,.034),(.568,0)],110,a,b,[OBSIDIAN,GOLD,GOLD,GOLD,OBSIDIAN,CRYSTAL,OBSIDIAN,GOLD,GOLD,GOLD]),None,34,pivot=V(),heat=.8)
    rail(r,.80,-.02,.0095,GOLD,90,radians(-20),radians(200)); rail(r,.515,-.01,.0075,BRONZE,80,a,b)
    for i in range(13):
        k=i/12*2-1; q=pi/2-k*radians(104); l=.62*(1-abs(k)**1.25)+.17; big=i%2==0
        r.take(turned(spike(l,.046 if big else .026,.036,OBSIDIAN if big else CRYSTAL,.10,GOLD if big else None),q,polar(q,.71)),None,0,pivot=polar(q,.8),heat=.7)
        if big: setting(r,*polar(q,.644,.035),.024,q-pi/2,ratio=1.4,heat=.9)
    for s in (-1,1):
        e=polar(pi/2-s*radians(128),.643); setting(r,e.x,e.y,.02,.055,heat=.8)
        for j in range(3):
            k=j/2; P=[V((s*x,y,z)) for x,y,z in ((.30,-.62-.13*k,.02),(.72,-.44-.26*k,.05),(1.12-.08*k,-.10-.46*k,.0),(1.62-.24*k,.44-.74*k,-.10))]; feather(r,P,.115-.018*k,V((s*(.9-.1*k),-.3-.3*k,0)),.4*s,GOLD,OBSIDIAN,.0,18)
            feather(r,[p+V((0,-.004,.035)) for p in [P[0].lerp(P[1],.4),P[0].lerp(P[1],1.),P[1].lerp(P[2],.9),P[2].lerp(P[3],.45)]],.040,V((s*(.9-.1*k),-.3-.3*k,0)),.4*s,CRYSTAL,CRYSTAL,.7,12)
        setting(r,s*.31,-.70,.045,.062,heat=.9)
def curve(P,n):
    """A smooth line through P in n even steps."""
    P=[V((*p,0)) for p in P]; Q=[P[0]*2-P[1]]+P+[P[-1]*2-P[-2]]; L=[]
    for i in range(1,len(Q)-2):
        a,b,c,d=Q[i-1:i+3]
        for k in range(16): t=k/16; L.append(.5*(2*b+(c-a)*t+(2*a-5*b+4*c-d)*t*t+(3*b-a-3*c+d)*t**3))
    L.append(P[-1]); s=[0.]
    for i in range(1,len(L)): s.append(s[-1]+(L[i]-L[i-1]).length)
    out=[]; j=0
    for k in range(n+1):
        u=s[-1]*k/n
        while j<len(L)-2 and s[j+1]<u: j+=1
        out.append(L[j].lerp(L[j+1],(u-s[j])/max(1e-9,s[j+1]-s[j])))
    return out
CRACK=[(.13,.94),(-.09,.62),(.15,.34),(-.17,.02),(.12,-.24),(-.08,-.60),(.02,-1.12)]
def bent(p): return V((p.x,p.y,p.z-.30*p.x*p.x-.05*p.y*p.y))
def half(r,s):
    """One side of the broken shield, from the raw edge of the crack to the rim."""
    rim=[(.13,.94),(.40,.86),(.62,.90),(.84,1.03),(.90,.62),(.87,.20),(.74,-.24),(.50,-.66),(.25,-.95),(.02,-1.12)] if s>0 else [(.13,.94),(.0,1.0),(-.40,.86),(-.62,.90),(-.84,1.03),(-.90,.62),(-.87,.20),(-.74,-.24),(-.50,-.66),(-.25,-.95),(.02,-1.12)]
    n=48; O=curve(rim,n); C=[]; pv=V((s*.42,.05,0))
    for i in range(n+1):
        u=i/n*(len(CRACK)-1); j=min(len(CRACK)-2,int(u)); a,b=V((*CRACK[j],0)),V((*CRACK[j+1],0)); C.append(a.lerp(b,u-j)+V((s*.012,0,0)))
    U=[(0,.018),(.05,.058),(.20,.070),(.45,.080),(.665,.070),(.675,.098),(.725,.098),(.735,.066),(.90,.056),(1.,.040)]; R=[]
    for c,o in zip(C,O):
        w=min(1.,(o-c).length/.20); R.append([bent(c.lerp(o,u)+V((0,0,z*w+.002))) for u,z in U]+[bent(c.lerp(o,u)-V((0,0,.040*w+.002))) for u in (1.,.66,.33,.0)])
    r.take(rows(R,True,True,[CRYSTAL,OBSIDIAN,OBSIDIAN,OBSIDIAN,GOLD,GOLD,GOLD,OBSIDIAN,OBSIDIAN,BRONZE,BRONZE,BRONZE,BRONZE,CRYSTAL]),None,28,pivot=pv,heat=.8)
    r.take(tube([bent(p) for p in O],[.020+.034*min(1.,min(i,n-i)/5) for i in range(n+1)],8,flat=1.25),GOLD,60,pivot=pv)
    r.take(tube([bent(p+V((0,0,.030))) for p in C],[.010+.016*min(1.,min(i,n-i)/4)*(1+.5*(i%8==0)) for i in range(n+1)],6),CRYSTAL,40,pivot=pv,heat=1.)
    for i in (5,14,22,30,38): p=bent(C[i].lerp(O[i],.86)+V((0,0,.058))); r.take(place(gem(.034,.034,.030,8,.6,GOLD),Matrix.Translation(p)),GOLD,0,pivot=pv)
    for i,a in ((13,-.55),(25,.30),(33,-.30)):                            # the cracks that run on from the great one
        c=C[i]; P=[bent(c.lerp(O[min(n,max(0,i+int(a*k*9)))],u)+V((0,(-1)**k*.022,.084))) for k,u in enumerate((0,.16,.30,.46,.60))]; r.take(tube(P,[.016,.013,.010,.007,.002],5),CRYSTAL,40,pivot=pv,heat=1.)
def wedge(r):
    """The star that has broken the shield."""
    at=V((0,.03,.15))
    r.take(turned(spike(1.36,.150,.130,CRYSTAL,.0),-pi/2,at),None,0,pivot=at,heat=1.); r.take(turned(spike(.98,.128,.120,CRYSTAL,.0),pi/2,at),None,0,pivot=at,heat=1.)
    for s in (0,pi): r.take(turned(spike(.60,.105,.100,CRYSTAL,.0),s,at),None,0,pivot=at,heat=.8)
    for i in range(4): r.take(turned(spike(.40,.055,.060,GOLD,.0),pi/4+tau*i/4,at+V((0,0,-.01))),None,0,pivot=at)
    r.take(place(lathe([(.150,-.02),(.205,-.02),(.215,.02),(.200,.055),(.165,.055),(.150,.02)],40),Matrix.Translation(at+V((0,0,.055)))),GOLD,36,pivot=at); r.take(place(gem(.135,.135,.10,8),Matrix.Translation(at+V((0,0,.085)))),CRYSTAL,0,pivot=at,heat=1.)
def wardl(r): half(r,-1)
def wardr(r): half(r,1)
def ward(r): half(r,-1); half(r,1); wedge(r)
def clock(r):
    """The wound clock behind an enemy. Its twelve hours light up one after the other with what the enemy has lost."""
    r.take(lathe([(.800,-.045),(.990,-.045),(1.015,0),(.995,.042),(.968,.042),(.954,.010),(.848,.010),(.834,.042),(.805,.042),(.785,0)],132,mats=[OBSIDIAN,GOLD,GOLD,GOLD,OBSIDIAN,OBSIDIAN,OBSIDIAN,GOLD,GOLD,GOLD]),None,34,pivot=V())
    for h in range(1,13):
        a=pi/2-tau*h/12; big=h%3==0; pv=polar(a,1.08); lit=(h-.5)/12
        numeral(r,ROMAN[h%12],a,.901,.010,.098,polar(a,.9))
        r.take(turned(spike(.56 if big else .36,.082 if big else .064,.070,LAMP,.26),a,polar(a,1.10,.01)),None,0,pivot=pv,heat=lit)
        for s in (-1,1): r.take(place(tube([polar(a+s*.110,1.0,.0),polar(a+s*.098,1.085,.018),polar(a+s*.058,1.19 if big else 1.15,.012),polar(a+s*.010,1.30 if big else 1.22,.0)],[.022,.027,.017,.003],7),Matrix()),GOLD,60,pivot=pv)
    for i in range(60): a=pi/2-tau*i/60; r.take(turned(gem(.024 if i%5==0 else .015,.007,.011,4,.6,GOLD),a,polar(a,.752)),GOLD,0,pivot=V())
    rail(r,.712,0,.010,GOLD); rail(r,.690,-.006,.005,BRONZE)
def pointer(r,l,w):
    r.take(tube([V((-.17,0,0)),V((0,0,0)),V((l*.58,0,0))],[w*.45,w*.95,w*.50],6,flat=.55),GOLD,40,pivot=V()); r.take(tube([V((l*.665,0,0))+polar(tau*i/28,w*2.1) for i in range(28)],w*.44,7,True),GOLD,60,pivot=V())
    r.take(turned(spike(l*.32,w*1.05,w*.8,CRYSTAL,.1),0,(l*.74,0,0)),None,0,pivot=V(),heat=1.); r.take(turned(gem(w*1.2,w*1.2,.024,8),0,(-.20,0,0)),GOLD,0,pivot=V())
def handl(r): pointer(r,.90,.040)
def hands(r): pointer(r,.62,.054); setting(r,0,0,.03,.070,heat=1.)
def nova(r):
    """What a closing singularity gives back: a black sun that bursts in all directions."""
    n=34
    for i in range(n):
        z=1-2*(i+.5)/n; a=i*2.39996; d=V((sqrt(1-z*z)*cos(a),sqrt(1-z*z)*sin(a),z)); k=i%3; l=(1.02,.60,.78)[k]*(.86+.28*rand.random()); q=d*.10
        m=Matrix.Translation(q)@d.to_track_quat('X','Z').to_matrix().to_4x4()@Matrix.Rotation(rand.random()*tau,4,'X')
        r.take(place(spike(l,(.088,.066,.040)[k],(.070,.055,.036)[k],(CRYSTAL,OBSIDIAN,GOLD)[k],.0,(None,CRYSTAL,None)[k]),m),None,0,pivot=d*(l*.45),heat=.9)
    for i,(tilt,turn) in enumerate(((.35,.2),(1.25,1.7),(-.95,3.9))):      # its gimbal, torn into arcs
        for j in range(3):
            a=tau*j/3+.25*i; b=a+1.30+.35*rand.random(); m=Matrix.Rotation(turn,4,'Y')@Matrix.Rotation(tilt,4,'X'); g=.44+.07*i; pv=m@polar((a+b)/2,g)
            r.take(place(lathe([(g-.022,-.020),(g+.022,-.020),(g+.034,0),(g+.022,.020),(g-.022,.020),(g-.032,0)],26,a,b,[OBSIDIAN,GOLD,GOLD,OBSIDIAN,GOLD,GOLD]),m),None,36,pivot=pv)
def mote(r):
    """One measure of swallowed harm. It circles the hole with its point ahead, along +X."""
    r.take(spike(1.0,.27,.22,CRYSTAL,.62),None,0,pivot=V(),heat=1.)
    for i in range(3):
        m=Matrix.Rotation(tau*i/3,4,'X'); r.take(place(tube([V((-.92,.03,0)),V((-.45,.26,0)),V((.06,.315,0)),V((.46,.19,0))],[.012,.060,.056,.006],7),m),GOLD,60,pivot=V())
def wardc(r): wedge(r)
BUILD=dict(rift=rift,hole=hole,arms=arms,wings=wings,gate=gate,dial=dial,dawn=dawn,coin=coin,link=link,soul=soul,shards=shards,mantle=mantle,
           ward=ward,wardl=wardl,wardr=wardr,wardc=wardc,clock=clock,handl=handl,hands=hands,nova=nova,mote=mote)

# ---------------------------------------------------------------- the picture
def studio():
    s=bpy.context.scene; s.render.engine='CYCLES'; s.cycles.samples=40; s.cycles.use_denoising=True; s.cycles.max_bounces=6; s.render.resolution_x=s.render.resolution_y=560; s.view_settings.view_transform='AgX'; s.view_settings.look='AgX - Punchy'
    w=bpy.data.worlds.new('sky'); s.world=w; w.use_nodes=True; w.node_tree.nodes['Background'].inputs[0].default_value=(.030,.036,.062,1)
    for at,size,power,col in (((-3.2,3.4,4.2),2.6,230,(.85,.92,1)),((3.6,-1.2,2.6),1.6,70,(1,.72,.42)),((0,4.5,-3.2),3.,190,(1,.80,.55)),((-4,-3,1),2.,40,(.5,.6,1))):
        l=bpy.data.lights.new('l','AREA'); l.size=size; l.energy=power; l.color=col; o=bpy.data.objects.new('l',l); o.location=at; o.rotation_euler=(-V(at)).to_track_quat('-Z','Y').to_euler(); s.collection.objects.link(o)
    c=bpy.data.cameras.new('c'); c.lens=62; o=bpy.data.objects.new('c',c); o.location=(.9,-.5,8.1); o.rotation_euler=(V((0,0,0))-o.location).to_track_quat('-Z','Y').to_euler(); s.collection.objects.link(o); s.camera=o
def aim(o,at=V()):
    f=(at-o.location).normalized(); x=f.cross(Y).normalized(); u=x.cross(f); m=Matrix((x,u,-f)).transposed(); o.rotation_euler=m.to_euler()
def main():
    bpy.ops.wm.read_factory_settings(use_empty=True); studio(); names=opt('--only',','.join(BUILD)).split(','); relics=[]
    for n in names:
        r=Relic(n); r.mats=[material(k,HUES[n]) for k in range(len(NAMES))]; BUILD[n](r); relics.append(r)
    dg=bpy.context.evaluated_depsgraph_get(); total=0
    for r in relics: r.tris=sum(len(p.vertices)-2 for o in r.objects for p in o.evaluated_get(dg).data.polygons); total+=r.tris; print('RELIC',r.name,len(r.objects),'pieces',r.tris,'tris')
    print('RELIC all',total)
    if opt('--render'):
        out=Path(opt('--render')).resolve(); out.mkdir(parents=True,exist_ok=True)
        for r in relics:
            for q in relics:
                for o in q.objects: o.hide_render=q is not r
            big={'dawn':10.6,'wings':8.8,'gate':8.8,'arms':9.0,'rift':8.2,'soul':6.6,'mantle':8.4,'clock':7.0}.get(r.name,6.6 if r.name in('hole','shards') else 5.2); c=bpy.context.scene.camera; c.location=V((.10,-.06,1.)).normalized()*big; aim(c)
            bpy.context.scene.render.filepath=str(out/f'{r.name}.png'); bpy.ops.render.render(write_still=True)
    if opt('--target'): import importlib.util; sp=importlib.util.spec_from_file_location('export',str(Path(__file__).with_name('export_relics.py'))); ex=importlib.util.module_from_spec(sp); sp.loader.exec_module(ex); ex.export(relics,Path(opt('--target')).resolve())
    if opt('--blend'):
        for i,r in enumerate(relics):
            for o in r.objects: o.hide_render=False; o.location+=V((i%4*4.2,-(i//4)*4.2,0))
        for s in (s for w in bpy.data.screens for a in w.areas for s in a.spaces if s.type=='FILE_BROWSER' and s.params): s.params.directory=b'/'*240; s.params.directory=b'//'      # no folder of this computer in the file
        bpy.context.preferences.filepaths.save_version=0
        bpy.ops.wm.save_as_mainfile(filepath=str(Path(opt('--blend')).resolve()),compress=True)
main()
