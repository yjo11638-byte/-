#version 330 core
in vec2 uv;
out vec4 outColor;
uniform sampler2D hdr,ink;
uniform vec3 eclipse, focus;
uniform float t,aspect,limit;
uniform int soft;
const vec3 gold=vec3(1.,.53,.153);
vec3 blur(vec2 v,float level){
    vec2 px=exp2(level)*.68/vec2(textureSize(hdr,0));
    return .25*(textureLod(hdr,v+px,level).rgb+textureLod(hdr,v-px,level).rgb+
                textureLod(hdr,v+px*vec2(-1,1),level).rgb+textureLod(hdr,v-px*vec2(-1,1),level).rgb);
}
void main(){
    vec2 dim=vec2(aspect,1.);
    vec2 v=uv, delta=(uv-eclipse.xy)*dim, spark=(uv-focus.xy)*dim;
    spark=mix(spark,(uv-.5)*dim,smoothstep(9.08,9.3,t)*(1.-smoothstep(10.,10.17,t)));
    float l=length(delta), r=length(spark);
    float radius=eclipse.z;
    float e=smoothstep(5.,6.72,t)*(1.-smoothstep(8.15,9.25,t))*step(.0001,radius);
    float side=abs(l-radius);
    float impact=smoothstep(9.996,10.055,t)*(1.-smoothstep(10.055,10.53,t));
    float singularity=smoothstep(8.15,9.29,t)*(1.-smoothstep(10.,10.27,t));
    float edge=exp(-side*22.)*e;
    float circle=abs(r-min(2.,focus.z*limit*pow(clamp((t-10.)/1.81,0.,1.),.78)));
    float rip=step(0.,focus.z)*exp(-circle*25.)*smoothstep(10.,10.26,t)*(1.-smoothstep(11.45,11.94,t));
    if(soft==0){
        v-=delta/(l+.01)/dim*(.021*edge*smoothstep(radius,radius+.038,l));
        v-=spark/(r+.001)/dim*(.021*rip+.077*impact*exp(-r*1.4));
    }
    v=clamp(v,vec2(.001),vec2(.999));
    vec3 raw=textureLod(hdr,v,0.).rgb;
    vec3 halo=blur(v,2.)*.29+blur(v,4.)*.32+blur(v,5.75)*.46;
    float f=smoothstep(0.,1.34,t)*(1.-smoothstep(13.4,15.,t));
    float atten=soft==1?.35:1.;
    float occlude=1.-e*(1.-smoothstep(max(.0,radius*.81),radius,l));
    vec3 c=raw+halo*vec3(1.,.81,.54)*(.44*f*atten)*occlude;
    vec2 fractureUV=delta/(.84+1.1*radius);
    float fissure=texture(ink,fractureUV+.5).b*(1.-smoothstep(.35,.51,length(fractureUV)));
    c+=occlude*gold*(e*(exp(-side*385.)*3.6+.6*exp(-side*56.)+.09*exp(-side*11.))+
             fissure*smoothstep(8.,8.65,t)*(1.-smoothstep(8.7,9.25,t))*smoothstep(radius,radius+.10,l)*exp(-l*3.)*e*4.3);
    c+=gold*(rip*1.17+edge*.12*occlude)*atten;
    float beam=exp(-abs(spark.y)*1300.-abs(spark.x)*34.)*.58+exp(-abs(spark.x)*1970.-abs(spark.y)*21.)*.41;
    c+=(vec3(1.,.898,.746)*(.115*exp(-r*46.)+9.*exp(-r*820.)+.66*beam))*singularity;
    float vign=1.-f*min(.31,.34*dot(uv*2.-1.,uv*2.-1.));
    c*=vign;
    c=mix(sqrt(max(c,vec3(0.))),sqrt(max(vec3(0.),c*(2.12*c+.16)/(c*(2.03*c+.78)+.218))),f);
    if(soft==0)c=mix(c,vec3(1.,.978,.937),impact*.91);
    else c=mix(c,min(c,vec3(.83)),f);
    float grain=texture(ink,uv*vec2(textureSize(hdr,0))*.0018).g;
    c+=(grain-.5)*.034*f;
    outColor=vec4(c,1.);
}
