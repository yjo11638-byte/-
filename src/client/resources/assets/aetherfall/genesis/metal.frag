#version 330 core
uniform sampler2D ink;
uniform vec3 eye;
uniform vec3 core;
uniform vec3 pit;
uniform float t, gain, dissolve, reveal, shell, lit, runner, swallow;
uniform int kind,tier;
in vec3 w,N,p;
in vec4 mat;
out vec4 col;
const vec3 GOLD=vec3(1.,.536,.143);
//CUES
//PORTAL
float noise(vec3 d,float s){
    vec3 a=abs(d);a/=a.x+a.y+a.z;
    return a.x*texture(ink,d.yz*s).r+a.y*texture(ink,d.zx*s+.37).r+a.z*texture(ink,d.xy*s+.71).r;
}
// Expanding pressure front. Brightness is the path length through a thin shell of hot air.
vec4 front(){
    vec3 ray=normalize(w-eye), to=core-eye;
    float along=dot(to,ray), b=sqrt(max(0.,dot(to,to)-along*along))/max(shell,.01);
    if(b>=1.)discard;
    vec3 dir=normalize(w-core);
    float s=sqrt(1.-b*b);
    float gas=(s-sqrt(max(0.,.90*.90-b*b)))/.436;
    float skin=(s-sqrt(max(0.,.986*.986-b*b)))/.167;
    float turb=noise(dir,1.3)*.6+noise(dir+.02*t,3.9)*.55;
    float wisps=smoothstep(.38,.95,turb);
    vec3 c=GOLD*gas*gas*(.10+.85*wisps)+vec3(1.,.86,.62)*skin*skin*skin*(.35+.9*turb);
    // From within, the front recedes as a wall of lit dust instead of a rim.
    float within=1.-smoothstep(.35,1.,length(to)/max(shell,.01));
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
    n=normalize(n+rough*.095);
    float nv=clamp(abs(dot(n,v)),.001,1.);
    float seal=.22+1.9*smoothstep(BANG,BANG+.4,t)*(1.-smoothstep(BANG+1.4,BANG+3.3,t));
    vec3 f0=mix(vec3(.045),a,metal);
    vec3 fresnel=f0+(1.-f0)*pow(1.-nv,5.)*.75;
    vec3 c=surroundings(reflect(-v,n),seal)*fresnel*(.7+.6*grain);
    float key=max(0.,dot(n,normalize(vec3(-.52,-.42,.74))));
    float under=max(0.,dot(n,normalize(vec3(0.,-.35,-1.))));
    // Soft self-shadowing: plates darken toward the core and the hem.
    float open=mix(.42,1.,smoothstep(8.,62.,abs(p.x)+.35*abs(p.z-95.)));
    c+=a*(1.-.55*metal)*(vec3(.030,.034,.048)+vec3(.62,.60,.60)*key*open+GOLD*under*seal*.95)*(.55+.7*ash);
    // The black sun lights whatever faces it.
    vec3 toPit=pit-w; float far=max(length(toPit),.001);
    c+=(a+.1)*GOLD*lit*(tier==1?1.15:tier==3?.30:.55)*max(0.,dot(n,toPit/far))*1400./(far*far+500.);
    float crown=smoothstep(5.2,6.2,t);
    float inner=1.-smoothstep(.001,.016,hi);
    float rim=pow(1.-nv,3.);
    vec3 fill=vec3(.47,.59,.79)*(.18+.57*max(0.,-n.x));
    c*=mix(.53,.91,metal);
    c+=fill*rim*(.36+.85*ash)*(1.-metal);
    c+=GOLD*pow(max(.0,dot(n,normalize(v+normalize(vec3(.58,-.57,.56))))),70.)*(.18+1.84*metal);
    c+=GOLD*.033*exp(-abs(p.z-134.-p.x*.1)*.115)*crown;
    c+=a*mat.a*(mat.a>1.5?1.19:.24);
    // Fired nacre has a broad cool sky reflection with a grazing pearly tint.
    // Black enamel takes a narrow edge and holds the shadow beside it.
    float pearl=smoothstep(.49,.735,a.b)*(1.-smoothstep(.36,1.42,mat.a));
    float enamel=(1.-smoothstep(.022,.080,hi))*step(.002,hi);
    float ivory=.096+.57*max(0.,dot(n,normalize(vec3(-.39,-.39,.89))));
    c=mix(c,c*.43+vec3(.70,.784,.91)*ivory*(.47+.74*ash)+vec3(.61,.67,.94)*rim,pearl);
    c=mix(c,c*vec3(.33,.44,.65)+vec3(.016,.027,.051)*(.55+ash)*(.2+key)+vec3(.064,.083,.152)*rim,enamel);
    float waves=abs(p.z-(192.-76.*(t-5.3))-.24*abs(p.x));
    c+=GOLD*(metal*.45+.062)*exp(-waves*.08);
    if(mat.a>.4)c+=a*mat.a*exp(-abs(p.z-132.)*.046)*crown*.74;
    return mix(c,vec3(.00005,.00003,.00012),inner);
}
void main(){
    if(kind==2){col=front();col.rgb=whole(col.rgb);return;}
    float hotEdge=0.;
    if(kind==4 && t<7.2){
        // Whatever is still behind the membrane is seen only through the tear.
        if(eye.y<36. && w.y>=36.){
            vec2 sampleAt=mix(eye.xz,w.xz,(36.-eye.y)/max(w.y-eye.y,.00001));
            float d=gate(sampleAt);
            if(d<0. && t<6.7)discard;
            hotEdge=exp(-abs(d)*.55)*(1.-smoothstep(5.6,6.6,t));
        }
        // Who stands on the far side sees a slit of light in an empty sky, and then what comes through it.
        if(eye.y>=36. && t<6.7){
            float d=gate(w.xz);
            if(d<0. || t<TEAR)discard;
            hotEdge=exp(-abs(d)*.55)*(1.-smoothstep(5.6,6.6,t));
        }
    }
    vec2 st=p.xz+.43*p.y;
    float grain=texture(ink,st*.056).g;
    float ash=texture(ink,st*.013).r;
    float edge=reveal*223.-abs(p.x)-(1.-reveal)*17.*ash;
    if(edge<0.)discard;
    float emb=.11+.59*p.z/197.+.09*sin(p.x*.12)+.19*(ash-.45)+.045*sin(st.y*.62+st.x*.4)-dissolve;
    if(dissolve>0. && emb<0.) discard;
    vec3 n=dot(N,N)>1e-20?normalize(N):vec3(0.,0.,1.), v=normalize(eye-w);
    n*=sign(dot(n,v));
    float lambert=max(0.,dot(n,normalize(vec3(-.51,-.35,.9))));
    vec3 h=normalize(v+normalize(vec3(-.53,-.3,.83)));
    float shine=pow(max(0.,dot(n,h)),22.);
    float rim=pow(clamp(1.-abs(dot(n,v)),0.,1.),3.1);
    vec3 gold=GOLD;
    vec3 albedo=mat.rgb;
    vec3 base=albedo*(.25+.93*lambert+.16*ash);
    vec3 reflection=reflect(-v,n);
    float band=pow(max(0.,1.-2.6*abs(reflection.z-.3)),4.);
    base+=vec3(.38,.405,.49)*(1.2*shine+.18*band)*(.25+albedo.r*1.5);
    base+=mix(vec3(.54,.65,.85),gold,.6)*rim*(.073+.56*albedo.r);
    base*=.8+.38*grain;
    base+=mat.a*albedo*1.36;
    if(kind==5){
        float rad=length(p.xy);
        float blades=.5+.5*cos(12.*atan(p.y,p.x+1e-9)-1.25*t);
        float burn=exp(-abs(rad-19.4)*.33)*(.34+.66*blades);
        base*=.54+.23*blades+.31*burn;
        base+=gold*burn*.47;
    }
    if(kind==1)base=vec3(.00007,.00005,.0001)+gold*(pow(rim,6.)*1.45);
    if(kind==4){
        base=armour(n,v,grain,ash,st);
        float dawn=smoothstep(4.81,6.12,t);
        float awake=smoothstep(4.48,5.19,t)*(1.-smoothstep(8.5,9.09,t));
        if(t<BANG){
            // Beyond the tear there is no light but that of the tear itself.
            float inside=smoothstep(33.,50.,w.y);
            base*=smoothstep(1.5,3.,t)*mix(1.,tier==1?.22+.78*dawn:.02+.98*dawn*dawn,inside);
            base+=GOLD*hotEdge*(.24+.76*rim)*(tier==1?.7:1.);
            // The torn edge is a line of fire: it lights fingers, knuckles and forearms from where they hold it.
            float burn=smoothstep(2.6,3.4,t)*(1.-smoothstep(5.7,6.7,t));
            vec2 line=vec2(w.x<0.?-pin.x:pin.x,36.)-w.xy;
            float d=length(line);
            vec3 l=vec3(line/max(d,.01),0.);
            float near=(tier==1?1.:.45)*burn/(1.1+d*.16+d*d*.012);
            base+=(albedo*.8+.06)*GOLD*max(0.,dot(n,l))*near*3.6;
            base+=vec3(1.,.80,.50)*pow(max(0.,dot(n,normalize(l+v))),34.)*near*2.2;
            // The open crack in front of it, and the hole behind.
            float web=smoothstep(CRACK,CRACK+.35,t);
            base+=albedo*GOLD*max(0.,dot(n,v))*web*.16;
            base+=(tier==1?vec3(.62,.74,1.)*.62:GOLD*.10)*rim*lit;
            if(tier==2){
                float pulse=exp(-abs(t-5.16)*6.);
                float sunward=max(.0,dot(n,normalize(vec3(.22,-.82,.39))));
                base+=vec3(.63,.74,.99)*albedo*(.08+.65*sunward)*awake;
                if(mat.a>.39)base+=albedo*(.48+mat.a*.81+3.2*pulse)*awake;
                vec3 fromEye=vec3(0.,32.,134.)-p;
                base+=vec3(1.,.68,.31)*(albedo+.07)*max(0.,dot(n,normalize(fromEye)))*160./(dot(fromEye,fromEye)+32.)*(.37+.80*awake);
            }
        }
        if(tier!=1){
            float stage=max(smoothstep(tier==2?4.41:4.9,tier==2?5.19:6.2,t),step(BANG,t));
            // While it works, everything behind the hands steps back into the dark.
            float work=smoothstep(6.4,7.4,t)*(1.-step(BANG,t));
            float breathe=tier==2?.93:tier==3?.46-.04*work:.51-.05*work;
            if(t>=BANG)breathe=mix(breathe,1.,.7);
            base*=mix(.12,breathe,stage);
            if(tier==3)base*=mix(vec3(.87,.98,1.20),vec3(.90,.87,.84),smoothstep(-80.,86.,p.x));
            if(tier==2 && mat.a>1.5)base+=vec3(1.,.94,.77)*stage*.15;
        }
        // A band of light runs from the opening pupil through the breastplate and
        // out to the hands. It follows the joints during the first outward sweep.
        float passage=tier==1?5.59+.0053*(109.-p.z):tier==3?5.61+.0061*abs(p.x):5.16+.013*abs(134.-p.z);
        float pulse=exp(-abs(t-passage)*9.3);
        if(albedo.r>.001)base+=pulse*vec3(1.,.81,.57)*(albedo+.033)*(.12+smoothstep(.16,.49,albedo.r-albedo.b)*.24+min(mat.a,1.2)*.58);
        if(tier==2 && mat.a<.001 && albedo.r<.001)base=vec3(.00003,.00004,.00008);
    }
    if(kind==3)base*=vec3(2.7,2.1,1.57);
    if(kind==7){
        float transit=fract((t-6.18)*1.21-1.83*p.z);
        float gleam=exp(-transit*7.8)+exp(-(1.-transit)*64.);
        base=(vec3(.79,.335,.056)+albedo*mat.a)*(.48+.24*grain+2.6*gleam);
        base*=smoothstep(2.5,19.,length(w-eye));
    }
    if(kind==8){
        float rise=exp(-abs(2.31*(t-1.03)-p.z)*2.);
        base=armour(n,v,grain,ash,st)*.63+albedo*(rise+.28)*(.34+mat.a);
    }
    if(kind==9)base*=.13+1.48*exp(-abs(length(p.xy)-.90)*8.);
    if(kind==10){
        float streak=exp(-abs((14.43-t)*1.84-p.z)*2.43);
        if(mat.r<.001)base=vec3(.0002,.00032,.00061);
        else base=armour(n,v,grain,ash,st)+albedo*streak*(.52+mat.a)*1.65;
    }
    if(kind==11){
        // Bands of quartz run through the dark rubble.
        float seams=texture(ink,p.xz*1.24+p.y*.43).r;
        float layer=sin(42.*p.z+8.32*p.y+3.41*p.x+5.5*seams);
        base*=.41+.71*seams+.16*layer;
        base+=vec3(.086,.117,.191)*(.2+.74*lambert)*ash;
        float heated=exp(-abs(w.y-36.)*.068-abs(w.x)*.042);
        base+=GOLD*(.081+smoothstep(.6,.93,layer)*.57)*heated*(.13+rim)*smoothstep(2.2,3.56,t);
        if(mat.r>.7)base=vec3(1.,.63,.19)*(.47+.72*grain);
    }
    if(kind==12){
        float plume=smoothstep(.01,.23,p.z)*(1.-smoothstep(.88,1.,p.z));
        float stream=fract(t*1.41+1.7*p.z);
        base=(gold*.83+albedo*mat.a)*(.17+1.51*exp(-stream*5.24))*plume;
    }
    if(kind==6){
        // Light runs along the ring, a tail behind each of the ten bodies on it.
        float u=(runner-atan(p.y,p.x))*1.5915494,behind=fract(u);
        float large=step(mod(mod(floor(-u)+1.,10.),3.),.5);
        base*=.38+(1.5+2.2*large)*exp(-behind*(large>.5?2.9:5.5));
    }
    if(reveal<.999)base+=gold*4.*exp(-abs(edge)*.35);
    if(dissolve>0.){
        float hot=exp(-abs(emb)*60.);
        base*=mix(.49,1.,smoothstep(.015,.12,emb));
        base+=mix(GOLD,vec3(1.,.89,.62),hot)*2.5*hot;
    }
    // What rushes past the eye on its way into the hand is only a shadow in the dark.
    if(swallow>.2)base*=mix(1.,smoothstep(1.5,17.,length(w-eye)),smoothstep(.2,.8,swallow));
    col=vec4(whole(base*gain),1.);
}
