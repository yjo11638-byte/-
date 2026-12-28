#version 330 core
// One stroke of the crack per instance, as a capsule wide enough for its own light.
layout(location=0) in vec4 ends;
layout(location=1) in vec4 life;      // distance the front has run when a and b open, half width, generation
uniform vec2 origin;
uniform float aspect,scale,front,left,pixel,rim,bold;
out vec2 p;
flat out vec4 bone,born;
flat out float clear;
void main(){
    // It runs out from the hole, and at the end the hole reels it in along the way it came.
    float open=min(front,1.28*left-.02+.95*smoothstep(.86,1.,left));
    if(life.x>=open){gl_Position=vec4(2.,2.,2.,1.);return;}
    float draw=scale*mix(.62,1.,left);
    vec2 a=ends.xy*draw,b=mix(ends.xy,ends.zw,min(1.,(open-life.x)/max(life.y-life.x,1e-4)))*draw;
    float w=life.z*scale*bold*mix(.42,1.,smoothstep(0.,.6,left));
    float halo=max(w*2.4,pixel*2.5)+.0052*scale*min(1.,life.z*420.);
    clear=rim;
    vec2 d=b-a;float l=length(d);
    d=l>1e-6?d/l:vec2(1.,0.);
    vec2 n=vec2(-d.y,d.x);
    p=((gl_VertexID&1)==0?a-d*halo:b+d*halo)+((gl_VertexID&2)==0?-halo:halo)*n;
    bone=vec4(a,b);born=vec4(open-life.x,open-min(life.y,open),w,halo);
    gl_Position=vec4(origin*2.-1.+2.*p/vec2(aspect,1.),0.,1.);
}
