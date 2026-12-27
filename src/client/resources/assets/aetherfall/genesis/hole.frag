#version 330 core
// Black sun. Bends each view ray around the mass, collects the accretion disk it crosses,
// then samples the finished scene in the direction the ray leaves.
in vec2 uv;
out vec4 outColor;
uniform sampler2D hdr,depthMap,ink;
uniform mat4 inverseClip,clip;
uniform vec3 eye,hole,axis;
uniform float t,solar,spread;
const float REACH=9.4, INNER=2.72, TAU=6.2831853;

vec4 disk(vec3 q,vec3 ray,vec3 a,vec3 b){
    float r=length(q), outer=mix(INNER+.4,7.9,spread);
    float x=(r-INNER)/(outer-INNER);
    if(x<0.||x>1.)return vec4(0.);
    float turn=atan(dot(q,b),dot(q,a))/TAU-t*.42/pow(r/INNER,1.5);
    float broad=textureLod(ink,vec2(turn*2.,r*.083+.11),1.5).r;
    float fine=textureLod(ink,vec2(turn*3.+.4*broad,r*.31),1.).r;
    float thread=textureLod(ink,vec2(turn,r*1.27),2.).r;
    float gas=.25+1.5*broad*fine*2.2+.7*(thread-.4);
    float dens=smoothstep(0.,.07,x)*pow(1.-x,1.35)*clamp(gas,.04,1.6);
    vec3 orbit=normalize(cross(axis,q));
    float doppler=pow(1./(1.-.40/sqrt(r/INNER)*dot(orbit,-ray)),2.7);
    vec3 heat=mix(vec3(1.,.31,.055),vec3(1.,.60,.23),smoothstep(.85,.25,x));
    heat=mix(heat,vec3(1.,.90,.74),exp(-x*7.5));
    return vec4(heat*(.55+4.6*exp(-x*3.6))*doppler,clamp(dens*1.15,0.,.94));
}
void main(){
    vec3 scene=textureLod(hdr,uv,0.).rgb;
    outColor=vec4(scene,1.);
    vec4 q=inverseClip*vec4(uv*2.-1.,.001,1.);
    vec3 d=normalize(q.xyz/q.w-eye);
    float rs=solar/2.6;
    vec3 p=(eye-hole)/rs;
    float along=-dot(p,d), miss=dot(p,p)-along*along;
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
        d=normalize(d-1.5*h2*p/(r*r*r*r*r)*taper*step_);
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
        back*=smoothstep(1.4,1.62,closest)*mix(.45,1.,smoothstep(2.,7.,closest));
    }
    // Light skimming the photon sphere.
    light+=through*vec3(1.,.74,.40)*1.1*exp(-abs(closest-1.6)*16.);
    outColor=vec4(light+through*back,1.);
}
