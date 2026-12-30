#version 330 core
in vec2 source;
in float bevel;
flat in vec3 face;
flat in vec3 property;
out vec4 color;
uniform float t,aspect,radius,pixel;
uniform vec2 origin;
uniform int ground;
uniform sampler2D hdr,field,ink;
const vec3 white=vec3(1.,.884,.652);
const vec3 gold=vec3(1.,.491,.094);
//CUES
vec2 fold(vec2 q){return clamp(1.-abs(1.-abs(q)),vec2(.0001),vec2(.9999));}
void main(){
    vec2 dim=vec2(aspect,1.);
    bool birth=t>=BANG;
    float k=property.y;
    vec2 uv=gl_FragCoord.xy*pixel/dim;
    if(ground==1){
        if(birth)color=textureLod(hdr,source,0.);
        else{
            vec2 p=(uv-origin)*dim;
            float r=length(p),s=atan(p.y,p.x);
            float rock=textureLod(ink,vec2(.47746*s,.47*r+t*.34),1.).r;
            vec3 deep=vec3(.0004,.0009,.0021)+vec3(.035,.054,.114)*pow(rock,3.);
            deep+=gold*pow(max(rock,.01),5.)*.74*exp(-r*2.8);
            color=vec4(whole(deep*smoothstep(radius*.87,radius+.016,r)),1.);
        }
        return;
    }
    float lift=property.x;
    float sweep=property.z;
    vec3 N=normalize(face);
    float slant=clamp(1.-abs(N.z),0.,1.);
    float edge=1.-smoothstep(pixel*.09,pixel*1.08,bevel);
    float rim=exp(-bevel/(pixel*3.1));
    float inside=length((source-origin)*dim);
    float energy=birth?smoothstep(BANG+.035,BANG+.19,t)*(1.-smoothstep(BANG+.58,BANG+1.25,t)):lift*smoothstep(radius,radius+.078,inside);
    vec2 deflect=N.xy*(birth?.135:.077)+vec2(.011,-.018)*lift*(k-.5);
    vec2 view=fold(source+deflect/dim);
    vec3 c=textureLod(hdr,view,0.).rgb;
    // A highlight catches the bevel, stays attached as the face turns, and dies away.
    float fres=slant*slant*slant;
    vec3 strip=reflect(normalize(vec3((uv-.5)*dim,-1.)),N);
    float stripLight=pow(max(0.,dot(strip,normalize(vec3(-.29,.45,.847)))),16.);
    float fire=exp(-abs(strip.x*.74+strip.y*.59-.21)*31.);
    float goldFoil=exp(-abs(strip.x*.04-strip.y*.93+.24)*12.);
    vec3 reflected=textureLod(hdr,fold(.5+.49*strip.xy),0.).rgb;
    vec3 silver=vec3(.46,.65,1.);
    vec3 sheen=(silver*.06+white*.96*fire+silver*.61*stripLight+gold*goldFoil*.31)*(1.+.5*fres);
    float smudge=textureLod(ink,source*4.13,.8).g;
    float gloss=min(.93,((birth?.27:.46)+fres)*energy);
    c=mix(c,c*mix(vec3(.34,.36,.47),vec3(.92,.93,1.),k)+reflected*.22+sheen*.67,gloss);
    float size=(.16+1.08*k*k)*(.7+.6*smudge);
    c+=energy*size*(edge*(white*.63+fire*gold*2.27)+rim*gold*.21);
    if(!birth){
        // The fault line travels with the shard after separation.
        vec4 stress=textureLod(field,fold(source),0.);
        c+=energy*(gold*stress.r*.31+white*stress.b*.68)*(1.-smoothstep(.00,.21,sweep));
        c*=1.-.87*smoothstep(.24,.97,sweep);
    }else{
        c+=energy*size*(sheen*.46+white*fres*fres*.92);
        c=mix(textureLod(hdr,uv,0.).rgb,c,energy);
    }
    color=vec4(whole(c),1.);
}

