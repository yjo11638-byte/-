#version 330 core
layout(location=0) in vec3 local;
layout(location=1) in vec3 normal;
layout(location=2) in vec4 material;
uniform mat4 clip,model;
uniform float dissolve,t,swallow,wind,clear;
uniform vec3 well,core,pole,eye;
uniform int remap,tier,kind;
out vec3 w,N,p;
out vec4 mat;
// Hole, rings and being shrink into the raised hand as one picture. What is near the hole is wound up by its turning first.
vec3 fall(vec3 v){
    vec3 d=v-well;
    float a=wind*exp(-length(d)*.013),c=cos(a);
    d=d*c+cross(pole,d)*sin(a)+pole*dot(pole,d)*(1.-c);
    return core+(well+d-core)*max(.002,1.-swallow);
}
void main(){
    p=local;
    vec3 q=local;
    if(kind==7){
        float a=local.z*.79*sin(2.7*t+local.z*4.4);
        q.xy=mat2(cos(a),sin(a),-sin(a),cos(a))*q.xy;
        q.xy+=vec2(.31,.43)*sin(local.z*3.14159265);
    }
    if(kind==12){
        float climb=max(local.z,0.);
        float spiral=4.1*pow(climb,1.72)+.69*t;
        q.xy=mat2(cos(spiral),sin(spiral),-sin(spiral),cos(spiral))*q.xy;
        q.xy*=.11+climb*1.27;
    }
    if(kind==4 && tier==0 && abs(local.x)<13. && local.z>115. && local.y<60.){
        float lean=smoothstep(4.89,5.64,t)-smoothstep(6.51,7.84,t)+smoothstep(11.19,11.93,t)-smoothstep(13.61,14.19,t);
        float neck=smoothstep(115.0,130.,local.z)*(1.-smoothstep(6.,12.99,abs(local.x)))*smoothstep(42.,51.,local.y);
        q+=vec3(0.,-14.6,3.)*neck*lean;
    }
    if(kind==4 && tier==0 && local.z<94.){
        float flow=1.-smoothstep(10.,94.,local.z);
        q.y+=flow*(11.+2.45*cos(t*1.3+local.x*.055));
        q.x+=flow*(2.16*sin(.095*local.z+t*1.46)+local.x*.18);
    }
    // Keep shared vertices together along the burn front, including at long silhouettes.
    q+=vec3(q.x*.046,4.*sin(q.x*.09),7.+3.*sin(q.z*.056))*dissolve*dissolve;
    if(kind==4 && tier==3 && local.z>4. && local.y>17. && abs(local.x)>24.){
        float lift=smoothstep(24.,123.,abs(local.x));
        q.y+=lift*3.0*sin(.055*local.z+t*1.42);
        q.z+=lift*2.7*cos(abs(local.x)*.042+t*1.15);
    }
    // A ring that sweeps past the caster is drawn out to a thread, so that it never bars the view.
    if(kind==6&&clear>0.){
        vec3 thread=vec3(normalize(q.xy+vec2(1e-9,0.)),0.);
        q=mix(thread,q,.03+.97*smoothstep(4.,clear,length((model*vec4(thread,1.)).xyz-eye)));
    }
    w=(model*vec4(q,1.)).xyz;
    if(swallow>0.)w=fall(w);
    gl_Position=clip*vec4(w,1.);
    if(remap==1)gl_Position.z=2.*gl_Position.z-gl_Position.w;
    N=mat3(model)*normal;
    mat=material;
}
