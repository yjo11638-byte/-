#version 330 core
// r: the opening   g: light it sheds   b: heat of the running tip   a: how deep inside the opening
in vec2 p;
flat in vec4 bone,born;               // born: age at a and b, half width, reach of its light
flat in float clear;
uniform float pixel;
out vec4 field;
void main(){
    vec2 e=bone.zw-bone.xy;
    float h=clamp(dot(p-bone.xy,e)/max(dot(e,e),1e-10),0.,1.);
    float d=length(p-bone.xy-h*e),age=max(0.,mix(born.x,born.y,h));
    // A hairline at the tip, gaping behind it.
    float w=born.z*(.30+.70*smoothstep(0.,.42,age));
    float slim=min(1.,w/(pixel*.60));
    w=max(w,pixel*.60);
    float soft_=pixel*.72,fade=1.-smoothstep(.25,1.,d/born.w);
    field.r=(1.-smoothstep(w-soft_,w+soft_,d))*slim;
    field.g=exp(-max(0.,d-w)/(born.w*.26))*fade*slim;
    field.b=exp(-age*11.)*(exp(-max(0.,d-w)/(pixel*1.3))*.75+.25*exp(-d/(born.w*.30))*fade);
    field.a=clamp(1.-d/(w+soft_),0.,1.)*slim*smoothstep(1.,2.6,w/pixel);
    // It starts at the rim. The hole itself does not crack.
    field*=smoothstep(clear,clear+.055+.35*clear,length(p));
}
