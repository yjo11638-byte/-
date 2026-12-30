"""Verify the exported Aion, timeline, sound and their actual mod copies.
python -I Atelier/verify_assets.py [--jar file.jar] [--mesh reexport.bin] [--track]
"""
from pathlib import Path
import argparse,struct,sys,wave
from zipfile import ZipFile
import numpy as np
HERE=Path(__file__).resolve().parent
sys.path.insert(0,str(HERE))
import motion,mirror
root=HERE.parent
assets=root/'Genesis/assets'
internal='assets/aetherfall/genesis'
resources=root/'Aetherfall/src/client/resources'/internal

def meshes(f):
    raw=f.read_bytes()
    n,=struct.unpack_from('<i',raw)
    assert n==67
    pos=4
    seen=set()
    for i in range(n):
        name,parent,x,y,z,count=struct.unpack_from('<32si3fi',raw,pos)
        pos+=52
        name=name.rstrip(b'\0').decode('ascii')
        assert name and name not in seen and -1<=parent<i and count>0 and count%3==0
        if i<len(motion.NAMES):
            assert name==motion.NAMES[i] and np.allclose((x,y,z),motion.BIND[name]),name
        seen.add(name)
        data=np.frombuffer(raw,dtype='<f4',count=10*count,offset=pos).reshape(count,10)
        assert np.isfinite(data).all()
        pos+=40*count
        yield (name,parent,x,y,z),data
    assert pos==len(raw)
if __name__=='__main__':
    p=argparse.ArgumentParser()
    p.add_argument('--jar',type=Path)
    p.add_argument('--mesh',type=Path)
    p.add_argument('--track',action='store_true')
    args=p.parse_args()
    for f in sorted(assets.iterdir()):
        if f.is_file():assert (resources/f.name).read_bytes()==f.read_bytes(),f.name
    if args.jar:
        with ZipFile(args.jar) as z:
            for f in sorted(resources.iterdir()):
                if f.is_file():assert z.read(internal+'/'+f.name)==f.read_bytes(),f.name
            assert not any('aetherfall/Probe.class' in k or 'genesis/Bench.class' in k for k in z.namelist())
        print('All game resources match the JAR.')
    parts=list(meshes(assets/'temple.bin'))
    print('Geometry:',len(parts),'parts,',sum(len(d) for k,d in parts)//3,'triangles.')
    if args.mesh:
        delta=0
        for (a,x),(b,y) in zip(parts,meshes(args.mesh),strict=True):
            assert a==b and x.shape==y.shape,(a,b)
            delta=max(delta,float(abs(x[:,:3]-y[:,:3]).max()))
        assert delta<.0001
        print('Max vertex position discrepancy:',delta)
    v=(assets/'vow.bin').read_bytes()
    assert struct.unpack_from('<iii',v)==(451,50,39)
    track=np.frombuffer(v,offset=12,dtype='<f4').reshape(451,389)
    assert np.isfinite(track).all()
    joints=track[:,39:].reshape(451,50,7)
    assert np.allclose(np.linalg.norm(joints[:,:,:4],axis=2),1,atol=1.e-5)
    assert (np.sum(joints[1:,:,:4]*joints[:-1,:,:4],axis=-1)>=-.001).all()
    if args.track:
        assert np.allclose(motion.track(),track,atol=1.e-5)
        assert not motion.slack
    panes,encoded=mirror.bake()
    assert encoded==(assets/'mirror.bin').read_bytes()
    for name in ('mirror.bin','fracture.bin'):
        f=(assets/name).read_bytes()
        assert len(f)==4+32*struct.unpack_from('<i',f)[0]
    print('Timeline: 451 samples, 50 joints;',panes,'panes.')
    for stem in ['origin','veil','height']:
        with wave.open(str(assets/(stem+'.wav')),'rb') as w:
            assert (w.getnchannels(),w.getsampwidth(),w.getframerate(),w.getnframes())==(1,2,44100,661500)
            values=np.frombuffer(w.readframes(w.getnframes()),'<i2')
            assert values[:441000].any() and not values[441000:485100].any()
            # The moving hands / rings have been swallowed. Only ground and
            # pressure return at the impact, within the first millisecond.
            if stem!='height':assert values[485100:485100+44].any()
    print('Audio: all three stems are silent from 10.000 to 11.000 seconds.')

