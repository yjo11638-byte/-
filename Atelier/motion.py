"""창세 이전  /  the motion of Aion, of the gate it tears open, of the hole and of the cameras.

Plain Python with numpy. Stage axes: x right on the screen, y away from the front camera, z up;
the caster stands at the origin and one unit is one block.

    python -I motion.py [out=folder]

writes vow.bin, the 30 Hz track genesis.Vow reads.
Frame: pin 3 | pit 4 | eye 3 | look 3 | gaze 3 | axis 3 | spin 1 | fall 1 | crack 2 | rings 4 * (radius, angle, tilt, phase)
       | joints * (quaternion xyzw, origin 3)
"""
from pathlib import Path
import struct, sys
import numpy as np
from math import sin, cos, pi, tau, sqrt, exp

V=lambda *a:np.array(a,dtype=float)
X,Y,Z=V(1,0,0),V(0,1,0),V(0,0,1)

# ---- the cue sheet, shared with genesis.Cue ----
GRIP,TEAR,IGNITE,CRACK,POINT,BANG,END=2.9,4.85,5.9,8.9,10.3,11.,15.
FIRST=.9                                      # once the hole burns, everything keeps the time of the first GENESIS film, this much later

# ---- the arms as they are modelled: hanging, backs of the hands to the viewer, thumbs inside ----
SHOULDER=(27.,53.,109.)
UPPER,LOWER=43.,45.
ELBOW=SHOULDER[2]-UPPER
WRIST=ELBOW-LOWER
# index, middle, ring, little, thumb: across (outwards), depth, below the wrist, length, radius
DIGITS=((-9.4,-.3,20.2,24.6,2.95),(-3.2,-1.,21.4,27.2,3.1),(3.1,-.8,20.6,25.2,2.95),(9.2,.2,18.3,20.6,2.6),(-8.6,1.5,6.2,21.5,3.5))
RATIO=(.44,.31,.25)
BIND={'aion':V(0,53,91),'head':V(0,53,128),'visor':V(0,42,134),'halo':V(0,64,137),'halo2':V(0,68,137),'aureole':V(0,72,137)}
SIDES=((-1,'L'),(1,'R'))
for s_,h_ in SIDES:
    BIND['lancet'+h_]=V(0.,37.7,145.)
    BIND['wing'+h_]=V(17*s_,60,114);BIND['crest'+h_]=V(18*s_,64,118);BIND['train'+h_]=V(18*s_,64,94)
    BIND['arm'+h_]=V(s_*SHOULDER[0],SHOULDER[1],SHOULDER[2])
    BIND['fore'+h_]=V(s_*SHOULDER[0],SHOULDER[1],ELBOW)
    BIND['hand'+h_]=V(s_*SHOULDER[0],SHOULDER[1],WRIST)
    for j_,(a_,d_,z_,l_,r_) in enumerate(DIGITS):
        for k_,seg_ in enumerate('abc'):
            BIND[f'digit{j_}{seg_}{h_}']=V(s_*(SHOULDER[0]+a_),SHOULDER[1]+d_,WRIST-z_-l_*sum(RATIO[:k_]))

# ---- small tools ----
def ease(a,b,t):
    x=min(1.,max(0.,(t-a)/(b-a)));return x*x*(3-2*x)
def snap(a,b,t,n=3):
    """Gone at once, settles late."""
    return 1-(1-min(1.,max(0.,(t-a)/(b-a))))**n
def swell(a,b,t,n=3):
    return min(1.,max(0.,(t-a)/(b-a)))**n
def bump(a,b,c,d,t):return ease(a,b,t)-ease(c,d,t)
def unit(v):return v/max(1e-9,np.linalg.norm(v))
class Path3:
    """Monotone cubic through authored keys: never swings past a pose that was not asked for."""
    def __init__(self,*keys):
        self.t=np.array([k[0] for k in keys],float)
        self.v=np.array([np.atleast_1d(np.asarray(k[1],float)) for k in keys])
        h=np.diff(self.t)[:,None];d=np.diff(self.v,axis=0)/h
        m=np.zeros_like(self.v)
        if len(d)>1:
            w1=2*h[1:]+h[:-1];w2=h[1:]+2*h[:-1]
            same=d[1:]*d[:-1]>0
            with np.errstate(divide='ignore',invalid='ignore'):
                mid=(w1+w2)/(w1/d[:-1]+w2/d[1:])
            m[1:-1]=np.where(same,mid,0)
        self.m=m
    def __call__(self,t):
        t=min(max(t,self.t[0]),self.t[-1])
        i=min(len(self.t)-2,max(0,int(np.searchsorted(self.t,t,'right'))-1))
        h=self.t[i+1]-self.t[i];u=(t-self.t[i])/h
        a,b=self.v[i],self.v[i+1]
        r=a*(1+2*u)*(1-u)**2+b*u*u*(3-2*u)+h*(self.m[i]*u*(1-u)**2+self.m[i+1]*u*u*(u-1))
        return r if len(r)>1 else float(r[0])
def rx(a):c,s=cos(a),sin(a);return np.array([[1,0,0],[0,c,-s],[0,s,c]])
def ry(a):c,s=cos(a),sin(a);return np.array([[c,0,s],[0,1,0],[-s,0,c]])
def rz(a):c,s=cos(a),sin(a);return np.array([[c,-s,0],[s,c,0],[0,0,1]])
def mul(a,b):return a[0]@b[0],a[0]@b[1]+a[1]
def about(tag,R):p=BIND[tag];return R,p-R@p
def put(m,p):return m[0]@p+m[1]
def frame(forward,palm):
    """Axes of a hand whose fingers run along forward and whose palm looks along palm."""
    z=-unit(forward);y=unit(palm-z*(palm@z));return np.column_stack((np.cross(y,z),y,z))
def quat(R):
    t=np.trace(R)
    if t>0:
        s=2*sqrt(t+1);q=((R[2,1]-R[1,2])/s,(R[0,2]-R[2,0])/s,(R[1,0]-R[0,1])/s,s/4)
    else:
        i=int(np.argmax(np.diag(R)));j,k=(i+1)%3,(i+2)%3
        s=2*sqrt(max(1e-12,1+R[i,i]-R[j,j]-R[k,k]));q=[0,0,0,(R[k,j]-R[j,k])/s]
        q[i]=s/4;q[j]=(R[j,i]+R[i,j])/s;q[k]=(R[k,i]+R[i,k])/s
    return np.array(q)

# ---- the gate ----
HEAVE=(3.98,4.30,4.60)                        # three pulls before it gives
gap_=Path3((0,.04),(1.2,.3),(2.1,.9),(2.36,1.3),(2.5,4.4),(2.72,7.4),(3.02,7.6),(3.2,6.4),(3.4,6.6),(3.75,7.),
    (3.96,7.1),(4.06,8.9),(4.24,8.3),(4.29,8.5),(4.41,11.6),(4.55,10.9),(4.6,11.2),(4.74,15.4),(4.84,15.),(4.93,18.),(5.04,31.),(5.2,64.),(5.4,92.),(5.66,106.),(5.8,109.),
    (6.0,128.),(6.3,205.),(6.7,300.),(15,300.))
def shiver(t,k):
    """Muscle under a load it can barely move."""
    return sin(61*t+k*2.1)*.55+sin(83.7*t+k*4.7)*.3+sin(37.3*t+k)*.35
def load(t):return ease(3.75,4.8,t)*(1-ease(5.05,5.5,t))
def gap(t):return gap_(t)+.22*load(t)*shiver(t,0.)
# height of the grip: the first hand low over the caster, the second above it; both go up as it stands
HOLD={1:Path3((0,33),(4.7,34),(4.95,37),(5.25,60),(5.6,85),(15,85)),-1:Path3((0,58),(4.7,56),(4.95,58),(5.25,75),(5.6,91),(15,91))}

# ---- the hole, and the place where everything comes back (Vision.CENTER) ----
BLAST=V(-.35,-1.46,4.69)
# The heart becomes a seed, held well below the mask. It descends as the wrists turn in.
pit_=Path3((0,(0,29,105)),(5.91,(0,29,105)),(6.48,(0,16,91)),(7.84,(0,-7,72)),(8.62,(0,-12,70)),(9.11,(0,-16,69)),(15,(0,-16,69)))
def solar(t):
    return (15.9*ease(5.98,7.88,t)+1.05*bump(7.67,8.30,8.42,8.78,t)+2.08*bump(8.80,8.95,8.97,9.32,t))*(1+.006*sin(3.1*t))

def fall(t):
    """0 while the world stands, 1 when all of it lies in the point: hole, rings and being shrink into it as one picture."""
    return 1-(1-ease(CRACK,POINT-.01,t))**1.69
def rate(t):
    """How fast it turns. What is drawn together turns faster, like a skater who pulls in the arms."""
    return ease(IGNITE,6.9,t)*(1+.35*ease(7.1,8.8,t))+6.5*ease(CRACK+.05,POINT-.1,t)**1.6
FINE=np.arange(0,END+.02,1/480)
TURNS=np.r_[0,np.cumsum([rate(t) for t in FINE])/480]
def spin(t):return float(np.interp(t,FINE,TURNS[:-1]))
def axis(t):
    """Pole of the disc. It opens towards the viewer while the rings swing into its plane, and nods like a top."""
    lean=.27+.25*ease(6.8,8.8,t)+.22*ease(CRACK,POINT-.2,t)+.04*sin(1.25*t)*ease(6.,7.5,t)
    roll=.215+.055*sin(1.02*t+.6)
    return V(sin(roll),-sin(lean)*cos(roll),cos(lean)*cos(roll))
def rings(t):
    """Radius, two angles of the plane and the turn of the four rings. They leave the hole crosswise and swing into one plane."""
    r=t-FIRST;n=axis(t);out=[];align=ease(6.05,7.64,r)
    for k in range(4):
        out.append((ease(5.23+.145*k,6.34+.11*k,r)*(40+15*k)*(1.-.31*ease(8.16+.041*k,8.93,t)),
            (1-align)*(.73*k+.24*r)+align*float(np.arctan2(n[0],n[2])),
            (1-align)*(.48+.61*k)+align*float(np.arcsin(-n[1])),
            spin(t)*(.80-.13*k)+.15*k))
    return out
def crack(t):
    """The one crack: how far it has run, in heights of the picture, and how much of it is left."""
    return 1.95*(1-(1-min(1.,max(0.,(t-CRACK)/.95)))**1.9),1-swell(9.52,POINT-.05,t,1.5)

# ---- cameras: eye and target of the front view, target of the first-person guide ----
# A single ascending crane. The eye is on the near side of the membrane until the
# tear clears. Only the blackout cuts from the hand to the rebirth.
front_eye=Path3((0,(.1,-4.1,1.78)),(.65,(3.65,-4.22,2.09)),(1.11,(4.45,-7.75,2.64)),(1.73,(5.62,-22.5,5.11)),(2.36,(4.8,-25.,3.8)),(3.41,(1.7,-20.,6.3)),
 (4.,(-.52,-13.,12.)),(4.36,(-1.18,-7.8,26)),(4.86,(-.48,12.,73.)),(5.27,(1.64,7.3,91.)),(5.53,(3.,-17.,81.)),
 (5.98,(7.,-104.,42.)),(6.42,(8.6,-127.,37.)),(7.23,(3.,-141.,44.)),(8.04,(-11.,-144.,54.)),
 (8.56,(-16.,-139.,56.)),(8.89,(-15.,-129.,54.)),(9.22,(-8.,-90.,42.)),(9.94,(1.52,-13.6,7.6)),(10.26,(1.07,-9.,5.3)),(10.77,(1.07,-9.,5.3)))
front_look=Path3((0,(0,0,1.7)),(.81,(0,0,2.28)),(1.17,(0,0,3.47)),(1.75,(0,12,12.5)),(2.6,(0,30,34)),(3.5,(.36,36,42)),
 (4.03,(.8,36,50)),(4.48,(0,56,95)),(4.87,(0,78,119)),(5.3,(0,51,131.)),(5.56,(0,44,124)),(6.06,(0,44,90)),
 (6.63,(0,45,88)),(7.5,(0,35,86)),(8.34,(0,22,82)),(8.92,(0,0,75)),(10.8,(0,0,70)))
# After the blast it stays within the land a game shows, about a hundred blocks, or there would be nothing to draw again.
return_eye=Path3((10.78,(-9,-68,22)),(11.2,(-13,-82,31)),(11.95,(-18,-104,64)),(12.6,(-15,-107,72)),(13.25,(-6,-84,58)),(13.84,(5,-33,16)),(14.16,(4.7,-17.,9.4)),(14.47,(2.86,-6.75,3.3)),(15,(1.05,-5,2.15)))
return_look=Path3((10.78,(0,0,24)),(11.3,(0,14,50)),(11.95,(0,24,50)),(12.65,(0,26,45)),(13.32,(0,22,42)),(13.95,(0,10,15)),(14.6,(0,0,2.1)),(15,(0,0,1.6)))
def front(t):
    if t>=BANG-.22:return return_eye(t),return_look(t)
    at,look=front_eye(t),front_look(t)
    hole=BLAST+(pit_(t)-BLAST)*(1-fall(t))
    return at,look+(hole-look)*ease(8.55,9.18,t)
def gaze(t):
    if t>=POINT+.15:
        # Out of the darkness the eye looks ahead, where the hands part it and the land is drawn from the feet to the
        # horizon. Then it follows the sky as that closes, up to the hole that stays, and comes back to where it looked.
        z=Path3((10.45,2.9),(11.1,14.),(11.6,19.),(12.2,8.),(12.6,8.),(13.3,46.),(13.75,50.),(14.75,1.7),(15.,1.7))(t)
        return V(0,-60.,z)
    turn=(ease(.85,2.26,t)+ease(6.58,8.42,t))*pi
    height=Path3((0,1.4),(.8,2.1),(1.6,10.),(2.3,26.),(3.2,39.),(4.10,51.),(4.91,110.),(5.5,131.),(6.35,135.),(7.48,79.),(8.7,70.),(11.,70.))(t)
    reach=Path3((0,9.),(1.6,16.),(2.3,34.),(4.1,39.),(4.92,69.),(5.45,42.),(6.35,33.),(7.44,15.),(8.75,13.),(11.,15.))(t)
    return BLAST+(V(reach*sin(turn),-reach*cos(turn),height)-BLAST)*(1-fall(t))

# ---- shapes of the hand: knuckle, middle and end joint for index..little, spread, thumb ----
def shape(knuckle,middle,end,fan,thumb,splay=0.):
    """fan opens straight fingers, splay turns the plane they bend in, so that bent ones open too.
    thumb: away from the palm, turn towards it, three joints"""
    return np.array([knuckle,splay,0,0,middle,end,fan,*thumb],float)
BLADE=shape(.02,.10,.08,.01,(.18,.5,.05,.1,.1))         # wedge driven into the slit
REACH=shape(-.16,.34,.30,.20,(.86,.2,-.1,.2,.3))        # open towards the viewer
HOOK=shape(.16,1.16,.56,.10,(.62,.05,.30,.62,.62),.30)     # over the edge
CLENCH=shape(.22,1.34,.72,.08,(.55,.05,.42,.74,.72),.24)   # the same with its whole strength
OPEN=shape(-.12,.22,.22,.17,(.92,.35,.02,.18,.2))
REST=shape(.18,.34,.26,.10,(.6,.6,.16,.3,.3))

def hands(t):
    """Wrist, direction of the fingers, direction of the palm, shape and elbow of both hands."""
    out={}
    g=gap(min(t,5.72))                      # they let go of the edges at 5.72
    for s,h in SIDES:
        d=0. if s>0 else .74                  # the second hand comes later and feels its way
        edge=s*g
        # -- grip: palm against the edge, fingers over it --
        lean=.10+.34*ease(3.9,4.9,t)+.16*ease(4.9,5.4,t)
        fw=V(s*sin(lean),-cos(lean),.10*s*(1-ease(4.6,5.3,t)));pw=V(s*cos(lean),sin(lean),0)
        hold=HOLD[s](t)
        w=V(s*(g-2.4)-s*(20.5*sin(lean)+4.2*cos(lean)),36+4.6+20.5*cos(lean)-4.2*sin(lean),hold)
        w=w+V(.25*s,.3,.35)*load(t)*shiver(t,s)
        curl=HOOK+(CLENCH-HOOK)*ease(3.9,4.5,t)
        # -- before it: through the slit --
        if s>0:
            inn=Path3((2.2,(2.,112.,40.)),(2.42,(1.5,86.,38.)),(2.66,(1.2,48.,35.)),(2.9,(1.2,41.,33.5)),(3.02,(1.6,42.,33.)),(3.22,w))
            close=snap(3.0,3.2,t,2)
            opened=ease(2.52,2.86,t)
            curls=(BLADE+(REACH-BLADE)*opened)
            f0=V(.04,-1.,-.10*opened);p0=V(1.,.05,-.35*opened)
        else:
            inn=Path3((2.9,(-1.,118.,62.)),(3.2,(-1.8,84.,60.)),(3.46,(-2.4,66.,58.)),(3.66,w))
            close=0;opened=1
            curls=BLADE+(REACH-BLADE)*.35
            f0=V(-.02,-1.,.06);p0=V(-1.,.05,.1)
        lock=ease(3.0+.62*(s<0),3.22+.46*(s<0),t)
        if t<3.22+.5*(s<0):
            q=inn(t);w=q+(w-q)*lock
        fw=f0+(fw-f0)*lock;pw=p0+(pw-p0)*lock
        fingers=[]
        for j in range(5):
            # The first hand slams down as one. The second lays finger after finger on the edge.
            wait=(.02*j if s>0 else (.30,.20,.10,0.,.36)[j])
            u=snap(3.02+wait,3.2+wait,t,2) if s>0 else snap(3.38+wait,3.56+wait,t,2)
            fingers.append(curls+(curl-curls)*u)
        elbow=V(s*1.,.45,.10+.25*ease(3.8,4.9,t)-.25*ease(5.0,5.7,t))
        # Release the rim. Pronate both hands and cup the forming sphere.
        # A staggered pair of arcs makes one hand carry the lower limb and one close on top.
        k=ease(5.54,6.52,t)
        if k>0:
            lead=t+.046*s
            atlas=Path3((5.44,(91.,51.,87.)),(6.12,(89.,37.,91.)),(6.54,(88.,28.,96.)),
                (7.22,(79.,14.,86.)),(7.82,(68.,4.,76.)),(8.45,(56.,-1.,69.)),
                (8.70,(55.,-2.,69.)),(8.99,(42.,-6.,69.)),(9.51,(34.,-9.,68.)),(10.3,(31.,-9.,67.)))(lead)
            rise=ease(6.45,8.12,lead)
            span0=sin(rise*pi*.89)*13.
            gather=ease(6.39,7.97,lead)
            clampdown=ease(8.52,9.08,lead)
            jolt=bump(8.80,8.97,8.99,9.37,t)
            c=V(s*atlas[0],atlas[1]+2.5*s*sin(rise*pi),atlas[2]+s*(span0+6.0*rise))
            # Wrists are far apart while the hands are palms-up. Fingers then turn across
            # the disc and flex from their bases to their nails, as the rings lose their tilt.
            f1=unit(V(.47*s,-.84,.35))*(1-gather)+unit(V(-s*(.14+.24*clampdown),-.89,.37-.46*s))*gather
            p1=V(-.39*s,-.59,.76)*(1-gather)+V(-s,-.11,.14-.51*s)*gather
            w=w+(c-w)*k;fw=fw+(f1-fw)*k;pw=pw+(p1-pw)*k
            elbow=elbow+(unit(V(s*.77,.28,-.83+.19*s))-elbow)*k
            for j,old in enumerate(fingers):
                u=ease(5.51+.055*j,6.31+.055*j,t)
                q=ease(6.94-.06*j,8.22-.04*j,t)
                # little finger draws in first
                tense=ease(8.38-.03*j,8.96-.025*j,lead)
                close=shape(.27,.59,.32,.101,(.68,.38,.17,.41,.35),.105)
                target=OPEN+(close-OPEN)*q
                target=target+(CLENCH-target)*tense*(.63+.08*j)
                target[0]+=.095*jolt+.032*sin(1.9*t+1.7*j+s)
                fingers[j]=old+u*(target-old)
        # Let the forces go, wrists first. Fingers extend in a wave when the sphere passes.
        if t>=BANG-.2:
            # It parts the dark like a curtain, low over the caster, and the land lies where the palms have passed.
            v=t-BANG-.03*(s<0)
            part=ease(.10,1.22,v);go=ease(1.35,3.1,v)
            w=Path3((0.,(15,-14,64)),(.28,(20,-19,59)),(.72,(47,-14,52)),(1.18,(72,0,53)),(1.7,(79,12,62)),(2.6,(70,28,80)),(4.,(64,34,90)))(v)
            w=V(s*w[0],w[1]-2.*s,w[2]+3.*s*(1-part))
            fw=V(s*(.10+.62*part-.1*go),-.80+.22*part+.2*go,-.42-.02*part+.62*go)
            pw=V(s*(.86-.62*part),-.10-.22*part,-.40-.55*part+.3*go)
            fingers=[]
            for j in range(5):
                r=ease(.04+.05*j,.62+.06*j,v)
                spread=BLADE+(REACH-BLADE)*r
                fingers.append(spread+(REST-spread)*ease(1.35+.06*j,2.7,v))
            elbow=V(s*.95,.30,-.10+.3*part)
        out[h]=(w,unit(fw),unit(pw),fingers,elbow)
    return out

def vow(t):
    e=lambda a,b:ease(a,b,t)
    v=t-BANG;reborn=t>=BANG-.2
    # -- the body: behind the hands at first, dragged through by them, then upright --
    dy=Path3((0,62),(2.45,60),(2.86,50),(3.7,52),(4.3,47),(4.8,42),(5.2,16),(5.8,2),(6.8,-1),(8.5,0),(15,0))(t)
    dz=Path3((0,-20),(2.6,-18),(3.8,-15),(4.8,-21),(5.02,-17),(5.35,-6),(5.8,3),(6.4,6),(7.4,4),(8.8,8),(15,8))(t)
    bow=Path3((0,.45),(3.6,.46),(4.75,.66),(4.95,.42),(5.26,.29),(5.65,.18),(6.14,-.005),(6.85,.06),(7.8,.24),(8.59,.34),(8.88,.40),(9.14,.06),(9.5,.16),(10.3,.30),(15,.30))(t)
    roll=.06*bump(2.4,2.9,3.4,3.9,t)-.05*bump(3.3,3.8,4.6,5.,t)
    dy+=10.3*bump(5.51,6.38,6.51,7.71,t)
    heave=sum(snap(a-.02,a+.09,t)-ease(a+.12,a+.27,t) for a in HEAVE)
    dy-=1.6*heave;bow+=.05*heave
    if reborn:
        dy=-7+3*ease(.1,1.2,v)+15*ease(1.2,3.,v);dz=-3+3*ease(.2,1.3,v)+17*ease(1.4,4,v);bow=.46-.10*ease(.2,1.2,v)-.34*ease(1.3,2.7,v);roll=0
    root=mul((np.eye(3),V(0,dy,dz)),about('aion',rx(bow*.34)@ry(roll)))
    nod=.16*sin(.9*t)*.2
    head=mul(root,about('head',rz(.10*sin(.7*t)*(1-e(6.2,7.2))+.085*bump(4.7,5.09,5.15,5.59,t))@rx(bow*.84+nod+.45*bump(4.77,5.34,5.40,6.38,t)+.17*bump(7.02,8.4,8.85,9.23,t)+.33*bump(5.43,6.30,6.51,7.8,t)+.42*bump(11.32,12.32,12.86,13.72,t))))
    approach=bump(4.89,5.64,6.51,7.84,t)+bump(11.19,11.93,13.61,14.19,t)
    head=mul((np.eye(3),V(0.,-14.6,3.0)*approach),head)
    ms={'aion':root,'head':head,'visor':head}
    # The enameled leaves part just before the main tear and seal as the hands close.
    awake=bump(4.47,5.18,8.47,9.09,t)+bump(10.99,11.51,12.64,13.74,t)
    for s,h in SIDES:
        arc=about('lancet'+h,ry(-s*.284*awake)@rz(s*.36*awake))
        ms['lancet'+h]=mul(head,mul((np.eye(3),V(s*5.12,1.15,1.42)*awake),arc))
    whirl=t+2.8*e(4.85,6.5)+3*e(CRACK,POINT)+3*ease(0,2.4,v)
    for i,tag in enumerate(('halo','halo2','aureole')):
        ms[tag]=mul(root,about(tag,ry((-1)**i*(.044+.029*i)*whirl)@rx(.095*sin(t*.76+i))))
    for s,h in SIDES:
        beat=.050*sin(t*1.22)*e(6.3,7.5)-.12*bump(8.12,8.86,8.93,9.39,t)
        spread=(e(5.12+.035*s,6.62)+beat+.16*bump(CRACK-.2,CRACK+.04,CRACK+.2,CRACK+1.,t)) if not reborn else ease(.05,1.12,v)-.47*ease(1.68,3.84,v)
        for wing,angle,turn in (('wing',.46,.65),('crest',-.49,.55),('train',.67,.43)):
            lag={'crest':.12,'wing':0.,'train':-.11}[wing]
            u=spread+lag*(bump(5.25,5.79,5.9,6.89,t)+bump(11.,11.4,11.55,12.22,t))
            ms[wing+h]=mul(root,about(wing+h,rz(s*turn*(1-u))@ry(s*angle*(1-u))))
    # -- the arms --
    pins=[gap(t)]
    for s,h in SIDES:
        w,f,p,fingers,pole=hands(t)[h]
        pins.append(HOLD[s](t))
        a=put(root,BIND['arm'+h])
        reach=np.linalg.norm(w-a);most=UPPER+LOWER-.6
        if reach>most:
            slack.append((round(t,2),h,round(float(reach-most),1)))
            w=a+(w-a)*most/reach;reach=most
        axis=unit(w-a)
        bend=pole-axis*(pole@axis)
        bend=unit(bend if np.linalg.norm(bend)>.05 else V(0,.2,-1)-axis*(V(0,.2,-1)@axis))
        foot=(UPPER**2-LOWER**2+reach*reach)/(2*reach)
        elbow=a+axis*foot+bend*sqrt(max(0,UPPER**2-foot**2))
        d=unit(elbow-a);R=frame(d,bend);ms['arm'+h]=(R,a-R@BIND['arm'+h])
        d=unit(w-elbow);side=p*(f@d)-f*(p@d)
        R=frame(d,side);ms['fore'+h]=(R,elbow-R@BIND['fore'+h])
        R=frame(f,p);ms['hand'+h]=hand=(R,w-R@BIND['hand'+h])
        wrists.append((t,h,float(np.degrees(np.arccos(np.clip(f@d,-1,1))))))
        for j,c in enumerate(fingers):
            base=hand
            if j<4:
                bends=(c[0],c[4]*(1,.97,1.,1.06)[j],c[5]);R0=ry(s*c[6]*(1.35,.35,-.55,-1.6)[j])@rz(s*c[1]*(1.2,.35,-.45,-1.3)[j])
            else:
                bends=c[9:12];R0=ry(s*c[7])@rz(-s*c[8])
            for k,seg in enumerate('abc'):
                tag=f'digit{j}{seg}{h}'
                base=mul(base,about(tag,(R0 if k==0 else np.eye(3))@rx(bends[k])))
                ms[tag]=base
    return ms,pins
slack=[];wrists=[]

NAMES=['aion','head']
for s_,h_ in SIDES:
    NAMES+=['arm'+h_,'fore'+h_,'hand'+h_]+[f'digit{j}{k}{h_}' for j in range(5) for k in 'abc']+['wing'+h_]
NAMES+=['halo','halo2']+[a+h for _,h in SIDES for a in ('crest','train')]+['aureole','visor','lancetL','lancetR']

def track():
    rows=[];last={}
    for i in range(451):
        t=i/30
        ms,pins=vow(t)
        at,to=front(t)
        row=[*pins,*pit_(t),solar(t),*at,*to,*gaze(t),*axis(t),spin(t),fall(t),*crack(t),*np.ravel(rings(t))]
        assert len(row)==HEAD
        for name in NAMES:
            R,o=ms[name];q=quat(R)
            if name in last and q@last[name]<0:q=-q
            last[name]=q;row+=[*q,*o]
        rows.append(row)
    return np.array(rows,dtype='<f4')
HEAD=39
if __name__=='__main__':
    out=Path(next((a[4:] for a in sys.argv if a.startswith('out=')),Path(__file__).resolve().parent.parent/'Genesis'/'assets'))
    data=track()
    assert np.isfinite(data).all()
    (out/'vow.bin').write_bytes(struct.pack('<iii',len(data),len(NAMES),HEAD)+data.tobytes())
    worst=max(wrists,key=lambda k:k[2])
    print(data.shape,'arm too short',len(slack),slack[:1],max(slack,key=lambda k:k[2]) if slack else '','most bent wrist %.2f s %s %.0f deg'%worst)
    print('turns of the inner ring %.1f until the crack, %.1f until the point'%tuple(spin(t)*.8/tau for t in (CRACK,POINT)))
