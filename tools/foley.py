"""Render spatial one-shot effects from the production's own firmament.wav.
No new sound events, background music, or extra runtime voices are required.
Run after art.py if regenerating the HUD. Requires NumPy and ffmpeg.
"""
from pathlib import Path
import wave, subprocess
import numpy as np

here = Path(__file__).resolve().parent
dest = here.parent / 'src/main/resources/assets/aetherfall/sounds'
rate = 48000
with wave.open(str(here/'firmament.wav')) as wav:
    assert wav.getframerate() == rate and wav.getsampwidth()==2
    stock=np.frombuffer(wav.readframes(wav.getnframes()),'<i2').reshape(-1,wav.getnchannels()).mean(axis=1)/32768.

def render(key,duration):
    rng=np.random.default_rng(1919+key)
    hz=2*np.pi/rate
    t=np.arange(round(duration*rate))/rate
    signal=np.zeros_like(t)
    def grain(offset, speed, at, level, attack, decay):
        u=np.maximum(0,t-at)
        x=np.interp((offset+speed*u)*rate,np.arange(len(stock)),stock)
        env=(1-np.exp(-u/attack))*np.exp(-u/decay)
        x=(x-np.mean(x))*env
        signal[:]+=x*(level/max(.0001,np.max(abs(x))))
    def body(at,f0,f1,level,length,curve=34,attack=.003):
        u=np.maximum(0,t-at)
        phi=hz*rate*(f1*u+(f0-f1)*(1.-np.exp(-curve*u))/curve)
        signal[:]+=np.sin(phi)*level*(1.-np.exp(-u/attack))*np.exp(-u/length)
    def metal(at,pitch,level,decay):
        for harmonic,amp in [(1.,.38),(1.492,.26),(2.437,.21),(3.22,.10),(5.637,.05)]:
            freq=pitch*harmonic
            body(at+rng.random()*.003,freq*1.024,freq,level*amp,decay/np.sqrt(harmonic),142,.001)
    def sweep(at,level,peak,low,high,end):
        n=rng.normal(size=len(t))
        fft=np.fft.rfft(n)
        axis=np.fft.rfftfreq(len(n),1/rate)
        noise=np.fft.irfft(fft*np.exp(-np.power(axis/high,2))*(1-np.exp(-np.power(axis/low,2))),n=len(n))
        u=t-at
        envelope=np.where(u<peak,np.clip(u/peak,0,1)**2,np.exp(-np.maximum(0,u-peak)/end))
        signal[:]+=level*noise/(np.std(noise)*3.2)*envelope
    if key==11:
        sweep(0,.57,.057,340,5400,.071)
        body(.025,446,49,.62,.111,34)
        grain(2.08,-2.1,.037,.83,.004,.119)
        metal(.047,1187,.30,.279)
        body(.049,187,51,.68,.145,30)
        sweep(.012,.38,.127,96,810,.085)
        grain(4.4,.74,.085,.25,.05,.25)
    elif key==12:
        grain(7.4,-.45,0,.69,.105,.68)
        body(.03,123,41,.57,.74,3.3,.048)
        body(.025,61,31,.30,.96,1.9,.079)
        grain(7.94,-.63,.42,.33,.21,.56)
        body(.06,138,43,.25,.84,3.2,.15)
        sweep(0,.59,.33,54,620,.49)
        for i in range(4):
            sweep(.31+i*.46,.29*(.87**i),.097,370,2030,.22)
    elif key==13:
        grain(7.74,1.65,0,.6,.019,.126)
        sweep(.001,.37,.038,380,4170,.085)
        body(.035,232,72,.64,.18,23)
        grain(4.18,-1.4,.082,.43,.057,.152)
        body(.003,336,86,.36,.114)
        for i in range(5):
            metal(.009+i*.019,902+rng.uniform(-248,301),.32-i*.04,.167)
        grain(3.36,-.68,.027,.29,.076,.267)
    elif key==14:
        sweep(0,.51,.084,214,4851,.13)
        grain(9.1,-1.49,0,.52,.046,.13)
        body(0,523,68,.36,.139,26)
        for j in range(3):
            sweep(.033*j,.32-.054*j,.069+.019*j,160+j*80,1850,.09)
        body(.108,181,68,.39,.167)
    elif key==15:
        grain(6.23,-.65,0,.62,.21,.43)
        grain(5.62,.78,.335,.6,.024,.5)
        body(.30,154,59,.54,.38,24)
        sweep(0,.44,.387,106,2308,.249)
        metal(.37,466,.31,.44)
        sweep(.018,.49,.335,68,432,.42)
        grain(3.39,-.77,.37,.22,.25,.45)
        body(.372,82,48,.34,.56,5)
    elif key==16:
        grain(9.,-.82,0,.61,.034,.34)
        sweep(.006,.43,.128,770,4230,.105)
        body(.012,260,73,.41,.167)
        # Mechanical escapement winds down before the frozen interval.
        for index,at in enumerate([.007,.084,.189,.344]):
            grain(10.147,2.5-index*.208,at,.57,.001,.013)
            metal(at,1341-index*47,.22,.052)
            body(at,390,109,.31,.036,52)
        metal(.346,752,.4,.28)
        body(.347,149,54,.6,.26)
        grain(8.55,-1.71,.40,.3,.019,.17)
    elif key==20:
        grain(10.12,1.49,.003,.67,.001,.052)
        body(.004,272,59,.49,.076,49)
        sweep(.0,.38,.012,262,4197,.038)
        body(.018,152,67,.58,.079,46)
    elif key==24:
        body(0,228,43,.68,.111)
        grain(4.83,-1.81,.008,.7,.019,.074)
        sweep(0,.58,.036,57,1210,.082)
        sweep(.033,.29,.066,213,2140,.145)
    elif key==25:
        grain(5.63,1.1,0,.62,.009,.132)
        body(0,415,74,.46,.104)
        metal(.02,1280,.27,.18)
        sweep(0,.4,.025,338,3456,.135)
        grain(5.05,-.64,.093,.32,.033,.17)
    elif key==26:
        grain(10.14,1.2,.003,.62,.002,.156)
        sweep(.004,.38,.019,959,5870,.052)
        for i in range(14):
            k=rng.uniform(.003,.283)
            metal(k,rng.uniform(889,2347),.27*(1-k*2.6),rng.uniform(.042,.213))
        body(.060,139,47,.77,.29,22)
        sweep(.034,.67,.086,78,560,.237)
        grain(4.3,.63,.068,.47,.039,.303)
    else: raise ValueError(key)
    # Sparse non-periodic reflections. Keep the attack dry and the end at zero.
    wet=np.zeros_like(signal)
    for n in range(21):
        dt=int(rate*(.023+.012*n+rng.uniform(0,.009)))
        wet[dt:]+=signal[:-dt]*(.106*np.exp(-n*.09)*(-1 if n%3==0 else 1))
    y=signal+wet
    # Broad damping above the glass resonance. Preserve space between repeated impacts.
    band=np.fft.rfftfreq(len(y),1/rate)
    y=np.fft.irfft(np.fft.rfft(y)/np.sqrt(1+(band/4580)**6),len(y))
    y*=np.clip(t/.001,0,1)*np.clip((duration-t)/.065,0,1)
    amp={13:.65,14:.60,20:.53,24:.56,25:.65,26:.90}.get(key,.81)
    y=np.tanh(y*1.55/max(.01,np.max(abs(y))))*amp
    assert np.isfinite(y).all()
    data=(y*32760).astype('<i2')
    subprocess.run(['ffmpeg','-loglevel','error','-y','-f','s16le','-ar',str(rate),'-ac','1','-i','-',
                    '-map_metadata','-1','-c:a','libvorbis','-q:a','7',str(dest/('astral_%d.ogg'%key))],
                   input=data.tobytes(),check=True)
if __name__=='__main__':
    for k,d in [(11,1.21),(12,2.74),(13,1.),(14,.82),(15,2.12),(16,1.61),(20,.47),(24,.71),(25,1.04),(26,1.73)]:
        render(k,d)
