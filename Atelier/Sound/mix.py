"""창세 이전  /  the sound of the first film, cut to the new picture.

    python -I mix.py [out=folder]

firmament.wav is the sound under everything: a held chord, a breath, a thunderclap. The first GENESIS film was mixed from it, and that
mix provides the source. The final pass follows the hinged mask, folded wings,
and glass. One second of complete silence precedes the impact. The return from
the ground still arrives 350 ms after the near pressure wave.

Three 15 s stems (44.1 kHz, 16 bit, mono) that genesis.Resonance plays sample-locked:
    origin.wav   ground, chord and thunder, stands at the caster
    veil.wav     depth, glass and echo, at the listener
    height.wav   hands and rings, moves with them
The cues are those of genesis.Cue. 10 s to 11 s is digital zero in every stem.
"""
from pathlib import Path
import sys, wave, numpy as np
HERE=Path(__file__).resolve().parent
sys.path.insert(0,str(HERE.parent))
from motion import TEAR,CRACK,POINT,BANG,END
HUSH=BANG-1.
TARGET=Path(next((a[4:] for a in sys.argv if a.startswith('out=')),HERE.parents[1]/'Genesis/assets'))
RATE=44100
N=RATE*15
T=np.arange(N)/RATE
rng=np.random.default_rng(851001)                       # the dice of the first film. The order of the throws below is its order

# ---- the tools of the first film ----
def smooth(a,b,t=T):
    u=np.clip((t-a)/(b-a),0,1)
    return u*u*(3-2*u)
def band(x,low,high,power=4):
    """Zero-phase damping at both ends of the frequency range."""
    f=np.fft.rfftfreq(len(x),1/RATE)
    return np.fft.irfft(np.fft.rfft(x)/np.sqrt((1+(f/high)**(2*power))*(1+(low/np.maximum(.01,f))**(2*power))),n=len(x))
def source():
    with wave.open(str(HERE/'firmament.wav'),'rb') as src:
        assert (src.getframerate(),src.getnchannels(),src.getsampwidth())==(48000,2,2)
        return np.frombuffer(src.readframes(src.getnframes()),dtype='<i2').reshape(-1,2)/32768
def read(buf,seconds):
    """The recording at any speed: one place in it, in seconds, for every sample."""
    out=np.zeros((len(seconds),2));half=16
    for start in range(0,len(seconds),16000):
        idx=seconds[start:start+16000,None]*48000
        where=np.floor(idx).astype(int)+np.arange(1-half,1+half)
        dx=where-idx
        kernel=np.sinc(.78*dx)*(.5+.5*np.cos(np.pi*dx/half))
        kernel/=kernel.sum(axis=1,keepdims=True)
        out[start:start+len(idx)]=np.einsum('ij,ijk->ik',kernel,buf[where.clip(0,len(buf)-1)])
    return out
def spray(length,low,high,dice=None):
    z=band((dice or rng).normal(size=length),low,high,2)
    return z/np.std(z)
def reflections(length):
    size=int(length*RATE)
    z=spray(size,110,6400)*np.exp(-5.*np.arange(size)/size)
    z[:round(.032*RATE)]=0.
    return z/np.linalg.norm(z)
def tail(x,z):
    """Diffuse early and late returns of the foley, kept out of the dry stem."""
    n=len(x)+len(z)
    return np.fft.irfft(np.fft.rfft(x,n)*np.fft.rfft(z,n),n)[:len(x)]
def strike(track,when,decay,strength,low,high,attack=.001,dice=None):
    j=round(when*RATE)
    stop=min(len(track),j+round(6*decay*RATE))
    t=np.arange(stop-j)/RATE
    shape=np.exp(-t/decay)*smooth(0,attack,t)*smooth(t[-1],t[-1]*.89,t)
    track[j:stop]+=strength*shape*spray(len(t),low,high,dice)
def glint(track,when,pitch,amount,decay):
    """An inharmonic cluster in the shape of a glass stress sound."""
    j=round(when*RATE)
    stop=min(len(track),j+round(6*decay*RATE))
    t=np.arange(stop-j)/RATE
    for k,gain in [(1.,1.),(1.026,.44),(1.478,.32),(2.173,.19),(3.34,.115)]:
        track[j:stop]+=(gain*amount*smooth(0,.0025,t)*np.exp(-t*k/decay)*np.sin(2*np.pi*pitch*(k*t-.00016*np.exp(-t/.016))))

# ---- the parts of the first film, on its own clock: rift 2.0, chord 3.4, lock 7.9, nothing 9.3, flash 10, thunder 10.35 ----
def first():
    buf=source()
    chord=read(buf,np.interp(T,[0,1.9,3.5,8,9.3,10.35,15],[.46,2.66,3.5,8,9.41,10.397,15.047]))
    level=np.interp(T,[0,.3,1.6,2.4,3.4,5,8,9.3,10.35,13,15],[0,19,7,2,.70,.67,.69,.64,1.13,1.52,1.60])
    chord=np.stack([band(channel*level,28,16700) for channel in chord.T])
    glass,grit,rift,ring,lock,intake,thunder,shards=np.zeros((8,N))
    # Filaments of light, then the irregular sound of grit rising.
    glint(glass,.21,1831,.006,.74);glint(glass,.53,3710,.0026,.59)
    strike(glass,.03,.55,.012,140,930,.34)
    for _ in range(34):
        at=rng.uniform(.42,2.19)
        strike(grit,at,rng.uniform(.004,.04),rng.uniform(.002,.009)*at,280,rng.uniform(750,3900))
    # A deep crack at the onset of the rift. Smaller fragments shear above it.
    strike(rift,1.81,.32,.053,98,430,.219)
    strike(rift,2.015,.09,.013,480,6900,.007)
    strike(rift,2.017,.49,.068,40,97,.127)
    for at in [2.078,2.19,2.263,2.31,2.54]:strike(rift,at,.067,.018,195,rng.uniform(950,2800))
    # A distant scratch of bronze accelerates toward the alignment.
    ring+=.007*spray(N,820,2820)*smooth(5.1,7.89)*smooth(8.01,7.89)
    glint(lock,7.891,823,.029,.37)
    strike(lock,7.885,.073,.042,390,5600)
    strike(lock,7.875,.14,.078,62,165)
    for _ in range(9):strike(lock,rng.uniform(8.12,8.85),.025,.024,770,3260)
    intake+=.022*spray(N,390,3070)*smooth(8.28,9.22)*smooth(9.3,9.22)
    # A tiny bright pressure release is heard at the flash. The thunder is delayed.
    glint(thunder,10.006,2251,.014,.105)
    strike(thunder,10.005,.016,.024,1400,9600)
    strike(thunder,10.350,.14,.091,85,386,.003)
    strike(thunder,10.352,.054,.046,560,6300)
    strike(thunder,10.385,.37,.037,170,1170,.048)
    for at in [10.549,10.58,10.79,11.026,11.1,11.21,11.5,11.76]:strike(thunder,at,.1,.018/(at-9.85),240,1820)
    for _ in range(13):
        at=rng.uniform(12.03,14.25)
        glint(shards,at,rng.uniform(1940,4180),.003*(15-at)/3,rng.uniform(.084,.36))
    near,far=reflections(1.48),reflections(1.74)
    return buf,chord,glass,grit,rift,ring,lock,intake,thunder,shards,near,far

# ---- the cut ----
def later(x,seconds):
    k=round(seconds*RATE)
    return np.concatenate([np.zeros(k),x[:N-k]]) if k else x.copy()
EDGES=(42,80,135,190,270,375,560,800,1300)
def split(x):
    """Bands that add up to x again."""
    f=np.fft.rfftfreq(N,1/RATE);X=np.fft.rfft(x);below=[1/(1+(f/e)**14) for e in EDGES]
    return [np.fft.irfft(X*k,N) for k in [below[0]]+[b-a for a,b in zip(below,below[1:])]+[1-below[-1]]]
def recut(channels,joints,last):
    """Plays the held chord again from an earlier place. joints: (from, to, delay before it), the latest one first.
    Two takes of one tone cancel when they meet out of step, so every band is moved a few milliseconds until it falls in step,
    and the loudness of the overlap is held whatever they still have in common."""
    out=np.zeros_like(channels);bands=[split(x) for x in channels];report=[]
    for b in range(len(EDGES)+1):
        pair=[x[b] for x in bands];mid=.5*(pair[0]+pair[1])
        centre=(EDGES[b-1] if b else 28);reach=min(.016,.62/centre)          # a little more than half a period either way
        now=last;y=[later(x,now) for x in pair]
        for a,z,delay in joints:
            i,j=round(a*RATE),round(z*RATE);ref=mid[i-round(now*RATE):j-round(now*RATE)];best=(-2,0)
            for k in range(round(max(0,delay-reach)*RATE),round((delay+reach)*RATE)+1,max(1,int(RATE/centre/60))):
                q=mid[i-k:j-k];c=np.dot(ref,q)/np.sqrt(np.dot(ref,ref)*np.dot(q,q)+1e-18)
                if c>best[0]:best=(c,k)
            c,k=best;w=smooth(a,z);norm=np.sqrt(w*w+(1-w)**2+2*max(0,c)*w*(1-w))
            y=[(w*u+(1-w)*later(x,k/RATE))/norm for u,x in zip(y,pair)];now=k/RATE
            report.append('%5.0f Hz at %.1f s: %+.1f ms, r=%.2f'%(centre,.5*(a+z),1000*(now-delay),c))
        for o,u in zip(out,y):o+=u
    return out,report
SHIFT=BANG-10.                                                                     # the first film's flash was at 10 s
CHORD=TEAR-3.42                                                                    # and its chord came in at 3.42 s: now it comes as the sky gives way
def render():
    buf,chord,glass,grit,rift,ring,lock,intake,thunder,shards,near,far=first()
    (left,right),report=recut(chord,((5.72,6.08,CHORD),(3.30,3.72,.35),(1.55,2.05,0.)),SHIFT)
    # While the hands strain, the recording's own swell, at its own pitch: an octave above the slowed one that opens the rift.
    swell=read(buf,np.clip(T-CHORD,0,15))
    swell=[band(x*np.interp(T-CHORD,[2.3,2.6,3.0,3.3],[4.,3.6,2.8,1.9])*smooth(3.62,4.7)*smooth(TEAR-.03,TEAR-.13),75,16700) for x in swell.T]
    left,right=left+swell[0],right+swell[1]
    center,space=.5*(left+right),.5*(left-right)
    bass=band(center,25,117,2)
    foley=grit+later(rift,.34)+later(lock,SHIFT)+later(thunder,SHIFT)
    detail=glass+later(intake,SHIFT)+later(shards,SHIFT)
    dice=np.random.default_rng(2360)
    for _ in range(9):
        at=dice.uniform(1.9,2.5)
        strike(foley,at,dice.uniform(.004,.04),dice.uniform(.002,.009)*2.1,280,dice.uniform(750,3900),dice=dice)
    # ---- the hands: the deep crack of the rift again, and bronze that carries weight ----
    hands=np.zeros(N)
    def blow(when,deep,body,bright,ring=0.,pitch=219.,lead=.05):
        strike(hands,when-lead,.34,deep,40,97,lead,dice);strike(hands,when-.008,.15,body,98,430,.008,dice)
        strike(hands,when-.002,.055,bright,480,5200,.002,dice)
        if ring:glint(hands,when,pitch,ring,.30)
    blow(3.19,.050,.040,.017,.013)                                                 # the first hand has the edge
    for at,s in ((3.55,.010),(3.65,.010),(3.75,.011),(3.85,.012),(3.91,.016)):     # the fingers of the other
        strike(hands,at,.067,s,195,dice.uniform(950,2800),dice=dice);strike(hands,at-.004,.05,s*.9,90,240,.004,dice)
    for at,s in ((3.98,.40),(4.30,.55),(4.60,.75)):                                 # three pulls
        strike(hands,at-.02,.26,.062*s,98,430,.16,dice);strike(hands,at,.32,.066*s,40,97,.10,dice)
        a=round(at*RATE);z=round(.34*RATE);u=np.arange(z)/RATE
        hands[a:a+z]+=.015*s*spray(z,620,2820,dice)*smooth(0,.12,u)*smooth(.34,.16,u)
        for q in dice.uniform(.05,.26,3):strike(hands,at+q,.05,.013*s,195,dice.uniform(950,2800),dice=dice)
    strike(hands,TEAR-.215,.36,.055,98,430,.215,dice)                              # and the sky gives way
    blow(TEAR,.150,.105,.050,.026,164.4)
    for q in np.sort(dice.uniform(.03,.75,14)):strike(hands,TEAR+q,.067,.040*(1-.8*q),195,dice.uniform(950,3300),dice=dice)
    height=hands+later(ring,SHIFT)
    whole=foley+detail+height
    echo=tail(whole*(T<POINT),near)*(T<POINT)+tail(whole*(T>=BANG),far)*(T>=BANG)
    # Preserve the presence of the celestial bass at a distance.
    origin=.79*center-.18*bass+foley
    veil=.21*center+.18*bass+.32*space+detail+.24*echo
    # Two counterweights lock above the mask. Folded metal follows them outwards.
    die=np.random.default_rng(129054)
    machinery=np.zeros(N)
    for at,amount in ((4.58,.032),(5.16,.069),(5.30,.026)):
        strike(machinery,at-.015,.115,amount,134,508,.016,die)
        strike(machinery,at,.074,.44*amount,860,3420,.003,die)
    for j in range(3):
        at=5.46+.17*j
        strike(machinery,at-.13,.43,.037-j*.007,47,186,.24,die)
        strike(machinery,at,.17,.016-j*.002,337,1280,.089,die)
    strike(machinery,6.14,.59,.049,38,96,.28,die)
    height+=machinery
    veil+=.27*tail(machinery,near)
    # Thin out the high end before the last low pressure is swallowed. The
    # picture keeps moving for 300 ms after silence has begun.
    dark=smooth(8.91,9.68)*smooth(BANG,BANG-.2)
    crush=np.zeros(N)
    strike(crush,9.02,.59,.083,35,92,.34,die)
    # A pressure wave in the chest at the server hit, then the original far return.
    strike(crush,BANG,.33,.125,32,86,.012,die)
    strike(crush,BANG,.16,.071,91,245,.006,die)
    strike(crush,BANG+.042,.18,.019,294,927,.031,die)
    strike(crush,BANG+.305,.62,.065,33,92,.083,die)
    pressure=band(crush,25,1500)
    origin+=pressure*.63
    veil+=pressure*.37+.28*tail(pressure*(T>=BANG),far)
    envelope=smooth(0,.05)*smooth(END,END-1.1)*(smooth(HUSH,HUSH-.19)+smooth(BANG,BANG+.004))
    def finish(x):
        dry=x*(1.-dark)+band(x,25,135,3)*dark
        return dry*envelope*GAIN
    stems={k:finish(x) for k,x in (('origin',origin),('veil',veil),('height',height))}
    # Link the limiter across all three emitter positions for the strongest mono fold-down.
    total=sum(abs(x) for x in stems.values())
    peak=min(1.,.935/np.max(total))
    return {k:v*peak for k,v in stems.items()},report
GAIN=1.12898                                                                       # that of the first film: just as loud

if __name__=='__main__':
    stems,report=render()
    print('\n'.join(report))
    TARGET.mkdir(exist_ok=True,parents=True)
    for name,x in stems.items():
        pcm=np.rint(x*32767)
        assert np.abs(pcm).max()<32767 and not pcm[round(HUSH*RATE):round(BANG*RATE)].any()
        with wave.open(str(TARGET/(name+'.wav')),'wb') as dst:
            dst.setparams((1,2,RATE,0,'NONE','not compressed'))
            dst.writeframes(pcm.astype('<i2').tobytes())
    x=sum(stems.values());print('peak of the sum %.3f, of the parts together %.3f'%(np.abs(x).max(),sum(np.abs(v) for v in stems.values()).max()))
    level=lambda v,a,b:20*np.log10(np.sqrt(np.mean(v[round(a*RATE):round(b*RATE)]**2))+1e-9)
    for a,b in [(0,1.6),(1.6,2.3),(2.3,3.1),(3.15,3.5),(3.5,3.95),(3.95,4.8),(4.85,5.3),(5.3,6),(6,8.85),(8.88,9),(9,10.2),(11,11.3),(11.35,11.7),(11.7,13),(13,14),(14,15)]:
        print('%5.2f-%5.2f  %6.1f dB'%(a,b,level(x,a,b)),'  '.join('%s %6.1f'%(k,level(v,a,b)) for k,v in stems.items()))
