"""GENESIS  /  Aion, keeper of the meridian.
Run in Blender's Python environment, or in a Python with bpy + numpy.
All ornaments and motion are generated locally, with deterministic seeds.
"""
from pathlib import Path
from math import *
import random, sys, struct, os
import numpy as np

HOME = Path(__file__).resolve().parent
sys.path.insert(0,str(HOME))
from motion import DIGITS,RATIO,SHOULDER,ELBOW,WRIST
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


def spline(k,u):
    """Catmull-Rom through evenly spaced rows."""
    k=A(k);n=len(k)-1
    x=np.clip(A(u)*n,0,n-1e-9);i=x.astype(int);f=(x-i)[:,None]
    a,b,c,d=(k[np.clip(i+j,0,n)] for j in (-1,0,1,2))
    return b+.5*f*(c-a+f*(2*a-5*b+4*c-d+f*(3*(b-c)+d-a)))
def bevel(n,e=.06):
    """0..1 with a narrow strip at both ends, where a plate turns down into its rolled edge."""
    return np.concatenate(([0.,e],np.linspace(e,1-e,n+1)[1:-1],[1-e,1.]))
def tube(p,w,mat,n=5,closed=False,flat=1.):
    """Round wire or horn along p. Its section is carried along without twisting."""
    p=A(p);N=len(p);w=np.broadcast_to(np.asarray(w,float),N)
    if closed:t=np.roll(p,-1,0)-np.roll(p,1,0)
    else:t=np.gradient(p,axis=0)
    t/=np.maximum(np.linalg.norm(t,axis=1),1e-9)[:,None]
    h=np.cross(t[0],Y)
    if np.linalg.norm(h)<.2:h=np.cross(t[0],X)
    h=unit(h);H=[]
    for q in t:
        h=unit(h-q*(h@q));H.append(h)
    turn=0.
    if closed:
        end=unit(h-t[0]*(h@t[0]));turn=atan2(np.dot(np.cross(end,H[0]),t[0]),end@H[0])
    rows=[]
    for i in range(N+(1 if closed else 0)):
        k=i%N;q=t[k];a=turn*i/N if closed else 0.
        side=H[k] if i<N else unit(h-t[0]*(h@t[0]))
        up=np.cross(q,side)
        side,up=cos(a)*side+sin(a)*up,cos(a)*up-sin(a)*side
        rows.append([p[k]+w[k]*(cos(b)*side+flat*sin(b)*up) for b in np.arange(n)*tau/n])
    if closed:rows[-1]=rows[0]
    skin(rows,mat)
def shell(c,prof,mid,mat,nu=5,nv=8,rim=None,w=.2,boss=.3,chev=0.,keel=0.,thick=.45,sharp=1.6,lace=None):
    """An armour plate bent round a limb along z. prof: rows of z, radius x, radius y, half angle.
    boss lifts the field above its border, keel folds a ridge, chev draws the middle towards the hand."""
    ramp=lambda x:np.clip(np.minimum(x,1-x)/.06,0,1)
    us,vs=bevel(nu),bevel(nv)
    grid=[]
    for (z,a,b,h),f in zip(spline(prof,us),ramp(us)):
        row=[]
        for q,k in zip(vs,ramp(vs)):
            v=2*q-1;th=mid+h*v
            up=thick+boss*min(f,k)+keel*max(0.,1-abs(v)*2.3)*min(1,f+.35)
            row.append(V(c[0]+(a+up)*cos(th),c[1]+(b+up)*sin(th),z-chev*(1-abs(v)**sharp)))
        grid.append(row)
    grid=A(grid);skin(grid,mat,loop=False)
    edge=np.concatenate((grid[0,:-1],grid[:-1,-1],grid[-1,:0:-1],grid[:0:-1,0]))
    axis=A([(c[0],c[1],q[2]) for q in edge]);inner=edge+(axis-edge)*.16
    skin([np.vstack((edge,edge[:1])),np.vstack((inner,inner[:1]))],D,loop=False)
    if rim is not None:tube(edge,w,rim,5,True)
    if lace is not None:
        # An engraved line a little inside the border.
        k=2 if nu>4 else 1
        for col in (k,len(vs)-1-k):tube(grid[1:-1,col],w*.42,lace,3)
    return grid
def slab(rows,mat,n=20,e=.72):
    """Closed form with softened box sections: x y z rx ry."""
    skin([[V(x+a*np.sign(cos(q))*abs(cos(q))**e,y+b*np.sign(sin(q))*abs(sin(q))**e,z) for q in np.arange(n)*tau/n] for x,y,z,a,b in rows],mat,caps=True)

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

# Sculpted surfaces. Every leaf has a folded midrib, a turned-back edge, and
# a narrow bevel so the highlight survives changes in angle and distance.
IVORY,ENAMEL,ELECTRUM,INK,GLASS=range(10,15)
pal.extend([
 ('Ivory  /  fired nacre',.94,.897,.775,.36),
 ('Night enamel',.015,.023,.047,.015),
 ('Electrum  /  brushed',.973,.647,.248,.46),
 ('Cobalt black',.004,.007,.015,.0),
 ('Radiant alabaster',1.,.931,.745,1.48)])
def select_part(name):
    global m
    m=parts[name]
def rib(ctrl,width,faces,*,n=13,h=.26,edge=G,spine=0,bias=.86,curve=.0,offset=.0,barbs=0):
    # A convex shell with its own transverse camber and three bevel radii.
    # Most quills are 100-200 blocks away, so the inlay is a real break in the surface.
    line=bez(ctrl,n)
    vs=np.linspace(0.,1.,n+1)
    tangent=np.gradient(line,axis=0)
    side=np.cross(Y,tangent)
    side/=np.maximum(.0001,np.linalg.norm(side,axis=1)[:,None])
    norm=np.cross(tangent,side)
    norm/=np.maximum(.0001,np.linalg.norm(norm,axis=1)[:,None])
    span=width*(.004+np.maximum(np.sin(vs*pi),0.)**bias*(1+offset*(.5-vs)))
    def point(q,z):
        return line+span[:,None]*(side*q+norm*(curve*q*q-z*h))
    grid=np.stack((point(-1,0),point(-.92,.21),point(-.17,.85),point(.0,1.14),
                   point(.10,.83),point(.88,.22),point(1,0),point(.12,-.48)),axis=1)
    skin(grid,faces)
    if edge is not None:
        lo=1 if edge==S else 0
        sweep(grid[lo:,0],.017+span[lo:]*.040,edge,n=3)
    if spine:
        sweep(grid[1:-1,3]-.02*Y,.015+span[1:-1]*.029,spine,n=3)
    if barbs:
        for i in range(n//3,n-2,barbs):
            for j in (1,5):
                p=grid[i,3]-.06*Y
                v=grid[i+2,j]-.065*Y
                sweep((p,(.58*p+.42*v)-.056*Y,v),(.096,.08,.01),G,n=3)
    return grid

def scroll(ctrl,w=.105,mat=S,n=20):
    q=bez(ctrl,n)
    sweep(q,.014+w*np.sin(np.pi*np.linspace(0,1,n+1))**.54,mat,n=3)
    return q

def regent():
    # A reliquary for the eclipse. The void is unlit; the rim is a graduated,
    # independently moving astronomical instrument, set into the mask.
    select_part('visor')
    c=V(0,38.32,134.0)
    orb(c+Y*1.54,(7.34,2.88,11.40),V0,32)
    for r,w,d,mat in [(6.95,.18,.82,B),(6.5,.107,.39,G),(5.96,.078,.26,E),
                      (4.97,.24,.14,B),(4.68,.085,.11,S),(3.73,.13,.01,W),(3.32,.044,-.08,E)]:
        ring(c-Y*(1.64-d),r,w,mat,n=80)
    for i in range(48):
        a=tau*i/48
        d,h=circ(a),circ(a+pi*.5)
        spoke(c-Y*1.72+d*5.46,d*(.54 if i%4==0 else .256),h,.14 if i%4==0 else .065,GLASS if i%4==0 else G)
        if i%4==0:
            ring(c-Y*1.56+d*6.56,.287,.069,E,n=9)
            spoke(c-Y*1.6+d*7.18,d*(1.84 if i%12==0 else .63),h,.205,IVORY)
    # A black occluder leaves one very thin, off-centre crescent. The upper left
    # carries the last contact of the eclipse. No eyes, mouth or human features.
    orb(c-Y*1.92,(3.56,1.61,3.56),V0,40)
    for j in range(4):
        a=1.99+tau*j/4.
        q=[c-2.22*Y+circ(a-1.281*u)*(3.56+1.26*u*u) for u in np.linspace(0,1,22)]
        sweep(q,np.linspace(.23,.019,22),E if j else W,n=4)
    for j in range(32):
        a=tau*j/32.
        u=circ(a);v=circ(a+pi*.5)
        spoke(c-2.36*Y+u*4.3,u*(.47+.20*sin(j*5.)),v-u*.5,.089,GLASS if j%3 else G)
    knot=c-Y*2.27+circ(1.98)*3.69
    orb(knot,.53,W,10)
    shard(knot,Z*1.66,.22,W)
    shard(knot,X*3.03,.12,GLASS)
    # Long prongs are curved in both Y and Z. Leave the portal between them completely empty.
    select_part('head')
    for s in (-1,1):
        def path(*pts):return [V(s*x,y,z) for x,y,z in pts]
        front=[ELECTRUM,ENAMEL,B,ELECTRUM,G,D,G,D]
        pearl=[S,IVORY,G,S,IVORY,Q,ELECTRUM,B]
        rib(path((.04,39,118),(10.2,35.1,128),(8.5,39.2,144),(13.9,50,165)),2.32,front,n=20,h=.54,edge=S,spine=E,barbs=3)
        rib(path((.6,40.1,120),(11.3,37.1,129),(10.,41,137),(9.4,42,147)),1.63,pearl,n=14,h=.24,edge=G)
        rib(path((5.2,43.4,128),(14.5,43.1,132),(21.7,49.1,148),(22.8,58.5,163)),2.66,front,n=19,h=.53,edge=S,spine=G,barbs=3)
        rib(path((9.5,44,132),(16,43,139),(14,47,151),(18.7,55,157.8)),1.30,pearl,n=13,h=.53,edge=G)
        # Split diadem with leaf-like gold channels frames a narrow arc of the night sky.
        rib(path((0,38.22,141.),(2.1,36,147),(8,38.9,149),(6.68,48,171.5)),1.98,pearl,n=18,h=.5,edge=G,spine=G)
        rib(path((0,39.4,144.),(4.5,36.9,156),(3.0,45,157),(0,49.0,173.6)),1.31,front,n=18,h=.56,edge=S)
        rib(path((.25,39,118),(3,38,120),(4.5,37,123),(5.5,37,127)),1.34,front,n=13,h=.6,spine=E)
        for j in range(3):
            # Pendant drops at three different lengths echo the asymmetry of the pinions.
            x=10.8+2.75*j
            p=bez(path((x-3,44,138+j*4),(x+1.73,40,128+j*5),(x+.32,37.,118+j*3)),20)
            sweep(p,.081 if j else .13,ELECTRUM,n=4)
            for i in (3,7,15):
                orb(p[i],.31,IVORY if i==7 else G,6)
            shard(p[-1],Z*(2.4+.43*j),.50,IVORY)
            shard(p[-1]-Z*(3.5+.43*j),Z*.81,.23,E)
        for i in range(2):
            scroll(path((5.1,38.,142+i),(8.+i,31.,154),(13.6,41.,144.),(18+i*6,44.,160+i*2)),.153,S)
        # An arched chain under each temple. The profile changes as the head nods.
        for j in range(2):
            q=scroll(path((9.,38.,135.),(9.5,36.,116.-6*j),(22.,43,131-j*3),(19.,48.,145)),.100, G if j else S,22)
            for e in range(4,20,4):shard(q[e],Z*(.6+.14*j),.22,E)
    shard((0,37,150),Z*5.66,.90,ELECTRUM)
    ring((0,37,150),2.48,.175,ELECTRUM,n=40)
    star((0,36.8,150),2.76,S)
    # Paired moving visor leaves. Pivots lie at the top hinge of the mask.
    for s,side in ((-1,'L'),(1,'R')):
        Part('lancet'+side,(0,37.7,145),'head')
        def path(*pts):return [V(s*x,y,z) for x,y,z in pts]
        # The enamel covers the bright meridian until the gaze is raised.
        row=[]
        for k in range(19):
            u=k/18;v=sin(u*pi)**.68
            row.append([V(s*x*v,35.08+.54*(1-v)+y*v,122.+23.*u)
                        for x,y in ((.04,0),(.34,-.4),(1.7,-1.2),(3.3,-1.28),(6.1,-.68),(7.8,-.2),(8.76,.26),(7.55,1.),(.06,1.1))])
        skin(row,[G,D,ENAMEL,INK,B,ELECTRUM,G,D,D])
        for k,ink in ((1,E),(3,G),(5,S)):
            sweep([r[k] for r in row],.079 if k==1 else .11,ink,n=4)
        for j in range(5):
            u=4+j*2
            scroll((row[u][1],row[u+1][2]-.11*Y,row[u+2][3]-.16*Y,row[u+3][5]-.09*Y),.067,ELECTRUM,8)
        shard(V(3.7*s,33.67,134.5),Z*2.47,.44,GLASS)


def mantle():
    # A gorget of overlapping leaves about a sunstone. The backbone runs down
    # over the robes into the tassets, broken in two where the hip would turn.
    pearl=[G,IVORY,Q,GLASS,IVORY,ELECTRUM,B,ENAMEL]
    night=[ELECTRUM,ENAMEL,L,G,D,INK,G,B]
    under=[G,L,D,B,ENAMEL,B,G,D]
    select_part('aion')
    for s in (-1,1):
        def path(*pts):return [V(s*x,y,z) for x,y,z in pts]
        rib(path((4,31,108),(11.,32.1,119),(21,35.,106),(30.5,46,130)),4.10,night,n=18,h=.46,edge=ELECTRUM,spine=S,barbs=3)
        rib(path((6.,32.2,109),(14.,30.,118),(14.,38.,117),(16.8,45.,127.)),2.06,pearl,n=16,h=.67,edge=G)
        rib(path((5.1,31.9,111.7),(10.3,34.1,117),(10.6,38.5,122),(11.5,43,126.4)),1.26,under,n=13,h=.5,edge=G,spine=ELECTRUM)
        rib(path((6.4,31.1,101.1),(12.6,29.1,110.7),(18.4,36.7,104.5),(29.4,39.,121.)),2.45,pearl,n=18,h=.38,edge=G,spine=ELECTRUM)
        for i in range(3):
            u=3.21*i
            v=2.8*i
            q=path((7.1-i*.7,32.,102.-u),(11.6,31.1,104.-v),(20.,35.,103.-u),(22.2-v,39.5,110.-u))
            rib(q,1.58,night,n=10,h=.46,edge=ELECTRUM,spine=G)
        # Layered shoulder guards, with a hollow between each crown and each counterweight.
        for i in range(4):
            x0=19.+i*2.64
            y0=37.+i*.89
            z0=110.-i*1.45
            ctrl=path((x0,y0,z0),(25.+i*2.3,32.+i,z0+8.),(36.+i*3.7,37.8+i*2.,112.-2.5*i),(39.+i*4.72,48.+i*2.,134.-i*4.))
            rib(ctrl,2.46-i*.17,night if i in (0,2,3) else pearl,n=16,h=.83,edge=S if i==0 else G,barbs=4,spine=G)
        for j in range(2):
            q=scroll(path((16.,33.,114.+j*2),(26.+j,28.,122.+2*j),(35.+j*2.,34.,109.+j*2),(48.+j*4,46.,129+j*2)),.12,S)
            for k in (5,11,17):shard(q[k],Z*.9,.22,GLASS)
        # Staggered silk bands with a sinuous edge above the hem.
        rib(path((4.6,34.4,84.1),(19.5,26.,62.),(9.6,33.,47.),(41.,32.,7.6)),2.68,pearl,n=21,h=.22,edge=S,spine=B,curve=.24)
        rib(path((4.,35.,88.),(16.2,27.,63.),(6.3,29.,44.),(24.,28.,5.)),4.16,night,n=22,h=.35,spine=G,edge=S,curve=.29,barbs=4)
        for i in range(3):
            q=scroll(path((3.,37.,90.),(30.+i*3,29.,53.-i*6),(46.,28.,18.+i*5),(66.-i*4,36.,33.-i*8)),.165,S if not i else G,29)
            for j in range(11,28,4):
                shard(q[j]-Z,Z*1.7,.31,IVORY if not i else G)
        # Counter-curved front lappets separating the robe from its black background.
        for i in range(4):
            rib(path((1.4,38.,90.-i*4),(9.0,34.,92.-i*4),(12.-i*.86,36.,97.-i*4),(15.9-i*.4,42.,103.-i*4)),1.63,under if i%2 else night,n=10,h=.36,edge=S if not i else G)
    # The door to the heart turns the eight-point star into an openwork compass rose.
    h=V(0.,32.41,104.)
    for r,th,mat in [(8.33,.34,B),(8.63,.11,GLASS),(9.84,.21,ELECTRUM),(10.16,.07,S),(5.94,.074,G)]:
        ring(h,r,th,mat,n=72)
    for i in range(32):
        u=circ(i*pi/16);v=circ((i+8)*pi/16)
        spoke(h+u*9.26,u*(.88 if not i%4 else .46),v,.19,E if not i%4 else G)
        if i%4==0:
            shard(h+u*10.10-Y*.30,u*(2.74 if not i%8 else 5.06),.62,ELECTRUM)
            orb(h+u*10.56-Y*.86,.35,GLASS,6)
        else:
            spoke(h+u*6.67+Y,u*.54,v,.095,G)
    for s,side in ((-1,'L'),(1,'R')):
        # Gilt cuffs pierced by a band of pale lozenges. Bind these to the forearm,
        # leaving the wrist free to turn when the fingers close.
        select_part('fore'+side)
        c=V(s*27.,53.,WRIST+7.8)
        ring(c,8.25,.215,G,X,Y,44)
        ring(c+Z*.7,8.23,.11,S,X,Y,48)
        for j in range(16):
            u=circ(j*pi/8,X,Y);v=circ((j+4)*pi/8,X,Y)
            spoke(c+u*8.46-Z*1.5,Z*(2.81 if not j%4 else 1.75),v,.64,IVORY if j%4 else G)
            shard(c+u*9.-Z*1.5,Z*.74,.24,S if j%4 else GLASS)
        for j in range(3):
            a=j*pi*.667
            u=circ(a,X,Y)
            ctrl=[c+u*r+Z*z for r,z in [(6.2,3.),(11.3,5.63),(10.72,16.),(10.,29.)]]
            rib(ctrl,1.18,pearl if j==2 else night,n=12,h=.6,edge=G)
        select_part('arm'+side)
        for j in range(16):
            a=j*pi/8
            u=circ(a,X,Y)
            v=circ(a+pi/2.,X,Y)
            x=V(s*27.,53.,109.)+u*12.72
            spoke(x-1.2*Z,6.22*Z,v,1.47,ENAMEL)
            spoke(x-2.7*Z+u*.77,3.59*Z,v,1.1,IVORY if j%2==0 else G)
            shard(x-2.8*Z+u*1.70,Z*1.7,.31,ELECTRUM)


def plumes():
    # Six independently hinged vanes. A white upper left fan is answered by
    # a broken gold-edged right fan and a white lower right train.
    nacre=[ELECTRUM,IVORY,Q,S,IVORY,IVORY,G,D]
    steel=[ELECTRUM,ENAMEL,L,G,ENAMEL,INK,G,D]
    dark=[ELECTRUM,INK,ENAMEL,B,ENAMEL,D,G,INK]
    gold=[G,B,ELECTRUM,S,G,B,ELECTRUM,B]
    for s,side in ((-1,'L'),(1,'R')):
        def path(*pts):return [V(s*x,y,z) for x,y,z in pts]
        select_part('crest'+side)
        for j in range(10):
            u=j/9;broken=s==1 and j%3!=0
            x=63+108*u**.85-9*sin(2.8*u)
            z=221.-61.*u**1.64-7*(s>0)+8.2*cos(j*2.61)
            y=69.-21.*u
            if broken:x-=7+j%3*3;z-=11.
            ctrl=path((22,61,117.-u*25),(60+16*u,55,117+27*u),(x-22.*u+6.,46.-24*u,z-76+u*19),(x,y,z))
            stripe=j in (0,5,9)
            face=(nacre if j not in (3,8) else steel) if s<0 else (gold if stripe else dark)
            w=4.38+2.36*sin(u*pi)
            grid=rib(ctrl,w,face,n=18,h=.49,edge=S if stripe else G,spine=G,curve=.22,offset=-.74,bias=.86,barbs=4)
            end=grid[-1,3]
            f=unit(end-grid[-3,3])
            if broken:
                shard(end+f*7.,f*4.3,1.1,IVORY)
                shard(end+f*14.,f*1.9,.39,E)
            if stripe:
                q=scroll(path((28.,48.,108.),(58.+42*u,37.,112.+18*u),(x-32.+6.*u,31.,z-57.),(x-7.,51.,z+4.)),.28,S,22)
                shard(q[-1]+f*5,f*4,.79,GLASS)
                star(q[-1]+f*10.,1.73,E)
        # A raised second row of short black coverts, picking out the curve of the shoulder.
        for j in range(6):
            u=j*.2
            ctrl=path((27.,48.,105.),(47.+u*25.,40.,109.-u*10.),(64.+u*39.,31.,118.-u*22.),(75.+65*u,48.,168.-52.*u))
            rib(ctrl,4.61-.81*u,steel if j%3!=1 else gold,n=13,h=.45,edge=G,spine=ELECTRUM)
        select_part('wing'+side)
        for j in range(7):
            u=j/6
            x=176+7.*cos(4.*u)-11.*u+9.*cos(j*2.17)
            z=168.-97*u
            if s>0:x-=21*sin(pi*u)**.9+6*(j%2);z+=3.
            ctrl=path((31,58.,111.-u*21),(62.,49.,100.-u*24.),(x-34.,44.-u*8,z-42.+32.*u),(x,47.+u*13,z))
            rib(ctrl,4.92+1.7*u,(steel if j%3 else gold) if s<0 else (nacre if j%3!=1 else dark),n=17,h=.35,edge=S if j%3==1 else G,spine=G,curve=.28,bias=.83,offset=-.44,barbs=5)
        # The leading vanes have a concave profile like the inside of a sail.
        # Three suspended stars cross the gap between the quills.
        for j in range(2):
            ctrl=path((32.,48.,109.-j*10),(79.,34.-j*3,91.-j*13),(139.,30.,87.-j*33.),(174.-j*15.,38.,133.-j*40))
            q=scroll(ctrl,.37 if not j else .23,S if j else G,35)
            for k in (18,25,32):
                shard(q[k],Z*3.72,.69,IVORY if k!=25 else E)
                ring(q[k],1.86,.11,G,n=16)
        select_part('train'+side)
        for j in range(7):
            u=j/6; x=62.+107.*u+9.*sin(3.57*j); z=2.+47.*u**1.36+6.*sin(2.37*j)+5*(s>0)
            ctrl=path((29.,52.,95.+8.*u),(64.,45.,42.+31.*u),(x-21.,27.+u*7,z+36.-39.*u),(x,26.+u*15.,z))
            face=(dark if j%3!=2 else gold) if s<0 else (nacre if j%3!=1 else steel)
            rib(ctrl,3.95+1.63*u,face,n=16,h=.46,edge=G,spine=S if not j%2 else G,barbs=4,offset=-.84)
        for j in range(2):
            ctrl=path((41.,40.,96.-j*5),(72.,23.,45.-j*9),(131.,19.,2.-j*9),(158.,54.,63.-j*4))
            q=scroll(ctrl,.18,S if not j else G,36)
            for k in range(12,34,3):
                shard(q[k]-Z*2,Z*3.5,.53,ELECTRUM)
                shard(q[k]-Z*6.,Z*.87,.32,E if not j else S)
    # A thick cut-work astrolabe reads at the scale of the whole figure.
    select_part('halo2')
    c=V(0.,66.6,137.)
    for j in range(12):
        u=j*tau/12
        a=u+.018;b=u+tau/12-.018
        seg=[]
        for v in np.linspace(a,b,11):
            r=circ(v)
            seg.append([c+r*d-Y*f for d,f in [(43.3,.2),(44.1,1.8),(47.4,1.8),(48.,.3),(47.,-1.),(43.8,-1.)]])
        skin(seg,[G,INK,ELECTRUM,B,ENAMEL,G],caps=True)
        ring(c-Y*1.91,46.15,.19,S,n=11,a=a+.007,b=b-.007)
        for i in range(7):
            h=circ(u+(i+1)*pi/48.)
            shard(c-Y*2.17+h*45.72,h*(1.91 if i==3 else .76),.26,GLASS if i==3 else G)
        d=circ(u)
        shard(c+d*45.-Y*3.,d*8.21,1.82,IVORY)
        shard(c+d*45.-Y*4.69,d*4.83,.73,G)
        ring(c+d*45.-Y*5.36,2.8,.25,ELECTRUM,n=18)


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
    for s,side in ((-1,'L'),(1,'R')):
        limb(s,side)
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
    # Split pinions. Two more hinges per side open out of the spine independently.
    for side,s in (('L',-1),('R',1)):
        def wing(*points):return [V(s*x,y,z) for x,y,z in points]
        for lower in (False,True):
            Part(('train' if lower else 'crest')+side,(18*s,64,94 if lower else 118),'aion')
            for k in range(9 if lower else 8):
                u=k/(8 if lower else 7)
                if lower:
                    x=62+78*u+(10 if s<0 else -6)*sin(u*7.6)
                    z=9+47*u+(5 if s<0 else 0)+3*sin(k*2.4)
                    ctrl=wing((18,64,98),(53,66,58+16*u),(x-10,39+35*u,z+27-34*u),(x,32+55*u,z))
                else:
                    x=52+88*u+6*sin(k*2.4)
                    z=208-68*u**1.55-9*(s==1)+5*cos(9*u)
                    ctrl=wing((15,66,117),(46,73,109+26*u),(x-20,92-u*52,z-61),(x,82-42*u,z))
                w=(3.3 if lower else 4.6)+1.25*sin(u*pi)
                if s==1 and k%3:ctrl[-1]-=unit(ctrl[-1]-ctrl[-2])*9
                ink=[D,L,D,B] if (k+s)%3 else [B,D,L,G]
                blade(ctrl,w,ink,S if k%3==1 else G,n=16,depth=.29,rail=True)
                spine=bez(ctrl,20)
                # Fine bronze inlays on the leading edge, cut away from the tip.
                for j in (9,12,15):
                    axis=unit(spine[j+1]-spine[j-1])
                    v=spine[j]-Y*(w*.35)
                    h=unit(np.cross(axis,Y))*w
                    sweep((v-axis*2.5,v+h*.64+axis*2.,v+h*.75+axis*4.),(.16,.11,.01),S if k%4==1 else B,n=3)
                axis=unit(spine[-1]-spine[-3])
                shard(spine[-1]+axis*4.1,axis*(3.1+2*sin(k)**2),.44,S if k%3 else E)
                if k%3==1:star(spine[-1]+axis*9.4,1.76,W)
            # Curving suspension chains and articulated pendants below the wings.
            if lower:
                for k in range(3):
                    line=bez(wing((32,51,78),(59,37,16+6*k),(88,40,-1+8*k),(119+4*k,59,53+k)),36)
                    sweep(line,.129,G if k else S,n=3)
                    for j in range(5,34,4):
                        tip=line[j]
                        shard(tip-Z*1.7,Z*2.5,.43,E if k==0 else G)
                        if k==0:shard(tip-Z*5.,Z*.7,.22,W)
    # The crown has a dark gap inside. The face remains empty other than the aperture.
    Part('aureole',(0,72,137),'aion')
    c=V(0,72,137)
    for k in range(48):
        a=k*tau/48
        u=circ(a); v=circ(a+pi/2)
        r=7+10*(k%4==0)+7*(k%12==0)
        spoke(c+u*(55+r*.5),u*(r*.65),v,1.5 if k%4==0 else .42,B if k%4 else G)
        shard(c+u*(56+r*.54)-Y,u*(r*.58),.145,E if k%4==0 else S)
        if k%4==0:star(c+u*(59+r*1.25),2.7,S)
    for k in range(12):
        a=k*tau/12
        ring(c-Y*4,58,.19,G,n=14,a=a+.05,b=a+tau/12-.05)
    # Double apse around the visor and a dark pupil, readable even at long range.
    Part('visor',(0,42,134),'head')

# The arms. They are the only part of the being the caster sees at arm's length, so they carry
# as much work as the rest of the body: plates over a dark core, light in every seam, a keel on
# every bone and a talon on every finger.
def digit(x,y,z,s,side,j):
    _,_,_,length,r0=DIGITS[j]
    parent='hand'+side
    for seg,ratio in zip('abc',RATIO):
        r=r0*dict(a=1.,b=.93,c=.83)[seg]
        l=ratio*length;u=z-l
        Part(f'digit{j}{seg}{side}',(x,y,z),parent);parent=f'digit{j}{seg}{side}'
        c=(x,y)
        profile([(x,y,u+.25*r,r*.62,r*.64),(x,y,u+.36*l,r*.78,r*.78),(x,y,z-.35*l,r*.84,r*.82),(x,y,z-.1*r,r*.70,r*.72)],[D,L,D,D],12)
        # hinge with a lit pin on both sides
        profile([(x,y,z-r*.8,r*.52,r*.5),(x,y,z-r*.45,r*.86,r*.82),(x,y,z,r*.97,r*.93),(x,y,z+r*.45,r*.86,r*.82),(x,y,z+r*.8,r*.52,r*.5)],[D,L,D],12)
        for k in (-1,1):
            ring((x+k*r*.95,y,z),r*.56,.19,G,Y,Z,14)
            orb((x+k*r*.94,y,z),(.30,r*.30,r*.30),E if seg!='a' else S,8)
        # back of the bone
        shell(c,[(z-.10*l,r*.74,r*.80,1.15),(z-.34*l,r*.93,r*.98,1.66),(z-.66*l,r*.88,r*.94,1.60),(u+.17*l,r*.70,r*.78,1.05)],
              -pi/2,[D,L,D],4,8,G,.20,.10*r,.13*l,.34*r,.28,lace=S if seg=='a' else None)
        # guard over the joint
        guard=shell(c,[(z+r*1.10,r*.55,r*.72,.42),(z+r*.55,r*.98,r*1.10,1.02),(z-r*.35,r*1.05,r*1.24,1.18),(z-r*1.15,r*.80,r*.98,.40)],
              -pi/2,[B,ENAMEL,D,L,ELECTRUM,D,D,G],5,8,S,.17,.10*r,.5*r,.36*r,.30)
        for col in (2,len(guard[0])-3):
            line=guard[1:-1,col,:]
            sweep(line,.074,S,n=3)
        ridge=guard[1:-1,len(guard[0])//2,:]-.05*Y
        sweep(ridge,.11,ELECTRUM,n=4)
        for tip in (ridge[1],ridge[-2]):shard(tip-.107*Y,Z*.323,.14,GLASS)
        for pivot in (1,-1):
            # Circular bearing with a recessed jewel under a chased outer lip.
            eye=V(x+pivot*r*.99,y,z)
            ring(eye+X*(.041*pivot),r*.39,.073,IVORY,Y,Z,14)
            shard(eye+X*(.29*pivot),Z*(r*.28),.19,S)
        # inner pads and the light between the plates
        orb((x,y+r*.52,z-l*.52),(r*.70,r*.56,l*.34),[L,D],10)
        ring((x,y,u+.17*l),r*.80,.16,E,X,Y,16)
        ring((x,y,z-.10*l),r*.84,.11,B,X,Y,14)
        if seg=='c':
            q=bez([(x,y-.42*r,u+.62*l),(x,y-1.12*r,u+.16*l),(x,y-.42*r,u-.34*l),(x,y+1.0*r,u-.62*l)],12)
            k=np.linspace(0,1,13)
            tube(q,r*(.40+.42*np.sin(np.clip(k*1.9,0,pi/2)))*(1-k**2.2)+.015,[S,G,S,B],8,flat=1.12)
            tube(q[1:-1]+V(0,-.02,0)-Y*(r*(.40+.42*np.sin(np.clip(k*1.9,0,pi/2)))*(1-k**2.2))[1:-1,None]*1.08,.09,E,3)
        z=u
def limb(s,side):
    X0,Y0,top=SHOULDER;x=X0*s;c=(x,Y0)
    turn=[(-pi/2,'back'),(pi/2,'palm'),(0. if s>0 else pi,'outer'),(pi if s>0 else 0.,'inner')]
    # -- upper arm: +y is the point of the elbow --
    Part('arm'+side,(x,Y0,top),'aion');e=ELBOW
    profile([(x,Y0,e+1,5.4,5.4),(x,Y0,e+7,6.4,6.3),(x,Y0,e+16,7.0,6.9),(x,Y0,top-14,7.6,7.4),(x,Y0,top-3,6.8,6.8),(x,Y0,top+3,4.6,4.6)],[D,L,D,D],20)
    for a in np.arange(4)*tau/4+pi/4:
        tube([(x+7.55*cos(a)*k,Y0+7.4*sin(a)*k,z) for z,k in ((e+7,.90),(e+12,.96),(e+20,1.),(top-15,1.03))],.24,E,4)
    for a in np.arange(4)*tau/4:
        shell(c,[(top-14,7.0,7.0,.30),(top-20,7.7,7.6,.60),(e+13,7.3,7.2,.56),(e+6,6.5,6.4,.16)],a,[D,L,D],7,6,G,.24,.35,0,.85,.5,lace=B)
    # elbow: disc, two lames and a spur
    orb((x,Y0,e),(6.7,7.0,7.0),[D,L,D],18)
    for k in (-1,1):
        for r,w,m_ in ((5.3,.42,G),(3.7,.20,S),(2.5,.22,E)):ring((x+k*6.5,Y0,e),r,w,m_,Y,Z,30)
        star((x+k*7.0,Y0,e),3.1,W,X if False else Y)
    for h,r in ((5.4,7.4),(-.8,7.9)):
        shell(c,[(e+h+4.2,r-1.1,r-.9,.9),(e+h+.6,r-.1,r+.3,1.45),(e+h-3.4,r-1.0,r-.6,.9)],pi/2,[B,D,L],4,8,S,.24,.3,1.6,1.2,.5)
    tube(bez([(x,Y0+6.5,e+1),(x,Y0+13,e+1.5),(x,Y0+17,e+6),(x,Y0+20.5,e+14)],12),np.linspace(1,0,13)**.8*2.5+.02,[S,G,B,G],8)
    # shoulder: a bell of three lames
    for i,(z0,z1,r0,r1) in enumerate(((top-9,top-18.5,11.4,10.6),(top-2.5,top-12.5,12.9,12.6),(top+11,top-6,3.2,13.6))):
        rows=[(z0,r0,r0,pi)]
        for k in (.33,.66,1.):
            r=r0+(r1-r0)*(sin(k*pi/2) if i==2 else k);rows.append((z0+(z1-z0)*k,r,r,pi))
        for a in (pi/2,) :
            shell(c,rows,a,[D,L,D,B] if i==2 else [D,L],6,28,G,.34,.4,3.4,.9,.5,2.2)
    for a in np.arange(12)*tau/12:
        orb((x+12.6*cos(a),Y0+12.6*sin(a),top+1.2),.62,S,6)
    for k in (-1,0,1):
        blade([(x+k*3.4,Y0+8,top+6),(x+k*6,Y0+16,top+9),(x+k*8.5,Y0+21,top+13),(x+k*11.5,Y0+25-2*abs(k),top+25-6*abs(k))],2.7,[D,B,L,G],S,12,.45,rail=True)
    ring((x,Y0,top+10.5),2.6,.34,S,X,Y,20);orb((x,Y0,top+11),1.7,E,10)
    # -- forearm: -y continues the back of the hand --
    Part('fore'+side,(x,Y0,e),'arm'+side);w_=WRIST
    core=[(w_+.5,5.0,4.7),(w_+7,6.0,5.7),(w_+16,7.7,7.3),(w_+27,8.9,8.6),(e-9,8.5,8.3),(e-3,6.4,6.4),(e+1,4.6,4.6)]
    profile([(x,Y0,z,a,b) for z,a,b in core],[D,L,D,D],20)
    radius=lambda z:np.interp(z,[k[0] for k in core],[k[1] for k in core])
    for a in np.arange(4)*tau/4+pi/4:
        tube([(x+(radius(z)+.12)*cos(a),Y0+(radius(z)-.12)*sin(a),z) for z in np.linspace(w_+9,e-6,9)],.27,E,4)
    for a,which in turn:
        big=which in('back','outer')
        h=1.22 if big else 1.
        shell(c,[(e-3.5,6.6,6.4,.20),(e-9,8.5,8.3,.62*h),(w_+27,8.9,8.6,.64*h),(w_+17,7.8,7.4,.60*h),(w_+9.5,6.4,6.0,.42)],a,
              [D,L,D] if big else [L,D],9,7,G,.28,.45,1.2,1.15 if big else .7,.55,lace=S if big else B)
    # flukes swept back from the wrist along the outer edge
    for i in range(4):
        z=w_+11+6.2*i;r=radius(z)+.4
        blade([(x+s*(r-1.),Y0-1.2,z-2),(x+s*(r+4.2+.6*i),Y0-2.0,z+3),(x+s*(r+6.6+1.1*i),Y0-1.2,z+9.5),(x+s*(r+4.6+2.3*i),Y0+1.8,z+19+1.6*i)],2.7,[B,D,L,G],S,12,.30,rail=True)
    # flared cuff over the wrist
    for i,(z0,z1,r0,r1) in enumerate(((w_+2.2,w_-1.6,5.2,6.6),(w_+6.8,w_+1.6,6.1,7.6),(w_+12.,w_+5.4,7.0,8.6))):
        shell(c,[(z0,r0,r0*.96,pi),((z0+z1)/2,(r0+r1)/2,(r0+r1)*.48,pi),(z1,r1,r1*.96,pi)],-pi/2,[[G,B],[D,L],[D,D,L]][i],4,20,[S,G,S][i],.30,.30,2.8,.7,.4,2.)
    ring((x,Y0,w_+3.8),6.3,.26,E,X,Y,32)
    # -- hand --
    Part('hand'+side,(x,Y0,w_),'fore'+side)
    lean=.6*s
    slab([(x,Y0+.2,w_+1,4.7,4.3),(x,Y0,w_-3,6.4,4.6),(x-lean,Y0,w_-8,9.0,4.6),(x-lean,Y0-.2,w_-13.5,10.9,4.3),(x-lean*.5,Y0-.4,w_-18,11.6,3.7),(x,Y0-.3,w_-20.6,10.7,2.6)],[D,L,D,D],24)
    # lames across the back, each under the last
    for i,(z0,z1,a0,a1,b) in enumerate(((w_-11.,w_-18.2,10.0,11.2,3.7),(w_-6.0,w_-13.4,8.2,10.5,4.3),(w_-.2,w_-8.6,5.6,9.0,4.7))):
        shell((x-lean*.6,Y0),[(z0,a0,b,1.05),((z0+z1)/2,(a0+a1)/2,b+.15,1.24),(z1,a1,b-.1,1.05)],-pi/2,[[D,L],[L,D],[D,L,B]][i],5,12,G,.26,.35,3.0,.95,.5,2.)
    # one tendon of gold to every knuckle, and the knuckles themselves
    for j in range(4):
        a_,d_,z_,_,r=DIGITS[j];k=x+s*a_;y=Y0+d_;z=w_-z_
        blade([(x+s*a_*.35,Y0-5.6,w_-3.5),(x+s*a_*.62,Y0-6.9,w_-9),(k,y-5.3,z+6),(k,y-3.6,z+.6)],1.55,[B,G,L,G],S,12,.55,rail=True)
        shell((k,y),[(z+r*1.9,r*.60,r*.9,.45),(z+r*.9,r*1.06,r*1.32,1.05),(z-r*.2,r*1.14,r*1.46,1.28),(z-r*1.15,r*.85,r*1.05,.45)],-pi/2,[D,L,B],5,8,S,.24,.3,1.1,1.25,.4)
        tube([(k,y-r*1.55,z+.6),(k,y-r*2.05,z-.2),(k,y-r*2.6,z-1.7)],[.85,.55,.02],[S,G],6)
        ring((k,y,z+.4),r*.98,.20,E,X,Y,16)
    # a small eclipse on the back of the hand
    q=V(x-lean*.6,Y0-6.4,w_-9.6)
    orb(q,(2.9,.9,2.9),V0,16)
    for r,w,m_ in ((3.9,.36,G),(3.05,.17,E),(4.7,.13,S)):ring(q-Y*.55,r,w,m_,n=36)
    star(q-Y*1.0,3.4,W)
    # palm: pads, and the sigil it works with
    orb((x-s*6.6,Y0+3.1,w_-7.4),(4.0,3.0,6.6),[D,L],12);orb((x+s*6.2,Y0+2.9,w_-9.2),(3.9,2.7,7.6),[D,L],12)
    for j in range(4):
        a_,d_,z_,_,r=DIGITS[j];orb((x+s*a_,Y0+d_+2.6,w_-z_+2.4),(r*.92,1.9,2.6),[L,D],10)
    q=V(x-lean,Y0+4.7,w_-10.8)
    orb(q-Y*.5,(4.0,.8,4.0),D,18)
    for r,w,m_ in ((4.5,.34,G),(3.6,.15,E),(2.3,.13,S),(1.3,.15,E)):ring(q+Y*.15,r,w,m_,n=40)
    for k in range(8):
        a=k*tau/8;spoke(q+Y*.2+circ(a)*2.95,circ(a)*.6,circ(a+pi/2),.17,W if k%2==0 else S)
    star(q+Y*.4,2.2,W)
    for j in range(5):
        a_,d_,z_,_,_=DIGITS[j];digit(x+s*a_,Y0+d_,w_-z_,s,side,j)
def investiture():
    # A jewel on the first moon of each quarter and the brass hoop which carries it.
    Part('astrolabe')
    orb((0,0,0),.78,V0,12)
    for r,mat,w in [(.88,W,.057),(1.15,G,.091),(1.29,S,.033)]:
        ring((0,0,0),r,w,mat,X,Y,24)
    ring((0,0,0),.94,.092,G,n=20)
    for a in np.arange(8)*pi/4:
        d=circ(a,X,Y)
        shard(d*1.38,d*(.86 if sin(a*2)**2<.1 else .34),.122,ELECTRUM)
        shard(d*1.36-Z*.06,Z*.16,.084,E)
    shard((0.,0.,0.),Z*1.96,.14,IVORY)
    # A real tapered braid between each palm's moving seal and the tidal radius.
    # The runtime matrix maps the unit Z span to that distance. The shader
    # adds torsion about its spine. Separate profiles leave visible negative space.
    Part('strand')
    for j in range(6):
        path=[];th=[]
        phase=2.*pi*(j//2)/3+(j%2)*.29
        for u in np.linspace(0.,1.,81):
            q=sin(u*pi)
            radius=(.035+.076*(j//2)+(.68 if j<4 else .92)*q**.9)*(1+.18*cos(tau*u*1.6+j*.42))
            a=phase+tau*(u*.69+.42*u*u+.09*sin(pi*u))
            path.append(V(radius*cos(a),radius*sin(a),u))
            th.append(.00065+(.024 if j==0 else .016 if j%2==0 else .0072)*q**.73)
        # Keep z exactly in [0,1], even when the sweep becomes oblique.
        rows=[[v+circ(a,X,Y)*width for a in np.arange(4)*pi/2] for v,width in zip(path,th)]
        skin(rows,[GLASS,E,G,S] if j%2==0 else S)
    # Floating meridian stones. A narrow, lancet-shaped piece of night in a carved
    # gold setting. Their glyphs are built into the metal, visible on both faces.
    Part('stele')
    profile([(0,0,-2.84,.06,.042),(0,0,-1.26,.44,.25),(0,0,.24,.55,.31),(0,0,1.96,.43,.21),(0,0,3.57,.025,.016)],
            [ELECTRUM,D,ENAMEL,ENAMEL,INK,G,G,ENAMEL,D,ENAMEL,INK,G],12)
    for s in (-1,1):
        rib([(s*.14,0,-1.1),(s*1.17,0,.22),(s*.54,0,1.45),(s*.66,.04,2.97)],.112,[B,G,S,ELECTRUM,G,G,D,B],n=9,edge=G,h=.49)
        q=V(0,s*.327,.71)
        ring(q,.333,.029,E,n=20)
        shard(q,Z*1.17,.078,GLASS)
        shard(q,X*.51,.062,S)
        for i in range(3):
            z=-.11-i*.48
            sweep([(s*.152,-.327,z+.116),(0,-.344,z),(0,-.327,z-.28)],(.014,.036,.012),E,n=3)
    ring((0,0,0),.88,.052,ELECTRUM,X,Y,24)
    ring((0,0,-.12),.70,.017,E,X,Y,24)
    shard((0,0,-2.96),Z*.62,.16,GLASS)
    star((0,0,3.77),.422,W)
    # Raised arched rays follow the ground wave rather than filling the sky.
    Part('mandorla')
    for j in range(24):
        a=tau*j/24;v=circ(a,X,Y);u=circ(a+pi*.5,X,Y)
        r=(.43 if j%2 else .26)
        for sign in (-1,1):
            f=sign*u
            points=(v*r,(r+.32)*v+f*.16+Z*.083,v*.79+f*.024+Z*.129,v*.984)
            q=bez(points,15)
            sweep(q,.00044+.0021*np.sin(np.linspace(0,pi,16)),S if j%2 else E,Z,n=3)
        spoke(v*.935+Z*.013,v*.141,u,.011,GLASS if j%2 else E)
        spoke(v*.883+Z*.021,u*.044,v,.006,G)
        ring(v*.906+Z*.01,.024,.0015,S,X,Y,n=14)
    for r in (.433,.657,.872,.905,.981):
        ring((0,0,.02),r,.00146,E,X,Y,144)
    # A last glint of the face is carried down to the player's halo.
    Part('vestige')
    orb((0,0,0),(.38,.28,.38),V0,16)
    for r,w,mat in [(.39,.037,W),(.48,.014,G),(.82,.024,S),(.94,.047,B),(1.,.018,E)]:
        ring((0,0,0),r,w,mat,n=52)
    for j in range(16):
        a=tau*j/16
        d=circ(a);v=circ(a+pi/2)
        spoke(d*.75,d*(.56 if j%4==0 else .21),v,.046,GLASS if j%2==0 else G)
        if j%2==0:orb(d*1.04,.054,E,6)
    for s in (-1,1):
        for i in range(3):
            x=.64*i
            rib([(0,0,-1.3),(s*(.65+x),-.26,-.6),(s*(1.43+x),.12,.16+x),(s*(1.15+x),.61,1.35+.27*i)],.107+.038*i,
                [G,B,S,G,IVORY,ELECTRUM,G,D] if i!=1 else [D,G,D,B,G,B,S,D],n=12,edge=S,h=.75)
    shard((0,0,-1.4),Z*.89,.087,E)
    shard((0,0,1.41),Z*.84,.082,GLASS)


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
    # Strata split away on the same axis as the caster pulls the stone.
    for j in (1,2):
        edge=A(rows[j])
        mid=(edge+A(rows[3-j])*.37)/1.37
        sweep([p*1.008 for p in [*mid,mid[0]]],.016,L,n=3)
    for j in (1,3,5):
        vein=A((rows[1][j],(rows[1][j]+rows[2][j])*.5,rows[2][j]))*1.016
        sweep(vein,(.007,.025,.012),B if j!=3 else S,n=3)
    for i in range(2):
        tip=V(1.1-2.45*i,.62-i*1.4,.3-.76*i)
        shard(tip,V(.2,-.05,.13),.139,L if i==0 else T)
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
    # The seal held at arm's length is modelled at a unit radius in the XZ plane.
    Part('cipher')
    o=V(0,0,0)
    for r,w,mat in [(.43,.004,E),(.46,.008,G),(.63,.005,E),(.898,.003,G),(.927,.006,S),(.971,.004,E)]:
        ring(o,r,w,mat,n=96)
    for j in range(12):
        a=tau*j/12; u=circ(a); h=circ(a+pi*.5)
        spoke(.926*u,u*(.19 if j%3==0 else .09),h,.022,S)
        for s in (-1,1):
            q=bez((u*.46,u*.71+h*.035*s,u*.738+h*.14*s,u*.83),7)
            sweep(q,.0047,G if j%3 else E,n=3)
        shard(u*.742-Y*.01,u*.069,.014,W)
        for k in range(6):
            d=circ(a+tau*(k+.5)/72)
            spoke(d*.951,d*.03,unit(np.cross(d,Y)),.006,G if k%2 else E)
    Part('relic')
    blade(((0,0,-1),(.18,.2,-.12),(.14,0,.49),(0,0,1)),.15,[D,G,L,B],S,rail=True)
    shard((0,-.05,0),Z*.94,.025,E)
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
regent()
mantle()
plumes()
space()
investiture()
import motion
assert list(parts)[:len(motion.NAMES)]==motion.NAMES
assert len(parts)==67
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
    sh.inputs['Metallic'].default_value=0 if j in [V0,Q,T,IVORY,GLASS] else .65
    sh.inputs['Roughness'].default_value=.36
    if j==V0:
        sh.inputs['Specular IOR Level'].default_value=0
    if j in [D,L,G,B,Q,T,IVORY,ENAMEL,ELECTRUM]:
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
    col=1 if name in ('halo','halo2','rift') else 2 if name in ('orbit','moon','sun','disk','strand','astrolabe') else 3 if name in ('cipher','relic','seal','wave','shock','point','rock','stele','mandorla','vestige') else 0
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



# Editable motion, from the same motion.py the game's track is written from: 450 frames, 15 seconds.
import motion
from motion import GRIP,TEAR,IGNITE,CRACK,POINT,BANG,BLAST,pit_,solar,ease
from mathutils import Matrix,Euler,Quaternion
def key(obj,frame,at=None,rot=None,scale=None):
    for prop,value in [('location',at),('rotation_euler',rot),('scale',scale)]:
        if value is None:continue
        if prop=='scale' and np.isscalar(value):value=(value,)*3
        setattr(obj,prop,value)
        obj.keyframe_insert(data_path=prop,frame=frame)
def dup(base,name,col=4):
    obj=bpy.data.objects.new(name,objs[base].data)
    collections[col].objects.link(obj)
    return obj
def mix(a,b,t):return (1-t)*A(a)+t*A(b)
def T3(p):return Matrix.Translation(Vector([float(v) for v in p]))
def stage(pair):
    """Rotation and offset of motion.py as a Blender matrix."""
    R,o=pair
    return Matrix([[*(float(v) for v in R[i]),float(o[i])] for i in range(3)]+[[0,0,0,1]])
def swallowed(t):
    """How much of hole, rings and being lies in the raised hand, as in genesis.Vision."""
    return motion.fall(t) if t<POINT else 1. if t<BANG else 1-ease(BANG+.1,BANG+1.15,t)
def drawn(p,t):return mix(p,BLAST,swallowed(t))

def animate():
    last={}
    for i in range(450):
        t=i/30;frame=1+i
        ms={tag:stage(v) for tag,v in motion.vow(t)[0].items()}
        for name in motion.NAMES:
            # Arms move faster than anything else here and get every frame. So does everything while it falls.
            quick=name.startswith(('arm','fore','hand','digit','lancet'))
            if not quick and i%3 and i!=449 and not 264<=i<=312 and not 328<=i<=366:continue
            o=objs[name];p=parts[name]
            local=ms[name] @ T3(p.pivot)
            if p.parent:local=(ms[p.parent] @ T3(parts[p.parent].pivot)).inverted_safe() @ local
            o.rotation_mode='QUATERNION'
            q=local.to_quaternion()
            if name in last and q.dot(last[name])<0:q.negate()
            last[name]=q;o.rotation_quaternion=q
            o.keyframe_insert(data_path='rotation_quaternion',frame=frame)
            if quick and name.startswith('digit') and i:continue          # fingers only turn
            at=A(local.to_translation())
            if name=='aion':                                              # the whole being shrinks into the hand with the hole
                at=drawn(at,t);o.scale=(max(.002,1-swallowed(t)),)*3;o.keyframe_insert(data_path='scale',frame=frame)
            o.location=at;o.keyframe_insert(data_path='location',frame=frame)
    rings=[objs['orbit'] if not i else dup('orbit','Meridian %d'%i) for i in range(4)]
    satellites=[[objs['moon'] if not i+j else dup('moon','Satel %d-%d'%(i,j)) for j in range(10)] for i in range(4)]
    for k,bodies in enumerate(satellites):
        for j in (0,3,6,9):
            if bodies[j] is objs['moon']:bodies[j].hide_render=True;bodies[j].hide_set(True)
            else:bpy.data.objects.remove(bodies[j],do_unlink=True)
            bodies[j]=objs['astrolabe'] if not k+j else dup('astrolabe','Axis %02d.%d'%(k,j))
    stelae=[objs['stele']]+[dup('stele','Meridian stone %02d'%j) for j in range(1,12)]
    threads=[objs['strand'],dup('strand','Spindle • R')]
    stones=[]
    for i in range(53):
        stone=objs['rock'] if i==0 else dup('rock','Quarry %02d'%i)
        stones.append((stone,circ(i*2.39996,X,Y)*rand.uniform(6,30),rand.uniform(4,24)))
    for i in range(0,450,3):
        t=i/30;frame=1+i
        c=A(pit_(t));left=(1-swallowed(t))*(t<POINT);core=drawn(c,t)
        eye=A([float(v) for v in motion.front(t)[0]])
        for band,bodies,(r,yaw,tilt,phase) in zip(rings,satellites,motion.rings(t)):
            turn=Euler((0,yaw,0)).to_matrix()@Euler((tilt,0,0)).to_matrix()@Euler((0,0,.35*phase)).to_matrix()
            key(band,frame,core,turn.to_euler(),r*left)
            for j,moon in enumerate(bodies):
                u=j*tau/10+.65*phase
                key(moon,frame,core+left*r*A(turn@Vector((cos(u),sin(u),0))),(phase*.9+j,0,0),left*min(1,r/40)*(2.04 if j%3==0 else .9))
        for j,o in enumerate(stelae):
            a=tau*(j+.5)/12+.135*t
            b=ease(.44+.043*(j%3),1.65+.047*(j%3),t)-ease(2.83+.07*(j%4),4.50,t)
            b+=ease(11.29+.04*(j%3),12.43,t)-ease(13.04,14.43,t)
            d=18.13*(ease(.02,2.47,t)-ease(9.25,9.84,t)+ease(BANG+.05,BANG+.45,t)-ease(13.,14.6,t))
            key(o,frame,(d*cos(a),d*sin(a),.36+b*(4.7+.76*cos(a*3+t))),(.14*b,0,a+pi/2),b*(.90+.26*(j%2)))
        for (sign,which),o in zip(motion.SIDES,threads):
            start=motion.put(motion.vow(t)[0]['hand'+which],V(26.4*sign,57.95,10.2))
            heading=unit(c-start)
            distance=max(.001,np.linalg.norm(c-start)-solar(t)*1.24)
            reach=ease(6.04,6.94,t)-ease(8.94,9.58,t)
            orient=Vector((0.,0.,1.)).rotation_difference(Vector(heading))@Quaternion((0.,0.,1.),sign*(t-6.19)*1.12)
            width=min(10.,.18*distance)*reach*left
            key(o,frame,drawn(start,t),orient.to_euler(),(width,width,distance*reach*left))
        sink=1.-ease(13.22,14.52,t)
        last=ease(13.,13.52,t)-ease(14.54,14.91,t)
        key(objs['vestige'],frame,(0.,.33+36.*sink*sink,2.22+109.*sink),(.20*sink,0.,0.),(.59+9.1*sink)*last)
        size=solar(t)*left
        key(objs['sun'],frame,core,scale=size)
        lean=Vector((0,0,1)).rotation_difference(Vector([float(v) for v in motion.axis(t)]))
        key(objs['disk'],frame,core,(lean@Quaternion((0,0,1),1.5*motion.spin(t))).to_euler(),size)
        key(objs['seal'],frame,(0,0,.13),(0,0,.135*t),ease(0,2.4,t)-ease(9.2,9.9,t)+ease(BANG+.05,BANG+.45,t)-ease(13.,14.6,t))
        gone=ease(6.2,6.9,t)               # the black star swallows the opening
        key(objs['rift'],frame,mix((0,36,89),c,gone),scale=A((max(.001,motion.gap(t)/9),1,1.24*ease(.84,3,t)))*(1-gone))
        blast=min(1,max(0,(t-BANG)/1.75))**.78
        key(objs['mandorla'],frame,(0,0,1.),(0,0,-.08*t),200*blast*(ease(11.0,11.11,t)-ease(12.4,13.2,t)))
        for name in ('wave','shock'):key(objs[name],frame,BLAST if name=='wave' else (0,0,.41),scale=200*blast*(t<BANG+2.1))
        for name in ('relic','cipher'):
            if i==0:key(objs[name],frame,c,scale=0.)
        for k,(stone,base,high) in enumerate(stones):
            at=mix(base+Z*(high*ease(.26+.13*(k%7),4.12+.31*(k%7),t)),core,ease(8.3+(k%9)*.11,9.75+.035*(k%12),t))
            room=min(1.,max(0.,(float(np.linalg.norm(at-eye))-10)/12))   # none of them may stand in front of the camera
            key(stone,frame,at,(t*.41,k*.7,t*.51),room*ease(.16,1.68,t)*(1-ease(9.7,10.1,t)))
    # One point holds everything, then gives it back.
    for t,size in ((0,0.),(POINT-.4,0.),(POINT,.55),(BANG-.34,.55),(BANG-.05,.2),(BANG,.2),(BANG+.07,9.),(BANG+.4,0.)):
        key(objs['point'],1+round(30*t),BLAST,scale=size)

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
        for t,v in [(0,-.1),(12.73,-.1),(13.3,.32),(13.65,.53),(13.95,.82),(14.3,1.1),(14.93,1.1)]:
            cmp.inputs[1].default_value=v
            cmp.inputs[1].keyframe_insert(data_path='default_value',frame=round(t*30)+1)
        trans=nodes.new('ShaderNodeBsdfTransparent');trans.location=(120,360)
        blend=nodes.new('ShaderNodeMixShader');blend.location=(470,330)
        bind(cmp.outputs[0],blend.inputs[0])
        bind(nodes.get('Principled BSDF').outputs[0],blend.inputs[1])
        bind(trans.outputs[0],blend.inputs[2])
        out=nodes.get('Material Output');out.location=(721,330)
        bind(blend.outputs[0],out.inputs[0])

def opening():
    """Once the crack is torn open the black in it gives way to the one who comes through. The game masks the body instead."""
    for slot in objs['rift'].material_slots:
        if slot.material is not mats[V0]:continue
        slot.link='OBJECT';slot.material=mats[V0].copy();slot.material.name='Beyond the crack'
        tree=slot.material.node_tree;nodes=tree.nodes
        out=nodes.get('Material Output');shown=out.inputs[0].links[0].from_socket
        clear=nodes.new('ShaderNodeBsdfTransparent');clear.location=(500,80)
        blend=nodes.new('ShaderNodeMixShader');blend.location=(720,200)
        tree.links.new(shown,blend.inputs[1]);tree.links.new(clear.outputs[0],blend.inputs[2]);tree.links.new(blend.outputs[0],out.inputs[0])
        out.location=(950,330)
        for t,v in ((0,0.),(TEAR,0.),(TEAR+.55,1.),(449/30,1.)):
            blend.inputs[0].default_value=v
            blend.inputs[0].keyframe_insert(data_path='default_value',frame=round(t*30)+1)

def picture():
    """The crack that covers the picture, one flat strip for every stroke the game draws. One unit is the height of the picture."""
    raw=(ASSETS/'fracture.bin').read_bytes()
    v=np.frombuffer(raw,'<f4',struct.unpack_from('<i',raw)[0]*8,4).reshape(-1,8).astype(float)
    a,b=v[:,:2],v[:,2:4];v=v[(np.abs((a+b)/2)<(.92,.53)).all(1)];a,b=v[:,:2],v[:,2:4]
    d=b-a;d/=np.maximum(1e-9,np.hypot(*d.T))[:,None];side=np.column_stack((-d[:,1],d[:,0]))*v[:,6:7]
    flat=np.stack((a-side,b-side,b+side,a+side),1).reshape(-1,2)
    mesh=bpy.data.meshes.new('fracture')
    mesh.from_pydata([(float(x),0.,float(z)) for x,z in flat],[],np.arange(len(flat)).reshape(-1,4).tolist())
    mesh.materials.append(mats[0])
    obj=bpy.data.objects.new('Fracture   /   the crack on the picture',mesh)
    obj.location=(0,-260,40);obj.scale=(60,)*3;obj.hide_render=True
    obj['note']='fracture.py writes this. It is drawn on the screen, not in the world.'
    collections[4].objects.link(obj)

def sequence():
    sc.frame_end=450
    for t,name in [(4.47,'II • 개안'),(6.52,'III • 현현'),(10.,'VII • 무음'),(12.59,'IX • 귀환'),(14.46,'X • 계승'),(0,'I • 전조'),(2.42,'II • 손'),(GRIP+.3,'II • 움켜쥠'),(TEAR,'III • 찢음'),(IGNITE,'IV • 검은 별'),(CRACK,'V • 균열'),(9.55,'VI • 낙하'),(POINT,'VII • 한 점'),(BANG,'VIII • 창세')]:
        sc.timeline_markers.new(name,frame=round(t*30)+1)
    for i in range(0,450,2):
        t=i/30;at,to=motion.front(t)
        aim(wide,[float(v) for v in at],[float(v) for v in to])
        key(wide,1+i,wide.location[:],wide.rotation_euler[:])
    wide.data.lens=14.46                       # 70 degrees upright, like the game
    sc.camera=wide
    sc.frame_set(1+round(6.38*30))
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
    sc['runtime']='The game plays vow.bin, written by motion.py. These actions hold the same poses. Lights and rocks are a study.'
    doc=bpy.data.texts.new('README • 창세 이전')
    doc.write("""GENESIS    /    창세 이전
Aion    •    1 Blender unit = 1 block    •    30 fps    •    450 프레임, 15초
기본 카메라 Convergence는 게임의 전면 카메라와 같은 자리에서 움직입니다. Heraldry, Crown, Rite로 형태와 정면 세부를 확인할 수 있습니다.
객체 aion의 자식으로 양팔·팔꿈치·손목·손가락 마디·경추·날개와 광륜을 배치했습니다.
모든 파트의 원점은 런타임 관절 중심과 일치합니다. 메쉬와 기본 좌표를 다시 만들려면 forge.py를 사용합니다.
게임이 재생하는 동작은 motion.py가 쓰는 vow.bin입니다. 이 파일의 키프레임을 고쳐도 게임에는 반영되지 않습니다.
편집 모드로 파트의 정점을 수정한 뒤 export_temple.py를 실행해 게임용 바이너리를 다시 생성할 수 있습니다.
가면을 덮는 두 개의 금속판은 lancetL과 lancetR입니다. 열리는 시점은 4.47초로 설정했습니다.\n화면 균열은 fracture.py가, 깨지는 유리는 mirror.py가 만듭니다. Fracture 객체는 균열의 모양을 보기 위한 것입니다.
메시는 블렌더 로컬 좌표를 사용하고 관절 중심은 사용자 정의 속성 genesis_bind에서 읽습니다.
""")
    for name in ['export_temple.py','forge.py','motion.py','fracture.py','mirror.py','firmament.py']:
        if (HOME/name).is_file():
            src=bpy.data.texts.new(name)
            src.write((HOME/name).read_text(encoding='utf-8-sig'))
def tidy():
    """The file goes to other people. It should not name the folders of the computer it was made on."""
    for img in bpy.data.images:
        for packed in img.packed_files:packed.filepath='//'+Path(packed.filepath).name
        if img.packed_files:img.filepath_raw='//'+Path(img.filepath_raw).name
    for scr in bpy.data.screens:
        for area in scr.areas:
            for sp in area.spaces:
                if sp.type=='FILE_BROWSER' and sp.params:
                    for d in (b'//'+b'-'*600,b'//'):sp.params.directory=d   # the long one wipes what the short one leaves behind
animate()
picture()
dissolve()
opening()
sequence()
bpy.context.preferences.filepaths.save_version=0
if '--preview' in sys.argv:
    sc.cycles.samples=4
    sc.render.resolution_percentage=46
    for f in [88,142,170,215,250,282,294,345,372,400]:
        sc.frame_set(f)
        sc.render.filepath=str(Path.cwd()/'work'/'atelier'/('study_%03d.png'%f))
        bpy.ops.render.render(write_still=True)
else:
    tidy()
    bpy.ops.wm.save_as_mainfile(filepath=str(HOME/'Aion.blend'),compress=True)
    if '--beauty' in sys.argv:
        sc.frame_set(222)
        sc.camera=study
        objs['rift'].hide_render=True
        for j in (2,3,4):collections[j].hide_render=True
        sc.render.resolution_x=2560
        sc.render.resolution_y=1536
        sc.cycles.samples=24
        sc.render.filepath=str(HOME/'Aion.png')
        bpy.ops.render.render(write_still=True)
