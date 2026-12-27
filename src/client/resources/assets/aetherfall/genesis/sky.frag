#version 330 core
in vec2 uv;
out vec4 outColor;
uniform sampler2D original,depthMap,ink;
uniform mat4 inverseClip;
uniform vec3 eye;
uniform float t,limit;
uniform int soft;
const vec3 gold=vec3(1.,.525,.129);
float sq(float x){return x*x;}
float glint(vec2 dir,float scale){
    vec2 xy=dir*scale;
    vec2 i=floor(xy);
    vec3 u=fract(vec3(i.xyx)*vec3(.1031,.1030,.0973));
    u+=dot(u,u.yzx+33.33);
    vec3 s=fract((u.xxy+u.yxx)*u.zyx);
    return step(.963,s.z)*max(0.,1.-6.5*length(fract(xy)-(.15+.7*s.xy)))*s.y;
}
void main(){
    float dep=texture(depthMap,uv).r;
    gl_FragDepth=dep;
    vec4 q=inverseClip*vec4(uv*2.-1.,dep,1.);
    vec3 pos=q.xyz/q.w;
    vec3 ray=normalize(pos-eye);
    vec3 raw=texture(original,uv).rgb;
    vec3 world=raw*raw;
    float fade=smoothstep(.03,1.69,t)*(1.-smoothstep(13.32,15.,t));
    float stop=smoothstep(8.38,9.30,t)*(1.-smoothstep(10.,10.48,t));
    float distanceToEye=length(pos-eye);
    float abyss=smoothstep(156.,360.,distanceToEye);
    if(dep<.000001)abyss=1.;
    vec2 d=ray.xz/(.49+abs(ray.y));
    vec2 sky=d*.44+vec2(.1,.48);
    float g=texture(ink,sky).r;
    float f=texture(ink,sky*2.65+.06*g).r;
    float veins=pow(max(.001,g*.72+f*.65),5.);
    float zen=smoothstep(-.15,.7,ray.z);
    vec3 haze=mix(vec3(.023,.025,.039),vec3(.001,.0016,.0045),zen);
    haze+=mix(vec3(.055,.07,.109),vec3(.14,.088,.031),f)*veins;
    haze+=(glint(d,107.)*.99+glint(d,217.)*.62)*vec3(.9,.84,.66);
    float rad=length(pos.xy);
    float home=1.-smoothstep(2.,11.,rad);
    vec3 land=world*vec3(.066,.081,.123)*(.62+.26*g+.34*home);
    land+=vec3(.026,.027,.038)*smoothstep(40.,195.,distanceToEye);
    vec3 night=mix(land,haze,abyss);
    float vertical=(76.-eye.y)/max(.0001,ray.y);
    vec3 slit=eye+ray*vertical;
    float enter=smoothstep(2.,2.65,t)*(1.-smoothstep(8.1,9.13,t));
    float rift=exp(-abs(slit.x)*.035)*exp(-sq((slit.z-98.)/114.))*step(0.,ray.y)*step(0.,vertical)*step(vertical,distanceToEye);
    night+=gold*rift*enter*(.088+.25*veins);
    vec3 color=mix(world,night,fade);
    // Pool of light behind the caster, so the body reads as a small dark figure from far away.
    float reach=length(eye.xy);
    float lift=1.1+3.*smoothstep(.2,2.,t);
    float flat_=max(.0001,dot(ray.xy,ray.xy)), nearest=-dot(eye.xy,ray.xy)/flat_;
    vec3 pass_=eye+ray*nearest;
    float aura=length(vec2(length(pass_.xy),max(0.,abs(pass_.z-lift)-.7)));
    float behind=step(0.,nearest)*smoothstep(.45,1.2,distanceToEye-nearest);
    float present=smoothstep(1.7,2.6,t)*(1.-smoothstep(8.3,9.1,t))*smoothstep(7.,16.,reach);
    color+=vec3(1.,.80,.50)*present*behind*(1.5*exp(-aura*1.15)+.28*exp(-aura*.30));
    float wave=limit*pow(clamp((t-10.)/1.81,0.,1.),.78);
    if(dep>0. && rad<limit && abs(pos.z)<91.){
        float b=texture(ink,pos.xy/(2.*limit)+.5).b*smoothstep(.1,8.,rad);
        b*=mix(.27,1.,smoothstep(5.,27.,distanceToEye));
        float veil=(1.-smoothstep(.8,1.,rad/limit))*(1.-smoothstep(14.,26.,pos.z));
        float r=abs(rad-wave);
        float ground=smoothstep(.02,.24,t-10.)*(1.-smoothstep(11.6,14.63,t));
        float local=smoothstep(.03,1.,t)*(1.-smoothstep(8.,9.18,t));
        color+=gold*(b*1.55*ground*step(rad,wave)+3.4*exp(-r*.42)*ground+exp(-r*.076)*.62*ground)*veil;
        color+=vec3(1.,.45,.076)*exp(-rad*.063)*local*(.035+.047*home);
        color+=gold*.39*exp(-abs(rad-19.*smoothstep(.01,1.85,t))*.96)*local*exp(-abs(pos.z)*.47);
        color+=gold*ground*.18*exp(-rad*.012);
    }
    outColor=vec4(mix(color,vec3(.00003,.000035,.00009),stop),1.);
}
