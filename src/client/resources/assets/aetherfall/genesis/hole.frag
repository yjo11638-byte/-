#version 330 core
// Black sun. Bends each view ray around the mass, collects the accretion disk it crosses,
// then samples the finished scene in the direction the ray leaves.
in vec2 uv;
out vec4 outColor;
uniform sampler2D hdr,depthMap,ink;
uniform mat4 inverseClip,clip;
uniform vec3 eye,hole,axis;
uniform float t,solar,spread,turn,haste,pixel;
//CUES
const float REACH=9.4, INNER=2.72, TAU=6.2831853;

// Gas on Kepler orbits: once around at the inner edge is a fifth of that at the rim. If one cloud were turned
// for ever it would be wound up into plain circles, and nothing would seem to turn. So two generations of
// clouds take turns, and each is gone before it is wound up.
vec2 clouds(float angle,float r,float speed,float shift){
    float age=turn/.92+shift,born=floor(age),wind=(age-born)*.92;
    float u=angle-speed*wind,seed=fract(born*.6180339+shift*.37);
    float lod=clamp(log2(1.+max(0.,haste)*speed*1.6),0.,4.);
    float broad=textureLod(ink,vec2(u*2.+seed,r*.071+seed),1.2+lod).r;
    float fine=textureLod(ink,vec2(u*5.+.35*broad,r*.36+seed),.8+lod).r;
    float strand=textureLod(ink,vec2(u+.09*fine,r*1.9+seed),1.+lod).r;
    float w=1.-abs(2.*(age-born)-1.);
    return w*vec2(pow(max(.001,.62*broad+.52*fine),2.2)*4.6*(.40+1.30*strand),broad);
}
vec4 disk(vec3 q,vec3 ray,vec3 a,vec3 b){
    float r=length(q), outer=mix(INNER+.4,8.6,spread);
    float x=(r-INNER)/(outer-INNER);
    if(x<0.||x>1.)return vec4(0.);
    float angle=atan(dot(q,b),dot(q,a))/TAU,speed=pow(r/INNER,-1.5);
    vec2 fog=clouds(angle,r,speed,0.)+clouds(angle,r,speed,.5);
    float gas=fog.x;
    // Two arms trail behind the turning, with dark lanes between them. They are what the eye follows.
    float arm=.5+.5*cos(2.*TAU*(angle-.40*turn)+8.4*log(r/INNER)+3.4*(fog.y-.45));
    arm=smoothstep(.06,.94,arm);
    // Knots of fire run on their own orbits, each with a tail, and come round again over the shadow.
    float knots=0.;
    for(int i=0;i<5;i++){
        float k=float(i),at=INNER*(1.11+.27*k+.05*k*k),v=pow(at/INNER,-1.5);
        float d=fract(angle-k*.382-turn*v)-.5;                   // turns behind the knot, half a turn is the far side
        d=d>0.?d-.5:d+.5;
        float along=d>0.?exp(-d*46.):exp(d*(5.+7.*exp(-.25*haste)));
        float off=(r-at-.9*min(0.,d)*at*.35)/(.085+.05*k);
        knots+=along*exp(-off*off)*(1.45-.17*k);
    }
    float edge=smoothstep(0.,.035,x);
    float flow=(.13+1.20*arm)*(.26+.88*min(gas,1.7));
    float dens=edge*(pow(1.-x,1.05)*clamp(.16+1.15*flow,.05,1.7)+knots*.9);
    vec3 orbit=normalize(cross(axis,q));
    float doppler=pow(1./(1.-.36/sqrt(r/INNER)*dot(orbit,-ray)),2.2);
    vec3 heat=mix(vec3(1.,.30,.05),vec3(1.,.56,.19),1.-smoothstep(.25,.85,x));
    heat=mix(heat,vec3(1.,.84,.60),exp(-x*6.5)*(.35+.65*arm));
    float lip=exp(-x*x*900.);                                  // the inner edge itself, thin and white
    float glow=(.34+1.75*exp(-x*3.3))*flow+1.5*lip*(.5+.8*gas);
    return vec4((heat*glow+mix(heat,vec3(1.,.93,.80),.65)*knots*3.2)*doppler,clamp(dens*1.15,0.,.94));
}
void main(){
    vec3 scene=textureLod(hdr,uv,0.).rgb;
    outColor=vec4(scene,1.);
    vec4 q=inverseClip*vec4(uv*2.-1.,.001,1.);
    vec3 d=normalize(q.xyz/q.w-eye);
    float rs=solar/2.6;
    vec3 p=(eye-hole)/rs;
    float along=-dot(p,d), miss=dot(p,p)-along*along, grain=length(p)*pixel;
    vec3 foot=p+d*along;
    float half_=REACH*REACH-miss;
    if(half_<=0.||along+sqrt(half_)<0.)return;
    // Rings and moons on the near side stay in front.
    float dep=textureLod(depthMap,uv,0.).r;
    if(dep>0.){
        vec4 s=inverseClip*vec4(uv*2.-1.,dep,1.);
        if(length(s.xyz/s.w-eye)<along*rs-.25*solar)return;
    }
    p+=d*max(0.,along-sqrt(half_));
    vec3 a=normalize(cross(axis,vec3(.21,.93,.3))), b=cross(axis,a);
    vec3 light=vec3(0.);
    float through=1., closest=99.;
    vec3 L=cross(p,d);
    float h2=dot(L,L);
    for(int i=0;i<72;i++){
        float r=length(p);
        closest=min(closest,r);
        if(r<1.02)break;
        if(r>REACH+.01&&dot(p,d)>0.)break;
        float step_=clamp(.17*(r-.55),.05,.85);
        float taper=1.-smoothstep(REACH*.45,REACH,r);
        d=normalize(d+(-1.5*h2*p/(r*r*r*r*r)+.33*cross(axis,p)/(r*r*r*r))*taper*step_);
        vec3 n=p+d*step_;
        float s0=dot(p,axis),s1=dot(n,axis);
        if(s0*s1<0.){
            vec4 g=disk(mix(p,n,s0/(s0-s1)),d,a,b);
            light+=through*g.a*g.rgb;
            through*=1.-g.a;
            if(through<.03)break;
        }
        p=n;
    }
    vec3 back=vec3(0.);
    if(closest>1.4){
        vec4 far=clip*vec4(hole+(p+d*2.)*rs+d*62.,1.);
        vec2 where=far.xy/max(far.w,.01)*.5+.5;
        vec2 over=abs(where-.5)-.5;
        float inside=far.w<=.01?0.:1.-smoothstep(-.02,.06,max(over.x,over.y));
        back=mix(vec3(.004,.0045,.008),textureLod(hdr,clamp(where,.001,.999),0.).rgb,inside);
        back*=smoothstep(1.4,1.62,closest)*mix(.13,1.,smoothstep(2.,6.,closest));
        back=mix(back,scene,smoothstep(4.6,8.6,sqrt(max(.0,miss))));
    }
    // Light skimming the photon sphere.
    float impact=sqrt(max(.0,miss));
    // It runs around the shadow with everything else: brighter where it comes towards the eye, with a wave going round.
    float place=atan(dot(foot,b),dot(foot,a))/TAU,off=(impact-2.78)/max(.026,1.25*grain);
    float wave=.62+.9*pow(.5+.5*cos(TAU*(place-.85*turn)),3.);
    light+=through*vec3(1.,.80,.54)*(1.7*exp(-off*off)+.10*exp(-abs(impact-2.78)*7.)*smoothstep(2.5,2.78,impact))*wave;
    back=mix(scene,back,1.-smoothstep(7.2,REACH,impact));
    outColor=vec4(whole(light+through*back),1.);
}
