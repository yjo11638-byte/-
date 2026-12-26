"""GENESIS  /  Aion, keeper of the meridian.
Run in Blender's Python environment, or in a Python with bpy + numpy.
All ornaments and motion are generated locally, with deterministic seeds.
"""
from pathlib import Path
from math import *
import random, sys, struct, os
import numpy as np

HOME = Path(__file__).resolve().parent
ASSETS = HOME.parent/'Genesis'/'assets'
ASSETS.mkdir(parents=True,exist_ok=True)
rand=random.Random(84)
V=lambda *a: np.array(a,dtype=float)
A=lambda p: np.array(p,dtype=float)
X,Y,Z=V(1,0,0),V(0,1,0),V(0,0,1)
def unit(p):
    return p/max(1.e-8,np.linalg.norm(p))
def circ(a,x=X,z=Z):
    return cos(a)*x+sin(a)*z
def bez(p,n=8):
    layers=A(p)
    t=np.linspace(0,1,n+1)[:,None]
    return sum(comb(len(p)-1,i)*t**i*(1-t)**(len(p)-i-1)*v for i,v in enumerate(layers))
parts={}
class Part:
    def __init__(self,name,pivot=(0,0,0),parent=None):
        global m
        self.pivot=A(pivot)
        self.name=name
        self.parent=parent
        self.P=[]
        self.F=[]
        self.M=[]
        parts[name]=self
        m=self
    def add(self,p,f,mat):
        b=len(self.P)
        self.P.extend(p)
        self.F.extend(tuple(b+i for i in face) for face in f)
        self.M.extend(mat if isinstance(mat,list) else [mat]*len(f))

def skin(rows,mat,loop=True,caps=False):
    r,c=len(rows),len(rows[0])
    f=[]; materials=[]
    for i in range(r-1):
        for j in range(c if loop else c-1):
            k=(j+1)%c; a=i*c
            f.append((a+j,a+k,a+k+c,a+j+c))
            materials.append(mat[j%len(mat)] if isinstance(mat,(list,tuple)) else mat)
    if caps:
        for j in range(1,c-1):
            f.extend([(0,j+1,j),((r-1)*c,(r-1)*c+j,(r-1)*c+j+1)])
            materials.extend([materials[0]]*2)
    m.add(np.reshape(rows,(-1,3)),f,materials)

def profile(p,mat,n=14,phase=0):
    skin([[V(x+rx*cos(a+phase),y+ry*sin(a+phase),z) for a in np.arange(n)*tau/n]
          for x,y,z,rx,ry in p],mat,caps=True)
def orb(p,r,mat,n=10):
    p=A(p)
    rx,ry,rz=r if isinstance(r,(tuple,list)) else (r,r,r)
    profile([(p[0],p[1],p[2]+rz*sin(a),rx*cos(a),ry*cos(a)) for a in np.linspace(-pi*.498,pi*.498,n//2+1)],mat,n)
def sweep(p,w,mat,axis=Y,depth=1.,n=4):
    p=A(p); widths=np.broadcast_to(w,len(p))
    rows=[]
    for i,v in enumerate(p):
        t=unit(p[min(i+1,len(p)-1)]-p[max(i-1,0)])
        h=unit(np.cross(axis,t))
        if np.linalg.norm(h)<.1:h=unit(np.cross(X,t))
        d=np.cross(t,h)*depth
        rows.append([v+widths[i]*circ(a,h,d) for a in np.arange(n)*tau/n])
    skin(rows,mat,caps=False)
def ring(p,r,w,mat,ax=X,ay=Z,n=96,a=0,b=tau,depth=1.):
    p=A(p); norm=np.cross(ax,ay)*w*depth
    rows=[]
    for t in np.linspace(a,b,n+1):
        q=circ(t,ax,ay); v=p+r*q
        if m.name in ('shock','disk','seal'):
            # Tilted ribbon supplies a visible profile even at a grazing angle.
            rows.append([v+w*q-.45*norm,v-w*q+.45*norm])
        elif m.name in ('wave','orbit'):
            rows.append([v+w*q,v-w*q,v+norm])
        else:
            rows.append([v+w*q,v-norm,v-w*q,v+norm])
    skin(rows,mat,len(rows[0])>2)
def spoke(p,a,b,w,mat):
    p=A(p);a=A(a);b=A(b)
    m.add([p+a,p+w*.92*b,p-a,p-w*.92*b,p+w*np.cross(unit(a),b),p-w*np.cross(unit(a),b)],
        [(i,(i+1)%4,4) for i in range(4)]+[((i+1)%4,i,5) for i in range(4)],mat)
def shard(p,d,w,mat):
    h=unit(np.cross(Y,d))
    if np.linalg.norm(h)<.1:h=X
    spoke(p,A(d),h,w,mat)
def blade(ctrl,w,mat,edge=None,n=10,depth=.25,cut=.42,rail=False):
    p=bez(ctrl,n)
    u=np.linspace(0,1,n+1)
    widths=w*np.maximum(.003,np.sin(pi*u)**.85*(1+(cut-.5)*3*(u-.5)))
    h=np.array([unit(np.cross(Y,t)) for t in np.gradient(p,axis=0)])*widths[:,None]
    skin(np.stack((p+h,p+widths[:,None]*Y*depth,p-h,p-widths[:,None]*Y*depth),axis=1),mat)
    if edge is not None:
        sweep(p+h*.965-Y*.04,widths*.065+.015,edge,n=3)
    if rail:
        sweep(p-(depth+.015)*widths[:,None]*Y,widths*.035+.012,G,n=3)
    return p
def star(p,r,mat,axis=Y):
    h=X; b=unit(np.cross(h,axis)); p=A(p)
    for i in range(4):
        d=circ(i*pi/4,h,b)
        spoke(p,d*r*[.75,.38,1,.38][i],unit(np.cross(axis,d)),r*.066,mat)


V0,D,L,B,G,S,E,W,Q,T=range(10)
pal=[
('Black hole',.0002,.0001,.00025,0.),
('Obsidian',.009,.011,.017,0.),
('Galena',.048,.049,.061,0.02),
('Patinated bronze',.29,.136,.036,.08),
('Chased gold',.84,.46,.117,.32),
('Champagne',.98,.76,.41,.92),
('Solar filament',1,.574,.148,2.6),
('Incandescence',1,.915,.704,5.),
('Moon porcelain',.79,.698,.537,.13),
('Basalt',.118,.1,.084,0.)]
def artisan():
    Part('aion',(0,53,91))
    # A long mantle with a split hem, a tapered waist and a broad chest
    profile([(0,57,16,7,4),(0,55,55,14,7),(0,53,75,9,6),(0,53,91,13,8),(0,53,105,22,10),(0,53,113,20,8),(0,53,119,9,6),(0,53,131,5.1,4.8)],[D,L,D,D],24)
    for i in range(26):
        a=i*tau/26
        side=1 if cos(a)>0 else -1
        span=rand.uniform(0,13)+5*abs(sin(a))
        drape=rand.uniform(0,12)
        h=rand.uniform(0,5)
        rows=[]
        for t in np.linspace(0,1,12):
            z=87-t*(60+span)
            r=10+17*t+9*sin(t*pi)-6*sin(t*pi*2)+drape*t*t+12*t**8
            y=53+18*t*t
            rows.append([V(r*cos(b),y+.49*r*sin(b),z) - V(1.7*cos(b),1.3*sin(b),t*t*7.)*u 
                         for u,b in zip([1,0,1],a+side*.28*t+.147*np.array([-1.,0.,1.]))])
        skin(rows,[D,L] if i%5 else [B,G],False)
        if i%5!=1:sweep([r[0] for r in rows],.146,E if i%7==0 else G,n=3)
    for s in (-1,1):
        def curve(*p):return [V(s*x,y,z) for x,y,z in p]
        for j in range(4):
            blade(curve((4,44-j,82-j*2),(10+j*3,34,46),(40-j*5,40,42),(47-j*10,45,32-j*9)),4.2,[D,L,D,L],G,n=12,rail=True)
        blade(curve((2,44,84),(7,39,60),(10,32,29),(0.1,31,6)),4.9,[B,G,D,L],S,n=14,rail=True)
        blade(curve((6,39,61),(10,30,40),(6,26,23),(0,31,3)),1.3,[G,B,D,G],S,n=12)
        for j in range(7):
            # Small votive pendants threaded through the open hem.
            x=9+4*j
            y=27+2*j
            z=10+1.2*j+3.8*cos(2*j)
            p=bez(curve((10+2*j,39,53+j*3),(11+5*j,30,38),(x,y,z)),8)
            sweep(p,.093,G,n=3)
            shard(p[-1],Z*(1.9+j*.27),.49,G)
            shard(p[-1]-Z*(3.6+j*.27),Z*.88,.29,S)
        for i in range(5):
            # Ribbed cuirass
            blade(curve((.1,41+i*.51,90-4*i),(11,40+i*.42,90-4*i),(19-i,47,105-5*i)),3.6,[D,L,B,L],G,n=8)
        blade(curve((1,38,86),(7,34,107),(24,44,100),(29,50,123)),6,[D,L,D,L],S,rail=True,depth=.71)
        blade(curve((2,38,104),(10,35,119),(24,47,112),(31,52,132)),5,[D,L,B,G],S,depth=.57,rail=True)
        blade(curve((0,40,108),(10,39,115),(12,44,129),(19,49,139)),3.8,[D,D,L,G],S,depth=.53)
        for i in range(3):
            blade(curve((17,45-i,106-4*i),(26,41-i,102-i*4),(32,44,114-i*5),(40-2*i,52,125-9*i)),4.2,[D,L,B,G] if i==0 else [D,L,D,L],G,rail=True,depth=.78)
        for j in range(3):
            p=bez(curve((3,37,106-j*1.6),(11,30,83-j*4),(25,42,105-j)),15)
            sweep(p,.12,G,n=3)
            for k,v in enumerate(p[2:-1]):
                if k%2==0:shard(v,Z*.7,.35,S)
        # Pendants
        for j in range(4):
            p=bez(curve((7+j*1.7,43,89),(9+j*2,34,75),(10+j*4,34,57+j*3)),9)
            sweep(p,.12,G,n=3)
            shard(p[-1],Z*3.8,.66,E if not j else G)
    # Open heart with a miniature orrery
    for z,r in ((104,8.),(80,3.1)):
        p=V(0,36 if z>90 else 38,z)
        orb(p,(r,2.,r),V0,16)
        for f,w,mat in ((1,.43,G),(.86,.11,E),(.67,.19,B)):
            ring(p-Y*1.72,r*f,w,mat,n=48)
        star(p-Y*2.5,r*1.29,E)
        shard(p-Y*2.6,Z*r*.56,r*.20,W)
    shard((0,35,61),Z*15.,1.7,G)
    star((0,33,60),5.,S)
    Part('head',(0,53,128),'aion')
    profile([(0,49.5,120,.4,1),(0,51,124,4.2,4.9),(0,53,134,7.9,7.8),(0,53,141,6.8,7.3),(0,53,145,5.7,5.7),(0,53,148,.1,.1)],[D,L,B,L],18)
    orb((0,46.8,134.2),(6.16,3.56,10.19),V0,18)
    # Featureless eclipse visor, a single white slit
    for s in (-1,1):
        blade(curve((.1,44,121),(8.2,42,132),(7.,44,142),(11.5,49,158)),2.36,[B,L,G,B],E,rail=True)
        for j in range(3):
            blade(curve((4+j,48+j,126+2*j),(11+j,45+j,134+2*j),(7+5*j,51+j,149+j),(5+8*j,54+j,168-8*j)),2.76,[D,G,B,G],S,n=9,rail=True)
        for j in range(3):
            x=7.5+j*1.23
            sweep(curve((x,47,140+j),(x,47,127),(x,47,116+3*j)),.12,G)
            shard((s*x,47,116+3*j),Z*2,.49,S)
    blade([(0,46,136),(0,45,153),(0,54,172)],3.16,[D,L,G,S],G,n=10,rail=True)
    star((0,42.72,134),5.68,W)
    shard((0,42.75,134),Z*8.,.32,E)
    for s,side in ((-1,'L'),(1,'R')):
        Part('arm'+side,(s*23,53,109),'aion')
        orb((s*23,53,109),6.8,D)
        sweep(curve((21,53,110),(25,53,104),(29,51,95),(32,47,86),(33,46,82)),[5,6.7,5.5,3.9,4.3],[L,D,D,L],n=12)
        for j in range(3):
            blade(curve((20+4*j,46,111),(21+6*j,41,100),(30+3*j,44,90),(33+2*j,44,82)),2.1,[D,L,B,G],G,n=7)
        Part('fore'+side,(s*33,46,82),'arm'+side)
        orb((33*s,46,82),5.2,B)
        sweep(curve((32,46,83),(37,43,81),(42,38,79),(51,30,77)),[4,5.7,4.6,3.0],[L,D,L,D],n=12)
        for j in range(3):
            blade(curve((49,27+j,76+2*j),(41,30+j,72+4*j),(33,38,72+6*j),(26,46,78+6*j)),2.46,[D,L,B,G] if j==2 else [D,L,L,D],G,n=8)
        for j in range(4):
            ring(V((50-j)*s,31+j,77+j*.23),3.54+j*.25,.36,S if j==1 else G,unit(X+s*Y),Z,n=18)
        Part('hand'+side,(s*51,30,77),'fore'+side)
        sweep(curve((50,31,77),(54,27.6,77),(58.3,24,78)),[3.1,4.7,4.8],[B,L,D,D],axis=Z,n=10,depth=.39)
        for j in range(4):
            span=[6.7,8.7,8.,6.4][j]
            b=V(s*(56.+1.67*j),21.+j*1.97,78.)
            d=V(s*(.5+j*.153),-.9+j*.263,.28-(j*.065))
            joints=[b,b+.46*span*d,b+.77*span*d+Z*.85,b+span*d+Z*(2.3+j*.2)]
            for k in range(3):
                x,y=joints[k:k+2]
                sweep([x,x*.76+y*.24,y],[.86-k*.14,1-k*.13,.80-k*.21],[G,B,D,D,B],axis=Z,n=6)
                orb(x,.87-k*.12,G,6)
        sweep(curve((52,26,77),(51,22,78),(53,19,81),(56,17,82)),[1.68,1.4,1.28,.57],[B,G,D],n=8)


        Part('wing'+side,(17*s,60,114),'aion')
        for i in range(14):
            t=i/13
            # Dissimilar silhouettes. A continuous pinion opposite a fractured porcelain fan.
            if s==-1:
                x=53+68*sin(2.01*t)+6*sin(17*t)
                z=181-108*t**1.4
            else:
                x=81+50*sin(2.62*t)+10*cos(34*t)
                z=165-112*t+6*cos(t*8)
            y=68+14*cos(5*t)
            p=curve((17+7*t,60,114-29*t),(32+50*t,70-25*t,116-55*t),
                    (x-13,y,125-64*t),(x,y,z))
            broken=s==1 and (i%3!=0)
            mat=[B,G,Q,G] if broken else [D,B,D,L]
            if broken:
                p[-1]-=unit(p[-1]-p[-2])*rand.uniform(5,12)
            width=(4.5 if broken else 5.)+(i%3)*.75
            blade(p,width,mat,E if i%4==0 else G,n=18,depth=.53,rail=True)
            line=bez(p,24)
            for j in range(11,21,2):
                u=j/24.
                half=width*sin(pi*u)**.85*(1-.24*(u-.5))
                tangent=unit(line[j+1]-line[j-1])
                outer=np.cross(Y,tangent)*half*s
                base=line[j]-Y*(half*.53+.15)
                tip=line[j+1]-Y*(half*.23+.12)+outer*.53
                sweep([base,tip],[.10,.014],B if broken else G,n=3)
            if broken:
                # A scalloped negative space between the quill and the separate tip.
                t=unit(p[-1]-p[-2])
                shard(p[-1]+t*5.42,t*4.31,1.10,G)
                shard(p[-1]+t*10.34,t*.69,.25,S)
            if s==1 or i%4==0:
                q=bez(p,20)
                for j in range(3,8):
                    v=q[2*j]+V(s*rand.uniform(2,11),rand.uniform(-6,5),rand.uniform(-8,8))
                    shard(v,unit(q[2*j+1]-q[2*j-1])*rand.uniform(2,8),rand.uniform(.28,1.53),rand.choice([S,G,D,L]))
        if s==1:
            for i in range(38):
                a=(i/37.-.5)*1.79
                rad=96+6*sin(i*.78)+11*cos(i*2.17)
                d=V(cos(a),0,sin(a))
                t=unit(d+V(-.42*sin(a),0,.56*cos(a)))
                v=V(39,62+13*sin(i*1.3),103)+d*rad
                shard(v,t*(2.96+1.88*cos(i)),.43+.24*cos(i*2.4),[S,B,G,Q][i%4])
                shard(v+t*7.,t*.64,.29,G)
        for j in range(8):
            x=48+6*j
            blade(curve((17,59,115-3*j),(39,47+2*j,88-j*5),(60,57,99-9*j),(x,64,142-16*j)),
                  3.2,[D,B,D,L],S if j%4==0 else G,rail=True)
        for i in range(3):
            q=bez(curve((21,44,109-i*5),(74,43,68-i*10),(97,70,104-i*10),(118,71,150-i*7)),24)
            sweep(q,.16,G,n=3)
            for j in range(4,21,3):
                shard(q[j],Z*2.43,.47,S)
    Part('halo',(0,64,137),'aion')
    c=V(0,64,137)
    for r,w,mat in [(11,.16,G),(14,.4,B),(15,.24,E),(26,.46,G),(27.4,.23,S),(29,.11,G),(38,1.4,B),(39,.37,E),(42,.15,G),(44,.32,S)]:
        ring(c,r,w,mat,n=128)
    for i in range(96):
        a=tau*i/96; u=circ(a); v=circ(a+pi/2)
        spoke(c+u*33,u*(5.7 if i%4==0 else 2),v,.32,G if i%4 else S)
        if i%4==0:
            spoke(c+u*20,u*6,v,1.24,B)
            spoke(c+u*40,u*6,v,1.23,G)
            shard(c+u*40-Y,u*4,.47,E)
    Part('halo2',(0,68,137),'aion')
    c=V(0,68,137)
    for i in range(12):
        a=tau*i/12; u=circ(a)
        for r,w,mat in ((49,.22,G),(52,.45,S),(54,.16,B)):
            ring(c,r,w,mat,n=14,a=a+.04,b=a+tau/12-.04)
        star(c+52*u,4,E)
        for j in range(1,12):
            v=circ(a+j*tau/144)
            shard(c+51.8*v,v*1.88,.34,G)
def space():
    Part('rift',(0,76,94))
    p=[V(rand.uniform(-3.,3.),76,196*i/31-4) for i in range(32)]
    widths=[.03+9*sin(pi*i/31.) for i in range(32)]
    sweep(p,widths,V0,depth=.23)
    for s in (-1,1):
        q=[v+w*X*s for v,w in zip(p,widths)]
        sweep(q,.53,E)
        for j in range(2,31,2):
            v=q[j]
            branch=[v,v+V(5*s,-2,7),v+V(4*s,-3,11),v+V(s*rand.uniform(11,21),-5,22)]
            sweep(branch,[.51,.28,.26,.013],S,n=3)
    Part('seal')
    c=V(0,0,.10)
    for r,w,mat in [(1,.04,S),(3.5,.026,G),(4.2,.07,E),(7.1,.023,E),(9,.066,G),(10,.027,E),(14,.035,E),(14.45,.056,G),(16.86,.028,E),(17,.136,G),(17.46,.038,E),(18.7,.06,S)]:
        ring(c,r,w,mat,X,Y,n=144)
    for i in range(12):
        a=tau*i/12; u=circ(a,X,Y); v=circ(a+pi/2,X,Y)
        sweep([c+u*14.42,c+Z*.21+circ(a+pi*.666666,X,Y)*14.42],.032,E,Z)
        ring(c+u*10,2.12,.063,G,X,Y,n=30)
        ring(c+u*10,1.81,.023,E,X,Y,n=28)
        spoke(c+u*10,u*3.1,v,.41,E)
        spoke(c+u*10,v*1.6,u,.16,S)
        spoke(c+u*17,u*2.,v,.56,W)
        for j in range(6):
            a2=a+tau*(j+.5)/72; d=circ(a2,X,Y); t=circ(a2+pi/2,X,Y)
            # Rotated, hand-built star runes
            for cmd in [[(-.38,-.26),(.38,.22),(.06,.51)],[(0,-.73),(0,.75)],[(-.38,.16),(.36,-.27)]]:
                if cmd[0][1]==.16 and j%2:continue
                sweep([c+(15.57+y)*d+x*t*(-1 if j%3 else 1) for x,y in cmd],.05,E,Z,n=4)
        for j in range(16):
            v=circ(a+tau*j/192,X,Y)
            spoke(c+18.1*v,v*(.43 if j%2==0 else .21),np.cross(Z,v),.068,S)
    Part('sun')
    orb((0,0,0),1,V0,80)
    Part('disk')
    for i in range(31):
        a=rand.random()*tau
        r=.98+1.34*(i/30)**1.52
        w=.004+rand.random()*.022
        ring((0,0,.021*sin(i*5.)),r,w,W if i<5 else [G,E,S,B][i%4],X,Y,n=96,a=a,b=a+(tau if i<8 else rand.uniform(.7,tau)),depth=.44)
    Part('orbit')
    for r,w,mat in [(.963,.0018,E),(.989,.0054,G),(1,.0023,S)]:
        ring((0,0,0),r,w,mat,X,Y,n=168)
    for i in range(96):
        a=tau*i/96; u=circ(a,X,Y); v=circ(a+pi/2,X,Y)
        spoke(u*.977,u*(.054 if i%8==0 else .011),v,.004,S if i%4 else E)
        if i%8==0:
            ring(.989*u,.039,.0024,G,X,Y,n=16)
            orb(.99*u,.014,E,n=6)
    Part('moon')
    orb((0,0,0),1,[D,L,L,B],10)
    ring((0,0,0),1.18,.079,E,X,Y,n=16)
    Part('rock')
    rows=[]
    for z,w in [(-.86,.28),(-.28,.93),(.54,.75),(.89,.39)]:
        rows.append([V(w*cos(a)*rand.uniform(.52,1.24),w*sin(a)*rand.uniform(.7,1.26),z+rand.uniform(-.18,.16)) for a in np.arange(7)*tau/7])
    skin(rows,[L,T,T,D,T,L,T],caps=True)
    sweep([rows[1][0],rows[1][1],rows[2][1],rows[2][2],rows[3][2]],.037,G,n=3)
    Part('wave')
    for i in range(8):
        ring((0,0,0),1,.001,S,circ(i*pi/8,X,Y),Z,n=72)
    for z in np.arange(-.8,.81,.2):
        ring((0,0,z),sqrt(1-z*z),.0013,S,X,Y,n=72)
    Part('shock')
    for i in range(12):
        a=rand.random()*tau
        ring((0,0,.001*i),1-.007*i,.003 if i<4 else .0015,W if i<2 else E,X,Y,n=128,a=a,b=a+(tau if i<4 else rand.uniform(1,4)))
    Part('point')
    orb((0,0,0),1,W,16)
    star((0,0,0),4,W)
    star((0,0,0),3,E,Z)
def export():
    with open(ASSETS/'temple.bin','wb') as fh:
        fh.write(struct.pack('<i',len(parts)))
        for o in parts.values():
            f=np.array([[face[0],face[k],face[k+1]] for face in o.F for k in range(1,len(face)-1)])
            cols=np.array([pal[v][1:] for face,v in zip(o.F,o.M) for _ in range(1,len(face)-1)])
            pos=A(o.P)[f]
            norm=np.cross(pos[:,1]-pos[:,0],pos[:,2]-pos[:,0])
            lengths=np.linalg.norm(norm,axis=1)
            live=lengths>1e-10
            norm/=np.maximum(lengths,1e-10)[:,None]
            attr=np.column_stack((norm,cols))
            buf=np.concatenate([pos,np.repeat(attr[:,None,:],3,axis=1)],axis=2)[live].astype('<f4')
            parent=-1 if not o.parent else list(parts).index(o.parent)
            fh.write(struct.pack('<32si3fi',o.name.encode(),parent,*o.pivot,len(buf)*3))
            fh.write(buf.tobytes())
            print(o.name, len(buf))
artisan()
space()
if '--skip-bin' not in sys.argv:
    export()


if '--mesh-only' in sys.argv:
    sys.exit(0)
try:
    import bpy
except ImportError:
    print("Binary meshes exported. Run forge.py in Blender to author the animated .blend.")
    sys.exit(0)
from mathutils import Vector
bpy.ops.wm.read_factory_settings(use_empty=True)
sc=bpy.context.scene
sc.name='PRE-GENESIS • Sequence'
sc.render.resolution_x=1920
sc.render.resolution_y=1080
sc.render.resolution_percentage=100
sc.render.fps=30
sc.frame_start=1
sc.frame_end=450
sc.render.engine='CYCLES'
sc.cycles.samples=24
sc.cycles.use_denoising=True
sc.cycles.max_bounces=3
sc.cycles.diffuse_bounces=1
sc.cycles.glossy_bounces=1
sc.view_settings.view_transform='AgX'
sc.view_settings.look='AgX - Medium High Contrast'
sc.world=bpy.data.worlds.new('Midnight')
sc.world.use_nodes=True
sc.world.node_tree.nodes.get("Background").inputs[0].default_value=(.056,.06,.076,1)
atlas=None
if (ASSETS/'firmament.png').is_file():
    atlas=bpy.data.images.load(str(ASSETS/'firmament.png'))
    atlas.colorspace_settings.name='Non-Color'
    atlas.pack()
def mood():
    # Environment shading stays separate from the camera-facing, faint nebula.
    nodes=sc.world.node_tree.nodes
    connect=sc.world.node_tree.links.new
    def node(t,x,y):
        n=nodes.new('ShaderNode'+t);n.location=(x,y);return n
    def mathop(t,x,y):
        n=node('Math',x,y);n.operation=t;return n
    def gradient(value,x,y,a,b,left,right):
        n=node('ValToRGB',x,y)
        connect(value,n.inputs[0])
        for i,(pos,tint) in enumerate(((a,left),(b,right))):
            n.color_ramp.elements[i].position=pos
            n.color_ramp.elements[i].color=(*tint,1)
        return n.outputs[0]
    coord=node('TexCoord',-1620,-100)
    sky=node('TexEnvironment',-1370,200)
    sky.image=atlas
    connect(coord.outputs['Normal'],sky.inputs[0])
    split=node('SeparateColor',-1080,200)
    connect(sky.outputs[0],split.inputs[0])
    gas=gradient(split.outputs[0],-840,260,.1,.95,(.001,.0016,.0035),(.026,.027,.038))
    v=node('VectorMath',-1310,-220);v.operation='DISTANCE'
    v.inputs[1].default_value=(.5,.55,0)
    connect(coord.outputs['Window'],v.inputs[0])
    veil=gradient(v.outputs[1],-1010,-90,.0,.65,(.13,.085,.038),(.0001,.0001,.0005))
    dust=node('TexVoronoi',-1320,-550)
    dust.inputs['Scale'].default_value=93
    connect(coord.outputs['Normal'],dust.inputs[0])
    twinkle=mathop('SUBTRACT',-990,-470);twinkle.use_clamp=True
    twinkle.inputs[0].default_value=.053
    connect(dust.outputs[0],twinkle.inputs[1])
    amp=mathop('MULTIPLY',-760,-450);amp.inputs[1].default_value=16
    connect(twinkle.outputs[0],amp.inputs[0])
    mix=node('MixRGB',-510,180);mix.blend_type='ADD';mix.inputs[0].default_value=1
    connect(gas,mix.inputs[1]); connect(veil,mix.inputs[2])
    add=node('MixRGB',-230,180);add.blend_type='ADD';add.inputs[0].default_value=1
    connect(mix.outputs[0],add.inputs[1]);connect(amp.outputs[0],add.inputs[2])
    select=node('MixRGB',50,240)
    select.inputs[1].default_value=(.056,.06,.076,1)
    path=node('LightPath',-230,640)
    connect(path.outputs[0],select.inputs[0]);connect(add.outputs[0],select.inputs[2])
    bg=nodes.get('Background')
    bg.location=(310,240);nodes.get('World Output').location=(530,240)
    connect(select.outputs[0],bg.inputs[0])
if atlas:
    mood()
sc.use_nodes=True
tree=sc.node_tree
tree.nodes.clear()
view=tree.nodes.new('CompositorNodeRLayers')
out=tree.nodes.new('CompositorNodeComposite')
glare=tree.nodes.new('CompositorNodeGlare')
glare.glare_type='FOG_GLOW'
glare.quality='HIGH'
if 'Size' in glare.inputs:
    glare.inputs['Size'].default_value=.43
    glare.inputs['Strength'].default_value=.52
else:
    glare.size=7
view.location=(-360,0)
out.location=(300,0)
tree.links.new(view.outputs['Image'],glare.inputs['Image'])
tree.links.new(glare.outputs['Image'],out.inputs[0])
collections=[]
for name in ['01   •   Aion   /   Faceless Sovereign','02   •   Meridian   /   Aureoles','03   •   Syzygy   /   Black sun','04   •   Genesis   /   Ground and shock','05   •   Celestial scatter','06   •   Light rig and cameras']:
    col=bpy.data.collections.new(name)
    sc.collection.children.link(col)
    collections.append(col)
mats=[]
for j,(name,r,g,b,e) in enumerate(pal):
    mat=bpy.data.materials.new(name)
    mat.use_nodes=True
    mat.diffuse_color=(r,g,b,1)
    mat['genesis_emission']=e
    sh=mat.node_tree.nodes.get('Principled BSDF')
    sh.inputs['Base Color'].default_value=(r,g,b,1)
    sh.inputs['Emission Color'].default_value=(r,g,b,1)
    sh.inputs['Emission Strength'].default_value=e*1.67
    sh.inputs['Metallic'].default_value=0 if j in [V0,Q,T] else .65
    sh.inputs['Roughness'].default_value=.36
    if j==V0:
        sh.inputs['Specular IOR Level'].default_value=0
    if j in [D,L,G,B,Q,T]:
        # Generated object coordinates keep the etched surface attached to the mesh.
        tex=mat.node_tree.nodes.new('ShaderNodeTexNoise')
        tex.inputs['Scale'].default_value=128
        tex.inputs['Detail'].default_value=3
        bump=mat.node_tree.nodes.new('ShaderNodeBump')
        bump.inputs['Strength'].default_value=.21
        bump.inputs['Distance'].default_value=.062
        tex.location=(-710,20); bump.location=(-411,100)
        mat.node_tree.links.new(tex.outputs['Fac'],bump.inputs['Height'])
        mat.node_tree.links.new(bump.outputs['Normal'],sh.inputs['Normal'])
    mats.append(mat)
objs={}
for name,o in parts.items():
    mesh=bpy.data.meshes.new(name)
    mesh.from_pydata((A(o.P)-o.pivot).tolist(),[],o.F)
    for mat in mats:mesh.materials.append(mat)
    mesh.polygons.foreach_set('material_index',np.array(o.M,dtype=np.int32))
    mesh.update()
    obj=bpy.data.objects.new(name,mesh)
    col=1 if name in ('halo','halo2','rift') else 2 if name in ('orbit','moon','sun','disk') else 3 if name in ('seal','wave','shock','point','rock') else 0
    collections[col].objects.link(obj)
    if o.parent:
        obj.parent=objs[o.parent]
        obj.location=o.pivot-parts[o.parent].pivot
    else:
        obj.location=o.pivot
    obj['genesis_id']=name
    obj['genesis_order']=len(objs)
    obj['genesis_bind']=o.pivot.tolist()
    objs[name]=obj
def aim(obj,pos,target):
    obj.location=pos
    obj.rotation_euler=(Vector(target)-Vector(pos)).to_track_quat('-Z','Y').to_euler()
def camera(name,pos,target,lens):
    data=bpy.data.cameras.new(name)
    data.lens=lens; data.clip_end=1600
    obj=bpy.data.objects.new(name,data); collections[-1].objects.link(obj)
    aim(obj,pos,target)
    return obj
wide=camera('CAM   /   Convergence',(10,-315,57),(0,46,92),33)
study=camera('CAM   /   Heraldry',(-28,-277,56),(0,53,94),33)
detail=camera('CAM   /   Crown',(64,-96,92),(0,51,120),49)
sealcam=camera('CAM   /   Rite',(10,-38,26),(0,0,0),28)
for i,(p,col,power,size) in enumerate([
    ((-90,-95,201),(1.,.83,.62),690000,116),
    ((135,-30,88),(.68,.75,1.),370000,103),
    ((-5,116,157),(1.,.72,.38),1200000,78),
    ((0,-25,35),(1.,.87,.72),80000,46)]):
    lamp=bpy.data.lights.new('Softbox %02d'%i,'AREA')
    lamp.energy=power;lamp.shape='DISK';lamp.size=size;lamp.color=col
    box=bpy.data.objects.new(lamp.name,lamp);collections[-1].objects.link(box)
    aim(box,p,(0,47,85))
sc.camera=study
if '--study' in sys.argv:
    for j in [2,3,4]:collections[j].hide_render=True
    sc.cycles.samples=6;sc.render.resolution_percentage=64
    sc.render.filepath=str(Path.cwd()/'work'/'atelier'/'first.png')
    bpy.ops.render.render(write_still=True)
    sys.exit(0)



# Editable motion. The binary contains the bind pose, not a baked copy of Blender's actions.
def key(obj,t,at=None,rot=None,scale=None):
    frame=max(1,round(30*t)+1)
    for prop,value in [('location',at),('rotation_euler',rot),('scale',scale)]:
        if value is None:continue
        if prop=='scale' and np.isscalar(value):value=(value,)*3
        setattr(obj,prop,value)
        obj.keyframe_insert(data_path=prop,frame=frame)
def dup(base,name,col=4):
    obj=bpy.data.objects.new(name,objs[base].data)
    collections[col].objects.link(obj)
    return obj
def ease(a,b,t):
    x=min(1.,max(0.,(t-a)/(b-a)))
    return x*x*(3-2*x)
def mix(a,b,t):return (1-t)*A(a)+t*A(b)
def tumble(t):
    return ease(8,9.27,t)
def spin(v,rx,ry,rz):
    from mathutils import Euler
    return A(Euler((rx,ry,rz)).to_matrix() @ Vector(v))
def animate():
    focus=V(0,-.9,7.)
    sun=V(0,-16,88.)
    for t in [0,2,2.3,2.6,3,3.8,4.5,5,5.7,6.4,7.8,8,8.4,8.9,9.27,9.3,10,10.33,10.8,11.4,12.1,13,13.75,14.35,14.75,15]:
        down=tumble(t)-ease(10.04,10.91,t)
        intro=ease(2.44,4.81,t)
        exit=ease(12.1,14.75,t)
        x=(1-down)*intro*(1-ease(14.22,14.75,t))
        centre=mix((0,53+23*(1-intro),91+13*exit-4*(1-intro)),focus,down)
        key(objs['aion'],t,centre,(.06*(1-intro),0,0),V(x*(.19+.81*intro),x,(intro**.28)*(1-down)*(1-ease(14.22,14.75,t))))
        key(objs['head'],t,rot=(.32-.27*ease(3.2,7.85,t)+.24*down+.12*exit,0,.071*sin(t*.8)))
        opening=ease(5.2,7.97,t)-ease(8.2,9.3,t)+.52*(ease(10,11,t)-ease(12,14,t))
        for side,f in (('L',1),('R',-1)):
            key(objs['arm'+side],t,rot=(.06*down,f*(.47*opening-.21*(1-intro)-.23*exit),-f*.08*down))
            key(objs['fore'+side],t,rot=(.15*down,.23*f*opening,f*.11*opening))
            key(objs['hand'+side],t,rot=(.05,-.36*f*opening+.12*f*down,-f*.15*opening))
            key(objs['wing'+side],t,rot=(0,f*(-.31*(1-intro)+.12*opening+.19*exit),f*.38*(1-intro)))
        for name,speed in [('halo',.134),('halo2',-.105)]:
            key(objs[name],t,rot=(0,t*speed,0),scale=ease(2.92,4.93,t)*(1-ease(12.52,14.4,t)))
        w=(ease(2,3,t)-ease(4.3,6.18,t))+.39*(ease(10,11.6,t)-ease(12.6,14.11,t))
        key(objs['rift'],t,scale=(w,w,sqrt(w)))
    for t in [0,.15,.8,1.41,2,3.7,5.1,7,8,8.9,9.27,10,10.32,11,12,13,14.5,15]:
        key(objs['seal'],t,rot=(0,0,t*.19),scale=(ease(.1,1.92,t)-ease(8.05,9.27,t))+1.56*(ease(10,10.81,t)-ease(12.35,14.93,t)))
    for t in [0,5,5.45,6,6.6,7,7.55,8,8.45,8.8,9.1,9.27,10,10.7,12,13.8]:
        v=ease(5,6.75,t)*(1-tumble(t))
        p=mix(sun,focus,tumble(t))
        key(objs['sun'],t,p,scale=26*v)
        key(objs['disk'],t,p,(.19+.18*sin(2*t),-.25*(1-ease(6.15,7.83,t)),t*.97),26*v)
    for i,r in enumerate([48,62,79,96,105]):
        band=objs['orbit'] if i==0 else dup('orbit','Meridian %02d'%i,2)
        satellites=[objs['moon'] if i==j==0 else dup('moon','Satellite %02d.%02d'%(i+1,j+1)) for j in range(8)]
        for f in [1]+list(range(151,280,4))+[279,280,301,321,344,369,396,422]:
            t=(f-1)/30
            q=ease(6.26,7.96,t)
            intro=ease(5+.12*i,6.45+.12*i,t)
            v=intro*(1-tumble(t))
            echo=.79*(ease(10,11.05,t)-ease(11.81+i*.18,13.36+i*.12,t))
            shutter=ease(10,10.83,t)
            p=mix(sun,focus,tumble(t)-shutter)
            rot=(.18+(.82*cos(i*1.54+.1*t))*(1-q),.92*sin(i*1.45)*(1-q),(.38+.09*i)*t*(-1)**i)
            key(band,t,p,rot,r*(v+echo))
            for j,moon in enumerate(satellites):
                off=spin(circ(tau*j/8,X,Y)*r*v,*rot)
                key(moon,t,p+off,(.2+.12*i,t*.61,j*tau/8),v*(1.08+.54*cos(j*3.21+i)))
    for i in range(53):
        stone=objs['rock'] if i==0 else dup('rock','Quarry %02d'%i)
        angle=i*2.39996
        distance=rand.uniform(6,30)
        base=circ(angle,X,Y)*distance
        high=rand.uniform(4,24); speed=rand.uniform(.17,.51)
        sz=rand.uniform(.18,1.32)
        for t in [0,.4,1.4,2.5,4.3,5.6,7.2,8,8.48,8.78,9.22,9.3]:
            rise=ease(.26+.13*(i%7),4.12+.31*(i%7),t)
            p=mix(base+Z*(-.3+rise*high+.46*sin(2*t+i)),focus,ease(8,9.25,t))
            key(stone,t,p,(t*speed,i*.7,t*.51),sz*ease(.16,1.68,t)*(1-ease(8.74,9.25,t)))
    for t,v in [(0,0),(8,0),(8.81,1.92),(9.3,.138),(10,.138),(10.11,5.21),(10.4,1.1),(11,0)]:
        key(objs['point'],t,focus,scale=v)
    for t,r in [(0,0),(10,0),(10.17,42),(10.57,121),(11.1,166),(11.93,205)]:
        key(objs['wave'],t,focus,scale=r)
        key(objs['shock'],t,V(0,0,.17),scale=r*.987)
    for n in ['wave','shock']:
        obj=objs[n]
        for t,v in [(0,False),(11.93,False),(11.97,True)]:
            obj.hide_render=v
            obj.keyframe_insert(data_path='hide_render',frame=round(t*30)+1)
            obj.hide_viewport=v
            obj.keyframe_insert(data_path='hide_viewport',frame=round(t*30)+1)
    # A separate glint layer follows the breakup of the breastplate and the pinions.
    for i in range(132):
        frag=dup('rock','Ember %03d'%i)
        for slot in frag.material_slots:
            slot.link='OBJECT'
            slot.material=mats[G if i%3 else E]
        p=V(rand.uniform(-1,1),rand.uniform(36,66),rand.uniform(16,154))
        p[0]*=25 if p[2]<82 else 108
        v=V(p[0]*.24,rand.uniform(-26,22),rand.uniform(13,42))
        start=12.01+rand.uniform(0,1.55)
        a=rand.uniform(.22,1.62)
        for t,u,w in [(0,0,0),(start,0,0),(start+.17,.09,1),(start+.82,.62,.54),(start+1.32,1,0)]:
            key(frag,t,p+v*u,(u,i*1.3,u*3),V(.48,.73,2.18)*a*w)

def dissolve():
    # Noise is evaluated in world space so the breakup crosses the different armour panels.
    for mat in mats:
        tree=mat.node_tree;nodes=tree.nodes;bind=tree.links.new
        geometry=nodes.new('ShaderNodeNewGeometry');geometry.location=(-680,740)
        noise=nodes.new('ShaderNodeTexNoise');noise.location=(-450,740)
        noise.inputs['Scale'].default_value=.091
        noise.inputs['Detail'].default_value=2
        bind(geometry.outputs['Position'],noise.inputs[0])
        cmp=nodes.new('ShaderNodeMath');cmp.operation='LESS_THAN';cmp.location=(-145,690)
        bind(noise.outputs['Fac'],cmp.inputs[0])
        for t,v in [(0,-.1),(12,-.1),(12.53,.32),(13.62,.53),(14.46,.82),(14.75,1.1)]:
            cmp.inputs[1].default_value=v
            cmp.inputs[1].keyframe_insert(data_path='default_value',frame=round(t*30)+1)
        trans=nodes.new('ShaderNodeBsdfTransparent');trans.location=(120,360)
        mix=nodes.new('ShaderNodeMixShader');mix.location=(470,330)
        bind(cmp.outputs[0],mix.inputs[0])
        bind(nodes.get('Principled BSDF').outputs[0],mix.inputs[1])
        bind(trans.outputs[0],mix.inputs[2])
        out=nodes.get('Material Output');out.location=(721,330)
        bind(mix.outputs[0],out.inputs[0])
def sequence():
    for frame,name in [(1,'I  •  Silence'),(61,'II  •  Arrival'),(151,'III  •  Syzygy'),(241,'IV  •  Compression'),
                       (280,'HOLD  •  21 frames'),(301,'V  •  Genesis'),(361,'VI  •  Return')]:
        sc.timeline_markers.new(name,frame=frame)
    for t,pos,target,lens in [
        (0,(5,-28,15),(0,0,1),32),
        (1.75,(11,-48,23),(0,0,1),32),
        (2.6,(24,-125,19),(0,44,66),29),
        (4.6,(-28,-289,56),(0,53,94),33),
        (5.02,(-38,-292,57),(0,53,94),33),
        (6.56,(-91,-297,57),(0,37,96),32),
        (7.94,(-75,-298,54),(0,36,95),31),
        (8.54,(-49,-204,24),(0,28,63),29),
        (9.30,(-1,-8.9,6.5),(0,-.9,7),37),
        (10.,(-1,-8.9,6.5),(0,-.9,7),37),
        (10.39,(-41,-178,32),(0,21,51),27),
        (11.27,(-58,-366,103),(0,40,82),30),
        (12.1,(-36,-331,69),(0,37,92),33),
        (13.7,(-10,-289,51),(0,42,97),33),
        (15,(8,-281,44),(0,39,95),33)]:
        aim(wide,pos,target)
        key(wide,t,pos,wide.rotation_euler[:])
        wide.data.lens=lens
        wide.data.keyframe_insert(data_path='lens',frame=round(t*30)+1)
    sc.camera=wide
    sc.frame_set(141)
    sc.render.filepath='//frames/Pre_Genesis_'
    sc.render.image_settings.file_format='PNG'
    for scr in bpy.data.screens:
        for area in scr.areas:
            if area.type!='VIEW_3D':continue
            sp=area.spaces.active
            sp.clip_end=1800
            sp.overlay.show_overlays=False
            sp.region_3d.view_perspective='CAMERA'
            sp.region_3d.view_camera_zoom=3
            sp.region_3d.view_distance=346
            sp.region_3d.view_location=(0,53,91)
            sp.shading.color_type='MATERIAL'
            sp.shading.show_cavity=True
            sp.shading.cavity_type='WORLD'
    for ob in sc.objects:ob.select_set(False)
    bpy.context.view_layer.objects.active=objs['aion']
    sc['runtime']='The Java renderer articulates the same bind-pose meshes. Blender actions, lighting and cameras are a separate production study.'
    doc=bpy.data.texts.new('README • 창세 이전')
    doc.write("""GENESIS    /    창세 이전
Aion    •    1 Blender unit = 1 block    •    30 fps    •    1–450
기본 카메라 Convergence는 15초 시퀀스용입니다. Heraldry, Crown, Rite로 형태와 정면 세부를 확인할 수 있습니다.
객체 aion의 자식으로 양팔·팔꿈치·손목·경추·날개와 광륜을 배치했습니다.
모든 파트의 원점은 런타임 관절 중심과 일치합니다. 메쉬와 기본 좌표를 다시 만들려면 forge.py를 사용합니다.
이 파일은 제작용 스튜디오입니다. 게임의 캐릭터·지형·실시간 후처리·타격 판정·음향은 모드에 포함됩니다.
편집 모드로 파트의 정점을 수정한 뒤 export_temple.py를 실행해 게임용 바이너리를 다시 생성할 수 있습니다.
메시는 블렌더 로컬 좌표를 사용하고 관절 중심은 사용자 정의 속성 genesis_bind에서 읽습니다.
""")
    for name in ['export_temple.py','forge.py','firmament.py']:
        if (HOME/name).is_file():
            src=bpy.data.texts.new(name)
            src.write((HOME/name).read_text(encoding='utf-8-sig'))
animate()
dissolve()
sequence()
bpy.context.preferences.filepaths.save_version=0
if '--preview' in sys.argv:
    sc.cycles.samples=4
    sc.render.resolution_percentage=46
    for f in [51,141,209,280,326,402]:
        sc.frame_set(f)
        sc.render.filepath=str(Path.cwd()/'work'/'atelier'/('study_%03d.png'%f))
        bpy.ops.render.render(write_still=True)
else:
    bpy.ops.wm.save_as_mainfile(filepath=str(HOME/'Aion.blend'),compress=True)
    if '--beauty' in sys.argv:
        sc.frame_set(141)
        sc.camera=study
        objs['rift'].hide_render=True
        for j in (2,3,4):collections[j].hide_render=True
        sc.render.resolution_x=2560
        sc.render.resolution_y=1536
        sc.cycles.samples=24
        sc.render.filepath=str(HOME/'Aion.png')
        bpy.ops.render.render(write_still=True)

