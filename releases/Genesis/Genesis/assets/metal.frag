#version 330 core
uniform sampler2D ink;
uniform vec3 eye;
uniform float t, gain, dissolve, reveal;
uniform int kind;
in vec3 w,N,p;
in vec4 mat;
out vec4 col;
void main(){
    vec2 st=p.xz+.43*p.y;
    float grain=texture(ink,st*.056).g;
    float ash=texture(ink,st*.013).r;
    float edge=reveal*149.-abs(p.x)-(1.-reveal)*12.*ash;
    if(edge<0.)discard;
    float emb=ash*.48+(.40+.54*p.z/185.)*.55-dissolve;
    if(dissolve>0. && emb<0.) discard;
    vec3 n=normalize(N), v=normalize(eye-w);
    n*=sign(dot(n,v));
    float lambert=max(0.,dot(n,normalize(vec3(-.51,-.35,.9))));
    vec3 h=normalize(v+normalize(vec3(-.53,-.3,.83)));
    float shine=pow(max(0.,dot(n,h)),22.);
    float rim=pow(1.-abs(dot(n,v)),3.1);
    vec3 gold=vec3(1.,.565,.18);
    vec3 albedo=mat.rgb;
    vec3 base=albedo*(.25+.93*lambert+.16*ash);
    vec3 reflection=reflect(-v,n);
    float band=pow(max(0.,1.-2.6*abs(reflection.z-.3)),4.);
    base+=vec3(.38,.405,.49)*(1.2*shine+.18*band)*(.25+albedo.r*1.5);
    base+=mix(vec3(.54,.65,.85),gold,.6)*rim*(.073+.56*albedo.r);
    base*=.8+.38*grain;
    base+=mat.a*albedo*1.36;
    if(kind==1)base=vec3(.00007,.00005,.0001)+gold*(pow(rim,6.)*1.45);
    if(kind==2)base*=vec3(.40,.34,.27);
    if(kind==3)base*=vec3(2.7,2.1,1.57);
    if(reveal<.999)base+=gold*4.*exp(-abs(edge)*.35);
    if(dissolve>0.)base+=vec3(1.,.64,.24)*3.*exp(-abs(emb)*48.);
    col=vec4(base*gain,1.);
}
