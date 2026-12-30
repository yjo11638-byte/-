#version 330 core
in vec2 uv;
out vec4 outColor;
uniform sampler2D original,depthMap,ink;
uniform int heroLayer,witness;
uniform mat4 inverseClip;
uniform vec3 eye;
uniform float t,limit;
uniform int soft;
uniform vec3 core,crownAt;   // the raised hand, and the breast of the being, wherever it stands now
uniform float heaven,wide;  // height and radius of the hole that stays in the sky
const vec3 gold=vec3(1.,.525,.129);
//CUES
//PORTAL
//REBIRTH
//WOUND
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
    // Only relax occlusion inside the isolated cinematic. Keep terrain shading sampled
    // from the original depth. Rain and incompatible depth never mask the summoned mesh.
    if(isnan(dep)||isinf(dep))dep=0.;
    float openSky=heroLayer==1 ? smoothstep(1.2,2.2,t)*(1.-smoothstep(12.7,14.1,t)) : 0.;
    gl_FragDepth=mix(dep,0.,openSky);
    vec4 q=inverseClip*vec4(uv*2.-1.,dep,1.);
    vec3 pos=q.xyz/q.w;
    vec4 horizon=inverseClip*vec4(uv*2.-1.,.001,1.);
    vec3 ray=normalize(horizon.xyz/horizon.w-eye);
    if(dep<.000001)pos=eye+ray*10000.;   // nothing there: the far end of the ray, never a division by nothing
    // Taken here, where every pixel of a block passes: inside a branch a graphics card may answer anything.
    vec3 at_=axes*pos+corner,acrossX=dFdx(at_),acrossY=dFdy(at_),grid=abs(acrossX)+abs(acrossY)+1e-5;
    vec3 raw=texture(original,uv).rgb;
    vec3 world=raw*raw;
    float fade=smoothstep(.02,1.19,t)*(1.-smoothstep(13.5,15.,t));
    float stop=smoothstep(CRACK+.35,POINT-.18,t)*(1.-smoothstep(BANG,BANG+.4,t));
    float distanceToEye=dep<.000001?10000.:length(pos-eye);
    float abyss=smoothstep(156.,360.,distanceToEye);
    if(dep<.000001)abyss=1.;
    vec2 d=ray.xz/(.66+abs(ray.y));
    float awakening=smoothstep(2.92,6.2,t)*(1.-.52*smoothstep(6.4,8.3,t))*(1.-smoothstep(9.0,10.,t));
    float after=smoothstep(BANG+.05,BANG+.6,t)*(1.-smoothstep(BANG+1.9,BANG+3.4,t));
    float summon=awakening+after;
    // Radial scattering through three shearing layers of cloud, anchored to the real crown.
    vec3 zenith=normalize(crownAt+vec3(0.,4.,1.)-eye);
    vec3 right=normalize(cross(zenith,vec3(0.,0.,1.))+vec3(1e-6,0.,0.));
    vec2 d0=vec2(dot(ray,right),dot(ray,cross(right,zenith)));
    float front=max(0.,dot(ray,zenith));
    float rad0=length(d0),theta=rad0>1e-6?atan(d0.y,d0.x):0.;
    vec2 cyclo=vec2(theta*.159155,rad0*.39);
    float tendril=textureLod(ink,cyclo*vec2(4.,.51)+vec2(.04*sin(rad0*6.-.51*t),-.12*t),1.5).r;
    float dust=textureLod(ink,cyclo*vec2(19.,.5)+vec2(.011*t,.71*tendril),1.).r;
    float pass=smoothstep(.26,.9,front);
    d+=d0*pass*.15*sin(rad0*7.-t*.27);
    d+=.005*t*vec2(1.,.45);
    vec2 sky=d*.44+vec2(.1,.48);
    float g=texture(ink,sky).r;
    float f=texture(ink,sky*2.65+.06*g).r;
    float veins=pow(max(.001,g*.72+f*.65),5.);
    float zen=smoothstep(-.15,.7,ray.z);
    vec3 haze=mix(vec3(.009,.014,.032),vec3(.00065,.0011,.004),zen);
    haze+=mix(vec3(.036,.058,.122),vec3(.08,.063,.052),f)*veins*.71;
    float radiance=(.23+1.78*pow(max(.001,tendril),3.)+1.86*pow(max(.001,dust),5.))*pass;
    float corona=.20*exp(-3.32*rad0)+.51*exp(-7.*rad0)+.074*exp(-abs(rad0-.36)*14.);
    haze+=mix(vec3(1.,.53,.19),vec3(1.,.81,.52),tendril)*summon*radiance*corona;
    haze+=vec3(.25,.32,.49)*pass*pow(max(.001,tendril),4.)*(.35+.65*after)*.52;
    haze+=(glint(d,107.)*.99+glint(d,217.)*.62)*vec3(.9,.84,.66);
    float rad=length(pos.xy);
    float home=1.-smoothstep(2.,11.,rad);
    vec3 land=world*vec3(.066,.081,.123)*(.62+.26*g+.34*home);
    land+=vec3(.026,.027,.038)*smoothstep(40.,195.,distanceToEye);
    vec3 night=mix(land,haze,abyss);
    float travel=abs(ray.y)>.0001?(36.-eye.y)/ray.y:-1.;
    if(travel>0. && t>.74 && t<7.4){
        vec2 at=eye.xz+ray.xz*travel;
        float sd=gate(at),a=abs(sd), strength=smoothstep(.74,1.6,t)*(1.-smoothstep(6.0,6.9,t))*smoothstep(-.6,.6,distanceToEye-travel);
        // Three successively deeper planes with parallax, soot, gold light and paring veins.
        vec3 beyond=vec3(.002,.004,.009);
        for(int j=0;j<3;j++){
            float k=float(j);
            vec2 q=at+ray.xz*((16.+42.*k)/abs(ray.y));
            vec2 u=(q-vec2(0.,98.))*(.0071-.0017*k);
            float cloud=textureLod(ink,u*vec2(1.,.53)+vec2(.24*k,.034*t),.65).r;
            float ash=textureLod(ink,u*1.7+vec2(k+.096*cloud,-.043*t),1.).r;
            float arc=exp(-abs(length(u)-(.52+.25*k))*(31.+27.*k));
            beyond+=(.007+pow(max(.01,cloud*.68+.51*ash),4.)*.25)*mix(vec3(.19,.29,.51),vec3(1.,.64,.27),k*.42);
            beyond+=gold*(arc*(.038+ash*.21)+glint(u+.012*t,41.)*.37);
        }
        float tear=smoothstep(1.18,3.95,t);
        float vein=textureLod(ink,vec2(.014*at.x,.008*at.y-.13*t),1.).r;
        float rim=.39+.91*vein+.38*(1.-tear);
        float h=at.y-(at.x<0.?pin.y:pin.z);
        float fork=textureLod(ink,at*.022,1.).r;
        float seams=abs(sin(.094*h+.068*sd+.42*sin(.14*h-.12*sd)+.2*sin(.39*h+.21*sd)+.69*fork));
        float split=exp(-seams*29.)*smoothstep(.3,5.,-sd)*exp(min(0.,sd)*.044)*smoothstep(3.0,5.2,t);
        float claw=exp(-abs(h)*.075)*smoothstep(3.02,3.5,t)*(1.-smoothstep(5.7,6.3,t));
        beyond+=gold*(.16+.57*claw)*rim*exp(-a*.055);
        // Once it stands in the open there is only one sky.
        night=mix(night,beyond,strength*(1.-smoothstep(5.5,6.3,t))*smoothstep(-.15,.15,sd));
        night+=strength*(vec3(1.,.85,.57)*exp(-a*3.6)*(2.56+3.*claw)+gold*rim*(.27*exp(-a*.098)+.91*exp(-a*.79)+split*.99+.95*claw*exp(-a*.138)));
    }
    vec3 air=vec3(0.),crown=crownAt-eye;
    float closest=dot(crown,ray);
    float shaft=length(ray*closest-crown);
    float volume=step(0.,closest)*smoothstep(-36.,66.,distanceToEye-closest);
    air+=vec3(1.,.67,.32)*summon*radiance*volume*(.048*exp(-shaft*.013)+.38*exp(-shaft*.086));
    float uplight=smoothstep(BANG,BANG+.24,t)*(1.-smoothstep(BANG+.42,BANG+2.0,t));
    vec3 delta=vec3(0.,0.,4.69)-eye;
    float beamDepth=dot(ray.xy,delta.xy)/max(.001,dot(ray.xy,ray.xy));
    vec3 beam=eye+ray*beamDepth;
    float height=smoothstep(-3.,4.,beam.z)*(1.-smoothstep(34.,232.,beam.z));
    air+=vec3(1.,.74,.37)*height*uplight*smoothstep(3.,36.,length(eye.xy))*step(0.,beamDepth)*smoothstep(0.,3.,distanceToEye-beamDepth)
        *(.5*exp(-length(beam.xy)*.074)+3.1*exp(-length(beam.xy)*.96));
    vec3 color=mix(world,night+air,fade);
    float x=t-BANG,reach_=(heaven-eye.z)/max(ray.z,.0001);
    bool under=ray.z>.004&&eye.z<heaven,ether=dep<.000001||under&&reach_<distanceToEye;
    vec2 roof=eye.xy+ray.xy*reach_;
    if(x>0.){
        // The land is gone with everything else: stars where it was, until the pen comes by.
        vec3 morning=world*mix(vec3(1.),vec3(1.30,1.14,.98),(1.-smoothstep(1.7,3.3,x))*(1.-smoothstep(50.,130.,distanceToEye)));
        color=haze*(ether?1.:.46);
        if(!ether){
            vec2 px=1./vec2(textureSize(depthMap,0));
            // An outline where the land falls away by some blocks behind a smooth edge. The holes in the leaves of a wood are no edge.
            float crease=0.;
            for(int k=0;k<4;k++){
                vec2 d=px*(k<2?vec2(1.-2.*float(k),0.):vec2(0.,5.-2.*float(k)))*max(1.,.00195/pixel);
                float near1=textureLod(depthMap,uv-d,0.).r,near2=textureLod(depthMap,uv-2.5*d,0.).r,slope=dep-near1,blocks=distanceToEye/dep;
                float drop=min(dep+slope-textureLod(depthMap,uv+d,0.).r,dep+2.5*slope-textureLod(depthMap,uv+2.5*d,0.).r)*blocks;
                crease=max(crease,smoothstep(1.3,3.6,drop)*step(abs(near2-dep+2.5*slope)*blocks,.6));
            }
            crease*=(1.-.72*smoothstep(30.,150.,distanceToEye))*smoothstep(4.,14.,distanceToEye);
            vec3 n=cross(acrossX,acrossY);n=dot(n,n)>1e-24?normalize(n):vec3(0.,1.,0.);
            vec4 pen=chart(at_,acrossX,acrossY,n,distanceToEye,x-arrival(length(pos.xy)+.6*abs(pos.z)),crease);
            // Everybody else keeps the ground under their feet: it only lies in the dark, they may be in the middle of a fight.
            if(witness!=0)color=mix(color,world*vec3(.34,.40,.52)+haze*.12,smoothstep(0.,.12,x));
            color=mix(color,morning,pen.a)+pen.rgb*(soft==1?.6:1.);
        }else{
            // The sky is closed from the horizon upwards, and stops at the rim of the wound.
            float u=clamp((x-1.45)/1.85,0.,1.),seam=torn_(roof);
            float m=under?log(length(roof)/((wide+3400.*pow(1.-u,3.3))*seam)):9.;
            float back=smoothstep(-.010,.014,m)*step(.0001,u);
            color=mix(color,morning,back);
            color+=vec3(1.,.77,.42)*(exp(-abs(m)*34.)*1.25+exp(-abs(m)*7.)*.22)*(.25+seam)*smoothstep(0.,.05,u)*(1.-smoothstep(.93,1.,u))*(soft==1?.55:1.);
        }
        color=mix(color,world,smoothstep(13.9,15.,t))+air;
    }
    float contact=1.-smoothstep(1.72,3.19,t);
    float bevel=1.-smoothstep(.12,.74,abs(pos.z));
    float rp=19.*smoothstep(.01,1.85,t);
    // The seal darkens the stone just before the engraved edge catches up with it.
    color*=1.-.76*contact*bevel*(1.-smoothstep(rp,rp+1.38,rad))*smoothstep(.0,.41,t);
    float dawn=1.-smoothstep(1.65,2.43,t);
    float wake=exp(-abs(rad-rp*.92)*1.4)*dawn*smoothstep(.05,.49,t);
    color+=vec3(1.,.74,.41)*wake*bevel*(.53+.83*g);
    // Golden dust remaining within the innermost air after the front passes.
    float silentAir=smoothstep(BANG+.15,BANG+.5,t)*(1.-smoothstep(BANG+1.5,BANG+3.1,t));
    float dustFront=exp(-abs(ray.z-.012)*9.);
    color+=gold*silentAir*dustFront*veins*.38;
    // Pool of light behind the caster, so the body reads as a small dark figure from far away.
    float reach=length(eye.xy);
    float lift=1.1+3.*smoothstep(.2,2.,t);
    float flat_=max(.0001,dot(ray.xy,ray.xy)), nearest=-dot(eye.xy,ray.xy)/flat_;
    vec3 pass_=eye+ray*nearest;
    float aura=length(vec2(length(pass_.xy),max(0.,abs(pass_.z-lift)-.7)));
    float behind=step(0.,nearest)*smoothstep(.45,1.2,distanceToEye-nearest);
    float present=smoothstep(.40,1.17,t)*(1.-smoothstep(8.9,10.1,t))*smoothstep(2.7,8.3,reach);
    color+=vec3(1.,.80,.50)*present*behind*(1.5*exp(-aura*1.15)+.28*exp(-aura*.30));
    // Preserve the caster's own colours. The light cast from the ground
    // reaches the avatar while the rest of the landscape falls into shadow.
    float rider=3.*(smoothstep(0.,2.,t)-smoothstep(BANG,15.,t));
    float portrait=(1.-smoothstep(.52,1.08,rad))*(1.-smoothstep(.86,1.43,abs(pos.z-rider-1.)));
    float closeup=(1.-smoothstep(2.,3.,t)+smoothstep(13.5,14.3,t))*fade;
    color=mix(color,world*vec3(1.12,.86,.69)+vec3(.016,.019,.030),portrait*closeup*.83);
    float sink=1.-smoothstep(13.22,14.52,t);
    vec3 sealPos=vec3(0.,.33+36.*sink*sink,2.22+109.*sink)-eye;
    float descent=length(cross(ray,normalize(sealPos)))*length(sealPos)/(.59+9.1*sink);
    float release=smoothstep(13.24,13.81,t)*(1.-smoothstep(14.54,14.91,t));
    color+=vec3(1.,.69,.29)*release*step(.0,dot(ray,sealPos))*smoothstep(1.6,5.,length(sealPos))*
        (.41*exp(-descent*.96)+.24*exp(-abs(descent-1.)*6.7));
    float veins_=dep>0.?textureGrad(ink,pos.xy/(2.*limit)+.5,clamp(dFdx(pos.xy)/(2.*limit),-.5,.5),clamp(dFdy(pos.xy)/(2.*limit),-.5,.5)).b:0.;
    float wave=limit*pow(clamp((t-BANG)/1.75,0.,1.),.78);
    if(dep>0. && rad<limit && abs(pos.z)<91.){
        float b=veins_*smoothstep(.1,8.,rad);
        // What ran over the ground lies on the ground only, and is gone when the land has its colours back.
        float bare=x>0.?(1.-smoothstep(.9,1.7,x))*smoothstep(.55,.85,abs(dot(normalize(cross(acrossX,acrossY)+vec3(1e-9)),vec3(0.,1.,0.)))):1.;
        b*=bare;
        b*=mix(.27,1.,smoothstep(5.,27.,distanceToEye));
        float veil=(1.-smoothstep(.8,1.,rad/limit))*(1.-smoothstep(14.,26.,pos.z));
        float r=abs(rad-wave);
        float ground=smoothstep(.02,.24,t-BANG)*(1.-smoothstep(BANG+1.7,BANG+3.6,t));
        float local=smoothstep(.03,1.,t)*(1.-smoothstep(9.2,10.2,t));
        color+=gold*(b*1.55*ground*step(rad,wave)+3.4*exp(-r*.42)*ground+exp(-r*.076)*.62*ground)*veil;
        color+=vec3(1.,.45,.076)*exp(-rad*.063)*local*(.035+.047*home);
        color+=gold*.39*exp(-abs(rad-19.*smoothstep(.01,1.85,t))*.96)*local*exp(-abs(pos.z)*.47);
        color+=gold*ground*(x>0.?.03:.14)*exp(-rad*.012);
        float ring1=exp(-abs(rad-wave*.75)*.39)+.47*exp(-abs(rad-wave*.68)*.26);
        color+=gold*ground*ring1*veil*(.17+.47*b);
        float shock=exp(-r*.091)*ground;
        color+=world*vec3(1.,.75,.34)*shock*(.76+.64*f)*veil;
        float contour=exp(-abs(rad-19.)*.18)*exp(-abs(pos.z)*.33);
        color+=world*vec3(1.,.58,.18)*contour*.24*local;
    }
    if(witness!=0){
        // A remote eclipse is in the world. The sky recedes but an observer can
        // still follow the terrain and the figure holding the last light.
        float localTerrain=(1.-smoothstep(18.,124.,distanceToEye))*step(x,0.);
        color+=world*fade*localTerrain*vec3(.20,.21,.235);
        if(stop>.0001){
            vec3 hand=core-eye;
            float depth=dot(hand,ray);
            float axis=length(ray*depth-hand);
            float lineOfSight=step(.01,depth)*smoothstep(-1.8,2.8,distanceToEye-depth);
            float crownShadow=exp(-.019*axis)*lineOfSight;
            color*=1.-stop*(.34+.57*crownShadow)*(1.-.82*localTerrain);
            float radius=max(.0,length(beam.xy));
            float heightFade=smoothstep(-1.,6.,beam.z)*(1.-smoothstep(20.,145.,beam.z));
            float thread=step(.0,beamDepth)*smoothstep(-1.,3.,distanceToEye-beamDepth);
            float veil=heightFade*thread*(.024*exp(-radius*.109)+.20*exp(-radius*1.39));
            float penumbra=(.050*exp(-axis*.117)+.37*exp(-axis*.58))*lineOfSight;
            float quiet=1.-.57*smoothstep(POINT-.05,BANG-.025,t);
            color+=vec3(1.,.71,.37)*stop*quiet*(veil+penumbra)*(soft==1?.46:1.);
        }
    }else color=mix(color,vec3(.00003,.000035,.00009),stop);
    if(x>2.2&&ether&&under){
        // First only its depth, inside the dark that is still there. Its rim takes over from the closing sky.
        vec4 w=wound(roof,wide,ray,t,smoothstep(2.2,3.1,x)*(soft==1?.8:1.),smoothstep(3.05,3.35,x));
        vec3 seen=sqrt(max(color,vec3(0.)))*(1.-w.a)+w.rgb;
        color=seen*seen;
    }
    outColor=vec4(whole(color),1.);
}
