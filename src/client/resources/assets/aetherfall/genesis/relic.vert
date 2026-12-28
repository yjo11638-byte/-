#version 330 core
layout(location=0) in vec3 pos;
layout(location=1) in vec4 normal; // w: how open the place is to the light
layout(location=2) in vec4 kind;   // material, own light, piece
layout(location=3) in vec4 pivot;
uniform mat4 vp,model;
uniform float open,apart;
out vec3 w,N,p;
out float air,heat,seed;
flat out int material;
vec3 turn(vec3 v,vec3 k,float a){float c=cos(a);return v*c+cross(k,v)*sin(a)+k*dot(k,v)*(1.-c);}
void main(){
  vec3 c=pivot.xyz*4.;
  float h=kind.z*255./251.,far=length(c);
  // Pieces leave the point one after the other and part again the same way.
  float o=smoothstep(h*.35,h*.35+.65,open);
  vec3 axis=normalize(vec3(sin(h*61.),cos(h*37.),sin(h*97.+2.)));
  vec3 way=normalize(c*min(1.,far*3.)/max(far,.05)+axis*.45);
  float fly=apart*(.5+fract(h*7.31)),size=o*(1.-smoothstep(.25,1.,apart*(.7+.3*fract(h*3.7))));
  float a=(1.-o)*2.4+fly*4.;
  p=pos;
  vec3 q=c*o+turn(pos-c,axis,a)*size+way*fly*1.15;
  w=(model*vec4(q,1.)).xyz;
  N=mat3(model)*turn(normal.xyz,axis,a);
  air=normal.w;heat=kind.y;seed=h;material=int(kind.x*255.+.5);
  gl_Position=vp*vec4(w,1.);
}
