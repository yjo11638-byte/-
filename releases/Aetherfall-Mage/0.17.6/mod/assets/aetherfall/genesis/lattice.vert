#version 330 core
layout(location=0) in vec3 pos;
layout(location=1) in vec4 tint;
uniform mat4 vp;
uniform vec4 mass[4]; // centre seen from the eye, Schwarzschild radius
uniform int masses;
out vec4 color;
out float seen;
out vec3 straight;
// Blades, swords and shards beyond a singularity take the same bent path as the landscape.
void main(){
  vec3 p=straight=pos;
  seen=1.;
  for(int i=0;i<masses;i++){
    vec3 c=mass[i].xyz;
    float rs=mass[i].w,near=length(c),far=dot(p,c)/max(near,.001),behind=far-near;
    if(rs<.004||near<.4||behind<=0.)continue;
    vec3 b=p*(near/far)-c;
    float beta=max(length(b),.0001);
    if(beta>14.*rs)continue;
    float fade=1.-smoothstep(8.*rs,14.*rs,beta);
    float theta=.5*(beta+sqrt(beta*beta+8.*rs*near*behind/far*fade));
    p=(c+b/beta*theta)*(far/near);
    seen*=mix(1.,smoothstep(2.3,2.8,theta/rs),smoothstep(0.,1.1*rs,behind));
  }
  gl_Position=vp*vec4(p,1.);
  color=tint;
}
