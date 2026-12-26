"""Generate three independent, linear, tileable shader data fields.
Requires Python 3.11+ with NumPy. No external texture files are read.
R = domain-warped interstellar gas, G = anisotropic metal, B = radiating fault network.
"""
import struct, zlib
import numpy as np
from pathlib import Path
from math import sin,cos,tau,pi,hypot
SIZE=1024
target=Path(__file__).resolve().parent.parent/'Genesis'/'assets'/'firmament.png'
target.parent.mkdir(exist_ok=True,parents=True)
rng=np.random.default_rng(2602)
Y,X=np.mgrid[0:SIZE,0:SIZE].astype(np.float32)
X/=SIZE
Y/=SIZE
def field(nx,ny=None,x=X,y=Y):
    ny=ny or nx
    lattice=rng.standard_normal((ny,nx),dtype=np.float32)
    sx=x*nx; sy=y*ny
    ix=np.floor(sx).astype(np.int32);iy=np.floor(sy).astype(np.int32)
    fx=sx-ix;fy=sy-iy
    fx=fx*fx*(3-2*fx)
    fy=fy*fy*(3-2*fy)
    a=lattice[iy%ny,ix%nx]*(1-fx)+lattice[iy%ny,(ix+1)%nx]*fx
    b=lattice[(iy+1)%ny,ix%nx]*(1-fx)+lattice[(iy+1)%ny,(ix+1)%nx]*fx
    return a*(1-fy)+b*fy
def fract(x,y,n=4,octaves=7,slope=.56):
    return sum(slope**k*field(n*2**k,x=x,y=y) for k in range(octaves))
def normal(f,mid,sigma):
    return mid+(f-f.mean())*(sigma/f.std())
def nebula():
    x=X+.061*fract(X,Y)
    y=Y+.055*fract(X,Y)
    a=fract(x,y,n=5,octaves=7,slope=.62)
    b=fract(x-.043*a,y+.039*a,n=8,octaves=6,slope=.59)
    c=np.exp(-np.abs(.86*a+b*.55)*2.14)
    ridge=.45*c+.25*c**3
    gas=.49*a+.23*b+ridge
    return normal(gas,.45,.173)
def metal():
    grain=rng.standard_normal((SIZE,SIZE),dtype=np.float32)
    rough=grain*.49+field(524)*.35+field(105,980)*.63+.12*field(16,786)+.12*field(67)
    return normal(rough,.48,.19)

def fractures():
    mask=np.zeros((SIZE,SIZE),dtype=np.float32)
    def line(a,b,w):
        dx,dy=b-a
        x0,y0=np.floor(np.minimum(a,b)-3).astype(int)
        x1,y1=np.ceil(np.maximum(a,b)+3).astype(int)
        yy,xx=np.mgrid[y0:y1,x0:x1]
        qx=xx+.5-a[0]
        qy=yy+.5-a[1]
        t=np.clip((qx*dx+qy*dy)/max(.0001,dx*dx+dy*dy),0,1)
        distance=np.hypot(qx-t*dx,qy-t*dy)
        value=np.clip(w*.5+.53-distance,0,1)
        mask[yy%SIZE,xx%SIZE]=np.maximum(mask[yy%SIZE,xx%SIZE],value)
    def split(a,b,w,depth):
        if depth<=0 or np.linalg.norm(a-b)<3.2:
            line(a,b,w)
            return
        d=b-a
        c=a+rng.uniform(.36,.67)*d+np.array([-d[1],d[0]])*rng.uniform(-.234,.234)
        split(a,c,w,depth-1); split(c,b,w*.95,depth-1)
    def fault(start,angle,length,width,depth):
        p=start
        count=max(3,int(length/rng.uniform(32,61)))
        side=rng.choice([-1,1])
        for j in range(count):
            a=angle+rng.uniform(-.63,.63)
            q=p+length/count*np.array([cos(a),sin(a)])
            w=width*(1-j*.57/count)
            split(p,q,w,4)
            if depth and j>0 and j<count-1 and rng.random()<.435:
                fault(q,a+side*rng.uniform(.63,1.17),min(length*(1-j/count)*.54,length*.32),w*.71,depth-1)
                side=-side
            p=q
    for i in range(24):
        angle=tau*(i+rng.uniform(-.32,.32))/24
        reach=SIZE*.48/max(abs(cos(angle)),abs(sin(angle)))
        fault(np.array([SIZE*.5,SIZE*.5]),angle,reach*rng.uniform(.74,1.13),rng.uniform(1.8,3.4),2)
    return mask

def chunk(t,data):
    return struct.pack('>i',len(data))+t+data+struct.pack('>I',zlib.crc32(t+data))
if __name__=='__main__':
    data=np.stack([nebula(),metal(),fractures()],axis=-1)
    data=np.rint(255*np.clip(data,0,1)).astype('uint8')
    scanlines=b''.join(b'\0'+row.tobytes() for row in data)
    target.write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>IIBBBBB',SIZE,SIZE,8,2,0,0,0))
                     +chunk(b'IDAT',zlib.compress(scanlines,9))+chunk(b'IEND',b''))
    print('R/G/B means',data.mean(axis=(0,1))/255)
    print('R/G/B std',data.std(axis=(0,1))/255)
