#version 330 core
in vec2 uv;
out vec4 result;
uniform sampler2D scene, fx, zmap;
uniform float t, gentle;
uniform int count;
uniform vec4 centers[12]; // xy, radius in screen heights, depth
uniform vec4 kinds[12]; // kind, phase, relative width and rotation
const float tau=6.2831853;
float filament(float r,float width){return width/(abs(r)+width);}
vec3 field(vec2 xy,float phase){
    float r=length(xy);
    float a=atan(xy.y,xy.x);
    vec3 c=vec3(.0);
    for(int j=0;j<3;j++){
        float w=float(j)*1.7;
        float b=phase*(.19+w*.03)+w+sin(4.*a-w+phase)*.05;
        float radial=r*(7.+w)-phase*.44;
        float l=abs(sin(2.*a+radial+b));
        c+=vec3(.09,.09,.34)*filament(l,.07)*(.5+.5*sin(radial*7.+2.*a));
    }
    return c;
}
void main(){
    vec2 pix=1./vec2(textureSize(scene,0)), ratio=vec2(pix.y/pix.x,1.);
    float depth=texture(zmap,uv).r;
    vec2 delta=vec2(0.);
    float night=0.,freeze=0.,rift=0.;
    vec3 emission=vec3(0.);
    for(int i=0;i<count;i++){
        vec4 p=centers[i],k=kinds[i];
        vec2 q=(uv-p.xy)*ratio/max(.001,p.z);
        if(dot(q,q)>3.24||depth>p.w*1.10+.00004)continue;
        float r=length(q);
        float gain=k.y;
        if(k.x<1.5){
            q=mat2(cos(k.w),-sin(k.w),sin(k.w),cos(k.w))*q;
            float blade=abs(q.y+q.x*q.x*.4);
            float m=gain*(1.-smoothstep(.48,1.,abs(q.x)))*(1.-smoothstep(.0,.24,blade));
            delta.y+=sign(q.y)*m*.014;
            night=max(night,m*.78);
        }else if(k.x<3.){
            float a=atan(q.y,q.x);
            float v=gain*(1.-smoothstep(.14,1.23,r));
            delta+=q*p.z*v*.63/ratio+vec2(-q.y,q.x)*v*.024;
            night=max(night,v);
            emission+=v*field(q,t*2.6)*2.;
            emission+=vec3(1.4,1.02,.56)*gain*filament(r-.21,.013)*(.9+.1*sin(t*8.+a*7.));
            float stream=length(q*vec2(.75,3.0)+vec2(.0,.15*sin(q.x*3.)));
            emission+=vec3(.58,.33,1.)*gain*filament(stream-.58,.028)*(1.-smoothstep(.68,1.25,r));
            if(r<.19){emission*=.03;night=max(night,gain);}
        }else if(k.x<5.5){
            vec2 l=vec2(q.x/max(.12,k.z),q.y);
            float R=length(l);
            if(R>1.35)continue;
            float v=gain*(1.-smoothstep(.81,1.,R));
            float a=atan(l.y,l.x);
            rift=max(rift,v);
            delta+=.027*v*vec2(sin(2.*a+t+R*9.),cos(a+R*14.-t))+.045*l*v;
            emission+=gain*vec3(.68,.52,1.32)*filament(R-.94,.022);
            emission+=v*field(l,t*3.)+v*vec3(.12,.46,.77)*pow(abs(sin(12.*R+sin(7.*a+t)*.7-t*3.)),20.)*.22;
        }else {
            float v=gain*(1.-smoothstep(.75,1.,r));
            freeze=max(freeze,v);
            emission+=gain*vec3(.1,.49,.58)*filament(r-.97,.004);
            delta+=gain*.004*q*filament(r-.97,.04);
        }
    }
    vec2 xy=clamp(uv+delta*gentle,.001,.999);
    vec3 raw=texture(scene,xy).rgb;
    float luma=dot(raw,vec3(.26,.64,.10));
    raw=mix(raw,luma*vec3(.47,.83,.97)+vec3(.0,.013,.038),freeze*.78);
    raw=mix(raw,raw.bgr*vec3(.44,.38,.72)+vec3(.02,.024,.12),rift*.93);
    raw*=1.-night*.98;
    vec4 magic=texture(fx,uv);
    vec3 glow=vec3(0.);
    for(int j=0;j<8;j++){
        float a=float(j)*2.39996323;
        vec2 dir=vec2(cos(a),sin(a))*pix;
        glow+=texture(fx,uv+dir*2.).rgb*.046+texture(fx,uv-dir*5.).rgb*.032+texture(fx,uv+dir*10.).rgb*.018;
    }
    vec3 lit=magic.rgb+glow*gentle+emission*gentle;
    vec3 composite=raw*(1.-magic.a)+lit;
    result=vec4(mix(composite,1.-exp(-composite*1.54),smoothstep(.05,1.2,max(lit.r,max(lit.g,lit.b)))*.65),1.);
}
