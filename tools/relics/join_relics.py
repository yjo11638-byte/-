"""Puts newly made relics into an existing relics.bin and leaves the old ones as they are, byte for byte.
python join_relics.py OLD.bin NEW.bin TARGET.bin      a relic of NEW replaces the one with the same name
"""
import struct, sys
from pathlib import Path
def read(path):
    b=Path(path).read_bytes(); n,=struct.unpack_from('<i',b,0); at=4; head=[]
    for _ in range(n): name,*x=struct.unpack_from('<32s4i',b,at); head.append((name.rstrip(b'\0').decode(),x)); at+=48
    nv,=struct.unpack_from('<i',b,at); at+=4; v=b[at:at+32*nv]; at+=32*nv; ni,=struct.unpack_from('<i',b,at); at+=4
    return head,v,struct.unpack_from(f'<{ni}I',b,at)
old,new=read(sys.argv[1]),read(sys.argv[2]); names={n for n,_ in new[0]}; head=[]; V=[]; I=[]; nv=0
for h,v,i in ((([x for x in old[0] if x[0] not in names]),old[1],old[2]),new):
    for name,(f,c,lf,lc) in h:
        row=[]
        for first,count in ((f,c),(lf,lc)):
            k=i[first:first+count]; lo,hi=min(k),max(k); row+=[len(I),count]; V.append(v[32*lo:32*(hi+1)]); I+=[x-lo+nv for x in k]; nv+=hi+1-lo
        head.append(struct.pack('<32s4i',name.encode(),*row))
data=struct.pack('<i',len(head))+b''.join(head)+struct.pack('<i',nv)+b''.join(V)+struct.pack('<i',len(I))+struct.pack(f'<{len(I)}I',*I)
Path(sys.argv[3]).write_bytes(data); print(len(head),'relics',nv,'vertices',len(I)//3,'triangles',len(data),'bytes')
