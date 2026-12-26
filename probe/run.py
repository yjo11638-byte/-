import json,urllib.request as u,re,subprocess,sys,os
g=lambda x:u.urlopen(x).read()
man=json.loads(g('https://piston-meta.mojang.com/mc/game/version_manifest_v2.json'));ver={v['id']:v['url'] for v in man['versions']}
v=json.loads(g(ver['26.2']));open('c.jar','wb').write(g(v['downloads']['client']['url']))
if '--map' in sys.argv and 0:
    want=set(open('probe/names.txt').read().split());o=json.loads(g(ver['1.20.1']));mp=g(o['downloads']['client_mappings']['url']).decode();ts=g('https://raw.githubusercontent.com/MinecraftForge/MCPConfig/master/versions/release/1.20.1/joined.tsrg').decode()
    fl={};me={};cls={};cur=None;raw=[]
    for l in mp.split('\n'):
        if l.startswith('#') or not l.strip():continue
        if not l.startswith(' '):a,b=l[:-1].split(' -> ');cls[a]=b;raw.append((b,a,[]))
        else:raw[-1][2].append(l.strip())
    P=dict(void='V',int='I',long='J',float='F',double='D',boolean='Z',byte='B',short='S',char='C')
    def ds(t):
        n=t.count('[]');t=t.replace('[]','');return '['*n+(P.get(t) or 'L'+cls.get(t,t).replace('.','/')+';')
    for ob,a,ms in raw:
        for m in ms:
            l,b=m.split(' -> ');l=re.sub(r'^\d+:\d+:','',l);q=re.match(r'(\S+) ([^\s(]+)(?:\(([^)]*)\))?',l)
            if '(' in l:me[ob.replace('.','/'),b,'('+''.join(ds(x) for x in q[3].split(',') if x)+')'+ds(q[1])]=(a,q[2])
            else:fl[ob.replace('.','/'),b]=(a,q[2])
    c=None;out={}
    for l in ts.split('\n')[1:]:
        if not l.strip():continue
        if not l.startswith('\t'):c=l.split(' ')[0]
        elif not l.startswith('\t\t'):
            p=l.strip().split(' ')
            if len(p)>=4 and p[2] in want and (c,p[0],p[1]) in me:out.setdefault(p[2],me[c,p[0],p[1]])
            elif len(p)==3 and p[1] in want and (c,p[0]) in fl:out.setdefault(p[1],fl[c,p[0]])
            elif len(p)==2 and p[1] in want and (c,p[0]) in fl:out.setdefault(p[1],fl[c,p[0]])
    for k in sorted(want):print('MAP',k,*(out.get(k) or ('?','?')))
for c in open('probe/classes.txt').read().split():
    r=subprocess.run(['javap','-protected','-cp','c.jar',c],capture_output=True,text=True);print('CLS',c);print(r.stdout if r.returncode==0 else 'MISSING')

snd=set(open('probe/sounds.txt').read().split())
r=subprocess.run(['javap','-public','-cp','c.jar','net.minecraft.sounds.SoundEvents'],capture_output=True,text=True).stdout
for l in r.split('\n'):
    m=re.search(r' (\w+);$',l)
    if m and m[1] in snd:print('SND',l.strip());snd.discard(m[1])
print('SNDMISS',snd)
r=subprocess.run(['jar','tf','c.jar'],capture_output=True,text=True).stdout
for l in r.split('\n'):
    if re.search(r'(CuboidModel|BlockModel|ItemDisplay|EntityTypes?|monster/.*(Husk|Stray|WitherSkel)|function/Command|FunctionInst|levelgen/structure/templatesystem/Struct)\w*\.class$',l):print('JAR',l)
