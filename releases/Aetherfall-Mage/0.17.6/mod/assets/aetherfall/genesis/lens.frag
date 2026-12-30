#version 330 core
in vec2 uv;
out vec4 outColor;
uniform sampler2D hdr,ink,field;
uniform vec3 eclipse, focus, visor;
uniform mat4 inverseClip;
uniform vec3 eye,core;
uniform float t,aspect,shell,seen;
uniform vec2 origin;
uniform int soft,torn;
const vec3 gold=vec3(1.,.53,.153);
//CUES
vec3 blur(vec2 v,float level){
    vec2 px=exp2(level)*1.15/vec2(textureSize(hdr,0));
    vec3 s=textureLod(hdr,v,level).rgb*4.;
    for(int x=-1;x<2;x+=2){
        s+=2.*(textureLod(hdr,v+vec2(x,0)*px,level).rgb+textureLod(hdr,v+vec2(0,x)*px,level).rgb);
        for(int y=-1;y<2;y+=2)s+=textureLod(hdr,v+vec2(x,y)*px,level).rgb;
    }
    return s/16.;
}
void main(){
    vec2 dim=vec2(aspect,1.);
    vec2 v=uv, delta=(uv-eclipse.xy)*dim, spark=(uv-focus.xy)*dim;
    if(focus.z<0.||length(spark)>1.5)spark=(uv-.5)*dim;
    // The point waits in the middle of the dark, whatever the camera does behind it.
    spark=mix(spark,(uv-.5)*dim,smoothstep(POINT-.34,POINT-.06,t)*(1.-smoothstep(BANG,BANG+(soft==1?.02:.17),t)));
    float l=length(delta), r=length(spark);
    float radius=max(eclipse.z,0.);
    float e=smoothstep(IGNITE,IGNITE+1.7,t)*(1.-smoothstep(POINT-.42,POINT-.12,t))*step(.0001,radius);
    float side=abs(l-radius);
    float impact=smoothstep(BANG-.004,BANG+.055,t)*(1.-smoothstep(BANG+.055,BANG+.44,t));
    float singularity=smoothstep(POINT-.62,POINT-.06,t)*(1.-smoothstep(BANG,BANG+.27,t));
    float edge=exp(-side*22.)*e;
    // Air compressed at the limb of the sphere refracts the world behind it.
    vec4 far=inverseClip*vec4(uv*2.-1.,.001,1.);
    vec3 ray=normalize(far.xyz/far.w-eye), to=core-eye;
    float along=dot(to,ray), circle=1.-sqrt(max(0.,dot(to,to)-along*along))/max(shell,.01);
    float rip=step(shell*1.01,length(to))*step(0.,along)*step(0.,circle)*exp(-max(circle,0.)*13.)*smoothstep(0.,.012,circle)*smoothstep(BANG,BANG+.2,t)*(1.-smoothstep(BANG+1.2,BANG+1.9,t));
    // Convergence is a changing map of space. It pinches the photographed terrain and
    // the distant orrery through the same centre, then releases it under the blackout.
    float fold=smoothstep(CRACK+.3,POINT-.3,t)*(1.-smoothstep(POINT-.28,POINT-.03,t));
    float visible=step(.001,radius)*(1.-smoothstep(.52,1.27,length((eclipse.xy-.5)*dim)));
    vec2 toCore=delta/(l+.00012);
    float theta=atan(delta.y,delta.x);
    vec2 polar=vec2(theta*.15915494,l*.18);
    float wisps=textureLod(ink,polar*vec2(3.,1.)+vec2(.036*sin(l*9.+t*3.),t*-.54),1.5).r;
    float lines=textureLod(ink,polar*vec2(14.,.24)+vec2(wisps*.19,-t*.97),1.5).r;
    if(soft==0){
        vec2 pull=toCore*min(l,.45)*(.38+.19*lines)+vec2(-toCore.y,toCore.x)*.13*min(l*4.,1.);
        v+=fold*visible*pull*exp(-1.5*l)*smoothstep(radius*.95,radius*1.5+.00001,l)/dim;
        v-=spark/(r+.001)/dim*(.034*rip+.077*impact*exp(-r*1.4));
    }
    // The picture gives way along the crack: both sides of it lie a little apart.
    vec4 rift=vec4(0.);
    if(torn==1){
        rift=texture(field,uv);
        vec2 px=2.2/vec2(textureSize(field,0));
        vec2 slope=vec2(texture(field,uv+vec2(px.x,0.)).g-texture(field,uv-vec2(px.x,0.)).g,texture(field,uv+vec2(0.,px.y)).g-texture(field,uv-vec2(0.,px.y)).g);
        if(soft==0)v+=slope*vec2(1./aspect,1.)*.0085;
    }
    // Reject invalid refraction coordinates before sampling the scene.
    if(any(isnan(v))||any(isinf(v)))v=uv;
    v=clamp(1.-abs(1.-abs(v)),vec2(.001),vec2(.999)); // what is pulled in from outside the picture is its mirror image
    vec3 raw=textureLod(hdr,v,0.).rgb;
    if(any(isnan(raw))||any(isinf(raw)))raw=vec3(.09,.064,.044);
    vec3 halo=blur(v,2.)*.28+blur(v,4.)*.28+blur(v,5.75)*.39;
    if(any(isnan(halo))||any(isinf(halo)))halo=vec3(0.);
    halo=clamp(halo,0.,128.);
    if(fold*visible>.001&&soft==0&&l>radius){
        float m=.27*fold*visible;
        vec3 trail=vec3(0.);
        for(int i=1;i<=6;i++)trail+=textureLod(hdr,v+delta/dim*(m*float(i)/6.),1.).rgb;
        raw=mix(raw,trail/6.,fold*.33);
    }
    float f=smoothstep(0.,1.34,t)*(1.-smoothstep(13.5,15.,t));
    float atten=soft==1?.35:1.;
    float occlude=1.-e*(1.-smoothstep(radius*1.02,radius*1.44+.0001,l));
    vec3 c=raw+halo*vec3(1.,.81,.54)*(.40*f*atten)*occlude;
    c+=gold*(edge*.052*occlude)*atten;
    float threads=pow(max(.001,lines),6.)*(.5+2.9*wisps);
    c+=vec3(1.,.71,.39)*threads*visible*fold*occlude*exp(-l*3.6)*atten*1.1;
    float ridge=abs(l-radius*1.27-.032*(1.-fold));
    c+=vec3(1.,.81,.56)*fold*visible*.46*exp(-ridge*310.)*atten;
    float rayBurst=smoothstep(BANG,BANG+.12,t)*(1.-smoothstep(BANG+.12,BANG+.85,t));
    c+=vec3(1.,.76,.41)*exp(-r*3.2)*rayBurst*atten*.62;
    float flare=exp(-abs(spark.y)*158.-abs(spark.x)*3.1);
    c+=vec3(1.,.75,.31)*flare*atten*(.16*fold*occlude+.97*rayBurst);
    float close=1.-smoothstep(13.,15.,t);
    float vault=smoothstep(1.,2.2,t)*close*(1.-smoothstep(CRACK+.3,POINT-.1,t));
    float falloff=clamp(length(eye)*.018,0.,1.);
    c+=vec3(.018,.024,.047)*vault*falloff*max(0.,raw.b-raw.r*.37);
    if(soft==0)c+=vec3(1.,.86,.62)*4.1*impact*impact*exp(-r*5.*(1.-impact));
    // Then there is nothing. One point holds everything that was here.
    c*=1.-smoothstep(POINT-.38,POINT-.02,t)*step(t,BANG-.0001);
    if(torn==1){
        // Gold like the bolts of the first film, white where it is deep. Its light goes last, into the point.
        float far_=length((uv-origin)*dim),power=(1.06+.75*exp(-far_*2.8))*(soft==1?.55:1.);
        c*=1.-.70*rift.r-.22*rift.g;
        c+=gold*power*(1.62*rift.r+.15*rift.g)+vec3(1.,.84,.55)*power*(.62*rift.a*rift.a+1.25*rift.b);
    }
    float beam=exp(-abs(spark.y)*1300.-abs(spark.x)*34.)*.58+exp(-abs(spark.x)*1970.-abs(spark.y)*21.)*.41;
    // It draws its own light in, one breath before it gives everything back.
    float hush=smoothstep(BANG-.34,BANG-.05,t)*step(t,BANG);
    beam*=1.-hush;
    // The last of it arrives, and the point flares once.
    float fed=smoothstep(POINT-.22,POINT-.03,t)*exp(-max(0.,t-POINT)*7.)*step(t,BANG);
    c+=(vec3(1.,.898,.746)*(.115*(1.-.8*hush)*(1.+2.2*fed)*exp(-r*46.*(1.+hush)/(1.+.6*fed))+9.*exp(-r*820.*(1.+.5*hush)/(1.+.4*fed))+.66*beam*(1.+.7*fed)))*singularity;
    if(visor.z>0.&&t>3.9&&t<7.2){
        vec2 q=(uv-visor.xy)*dim;
        float ignition=smoothstep(5.1,5.65,t)*(1.-smoothstep(5.8,7.,t))+seen*(smoothstep(3.92,4.04,t)*.62+.9*exp(-abs(t-4.05)*9.))*(1.-smoothstep(5.,5.5,t));
        float lengthwise=abs(q.x);
        float filament=exp(-abs(q.y)*982.-lengthwise*6.7)+.28*exp(-abs(q.y)*183.-lengthwise*3.9);
        float streak=filament+.74*exp(-length(q)*38.);
        c+=vec3(1.,.77,.42)*streak*ignition*.52*atten;
    }
    float vign=1.-f*min(.31,.34*dot(uv*2.-1.,uv*2.-1.));
    c*=vign;
    if(any(isnan(c))||any(isinf(c)))c=raw; c=clamp(c,0.,512.);
    c=mix(sqrt(max(c,vec3(0.))),sqrt(max(vec3(0.),c*(2.12*c+.16)/(c*(2.03*c+.78)+.218))),f);
    if(soft==0)c=mix(c,vec3(1.,.978,.937),smoothstep(.45,1.,impact)*.76);
    else c=mix(c,min(c,vec3(.83)),f);
    float grain=texture(ink,uv*vec2(textureSize(hdr,0))*.0018).g;
    c+=(grain-.5)*.034*f;
    outColor=vec4(c,1.);
}
