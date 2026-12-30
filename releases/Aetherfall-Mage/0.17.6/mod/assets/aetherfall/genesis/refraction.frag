#version 330 core
// Projected solids use the actual camera ray. Stencil the nearest surface against
// the scene so that light pools on stairs, walls and the receiver, not the HUD.
in vec2 uv;
out vec4 result;
uniform sampler2D scene, fx, zmap, ink;
uniform mat4 viewRay,vp;
uniform vec4 centers[12],kinds[12],origin[12],axis[12],extra[12],low[4],high[4];
uniform vec4 wash[12]; // the colour an object has from the step before it, and its share
uniform int passing; // the skill before the dash
uniform vec3 passHue;
uniform int count;
uniform float t,gentle,dash;
const float TAU=6.28318530718;
const vec3 gold=vec3(1.,.55,.153), ivory=vec3(1.,.87,.61), ice=vec3(.32,.87,1.), amethyst=vec3(.50,.32,1.);
const vec3 up=vec3(0,1,0);
vec2 pix,ratio;
float aa;
float sat(float x){return clamp(x,0.,1.);}
float sq(float x){return x*x;}
mat2 rot(float a){float c=cos(a),s=sin(a);return mat2(c,s,-s,c);}
float wire(float d,float w){return (1.-smoothstep(max(0.,w-aa*.65),w+aa*.69,abs(d)))*min(1.,1.7*w/aa);}
float glow(float s,float w){return w*w/(s*s+w*w);}
float band(float r,float l,float h){return smoothstep(l-aa,l+aa,r)*(1.-smoothstep(h-aa,h+aa,r));}
float hash(vec2 s){
  vec3 p=fract(vec3(s.xyx)*vec3(.1031,.103,.0973));
  p+=dot(p,p.yzx+33.33); return fract((p.x+p.y)*p.z);
}
float noise(vec2 p){
  vec2 i=floor(p), f=fract(p);f=f*f*(3.-2.*f);
  return mix(mix(hash(i),hash(i+vec2(1.,0.)),f.x),mix(hash(i+vec2(0.,1.)),hash(i+1.),f.x),f.y);
}
float periodic(float a,float n){return (fract(a*n/TAU+.5)-.5)*TAU/n;}
float strokes(vec2 p,int k){
  if(k==1)return abs(p.x);
  if(k==5)return abs(abs(p.x)-(.48+.40*p.y));
  return abs(abs(p.x)-abs(.68*p.y));
}
// I to XII, engraved as real strokes in the enamel band.
float numeral(float angle,float r){
  float u=1.57079633-angle;
  int h=int(mod(floor(u*12./TAU+.5)+11.,12.))+1;
  vec2 q=vec2(periodic(u,12.)*r,(r-.855))/.034;
  float d=16.;
  if(abs(q.y)>1.3||abs(q.x)>2.4)return 0.;
  if(h<4){d=strokes(q,1);if(h==2)d=abs(abs(q.x)-.46);if(h==3)d=min(d,abs(abs(q.x)-.97));}
  else if(h==4||h==9){d=min(abs(q.x+.99),strokes(q-vec2(.46,0.),h==4?5:10));}
  else{
    int n=h<9?h-5:h-10;
    d=strokes(q+vec2(float(n)*.48,0.),h<9?5:10);
    for(int j=0;j<3;j++)if(j<n)d=min(d,abs(q.x-(1.46+float(j)*.89-float(n)*.48)));
  }
  return wire(.034*d,.005)*band(r,.82,.89);
}
vec3 enamel(vec2 q,float age,float wind){
  float r=length(q),a=atan(q.y,q.x)+.88*wind;
  if(r<.716||r>1.09)return vec3(0.);
  float scale=.75+.25*cos(2.*a-1.);
  float bright=pow(.5+.5*cos(a*4.+.59*wind+.5),12.);
  vec3 detail=ivory*(.8*wire(r-.911,.003)+.63*wire(r-.795,.003)+.52*wire(r-1.,.002));
  detail+=gold*(1.04*wire(r-.925,.006)+.84*wire(r-.774,.007)+.62*wire(r-.949,.002));
  detail+=vec3(.96,.68,.32)*numeral(a,r)*1.29;
  float ticks=wire(periodic(a,60.),.005)*band(r,.917,.956);
  float inc=wire(periodic(a,120.),.0026)*band(r,.919,.934);
  float large=wire(periodic(a,12.),.008)*band(r,.912,.987);
  detail+=ice*(ticks+inc*.68)+ivory*large;
  float edge=abs(periodic(a+TAU/24.,12.));
  detail+=gold*wire(edge+.58*abs(r-.857)-.033,.0045)*band(r,.798,.916);
  detail+=ice*.57*wire(r-.743,.0028)*smoothstep(.04,.08,edge);
  detail+=gold*(.18*glow(r-.92,.024)+.085*glow(r-.77,.012));
  return detail*scale*(1.+.73*bright);
}
float stars(vec2 p){
  vec2 cell=floor(p),q=fract(p)-.5;
  float seed=hash(cell);
  q+=.72*(vec2(hash(cell+24.),hash(cell+97.))-.5);
  return smoothstep(.80,.99,seed)*glow(length(q),.022+.031*seed);
}
// The singularity of spell 2 uses the method of the ultimate's black sun: follow every view
// ray around the mass, gather the gas it crosses, then look where the ray leaves.
const float REACH=12.,INNER=2.62;
vec4 gas(vec3 q,vec3 ray,vec3 n,vec3 a,vec3 b,float time,float spread,float lod){
  float r=length(q),x=(r-INNER)/mix(.35,4.9,spread);
  if(x<0.||x>1.)return vec4(0.);
  float turn=atan(dot(q,b),dot(q,a))/TAU-time*.62/pow(r/INNER,1.5);
  float broad=textureLod(ink,vec2(turn*2.,r*.083+.11),max(1.,lod-3.6)).r;
  float fine=textureLod(ink,vec2(turn*3.+.4*broad,r*.23),max(1.,lod-2.1)).g;
  float thread=textureLod(ink,vec2(turn,r*.61+.3),max(1.,lod-.9)).g;
  float arms=.5+.5*cos(2.*TAU*(turn+.21*r));
  float lanes=textureLod(ink,vec2(turn*2.+.31*r,r*1.4+fine*.25),max(.85,lod-1.3)).r;
  float ribbon=.5+.5*cos(43.*r+TAU*turn*2.+5.*lanes+1.5*arms);
  float wave=pow(1.-fract(time*1.11+.47*r+.15*lanes),4.);
  float dens=smoothstep(0.,.08,x)*pow(1.-x,1.25)*clamp(.22+2.1*broad*(.4+fine)*(.55+.6*arms)+1.3*(thread-.45),.05,1.7);
  float doppler=pow(1./(1.-.40/sqrt(r/INNER)*dot(normalize(cross(n,q)),-ray)),2.5);
  vec3 heat=mix(vec3(.36,.17,1.),vec3(1.,.46,.17),1.-smoothstep(.16,.72,x));
  heat=mix(heat,vec3(1.,.88,.70),exp(-x*8.));
  heat*=.72+.38*ribbon+.58*lanes*arms;
  heat+=vec3(.49,.31,.97)*wave*lanes;
  return vec4(heat*(.51+3.2*exp(-x*4.1))*doppler,clamp(dens*(.79+.54*ribbon),0.,.96));
}
// Share of a point that belongs to a body in the grip of a mass, or to the figures above it.
// The walls, the floor and the ceiling around the mass do not belong to it.
float grip(vec3 r,vec4 a,vec4 b){
  vec3 room=min(r-a.xyz,b.xyz-r);
  return a.w<.01?0.:(1.-smoothstep(a.w*.9,a.w,length(r*vec3(1.,r.y>0.?.55:1.,1.))))*smoothstep(.05,.14,min(room.x,min(room.y,room.z)));
}
vec2 screen(vec3 at,out float ahead){
  vec4 far=vp*vec4(at,1.);
  ahead=far.w;
  return far.xy/max(far.w,.01)*.5+.5;
}
// c: centre and reach. held: the point belongs to a caught body. back: how far the landscape lies
// behind that body. solid: the point belongs to a block. through: what is left of the landscape. where: the place it now shows.
vec3 orbit(vec3 ray,vec4 c,vec3 n,float time,float spread,float surf,float held,float back,float solid,float size,float body,out float through,out vec2 where,out float miss){
  float rs=c.w/REACH;
  vec3 p=-c.xyz/rs,d=ray,light=vec3(0.);
  float along=-dot(p,ray);
  miss=sqrt(max(0.,dot(p,p)-along*along));
  through=1.;where=uv;
  float half_=REACH*REACH-miss*miss;
  if(half_<=0.)return light;
  half_=sqrt(half_);
  // A floor close to the mass does not cut the ring. A free body in front of it does.
  float wall=surf/rs+6.2*solid*(1.-smoothstep(4.6,8.4,miss)),run=max(0.,along-half_);
  wall=mix(wall,max(wall,along+back/rs),held);
  if(along+half_<0.||wall<run)return light;
  p+=ray*run;
  vec3 a=normalize(cross(n,vec3(.61,.13,.78))),b=cross(n,a),L=cross(p,d);
  float h2=dot(L,L),closest=99.;
  float lod=log2(1024.*REACH*pix.y/max(size,.001));
  for(int i=0;i<66;i++){
    float r=length(p);
    closest=min(closest,r);
    if(r<1.02||run>wall||(r>REACH+.01&&dot(p,d)>0.))break;
    float s=clamp(.18*(r-.55),.06,1.5);
    float taper=1.-smoothstep(REACH*.42,REACH,r);
    // Space turns with the disk: a small drag on top of the exact deflection.
    d=normalize(d+(1.5*h2*-p/(r*r*r*r*r)+.42*cross(n,p)/(r*r*r*r))*taper*s);
    vec3 q=p+d*s;
    float s0=dot(p,n),s1=dot(q,n);
    if(s0*s1<0.){
      float f=s0/(s0-s1);
      if(run+s*f<wall){
        vec4 g=gas(mix(p,q,f),d,n,a,b,time,spread,lod);
        light+=through*g.a*g.rgb;
        through*=1.-g.a;
        if(through<.02)break;
      }
    }
    p=q;run+=s;
  }
  light+=through*vec3(1.,.76,.46)*1.25*exp(-abs(closest-1.6)*15.);
  if(closest<1.4){through=0.;return light;}
  float near=length(c.xyz),ahead;
  vec3 there=c.xyz+(p+d*clamp(wall-run,1.,64./rs))*rs;
  // A body in the grip of the mass is not behind it. Sight passes around its outline.
  float deep=dot(there,c.xyz)/near;
  if(deep>near){
    vec3 side=there*(near/deep)-c.xyz;
    float rho=max(length(side),.0001),hide=body*rs*(1.-smoothstep(REACH*.5,REACH,miss))*smoothstep(0.,5.*rs,deep-near);
    there=(c.xyz+side/rho*sqrt(rho*rho+hide*hide))*(deep/near);
  }
  vec2 xy=screen(there,ahead),over=abs(xy-.5)-.5;
  where=mix(uv,clamp(xy,.001,.999),ahead<=.01?0.:1.-smoothstep(-.04,.03,max(over.x,over.y)));
  through*=smoothstep(1.4,1.62,closest)*mix(.55,1.,smoothstep(2.,6.,closest));
  return light;
}
vec3 tunnel(vec2 q,float a,float r,float time,vec3 colour){
  float fall=max(.04,r);
  float th=a+time*.32+log(fall)*1.89;
  vec2 whirl=rot(log(fall)*1.6+time*.24)*q;
  float n=noise(whirl*5.2+time*.095);
  float cloud=noise(whirl*12.6+2.4*n);
  float ridges=noise(vec2(r*66.+n*1.6,th*2.3-time*.31));
  float arm=sq(.52+.48*sin(th*3.1+n*5.21+cloud*3.54));
  float g=cloud*(.28+arm*1.37)*(.75+1.23*ridges);
  vec3 nebula=mix(vec3(.09,.23,.67),colour,g*.70)*g;
  nebula*=.6*r+.39;
  vec3 dust=ivory*stars(whirl*17.)*1.9+ice*stars(whirl*41.)*.91;
  float throat=glow(r-.164,.025)+glow(r-.168,.008);
  float current=fract(log(fall)*1.9+time*.84);
  float repeatArc=wire((current-.5)*r,.004)*smoothstep(.25,.99,.5+.5*cos(th*4.+r*9.));
  return (nebula+dust+repeatArc*colour*.64)*smoothstep(.13,.24,r)+throat*colour*.65+colour*.33*glow(r-.91,.090);
}
// The outline of a gate that belongs to a long chant, as a share of its radius. The same curve as Figure.rim.
float brim(float a,int k,float age){
  if(k==1){float s=abs(sin(a-1.12));return .92*(sqrt(.390625*s*s+2.25)-.625*s);}
  if(k==2)return .96+.25*pow(1.-fract((a+.012*age)*5./TAU),2.2);
  if(k==3)return 1.31/(abs(cos(a))+abs(sin(a)));
  float v=abs(periodic(a-TAU/4.,1.));
  if(k==4)return .94+.44*exp(-sq((v-.80)/.22))+.22*exp(-sq((v-1.48)/.16))+.24*exp(-sq((TAU/2.-v)/.24));
  if(k==5)return .92+.22*pow(abs(cos(3.*(a-TAU/4.))),.6);
  return .96+.10*(1.-smoothstep(.095,.14,abs(periodic(a,12.))));
}
vec3 bezel(float a,float r,float spin,vec3 colour){
  float e=abs(periodic(a-spin,8.));
  float f=periodic(a+spin*.42,64.);
  float lead=wire(r-.97,.006)+.49*wire(r-1.083,.0034);
  float arc=wire(r-1.04,.005)*smoothstep(.05,.085,e);
  float ticks=wire(f,.004)*band(r,1.,1.034);
  float wave=wire(r-.887-.019*cos((a+spin*.71)*16.),.0028)+wire(r-.887+.019*cos((a+spin*.71)*16.),.0031);
  return ivory*(lead+ticks*.81)+colour*(1.40*wire(r-.941,.013)+.82*glow(r-.94,.044))+gold*(arc+wave*.68+.5*glow(r-1.04,.018));
}

// A sapphire escapement. The teeth on the smaller wheels meet the larger
// wheel at a fixed ratio. The dial's last excursion winds all four together.
vec3 gear(vec2 xy,float rad,float angle,float teeth,float scale,out float solid){
  vec2 s=xy/rad;
  float r=length(s);
  solid=0.;
  if(r>1.08+aa/rad)return vec3(0.);
  float a=atan(s.y,s.x)+angle;
  float phase=teeth*a;
  float tooth=.88+.12*smoothstep(-.28,.28,cos(phase));
  float web=abs(r*sin(a*3.));
  float d=min(max(.70-r,r-tooth),min(max(web-.064,r-.732),r-.26))*rad;
  solid=1.-smoothstep(-aa,aa,d);
  float spec=pow(.5+.5*cos(2.*a-1.71-angle*2.),5.);
  vec3 brass=mix(vec3(.15,.069,.025),vec3(.81,.44,.14),.17+.54*spec);
  vec3 c=solid*brass*(.37+.63*smoothstep(.17,.65,r));
  c+=ivory*wire(d,.0034)*(.36+.41*spec);
  c+=gold*(wire((r-.79)*rad,.0019)+wire((r-.19)*rad,.0027))*.58;
  c+=ice*(wire((r-.14)*rad,.0026)+glow(r,.079)*.60);
  return c*scale;
}
vec3 movement(vec2 q,float w,float age,out float mask){
  float h,g,k,j;
  vec2 pos=q-vec2(-.425,.21);
  vec3 light=gear(pos,.194,-2.8*w,18.,.82,h);
  light+=gear(pos-vec2(.118,.25),.116,4.58*w+.21,11.,.77,g);
  light+=gear(q-vec2(.436,.08),.232,1.85*w+.39,20.,.85,k);
  light+=gear(q-vec2(.365,-.264),.142,-3.083*w,12.,.71,j);
  mask=max(max(h,g),max(k,j));
  float r=length(q),a=atan(q.y,q.x);
  float cut=abs(periodic(a-w*.29,12.));
  float spoke=wire(cut-.026-.44*abs(r-.69),.0037)*band(r,.608,.745);
  light+=ice*.44*spoke;
  light+=ivory*.52*wire(r-.689,.0019)*smoothstep(.06,.145,cut);
  light+=gold*.46*wire(r-.72,.002)*wire(periodic(a+w*.43,120.),.009);
  // The seconds stop with the pinion. The face is free at the reticle.
  vec2 needle=rot(1.37+TAU*w)*q;
  light+=ice*.87*wire(needle.y,.0027)*band(needle.x,.109,.725);
  light+=ivory*glow(length(needle-vec2(.7,0.)),.012);
  light+=gold*.84*(wire(r-.118,.005)+wire(r-.096,.002));
  vec2 moon=q-vec2(0.,.51);
  float m=length(moon);
  float crescent=(1.-smoothstep(.076-aa,.076+aa,m))*smoothstep(.068-aa,.068+aa,length(moon-vec2(.037,.027)));
  light+=ivory*(crescent+.4*wire(m-.102,.003));
  return light;
}

// The far sky is seen along a ray through the opening. A closer ring system
// moves against it as the observer walks. No additional world render is needed.
vec3 threshold(vec2 l, vec2 slant, float age, vec3 tint, float side, float rim){
  vec2 sky=l*.86+slant*.42;
  vec2 disk=rot(-side*.32)*(sky-vec2(-.32,.33));
  float r=length(disk);
  float e=length(disk*vec2(1.,4.92));
  float s=.284;
  vec2 b=disk/s;
  vec3 radial=normalize(vec3(b,sqrt(max(.0001,1.-dot(b,b)))));
  float sun=max(.0,dot(radial,normalize(vec3(.84,.48,-.35))));
  float strata=textureLod(ink,vec2(atan(radial.x,radial.z)*.18+age*.004,radial.y*.74),1.8).r;
  vec3 planet=vec3(.015,.02,.05)+tint*(.29+.63*strata)*sun+ivory*.87*pow(sun,5.);
  vec3 bg=mix(vec3(.012,.021,.079),tint*.15,smoothstep(-.4,.85,sky.y));
  vec2 cloudUV=sky*.49+vec2(.023*age,.38);
  float plume=textureLod(ink,cloudUV,2.).r;
  float cloud=textureLod(ink,cloudUV*2.31+plume*.22,1.).r;
  bg+=tint*pow(max(.0,.78*plume+.66*cloud),4.)*.39;
  bg+=ivory*(stars(sky*22.)*1.78+stars(sky*48.+.5)*.64);
  float cut=1.-smoothstep(s-aa,s+aa,r);
  vec3 c=mix(bg,planet,cut);
  c+=tint*glow(r-s,.015)*(.25+.59*sun)+ivory*wire(r-s,.0036)*(.2+sun);
  float belt=band(e,.343,.561)*(.44+.17*sin(e*173.)+.27*noise(vec2(86.*e,age*.1)));
  c+=mix(gold,ivory,.44)*(belt+wire(e-.596,.006))*(disk.y<0.?1.:1.-cut);
  // Receding thresholds are offset by their individual plane depths.
  for(int j=1;j<=4;j++){
    float k=float(j);
    float radius=1.-.145*k;
    vec2 p=l+slant*(.032*k);
    float d=length(p)-radius;
    float a=atan(p.y,p.x)+k*.67+.18*age*side;
    float arch=smoothstep(.04,.13,abs(periodic(a,6.)));
    float angle=periodic(a,24.);
    float key=wire(angle,.005)*band(d,-.031,.029);
    c+=tint*(.61*arch*wire(d,.0037)+.13*glow(d,.022))*(1.-.151*k);
    c+=ivory*(key*.32+.31*wire(d+.012,.0017)*smoothstep(.48,.94,cos(3.*a)));
  }
  return c;
}

// Fracture the light around the stopped dome in a ring of hinged glass facets.
// Their shape and direction are local to this cast, never fixed to the screen.
vec4 crystal(vec2 p, float u){
  float r=length(p),a=atan(p.y,p.x);
  float phi=a*4.77465+.46*sin(a*6.+u)+.18*sin(a*13.-.17)+1.3*r*cos(3.*a);
  float key=floor(phi);
  float j=hash(vec2(key,17.3));
  float radius=.57+.24*j+.54*u;
  float h=(r-radius)/(.12+.23*j);
  float s=fract(phi)-.5;
  float cut=.48-.38*abs(h)+.17*s*h;
  float d=min(cut-abs(s),1.-abs(h));
  float plate=smoothstep(-.015,.02,d);
  vec2 move=rot(-a)*vec2(.054+.077*j,(j-.5)*.12);
  float gleam=wire(d*.17,.0032)*(.19+.39*j)*smoothstep(-.54,.12,h*sign(j-.51))*smoothstep(.18,.35,j);
  plate*=.37+.56*j;
  return vec4(plate*move,gleam,plate*(.12+.43*j));
}

// Only this field's light is gilded. Distortion, depth clipping and neighbours are unchanged.
vec3 gild(vec3 c){
  float l=max(0.,dot(c,vec3(.30,.55,.15)));
  vec3 metal=mix(vec3(.52,.22,.048),vec3(1.46,.84,.225),smoothstep(.0,.37,l));
  return mix(c,l*mix(metal,vec3(1.24,1.04,.65),smoothstep(.55,2.15,l)),.96);
}

// The same light in the borrowed colour. What is nearly white stays light.
vec3 dyed(vec3 c,vec4 w){
  float lum=dot(c,vec3(.30,.55,.15));
  vec3 full=mix(w.rgb,vec3(1.),.35*smoothstep(.7,2.4,lum))*lum*1.45;
  return mix(c,full,w.w);
}

void main(){
  pix=1./vec2(textureSize(scene,0));ratio=vec2(pix.y/pix.x,1.);
  float depth=texture(zmap,uv).r;
  vec4 world=viewRay*vec4(uv*2.-1.,max(depth,.000001),1.);
  vec3 surface=world.xyz/world.w,ray=normalize(surface);
  float distanceToSurface=length(surface);
  vec2 shift=vec2(0.),bend=vec2(0.);
  float gilt=0.,shade=0.,cold=0.,ghost=0.,edgeBlur=0.,portal=0.,split=0.,focus=0.,night=1.,squeeze=0.;
  vec3 light=vec3(0.),shine=vec3(0.),strike=vec3(0.);
  for(int i=0;i<count;i++){
    vec4 p=centers[i],k=kinds[i],c=origin[i],ax=axis[i];
    float size=max(.001,p.z);
    vec2 q=(uv-p.xy)*ratio/size;
    if(k.x==2.||k.x==6.||k.x==5.||k.x==9.){
      float influence=(1.-smoothstep(.28,1.1,length((p.xy-.5)*ratio)))*sat(5.5*size);
      focus=max(focus,k.y*influence*(k.x==9.?.85:1.));
    }
    if(dot(q,q)>4.41&&k.x!=5.)continue;
    aa=clamp(pix.y/size,.0006,.12);
    float r=length(q),gain=k.y,age=ax.w;
    vec3 rel=surface-c.xyz;
    float dist=length(rel)/c.w;
    float z=dot(c.xyz,ray);
    float vis=smoothstep(-.072,.07,(distanceToSurface-z)/c.w);
    vec3 light0=light,shine0=shine,strike0=strike;
    float cold0=cold;
    if(k.x==10.){
      vec2 direction=(vp*vec4(ax.xyz,0.)).xy*ratio;
      if(dot(direction,direction)<.0001)continue;
      direction=normalize(direction);
      vec2 normal=vec2(-direction.y,direction.x);
      vec2 local=vec2(dot(q,direction),dot(q,normal));
      float x=local.x;
      float end=1.-smoothstep(.71,.99,abs(x));
      if(end<.002)continue;
      float air=local.y-.105*(1.-x*x)+.015*sin(x*12.);
      float gap=.069*end*(1.-k.z)+.009*end;
      float edge=abs(air)-gap;
      float fade=vis*gain*end;
      vec2 gravity=normal*sign(air)+direction*.36;
      shift+=fade*gravity*size*glow(edge,.112)*.112/ratio;
      float grain=textureLod(ink,local*.67+vec2(.19*k.z,.25),1.).r;
      shade=max(shade,fade*(.28*glow(edge,.163)+.65*(1.-smoothstep(-aa,aa,edge))));
      vec2 dust=vec2(x,air)*vec2(13.,27.);
      float motes=stars(dust+vec2(.59*k.z,0.));
      light+=fade*(ice*(.42*glow(edge,.019)+.61*wire(edge,.005))+
            vec3(.065,.15,.54)*grain*glow(air,gap+.021)+ivory*(1.46*motes+.88*glow(x+1.-2.49*k.z,.045)*glow(air,.071)));
      split=max(split,fade*glow(edge,.191));
    }else if(k.x==11.){
      float backlight=gain*smoothstep(-1.02,-.05,(distanceToSurface-z)/c.w);
      float wake=glow(r-.45-.18*k.z,.059);
      vec2 side=vec2(abs(q.x),q.y);
      float arc=length(side-vec2(.29,.42));
      float halo=glow(arc,.34);
      shade=max(shade,.44*backlight*glow(r,.85));
      light+=backlight*(ice*(halo*.25+.09*wake)+gold*.092*glow(r-.36,.047));
      shift+=backlight*q*wake*.031*size/ratio;
      shine+=gain*ice*.27*glow(dist,.39)*smoothstep(.10,.67,r);
    }else if(k.x==1.){
      vec2 b=rot(-k.w)*q;
      float h=1.-b.x*b.x;
      if(h<=0.)continue;
      float d=b.y-(.23*h-.08);
      float hot=glow(d,.032)*h;
      float tear=glow(d+.12*h,.155)*gain*sat(h*3.)*vis;
      float edge=d+.072*h;
      float fork=abs(edge);
      float grooves=noise(vec2(16.*b.x+fork*21.,floor(b.x*7.)));
      float tooth=abs(fract(7.*b.x+.74*fork+.23*grooves)-.5);
      float lengthwise=sat(h*4.)*vis*gain;
      float wedge=smoothstep(.032,.076,fork)*(1.-smoothstep(.08,.18+.46*grooves,fork));
      float seam=glow(tooth,.018)*wedge;
      vec2 shear=sign(edge)*vec2(.158,-.093)*glow(fork,.278)*(.63+.37*grooves);
      shift+=rot(k.w)*(shear*lengthwise+vec2(0.,sign(edge)*.073)*tear)*size/ratio;
      light+=lengthwise*(ice*.36*seam+ice*wire(fork-.243*h,.0045)*.37+ivory*glow(length(vec2(b.x-.41*sin(age*.7),d)),.043)*2.2);
      shade=max(shade,.54*lengthwise*glow(fork,.28));
      shade=max(shade,.94*tear);
      light+=vis*gain*(ice*glow(d+.156*h,.013)*.85*sat(h*3.)+ivory*hot*.89+vec3(.032,.18,.31)*glow(d,.164)*h);
      shine+=ice*gain*glow(dist,.38)*.46;
      split=max(split,tear);
    }else if(k.x==2.){
      float through,miss;
      vec2 where;
      int m=int(extra[i].y)-1;
      float held=0.,back=0.,solid=1.;
      if(m>=0){
        vec3 room=min(rel-low[m].xyz,high[m].xyz-rel);
        solid=1.-smoothstep(.05,.14,min(room.x,min(room.y,room.z)));
        held=grip(rel,low[m],high[m]);
      }
      if(held>0.){
        // Three sight lines tell the depth of the landscape below, behind and above the body.
        float w=rel.y<0.?mix(extra[i].z,high[m].w,min(1.,-rel.y)):mix(extra[i].z,extra[i].w,min(1.,rel.y/1.9));
        back=length(c.xyz)*w/max(.02,1.-w);
      }
      vec3 disk=orbit(ray,c,ax.xyz,age*.05,k.z,distanceToSurface,held,back,solid,size,k.w,through,where,miss);
      float px=REACH*pix.y/size;
      if(abs(miss-2.62)<.28+1.5*px){
        // The photon ring is thinner than a pixel. Take more rays along its edge.
        vec2 found=where*through;
        float sum=through;
        for(int j=0;j<3;j++){
          vec2 o=pix*(j==0?vec2(.36,.12):j==1?vec2(-.12,.36):vec2(-.24,-.30));
          vec4 v=viewRay*vec4((uv+o)*2.-1.,max(depth,.000001),1.);
          float th,ms;
          vec2 wh;
          disk+=orbit(normalize(v.xyz/v.w),c,ax.xyz,age*.05,k.z,distanceToSurface,held,back,solid,size,k.w,th,wh,ms);
          found+=wh*th;sum+=th;
        }
        disk*=.25;through=sum*.25;
        if(sum>.001)where=found/sum;
      }
      vis=max(vis,held);
      bend+=(where-uv)*gain;
      night*=1.-gain*max(1.-through,held);
      squeeze=max(squeeze,gain*(1.-smoothstep(4.2,6.4,miss)));
      // The air darkens towards the mass so the ring also reads against a noon sky.
      float halo=vis*(1.-smoothstep(2.4,REACH*.86,miss));
      shade=max(shade,gain*max(1.-through,halo*.62));
      light+=gain*disk*(1.+extra[i].x);
      shine+=gain*(amethyst*.62*glow(dist,.30)+gold*.55*glow(dist,.13));
      split=max(split,gain*halo*.42*through);
      // The shadow sitting on the floor contracts before matter falls through.
      float R=length(rel.xz)/c.w;
      float pool=1.-smoothstep(-.23,-.014,rel.y/c.w);
      float angle=atan(rel.z,rel.x);
      float tide=TAU*(R*2.8+age*.055)+angle*3.;
      float wake=glow(sin(tide*.5),.108);
      float orbitBand=glow(R-.73,.012)+.37*glow(R-.77,.043);
      float land=pool*gain*smoothstep(.11,.47,R)*(1.-smoothstep(.74,1.24,R))*(1.-smoothstep(.21,.81,abs(rel.y)/c.w));
      shine+=land*(amethyst*(.3*wake+.35*orbitBand)+ivory*.28*wake*orbitBand);
      shade=max(shade,.47*land);
      light+=vis*through*gain*amethyst*.21*glow(miss-3.16,.57);
    }else if(k.x==4.){
      float b=vis*gain;
      float y=abs(q.y);
      float v=1.-smoothstep(.43,1.02,y);
      float width=(.085+.24*sat(age/6.))*v;
      float d=abs(q.x+.039*cos(q.y*4.4+age*.14));
      float streak=glow(d-width,.013);
      shift.x+=b*size*.064*v*sign(q.x)*glow(d,.39)/ratio.x;
      ghost=max(ghost,b*glow(d,.36)*v);
      light+=b*(ivory*streak*.31+ice*glow(d-width,.115)*.20)*v;
      shine+=b*ice*glow(dist,.6)*.37;
    }else if(k.x==5.){
      vec3 normal=ax.xyz;
      float dotRay=dot(normal,ray);
      if(abs(dotRay)<.012)continue;
      float travel=dot(c.xyz,normal)/dotRay;
      if(travel<=.02)continue;
      vec3 local=(ray*travel-c.xyz)/c.w;
      vec2 l=vec2(dot(local,cross(normal,up)),local.y);
      // The one body of a long chant stands in this window or behind it. The sky there is quiet.
      float calm=extra[i].y,framed=calm*fract(extra[i].z),edge=1.;
      if(framed>.01){ // the sky takes a gentle outline, but does not break at the teeth of a whirl or a wheel
        int k0=int(extra[i].z);
        float full=mix(1.,brim(atan(l.y,l.x),k0,age),framed);
        if(k0==2||k0==6)edge=full;else l/=full;
      }
      float R=length(l),E=R/edge;
      vec3 tint=k.z<0.?vec3(.12,.74,1.):vec3(.64,.37,1.);
      float imprint=calm>.5?(framed>.01?extra[i].w:0.):extra[i].x;
      float art=abs(imprint);
      if(art==1.) tint=mix(tint,ice,.65);
      if(art==2.) tint=mix(tint,vec3(.40,.17,.87),.74);
      if(art==3.) tint=mix(tint,gold,.81);
      if(art==4.) tint=mix(tint,vec3(.06,.58,1.),.8);
      if(art==6.) tint=mix(tint,vec3(.06,.85,.76),.78);
      // Gate spills light on the actual floor at the lip.
      shine+=gain*tint*.44*glow(dist,.91)*glow(dot(rel,normal),.99);
      float footprint=length(vec2(dot(rel,cross(normal,up)),dot(rel,normal)*1.73))/c.w;
      float ground=(1.-smoothstep(-.3,.04,rel.y/c.w))*(1.-smoothstep(.71,1.2,dist));
      shine+=ground*gain*(tint*.44*glow(footprint,.54)+ivory*.56*glow(footprint-.72,.015));
      shade=max(shade,.29*gain*vis*glow(E-1.07,.34));
      if(E>1.25||distanceToSurface<travel-.11)continue;
      float a=atan(l.y,l.x);
      float b=gain*(1.-smoothstep(.92,.985,E));
      float near=smoothstep(.28,3.1,length(c.xyz));
      float throat=.40+.55*near;
      float life=age*.05*k.z;
      float winding=a+log(max(.08,R))*1.86-life;
      vec3 spire=vec3(0.);
      if(E<1.){
        vec2 slant=vec2(dot(ray,cross(normal,up)),ray.y)/max(.35,abs(dotRay));
        // Carry the actual fusion into the aperture. Incoming and outgoing energy
        // circulate in opposite directions. A lone gate keeps its original sky.
        float orient=sign(imprint)*k.z;
        vec2 sky=l;
        if(art==1.) sky+=vec2(-.035,.08)*sign(l.y-.47*l.x);
        if(art==2.) sky=rot(orient*1.32*exp(-R*2.2))*l*(1.+.063/(.085+R*R));
        if(art==5.) sky=rot(orient*.73*(1.-R))*l*(1.+.22*cos(13.*R));
        vec3 other=threshold(sky,slant,life,tint,k.z,R);
        vec3 plume=tunnel(l,a,R,life,tint);
        float mouth=smoothstep(.51,.96,R);
        spire=other*(1.-.58*mouth)+plume*(.18+.88*mouth);
        vec3 plain=spire;
        if(art==1.){
          float edge=l.y-.47*l.x;
          spire*=smoothstep(.02,.055,abs(edge));
          spire+=mix(ice,ivory,.56)*.83*wire(abs(edge)-.034,.0037);
        }else if(art==2.){
          float r0=imprint>0.?.30:.405;
          vec2 p=rot(.38*orient)*l;
          float orbit=length(p*vec2(1.,3.45));
          float streak=glow(orbit-r0*1.49,.048);
          float drag=.63+.31*cos(6.*a-6.*life*orient+13.*R);
          spire*=smoothstep(r0-.01,r0+.065,R);
          spire+=mix(gold,ivory,.51)*wire(R-r0,.0055)*.82;
          spire+=mix(tint,ivory,.42)*(glow(R-r0,.037)*.48+streak*drag);
          spire+=mix(ice,gold,.54)*streak*.54*smoothstep(.0,.13,p.y);
        }else if(art==3.){
          float k0=abs(periodic(a+.16*life,6.));
          float edge=abs(k0-.145*(R-.32));
          spire+=band(R,.32,.78)*(gold*.80*wire(edge,.005)+ivory*.43*glow(k0,.023));
          spire+=gold*.82*wire(R-.735,.005)*band(k0,.015,.17);
        }else if(art==4.){
          vec2 wing=vec2(abs(l.x),l.y);
          float chevron=wing.y-.92*wing.x;
          spire+=band(wing.x,.08,.73)*ice*.64*(wire(chevron+.34,.007)+wire(chevron+.18,.004));
          spire+=tint*glow(periodic(a+.82*R,32.),.012)*smoothstep(.43,.94,R)*.49;
        }else if(art==5.){
          for(int n=1;n<=3;n++){
            float k0=float(n);
            float ang=a+k0*.92-life*orient;
            float inner=R-(.87-.173*k0)-.025*cos(4.*ang);
            spire+=mix(tint,ice,k0*.26)*(wire(inner,.0048)+glow(inner,.018)*.47);
            spire+=gold*.92*glow(inner,.057)*wire(periodic(ang,8.),.015);
          }
        }else if(art==6.){
          float mask;
          vec3 clockwork=movement(l*1.08,orient*.18,age,mask);
          spire=spire*(.48-.27*mask)+clockwork*1.2;
        }
        if(calm>.5)spire=max(vec3(0.),plain*mix(.18+.40*smoothstep(.45,.95,R),.10+.24*smoothstep(.55,.98,R),framed)+max(vec3(0.),spire-plain)*framed*.80*smoothstep(.40,.80,R));
      }
      // Keep an aiming window through the pupil when standing at the entrance.
      float interior=mix(.35,.99,near)*mix(.27+.73*smoothstep(.07,.4,R),1.,near);
      if(art>0.) interior*=mix(.24,1.,smoothstep(.105,.52,R));
      shift+=b*(vec2(sin(winding),cos(winding))*.018+q*.047)*min(1.,R*2.);
      portal=max(portal,b*interior*(1.-.40*framed));
      float pupil=mix(.30+.70*smoothstep(.04,.35,R),1.,smoothstep(1.4,3.8,length(c.xyz)));
      light+=b*spire*(.59+.49*near)*pupil+gain*(1.-framed)*(1.-.55*calm)*bezel(a,R,k.w,tint)+gain*framed*tint*(.5*wire(E-.975,.006)+.24*glow(E-.97,.024));
      split=max(split,b*.46);
    }else if(k.x==6.){
      vec3 off=ray*z-c.xyz;
      float sphere=length(off)/c.w;
      float front=z-c.w*sqrt(max(0.,1.-sphere*sphere));
      float cover=gain*smoothstep(front-.04,front+.04,distanceToSurface);
      float mask=cover*(1.-smoothstep(.955,1.005,sphere));
      float rim=glow(sphere-.98,.064);
      float a=atan(q.y,q.x);
      // Inside the one body of a long chant the clock keeps its glass, not its works.
      float quiet=extra[i].x;
      cold=max(cold,mask*(quiet>.5?.55:.86));
      float dial=band(r,.773,.936);
      shade=max(shade,cover*dial*(quiet>.5?0.:.82));
      if(r<.765&&quiet<.5){
        float metal;
        vec3 goldwork=movement(q,k.z,age,metal);
        float glass=1.-smoothstep(.017,.088,abs(r-.65));
        shade=max(shade,mask*(.29+.55*metal+.063*glass));
        light+=mask*goldwork*.9;
        float side=periodic(a,12.);
        float star=glow(side,.007)*band(r,.176,.65);
        light+=ice*mask*(star*.157+.16*glow(r-.709,.015));
        shift+=mask*size*q*glass*.017/ratio;
      }
      float reflection=.55+.26*cos(a*6.+1.)+.19*sin(a*22.);
      light+=cover*((quiet>.5?vec3(0.):enamel(q,age,k.z))+ice*(.15*rim+1.19*wire(sphere-.99,.005))*reflection);
      light+=mask*vec3(.023,.13,.20)*pow(sphere,3.)*reflection;
      shift+=q*cover*size/ratio*(rim*.061+.012*mask);
      split=max(split,cover*rim);
      if(dist<1.22){
        float rr=length(rel.xz)/c.w;
        float plane=1.-smoothstep(-.29,.04,rel.y);
        float phi=atan(rel.z,rel.x)+.41*k.z;
        float pool=glow(rr-.88,.093)*.48+wire(rr-.867,.005)*1.9+wire(rr-.931,.004)*1.12;
        pool+=band(rr,.865,.926)*wire(periodic(phi,72.),.003)*1.26;
        pool+=wire(rr-.69-.11*cos(6.*phi),.0035)*.65;
        shine+=gain*plane*(quiet>.5?.45:1.)*(ice*pool+vec3(.012,.14,.27)*glow(rr,.6))*(1.-smoothstep(1.01,1.22,dist));
      }
    }else if(k.x==7.){
      float b=gain*smoothstep(-.55,.1,(distanceToSurface-z)/c.w);
      float d=r-(.25+1.16*k.z);
      float h=glow(d,.042);
      shift+=q*b*h*.13*size/ratio;
      split=max(split,b*h);
      float ground=abs(length(rel.xz)/c.w-1.54*k.z);
      shine+=gain*mix(ice,amethyst*1.5,k.w)*(glow(ground,.021)+glow(ground,.08)*.38)*(1.-smoothstep(.3,1.,abs(rel.y)/c.w));
      vec3 hue=mix(ice,amethyst*1.3,k.w);
      light+=b*(hue*h*.51+ivory*wire(d,.006));
      cold=max(cold,b*glow(d,.18)*(1.-k.w));
      if(k.w<.5 && r<1.7){
        vec4 piece=crystal(q,k.z);
        shift+=piece.xy*size*b/ratio;
        light+=b*(ivory*piece.z+ice*.53*piece.w);
        shade=max(shade,b*.8*piece.w);
      }
    }else if(k.x==8.){
      float b=smoothstep(-.85,-.54,(distanceToSurface-z)/c.w)*gain;
      vec2 tear=rot(k.w)*q;
      float crack=abs(tear.y+.044*(noise(vec2(tear.x*9.,k.w))-.5));
      float strength=b*(1.-smoothstep(.31,.56+k.z*.46,abs(tear.x)));
      shift+=rot(-k.w)*vec2(0.,sign(tear.y)*.060)*strength*glow(crack,.098)*size/ratio;
      float core=glow(crack,.010+aa*.57);
      strike+=strength*(ivory*core*1.36+gold*.43*glow(crack,.046)+vec3(.92,.68,.26)*glow(r,.13));
      split=max(split,strength*.83);
      float ripple=glow(r-.78*k.z,.082);
      shift+=b*q*ripple*size*.093/ratio;
      shine+=gold*.32*gain*glow(dist,.65);
      light+=ivory*b*.23*ripple;
    }else if(k.x==9.){
      // Conjuration. Gold is reflected by the receiving surface, with room for the victim.
      float phi=atan(rel.z,rel.x)+k.w;
      float ring=length(rel.xz)/c.w;
      float floorA=(1.-smoothstep(-.23,.03,rel.y))*(1.-smoothstep(.37,.81,abs(rel.y)/c.w));
      float disc=wire(ring-.80,.005)+wire(ring-.84,.0027)+wire(ring-.64,.003);
      float dashlet=wire(periodic(phi,48.),.004)*band(ring,.75,.81);
      float rosette=wire(ring-.54-.16*cos(phi*8.),.0038);
      float spoke=wire(periodic(phi,8.),.008)*band(ring,.67,.93);
      shine+=floorA*gain*(ivory*disc+gold*(.37*rosette+dashlet+spoke+.49*glow(ring-.81,.052)+.27*glow(ring,.47)));
      float a=atan(q.y,q.x);
      vec2 sun=q-vec2(0.,.69);
      float rho=length(sun);
      float rays=atan(sun.y,sun.x)+.84*k.w;
      float offset=abs(periodic(rays,16.));
      float teeth=glow(offset,.008)*band(rho,.259,.69+.06*cos(8.*rays));
      float crown=wire(rho-.405,.0048)+.61*wire(rho-.471,.0023);
      float circle=glow(rho-.258,.064)+wire(rho-.249,.008);
      float inkShadow=1.-smoothstep(.18,.27,rho);
      shade=max(shade,vis*gain*(.96*inkShadow+.37*glow(rho-.34,.24)));
      light+=gain*vis*(ivory*(circle*.65+crown*.62)+gold*(.61*teeth+.23*glow(rho-.41,.12)));
      float apex=smoothstep(.74,.96,r)*(1.-smoothstep(1.,1.36,r))*smoothstep(.21,.70,q.y);
      light+=vis*gain*gold*apex*(.31*glow(r-.954,.067)+.15*wire(periodic(a+.14,72.),.002));
      shade=max(shade,vis*gain*.52*smoothstep(.48,.89,r)*(1.-smoothstep(.94,1.28,r))*smoothstep(.0,.65,q.y));
    }
    if(wash[i].w<0.){
      light=light0+gild(light-light0);
      shine=shine0+gild(shine-shine0);
      strike=strike0+gild(strike-strike0);
      gilt=max(gilt,cold-cold0);
      cold=cold0;
    } else if(wash[i].w>0.){
      light=light0+dyed(light-light0,wash[i]);
      shine=shine0+dyed(shine-shine0,wash[i]);
      strike=strike0+dyed(strike-strike0,wash[i]);
    }
  }
  // Nothing that shines on the landscape reaches the eye through the shadow of a singularity.
  light+=strike*night;
  shine*=night;
  vec2 d=(uv-.5)*ratio;
  if(dash>.001){
    float a=atan(d.y,d.x),far=length(d);
    float v=smoothstep(.23,.83,far)*dash;
    // The skill before the dash gives the wind its colour and its figure.
    vec3 own=passing>0?pow(passHue,vec3(1.8)):ice,sign=vec3(0.);
    if(passing==1){
      vec2 q=rot(-.44)*d;
      float s=abs(abs(q.y)+.42*q.x*q.x-.47+.16*dash);
      sign=ivory*wire(s,.0035)+own*(.75*glow(s,.012)+.2*glow(s,.05));
    }else if(passing==2){
      a+=2.6*far*(1.25-dash);
    }else if(passing==3){
      float n=periodic(a+.35,9.)*far,s=clamp((far-.34-.10*(1.-dash))/.36,0.,1.);
      float blade=abs(n)-.017*(1.-s)*step(.001,s)*step(s,.999);
      sign=(ivory*.95*(1.-smoothstep(0.,aa*1.4,blade))+own*.8*glow(max(blade,0.),.008))*step(.001,s)*step(s,.999);
      sign+=own*wire(far-.36-.10*(1.-dash),.0035)*(1.-smoothstep(.03,.038,abs(n)));
    }else if(passing==4){
      float n=abs(periodic(a,10.)),s=abs(fract(far*3.4+n*2.4+dash*2.2)-.5);
      sign=own*(.8*glow(s,.022)+.16*glow(s,.09))*smoothstep(.40,.8,far);
    }else if(passing==5){
      float s=abs(fract(far*2.3+dash*1.7)-.5);
      sign=own*(.85*glow(s,.010)+.22*glow(s,.05))+ivory*.5*wire(s/2.3,.0018);
    }else if(passing==6){
      float beat=.5236*floor((1.-dash)*6.),n=abs(periodic(a+beat*.5,12.))*far;
      sign=(ivory*wire(n,.0042)*band(far,.43,.52)+own*(wire(far-.55,.003)+.35*glow(far-.55,.02)+wire(far-.41,.0018)));
      sign+=own*wire(abs(periodic(a+beat*.5,60.))*far,.0016)*band(far,.49,.52);
    }
    light+=sign*dash*smoothstep(.16,.36,far);
    float thread=noise(vec2(a*112.,length(d)*.9+dash));
    float lane=hash(vec2(floor(a*18.),58.));
    float cavity=(.57+.24*lane)*(.64+.41*dash);
    float splinter=abs(fract(18.*a)-.5)+.85*abs(length(d)-cavity);
    float fracture=(1.-smoothstep(.055,.077,splinter))*step(.33,lane);
    light+=v*(ivory*(.87*fracture)+own*glow(splinter,.09));
    shift+=v*rot(1.57)*d*.037*fracture;
    float frame=abs(periodic(a+.19*length(d)+dash*.097,14.));
    float strain=(.41+.36*lane)*v;
    float eta=pow(frame*3.,2.);
    shift+=strain*(d*.147+rot(1.57)*d*(eta-.25)*.13)/ratio;
    shade=max(shade,strain*(.37+.26*eta));
    light+=strain*(own*(.89*glow(frame,.0021)+.06)+gold*.37*glow(frame-.019,.0027))*smoothstep(.25,.62,length(d));
    light+=v*(.065+2.79*pow(thread,11.))*own;
    edgeBlur=v;
    split=max(split,v);
  }
  vec2 xy=clamp(uv+bend*mix(.45,1.,gentle)+clamp(shift*gentle,vec2(-.085),vec2(.085)),.001,.999);
  float haze=0.;
  vec2 stepX=dFdx(uv+bend)/pix,stepY=dFdy(uv+bend)/pix;
  if(dot(bend,bend)>1e-8)haze=clamp(.5*log2(max(max(dot(stepX,stepX),dot(stepY,stepY)),1.))-.35+2.*squeeze,0.,4.);
  vec3 raw=textureLod(scene,xy,haze).rgb;
  // Light that falls on a block or a body keeps the grain of its texture.
  if(shine.r+shine.g+shine.b>.004){
    const vec3 eyeWeight=vec3(.263,.64,.097);
    vec2 e=vec2(.0052,0.)/ratio.x;
    vec2 g=vec2(0.,.0052);
    float mean=.25*dot(textureLod(scene,xy+e,haze).rgb+textureLod(scene,xy-e,haze).rgb+textureLod(scene,xy+g,haze).rgb+textureLod(scene,xy-g,haze).rgb,eyeWeight);
    shine*=clamp((dot(raw,eyeWeight)+.012)/(mean+.012),.38,1.85);
  }
  if(split>.018){
    vec2 off=split*gentle*pix*vec2(2.3,.74);
    raw.r=textureLod(scene,xy-off,haze).r;
    raw.b=textureLod(scene,xy+off,haze).b;
  }
  if(edgeBlur>.001)raw=mix(raw,.5*(textureLod(scene,mix(xy,uv,.4),haze).rgb+textureLod(scene,mix(xy,uv,.71),haze).rgb),edgeBlur*.66*gentle);
  float value=dot(raw,vec3(.263,.64,.097));
  raw=mix(raw,value*vec3(.44,.81,1.)+vec3(.003,.014,.049),cold);
  raw=mix(raw,raw.bgr*vec3(.34,.32,.61)+vec3(.02,.035,.10),ghost);
  raw=mix(raw,vec3(.013,.013,.068)+raw.bgr*vec3(.16,.14,.26),portal);
  raw=mix(raw,value*vec3(.65,.43,.20)+vec3(.014,.009,.007),gilt);
  raw*=1.-shade*.989;
  float surround=smoothstep(.12,.83,length(d));
  raw=mix(raw,raw*vec3(.73,.78,.92)*mix(1.,.64,surround),focus*gentle);
  // A little light absorbed in haze ties the bright volumes to the native sky.
  raw+=vec3(.007,.016,.033)*focus*surround*.73;
  vec4 paint=textureLod(fx,uv,0.);
  // Diffusion is computed on the HDR geometry buffer alone, never on the player's UI.
  vec3 blur=textureLod(fx,uv,1.4).rgb*.19+textureLod(fx,uv,2.6).rgb*.29
           +textureLod(fx,uv,3.8).rgb*.40+textureLod(fx,uv,4.85).rgb*.53;
  vec3 radiance=light*mix(.56,1.,gentle)+shine*gentle;
  vec3 color=(raw+radiance)*(1.-paint.a)+paint.rgb+blur*.53*gentle;
  // Preserve both gold and blue in the high end rather than clipping to white.
  vec3 top=max(vec3(0.),color-.62);
  vec3 mapped=min(vec3(.62),color)+.38*top/(top+.38);
  float weight=sat(length(light)+paint.a+length(blur+shine));
  result=vec4(mix(color,mapped,weight),1.);
}
