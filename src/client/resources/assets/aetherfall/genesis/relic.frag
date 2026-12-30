#version 330 core
in vec3 w,N,p;
in float air,heat,seed;
flat in int material;
out vec4 pixel;
uniform sampler2D depthMap,ink;
uniform mat4 viewRay;
uniform mat3 look; // world to eye: right, up, towards the eye
uniform vec2 extent;
uniform vec3 hue;
uniform float alpha,white,lenient,slack,gilded,t,gain,lit;
const vec3 GOLD=vec3(1.,.60,.20),BRONZE=vec3(.46,.20,.065),STEEL=vec3(.78,.85,.96);
float sat(float x){return clamp(x,0.,1.);}
// What the polished parts see: a lamp above, a cool window, warm ground, and the spell itself behind them.
vec3 studio(vec3 r){
  vec3 c=mix(vec3(.010,.010,.020),vec3(.085,.115,.19),smoothstep(-.35,.95,r.y));
  c+=vec3(1.,.95,.88)*2.6*smoothstep(.66,.80,dot(r,normalize(vec3(-.52,.60,.61))));
  c+=vec3(.58,.74,1.)*1.0*smoothstep(.84,.92,dot(r,normalize(vec3(.88,.12,.46))));
  c+=vec3(1.,.50,.18)*.55*smoothstep(.55,.95,dot(r,normalize(vec3(.22,-.90,.38))));
  c+=vec3(1.,.82,.60)*.42*exp(-30.*(r.y-.04)*(r.y-.04))*smoothstep(-.4,.6,r.z);
  return c+hue*(.75*pow(max(0.,-r.z),2.)+.05);
}
void main(){
  float z=texelFetch(depthMap,ivec2(gl_FragCoord.xy),0).r,shown=1.;
  if(lenient>=1.){if(gl_FragCoord.z+0.000002<z)discard;}
  else if(z>0.){ // An ornament before a body or above the ground gives way only to what stands clearly nearer.
    vec4 q=viewRay*vec4(gl_FragCoord.xy/extent*2.-1.,z,1.);
    float d=length(w),room=min(d*(1.-lenient),slack);
    shown=1.-smoothstep(room,room*1.2+.05,d-length(q.xyz/q.w));
    if(shown<.004)discard;
  }
  float a=alpha*shown*smoothstep(.35,1.5,length(w));
  if(a<.004)discard;
  vec3 v=normalize(-w),n=N/max(length(N),.0001);
  if(dot(n,v)<0.)n=-n;
  float grain=texture(ink,p.xy*.9+seed).g-.5;
  vec3 e=normalize(look*n),s=normalize(look*v);
  bool stone=material==2;
  if(!stone)e=normalize(e+vec3(grain,texture(ink,p.yx*.8+.4+seed).g-.5,0.)*(material==0?.03:.09));
  float nv=clamp(dot(e,s),.001,1.),f=pow(1.-nv,5.),room=mix(.22,1.,air*air);
  vec3 seen=studio(reflect(-s,e)),c;
  float key=max(0.,dot(e,normalize(vec3(-.52,.60,.61))));
  if(material==0)c=vec3(.010,.010,.017)+hue*.030*air+seen*(.055+.85*f)*room+hue*pow(1.-nv,3.)*.42*air;
  else if(stone){
    vec3 in1=studio(refract(-s,e,.62)),in2=studio(reflect(refract(-s,e,.62),vec3(.0,.35,.94)));
    float facet=fract(sin(dot(floor(e*9.),vec3(12.9,78.2,37.7)))*4375.5);
    c=hue*(.16+.34*nv+.30*facet*air)+hue*(in1*.42+in2*.30)+seen*(.08+.92*f)*.8;
    c+=hue*heat*(.55+.30*sin(t*2.6+seed*40.));
  }
  else if(material==3)c=mix(vec3(1.),hue,.45)*2.3;
  else if(material==7){ // an hour of the wound clock: dark glass until its time has come
    float on=clamp(lit-floor(heat*12.),0.,1.),fresh=on*(1.-smoothstep(0.,1.4,lit-floor(heat*12.)-.2));
    vec3 in1=studio(refract(-s,e,.62));
    c=vec3(.012,.013,.020)+hue*.035+seen*(.10+.90*f)*.7;
    c=mix(c,hue*(.55+.45*nv)+in1*hue*.5+vec3(.20,.24,.22)*nv+seen*(.08+.92*f)*.8+hue*.25*sin(t*3.+heat*40.),on)+(hue+.4)*fresh*.6;
  }
  else if(material==5)c=hue*pow(1.-nv,7.)*.5;
  else{
    vec3 m=material==1?GOLD:material==6?mix(BRONZE,GOLD,gilded*.35):mix(STEEL,GOLD,gilded);
    c=seen*(m+(1.-m)*f)*room*(1.+grain*.5)+m*(.05+.34*key)*room;
  }
  // Fresh out of the point it glows, but it keeps its relief.
  c=c*(1.+1.5*white)+(hue*.75+.10)*white*(.35+.65*nv);
  if(!(c.r+c.g+c.b<64.))c=hue;
  pixel=vec4(c*a*gain,a);
}
