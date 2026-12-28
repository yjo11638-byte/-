#version 330 core
in vec4 color;
in float seen;
in vec3 straight; // the place before the light was bent
out vec4 pixel;
uniform sampler2D depthMap,ink;
uniform mat4 viewRay;
uniform vec2 extent;
uniform float t;
uniform vec4 mass[4],low[4],high[4]; // low.w: reach of the grip on a caught body
uniform int masses;
uniform vec4 core[6],coreLow[6],coreHigh[6]; // figures of long chants: centre and strength, free space around, low.w: reach
uniform int cores;
uniform vec4 nearLow,nearHigh; // the same around the eye
float hash(vec2 s){
  vec3 p=fract(vec3(s.xyx)*vec3(.1031,.103,.0973));
  p+=dot(p,p.yzx+33.33);return fract((p.x+p.y)*p.z);
}
float stars(vec2 p,float size){
  vec2 cell=floor(p),q=fract(p)-.5;
  float seed=hash(cell),r=length(q+.6*(vec2(hash(cell+24.),hash(cell+97.))-.5));
  float w=size*(.4+seed);
  return smoothstep(.62,1.,seed)*w*w/(r*r+w*w)*(1.-smoothstep(.2,.38,r));
}
// The sky of another place. It is fixed to the view direction, so a cut reads as an opening.
vec3 beyond(vec3 d){
  vec2 s=vec2(atan(d.z,d.x),asin(clamp(d.y,-1.,1.)))/6.2831853;
  float cloud=textureLod(ink,s*vec2(2.,2.)+vec2(.004*t,.31),2.).r;
  float wisp=textureLod(ink,s.yx*vec2(3.,2.)+.17*cloud,2.).r;
  float gas=smoothstep(.42,.86,cloud)*(.2+wisp);
  vec3 c=mix(vec3(.05,.06,.30),vec3(.12,.44,.78),smoothstep(.45,.95,wisp))*gas*.62;
  c+=vec3(.50,.20,.76)*pow(max(0.,1.-abs(cloud-.55)*6.),2.)*.17;
  c+=vec3(.95,.98,1.)*stars(s*330.,.055)*2.1+vec3(1.,.82,.55)*stars(s*170.+7.,.042)*2.6;
  return c;
}
// Share of a point that belongs to a body in the grip of a mass, or to the figures above it.
// The walls, the floor and the ceiling around the mass do not belong to it.
float grip(vec3 r,vec4 a,vec4 b){
  vec3 room=min(r-a.xyz,b.xyz-r);
  return a.w<.01?0.:(1.-smoothstep(a.w*.9,a.w,length(r*vec3(1.,r.y>0.?.55:1.,1.))))*smoothstep(.05,.14,min(room.x,min(room.y,room.z)));
}
vec3 place(float z){
  vec4 q=viewRay*vec4(gl_FragCoord.xy/extent*2.-1.,z,1.);
  return q.xyz/q.w;
}
// A held body is not where it seems, so it covers nothing that circles the mass.
bool held(float z){
  vec3 at=place(z);
  for(int i=0;i<masses;i++)if(grip(at-mass[i].xyz,low[i],high[i])>.5)return true;
  return false;
}
// A creature inside of a figure, or around the eye, does not hide its heart: a part of the light shows through.
float through(float z){
  vec3 at=place(z),own=place(gl_FragCoord.z);
  float s=0.,close=grip(at,nearLow,nearHigh);
  for(int i=0;i<cores;i++){
    float r=max(coreLow[i].w,.01);
    s=max(s,core[i].w*max(close,grip(at-core[i].xyz,coreLow[i],coreHigh[i]))*(1.-smoothstep(1.15*r,1.5*r,length(own-core[i].xyz))));
  }
  return s;
}
// The same path as in lattice.vert.
vec3 bent(vec3 p,vec4 m){
  vec3 c=m.xyz;
  float rs=m.w,near=length(c),far=dot(p,c)/max(near,.001),behind=far-near;
  if(rs<.004||near<.4||behind<=0.)return p;
  vec3 b=p*(near/far)-c;
  float beta=max(length(b),.0001);
  if(beta>14.*rs)return p;
  float fade=1.-smoothstep(8.*rs,14.*rs,beta);
  return (c+b/beta*.5*(beta+sqrt(beta*beta+8.*rs*near*behind/far*fade)))*(far/near);
}
// What passes behind the mass is lost inside its shadow. A face that the lens has torn to both
// sides of the mass is lost as well.
float lit(){
  vec3 at=place(gl_FragCoord.z),ray=normalize(at),whole=straight;
  float size=1e4;
  float open=smoothstep(.12,.55,length(at)); // nothing brushes the eye
  for(int i=0;i<masses;i++){
    vec3 c=mass[i].xyz;
    float along=dot(c,ray),rs=max(mass[i].w,.001),miss=sqrt(max(0.,dot(c,c)-along*along))/rs;
    if(along<=0.)continue; // it stands behind the eye
    open*=mix(1.,smoothstep(2.45,2.7,miss),smoothstep(0.,.5*rs,length(at)-along));
    whole=bent(whole,mass[i]);
    size=min(size,miss*rs*length(at)/along);
  }
  return open*(1.-smoothstep(.12,.3,length(whole-at)/max(size,.001)));
}
void main(){
  // MSAA and single sample use the identical reversed-Z scene visibility test.
  float z=texelFetch(depthMap,ivec2(gl_FragCoord.xy),0).r;
  float shown=1.;
  if(gl_FragCoord.z+0.000002<z&&!held(z)){
    shown=through(z);
    if(shown<.004)discard;
  }
  float a=abs(color.a)*seen*lit()*shown;
  vec3 c=color.rgb;
  if(color.a<0.){ // Negative opacity marks the inside of a dimensional cut.
    vec4 q=viewRay*vec4(gl_FragCoord.xy/extent*2.-1.,.001,1.);
    c+=beyond(normalize(q.xyz/q.w));
  }
  pixel=vec4(c*a,a);
}
