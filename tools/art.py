"""Rebuild the instrument faces and spatial sound cues. Requires Pillow, numpy and ffmpeg."""
from pathlib import Path
from PIL import Image, ImageDraw
from math import *
import json,sys,subprocess,wave,numpy as np
root=Path(__file__).resolve().parents[1]/'src'
M=root/'main/resources/assets/aetherfall'
C=root/'client/resources/assets/aetherfall'
T=C/'textures/gui/astral'
T.mkdir(exist_ok=True,parents=True)
A=M/'sounds'
A.mkdir(exist_ok=True,parents=True)
def sigil(i):
 size=128
 gold=(231,187,105,255);sun=(255,246,192,255)
 blue=[(140,240,255),(151,223,255),(185,168,255),(255,230,143),(103,222,247),(200,180,255),(129,239,238),(255,197,80)][i]
 ink=(4,11,21,252)
 im=Image.new('RGBA',(size,size))
 p=ImageDraw.Draw(im)
 def line(coords,c=blue,w=4):p.line(coords,c,w,joint='curve')
 def circ(r,c=gold,w=2,ox=64,oy=64,fill=None):p.ellipse((ox-r,oy-r,ox+r,oy+r),fill,outline=c,width=w)
 def point(a,r):return (64+cos(a)*r,64+sin(a)*r)
 def poly(s,col=blue):p.polygon(s,col)
 def diamond(x,y,a,b,col=sun):poly([(x,y-b),(x+a,y),(x,y+b),(x-a,y)],col)
 def arc(r,a,b,c,w=2):p.arc((64-r,64-r,64+r,64+r),a,b,c,w)
 poly([point(pi*j/4+pi/8,64) for j in range(8)],ink)
 for r in range(54,0,-1):
  v=(1-r/54)**.6
  circ(r,None,fill=tuple(int(u*(.11+v*.16))for u in blue)+(248,))
 for j in range(8):
  arc(58,45*j+3,45*j+42,gold,2)
  arc(54,45*j+9,45*j+36,(166,152,116,255),1)
  line([point(j*pi/4,49),point(j*pi/4,61)],gold,3)
 if i==1:
  poly([(18,91),(61,63),(109,27),(74,68)],blue);poly([(18,91),(70,64),(109,27)],sun)
  line([(32,74),(46,49),(80,32)],blue,3);line([(52,94),(78,82),(92,63)],blue,3)
  diamond(68,62,4,23)
 if i==2:
  for j in range(3):
   line([point(2*pi*j/3+q*.032,17+q*.42) for q in range(62)],blue,5)
  circ(17,sun,4,fill=ink);diamond(87,41,4,9)
 if i==3:
  for a in [-.54,.54,0]:
   def pt(x,y):return (64+x*cos(a)-y*sin(a),80+x*sin(a)+y*cos(a))
   top=57 if not a else 46
   poly([pt(-6,-13),pt(-4,2-top),pt(0,-top),pt(5,5-top),pt(5,-13),pt(0,-7)],blue)
   line([pt(0,-top),pt(0,-10)],sun,2)
   line([pt(-10,-17),pt(0,-10),pt(10,-17)],gold,3);line([pt(0,-10),pt(0,8)],gold,4)
  diamond(64,93,4,8)
 if i==4:
  for j in range(3):
   x=28+16*j;line([(x,88),(x+22,64),(x+6,40)],blue if j<2 else sun,3+2*j)
  diamond(91,61,5,18)
 if i==5:
  for x,y in [(49,71),(79,57)]:
   p.ellipse((x-16,y-28,x+16,y+28),None,blue,4)
   diamond(x,y,4,15,sun)
  line([(27,68),(64,64),(100,52)],gold,2)
 if i==6:
  circ(34,blue,4)
  for j in range(12):line([point(j*pi/6,25),point(j*pi/6,32)],gold,3)
  line([(64,39),(64,65),(82,77)],sun,5);diamond(64,64,6,8)
  diamond(93,41,4,11)
 if i in (0,7):
  for j in range(16):line([point(j*pi/8,26),point(j*pi/8,35 if j%2 else 43)],blue,3)
  circ(27,gold,4,fill=ink);circ(21,sun,1)
  diamond(64,64,6,30);diamond(64,64,20,4)
 im.save(T/f'{i}.png')
for n in range(1,8):sigil(n)
for lang in ['en_us','ko_kr']:
 f=M/'lang'/f'{lang}.json';o=json.loads(f.read_text('utf8'));ko=lang=='ko_kr'
 keys=['mode',*[f'spell{j}' for j in range(1,8)],'hold','alternate','tips','toggle','ignore','soft','cancel']
 vals=['전투 모드 전환','차원절개','특이점','천체병장','허수보행','차원문','시간동결 / 조기 해제','창세 이전','재귀영창','보조 영창','미사용 조합 추천','누르기 / 토글 변경','타인 전개물 무시','빛 효과 감소','영창 취소'] if ko else ['Combat mode','Space cleave','Singularity','Celestial arsenal','Phantom stride','Portal','Stasis / release','Pre-Genesis','Hold to weave','Second weave key','Unused spells','Hold / toggle','Ignore foreign fields','Reduce light','Cancel']
 o['key.category.aetherfall.mage']='Aetherfall  /  '+('마법사' if ko else 'Mage')
 for k,v in zip(keys,vals):o['key.aetherfall.'+k]=v
 for j in range(1,4):
  o[f'skill.aetherfall.mage.{j}']=o[f'relic.aetherfall.mage.{j}']=f'{j*2-1} {vals[j*2-1]}    {j*2} {vals[j*2]}'
 f.write_text(json.dumps(o,ensure_ascii=False,separators=(',',':')),'utf8')
# Short nonmusical sound design using our original Sound Foley recording.
rate=48000
with wave.open(str(Path(__file__).with_name('firmament.wav'))) as f:
 track=np.frombuffer(f.readframes(f.getnframes()),'<i2').reshape(-1,2).mean(axis=1)/32768
rng=np.random.default_rng(1849)
sounds=json.loads((M/'sounds.json').read_text('utf8'))
# id, source offset, duration, tape ratio, initial/final resonance Hz, attack, decay
cues=[(0,3,.15,.52,215,86,.001,19),(1,1.4,.18,2.4,2070,1410,.001,23),
 (11,2.15,.78,-1.21,620,42,.018,6),(12,4.1,2.1,-.61,148,34,.21,1.6),(13,7.7,.93,1.95,1740,520,.004,6.2),
 (14,9.1,.68,-2,138,640,.065,7),(15,5.8,1.75,.77,185,315,.074,1.8),(16,8.95,1.9,-1.04,1140,162,.013,3.8),
 (20,10.14,.41,1.52,335,69,.001,13),(24,4.6,.49,-1.6,318,61,.006,10),(25,2,.46,1.38,256,81,.012,9),(26,10.1,1.45,1.3,750,53,.003,3)]
for key,offset,seconds,speed,a,b,attack,decay in cues:
 t=np.arange(int(rate*seconds))/rate
 phase=np.cumsum((b+(a-b)*np.exp(-t*decay*2))*2*pi/rate)
 x=np.interp(rate*(offset+t*speed),np.arange(len(track)),track)
 x/=max(.0001,np.max(abs(x)))
 n=rng.normal(size=len(t))
 lp=np.convolve(n,np.hanning(33),mode='same')*.022
 y=.62*x+.20*np.sin(phase)+.085*np.cos(phase*1.514)+.28*lp
 if key in (0,1,13,16,26):
  for f in [1861,2216,3291,4721,6529]:
   y+=.061*np.cos(2*pi*t*f)*np.exp(-t*f*.001)
 if key in (11,12,14,20,26):y+=.36*np.sin(phase*.4)+.63*lp
 y*=np.minimum(1,t/attack)*np.exp(-decay*t)*np.minimum(1,(seconds-t)*12)
 for delay,level in [(.032,.28),(.068,.18),(.123,.12)]:
  shift=int(rate*delay);y[shift:]+=y[:-shift]*level
 y*=np.minimum(1,(seconds-t)*32)
 buf=(y/max(.02,max(abs(y)))*25500).astype('<i2')
 name=f'astral_{key}'
 subprocess.run(['ffmpeg','-v','error','-y','-f','s16le','-ar',str(rate),'-ac','1','-i','-','-c:a','libvorbis','-q:a','6',str(A/(name+'.ogg'))],input=buf.tobytes(),check=True)
 sounds[name]={'sounds':[{'name':'aetherfall:'+name,'attenuation_distance':36}]}
(M/'sounds.json').write_text(json.dumps(sounds,indent=1),'utf8')

