"""Bake a single connected radial fracture. Each pane has its own centre of mass,
rotation axis, bevel distance and optical variation. Coordinates in viewport heights.
One triangle fan per shard. The borders match before the shock arrives.
"""
from math import pi,tau,cos,sin,dist
from pathlib import Path
from random import Random
import struct
def signed(a,b,c):
    return (b[0]-a[0])*(c[1]-a[1])-(b[1]-a[1])*(c[0]-a[0])
def bake():
    rnd=Random(86027)
    # Correlated distances produce long radial faults. Short cross-fractures
    # grow on opposite sides at different rates.
    count=41
    angles=sorted([(j+rnd.uniform(-.385,.385))*tau/count for j in range(count)])
    layers=[[(0.,0.)]*count]
    for n,r in enumerate((.078,.145,.240,.39,.635,.98,1.54,2.48,4.12,7.5)):
        layer=[]
        for j,a in enumerate(angles):
            span=min((a-angles[(j-1)%count])%tau,(angles[(j+1)%count]-a)%tau)
            q=a+span*rnd.uniform(-.29,.29)+.025*sin(n*.65+a*4.)
            radius=r*rnd.uniform(.847,1.159)
            layer.append((radius*cos(q),radius*sin(q)))
        layers.append(layer)
    shards=[]
    for n,(inside,outside) in enumerate(zip(layers,layers[1:])):
        for j in range(count):
            a,b,c,d=inside[j-1],outside[j-1],outside[j],inside[j]
            if not n:shards.append((a,b,c));continue
            # Cut concave panes along their inside diagonal. Else choose between
            # trapezoids, lanceolate triangles, and narrow splinters.
            p=min(signed(a,b,c),signed(c,d,a))
            q=min(signed(a,b,d),signed(b,c,d))
            if min(p,q)>0 and rnd.random()>.44:
                shards.append((a,b,c,d))
            elif p>0 and (q<=0 or rnd.random()<.5):
                shards.extend([(a,b,c),(a,c,d)])
            else:
                assert q>0,(p,q,n,j)
                shards.extend([(a,b,d),(b,c,d)])
    data=bytearray()
    for poly in sorted(shards,key=lambda p:-dist(p[0],(0,0))):
        c=tuple(sum(p[k] for p in poly)/len(poly) for k in range(2))
        k=rnd.random()
        theta=rnd.uniform(-pi,pi)
        for a,b in zip(poly,poly[1:]+poly[:1]):
            h=signed(a,b,c)/dist(a,b)
            assert h>0.
            for x,margin in ((a,0.),(b,0.),(c,h)):
                data.extend(struct.pack('<8f',*x,*c,margin,k,cos(theta),sin(theta)))
    return len(shards),struct.pack('<i',len(data)//32)+data
if __name__=='__main__':
    n,data=bake()
    target=Path(__file__).resolve().parents[1]/'Genesis'/'assets'/'mirror.bin'
    target.parent.mkdir(parents=True,exist_ok=True)
    target.write_bytes(data)
    print(n,'independent panes,',len(data),'bytes')

