#version 330 core
uniform sampler2D ink;
uniform vec3 eye;
uniform vec3 core;
uniform float t, gain, dissolve, reveal, shell;
uniform int kind;
in vec3 w,N,p;
in vec4 mat;
out vec4 col;
const vec3 GOLD=vec3(1.,.565,.18);
float noise(vec3 d,float s){
    vec3 a=abs(d);a/=a.x+a.y+a.z;
    return a.x*texture(ink,d.yz*s).r+a.y*texture(ink,d.zx*s+.37).r+a.z*texture(ink,d.xy*s+.71).r;
}
// Expanding pressure front. Brightness is the path length through a thin shell of hot air.
vec4 front(){
    vec3 ray=normalize(w-eye), to=core-eye;
    float along=dot(to,ray), b=sqrt(max(0.,dot(to,to)-along*along))/shell;
    if(b>=1.)discard;
    vec3 dir=normalize(w-core);
    float s=sqrt(1.-b*b);
    float gas=(s-sqrt(max(0.,.90*.90-b*b)))/.436;
    float skin=(s-sqrt(max(0.,.986*.986-b*b)))/.167;
    float turb=noise(dir,1.3)*.6+noise(dir+.02*t,3.9)*.55;
    float wisps=smoothstep(.38,.95,turb);
    vec3 c=GOLD*gas*gas*(.10+.85*wisps)+vec3(1.,.86,.62)*pow(skin,3.)*(.35+.9*turb);
    // From within, the front recedes as a wall of lit dust instead of a rim.
    float within=1.-smoothstep(.35,1.,length(to)/shell);
    float grit=noise(dir,.55+shell*.021)*.6+noise(dir+.31,1.4+shell*.052)*.55;
    float dust=(.12+1.9*pow(smoothstep(.36,1.,grit),1.6))*exp(-abs(dir.z)*(5.+shell*.05))*(1.-.55*smoothstep(60.,190.,shell));
    c+=GOLD*mix(.9*exp(-abs(dir.z)*70.)*(.3+wisps),dust,within);
    return vec4(c*gain*.62*smoothstep(1.,9.,length(w-eye)),1.);
}
// What polished armour sees: cold key light, the rift behind it, the seal below.
vec3 surroundings(vec3 d,float seal){
    float cloud=texture(ink,d.xz*.23+.5).r;
    vec3 c=mix(vec3(.010,.012,.020),vec3(.085,.095,.135),smoothstep(-.35,.9,d.z))*(.35+1.5*cloud);
    c+=vec3(.86,.92,1.)*1.9*smoothstep(.72,.98,dot(d,normalize(vec3(-.52,-.42,.74))));
    c+=GOLD*1.7*pow(max(0.,dot(d,normalize(vec3(.12,.96,.22)))),5.);
    c+=GOLD*seal*pow(max(0.,-d.z),2.);
    return c;
}
vec3 armour(vec3 n,vec3 v,float grain,float ash,vec2 st){
    vec3 a=mat.rgb;
    float hi=max(a.r,max(a.g,a.b)), metal=smoothstep(.28,.6,(hi-min(a.r,min(a.g,a.b)))/max(hi,.001));
    vec3 rough=vec3(texture(ink,st*.19).g,texture(ink,st.yx*.17+.31).g,texture(ink,st*.23+.62).g)-.5;
    n=normalize(n+rough*.20);
    float nv=max(.001,abs(dot(n,v)));
    float seal=.22+1.9*smoothstep(10.,10.5,t)*(1.-smoothstep(11.6,13.6,t));
    vec3 f0=mix(vec3(.045),a,metal);
    vec3 fresnel=f0+(1.-f0)*pow(1.-nv,5.)*.75;
    vec3 c=surroundings(reflect(-v,n),seal)*fresnel*(.7+.6*grain);
    float key=max(0.,dot(n,normalize(vec3(-.52,-.42,.74))));
    float under=max(0.,dot(n,normalize(vec3(0.,-.35,-1.))));
    // Soft self-shadowing: plates darken toward the core and the hem.
    float open=mix(.42,1.,smoothstep(8.,62.,abs(p.x)+.35*abs(p.z-95.)));
    c+=a*(1.-.55*metal)*(vec3(.030,.034,.048)+vec3(.62,.60,.60)*key*open+GOLD*under*seal*.95)*(.55+.7*ash);
    // The black sun lights whatever faces it.
    vec3 toSun=vec3(0.,-16.,75.)-w; float far=length(toSun);
    float sun=smoothstep(5.2,6.8,t)*(1.-smoothstep(8.,9.,t));
    c+=(a+.1)*GOLD*sun*max(0.,dot(n,toSun/far))*1400./(far*far+500.);
    c+=a*mat.a*(mat.a>1.5?1.25:.32);
    return c;
}
void main(){
    if(kind==2){col=front();return;}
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
    vec3 gold=GOLD;
    vec3 albedo=mat.rgb;
    vec3 base=albedo*(.25+.93*lambert+.16*ash);
    vec3 reflection=reflect(-v,n);
    float band=pow(max(0.,1.-2.6*abs(reflection.z-.3)),4.);
    base+=vec3(.38,.405,.49)*(1.2*shine+.18*band)*(.25+albedo.r*1.5);
    base+=mix(vec3(.54,.65,.85),gold,.6)*rim*(.073+.56*albedo.r);
    base*=.8+.38*grain;
    base+=mat.a*albedo*1.36;
    if(kind==1)base=vec3(.00007,.00005,.0001)+gold*(pow(rim,6.)*1.45);
    if(kind==4)base=armour(n,v,grain,ash,st);
    if(kind==3)base*=vec3(2.7,2.1,1.57);
    if(reveal<.999)base+=gold*4.*exp(-abs(edge)*.35);
    if(dissolve>0.)base+=vec3(1.,.64,.24)*3.*exp(-abs(emb)*48.);
    col=vec4(base*gain,1.);
}
