#version 330 core
layout(location=0) in vec3 local;
layout(location=1) in vec3 normal;
layout(location=2) in vec4 material;
uniform mat4 clip,model;
uniform float dissolve;
uniform int remap;
out vec3 w,N,p;
out vec4 mat;
void main(){
    p=local;
    vec3 q=local;
    float cell=fract(sin(dot(floor(local*.36),vec3(32.48,71.13,5.57)))*578.78);
    q+=vec3(q.x*.13,(cell-.54)*18.,24.*cell)*dissolve*dissolve;
    w=(model*vec4(q,1.)).xyz;
    gl_Position=clip*vec4(w,1.);
    if(remap==1)gl_Position.z=2.*gl_Position.z-gl_Position.w;
    N=mat3(model)*normal;
    mat=material;
}
