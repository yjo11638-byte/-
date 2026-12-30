"""The crack of the first GENESIS film, the same bolts, enlarged until they cover the whole picture.

There they were painted into the blue channel of firmament.png and laid around the hole, as wide
as half the height of the picture. This file replays the very same dice, so knee for knee it is
that crack. But it keeps the bolts as strokes: they stay sharp at the new size, they can grow out
of the hole, and they carry one more generation of twigs where enlarging alone would leave gaps.
Coordinates are heights of the picture, measured from the hole.

    python -I fracture.py [out=file] [grow=number]

fracture.bin, little endian
  int  strokes
  stroke  8 floats   ax ay bx by   birth a, birth b   half width, generation
Birth is the distance the front has to run before that point opens.
"""
from pathlib import Path
from math import cos,sin,tau,hypot,dist
import random,struct,sys
import numpy as np
sys.path.insert(0,str(Path(__file__).resolve().parent))
import firmament
SIZE=firmament.SIZE
arg=lambda k,d:next((a[len(k)+1:] for a in sys.argv if a.startswith(k+'=')),d)
GROW=float(arg('grow',2.34))         # heights of the picture across the old square. It was 0.92 in the first film
strokes=[]                           # a, b, born a, born b, width, generation, in pixels of the old square

def original():
    """firmament.fractures(), dice for dice, but the lines are kept instead of painted."""
    rng=firmament.rng
    firmament.nebula();firmament.metal()                # they roll the same dice first
    twigs=[]
    def split(a,b,w,depth,out):
        if depth<=0 or np.linalg.norm(a-b)<3.2:out.append((a,b,w));return
        d=b-a
        c=a+rng.uniform(.36,.67)*d+np.array([-d[1],d[0]])*rng.uniform(-.234,.234)
        split(a,c,w,depth-1,out);split(c,b,w*.95,depth-1,out)
    def fault(start,angle,length,width,depth,born):
        p=start;count=max(3,int(length/rng.uniform(32,61)));side=rng.choice([-1,1])
        for j in range(count):
            a=angle+rng.uniform(-.63,.63)
            q=p+length/count*np.array([cos(a),sin(a)])
            w=width*(1-j*.57/count);out=[];split(p,q,w,4,out)
            for u,v,k in out:
                d=float(np.linalg.norm(v-u));strokes.append((*u,*v,born,born+d,k,2-depth));born+=d
            bare=True
            if depth and j>0 and j<count-1 and rng.random()<.435:
                fault(q,a+side*rng.uniform(.63,1.17),min(length*(1-j/count)*.54,length*.32),w*.71,depth-1,born)
                side=-side;bare=False
            twigs.append((q,a,length*(1-j/count),w,2-depth,born,side if bare else -side,j==count-1))
            p=q
    for i in range(24):
        angle=tau*(i+rng.uniform(-.32,.32))/24
        reach=SIZE*.48/max(abs(cos(angle)),abs(sin(angle)))
        fault(np.array([SIZE*.5,SIZE*.5]),angle,reach*rng.uniform(.74,1.13),rng.uniform(1.8,3.4),2,0.)
    return twigs

def enlarge(twigs):
    """At the new size there is room for finer twigs, and the bolts run on until they are out of the picture."""
    dice=random.Random(2602);U=dice.uniform
    def rough(a,b,levels):
        d=(b[0]-a[0],b[1]-a[1])
        if levels<=0 or hypot(*d)<2.2:return [b]
        f=U(.36,.67);k=U(-.234,.234);c=(a[0]+f*d[0]-k*d[1],a[1]+f*d[1]+k*d[0])
        return rough(a,c,levels-1)+rough(c,b,levels-1)
    def grow(p,angle,length,width,depth,born,gen,step):
        count=max(2,int(length/step/U(.8,1.25)));side=dice.choice((-1,1))
        for j in range(count):
            a=angle+U(-.63,.63);q=(p[0]+length/count*cos(a),p[1]+length/count*sin(a));w=width*(1-.6*j/count)
            line=[p]+rough(p,q,4)
            for u,v in zip(line,line[1:]):
                d=dist(u,v);strokes.append((*u,*v,born,born+d,w,gen));born+=d
            if depth and dice.random()<.42 and j<count-1:
                grow(q,a+side*U(.6,1.15),length*(1-j/count)*.5,w*.72,depth-1,born,gen+1,step*.8);side=-side
            p=q
    for q,a,left,w,gen,born,side,last in twigs:
        r=hypot(q[0]-SIZE/2,q[1]-SIZE/2)/SIZE
        out=np.arctan2(q[1]-SIZE/2,q[0]-SIZE/2)
        if last and gen==0:grow(tuple(q),float(out),SIZE*.26,w*.95,2,born,1,38)         # runs on, for very wide pictures
        elif r>.10 and dice.random()<.36+.5*min(1,r/.4)*(gen<2):
            grow(tuple(q),a+side*U(.55,1.2),U(20,62)*(.6+.9*min(1,r/.4)),w*.52,int(gen<2),born,3,17)

if __name__=='__main__':
    dest=Path(arg('out',Path(__file__).resolve().parent.parent/'Genesis'/'assets'/'fracture.bin'))
    dest.parent.mkdir(parents=True,exist_ok=True)
    twigs=original();old=len(strokes);enlarge(twigs)
    v=np.array(strokes,'<f4');k=GROW/SIZE
    v[:,:4]=(v[:,:4]-SIZE/2)*k;v[:,[1,3]]*=-1;v[:,4:6]*=k;v[:,6]*=k/2
    v=v[np.hypot(v[:,0]/1.75,v[:,1]/1.25)<1]
    dest.write_bytes(struct.pack('<i',len(v))+v.tobytes())
    if 'check' in sys.argv:
        blue=firmament.np.zeros((SIZE,SIZE));Y,X=np.mgrid[0:SIZE,0:SIZE]+.5
        for ax,ay,bx,by,_,_,w,_ in strokes[:old]:
            x0,x1=int(max(0,min(ax,bx)-4)),int(min(SIZE,max(ax,bx)+4));y0,y1=int(max(0,min(ay,by)-4)),int(min(SIZE,max(ay,by)+4))
            if x0>=x1 or y0>=y1:continue
            qx,qy=X[y0:y1,x0:x1]-ax,Y[y0:y1,x0:x1]-ay;dx,dy=bx-ax,by-ay
            t=np.clip((qx*dx+qy*dy)/max(1e-4,dx*dx+dy*dy),0,1)
            blue[y0:y1,x0:x1]=np.maximum(blue[y0:y1,x0:x1],np.clip(w*.5+.53-np.hypot(qx-t*dx,qy-t*dy),0,1))
        from PIL import Image
        real=np.asarray(Image.open(firmament.target))[...,2]/255
        mid=(slice(100,924),)*2
        print('difference to the crack of the first film: mean %.5f, largest %.3f'%(abs(real-blue)[mid].mean(),abs(real-blue)[mid].max()))
    mid=(v[:,:2]+v[:,2:4])/2;long=np.hypot(*(v[:,2:4]-v[:,:2]).T);seen=(abs(mid[:,0])<.889)&(abs(mid[:,1])<.5)
    h,_,_=np.histogram2d(mid[:,0],mid[:,1],bins=(16,9),range=((-.889,.889),(-.5,.5)),weights=long)
    print(old,'old strokes,',len(v),'in all,',int(seen.sum()),'inside 16:9,',dest.stat().st_size,'bytes, empty fields of 144:',int((h<.02).sum()),'last',v[:,5].max().round(2))
    print('widths at 1080p: %.1f-%.1f px'%tuple(np.percentile(v[seen,6]*2*1080,(5,99))),'corners open at',['%.2f'%min(v[(v[:,0]*x>.75)&(v[:,1]*y>.40),4]) for x,y in ((1,1),(1,-1),(-1,1),(-1,-1))])
