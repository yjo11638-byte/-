uniform vec3 pin;
// Signed material distance in the membrane, in blocks. Around a knuckle the
// membrane must stay straight. Away from the grip it can split along its grain.
float gate(vec2 p){
    float dz=abs(p.y-(p.x<0.?pin.y:pin.z));
    float free=smoothstep(6.,45.,dz), drag=(1.-smoothstep(5.6,6.6,t));
    float bend=sin(p.y*.073)*1.8+.93*sin(.31*p.y)+.51*sin(.86*p.y)+.26*sin(2.1*p.y);
    float side=abs(p.x-free*bend*(.4+.6*smoothstep(2.,4.,t)));
    float flute=(sin(.19*p.y+sign(p.x))+.51*cos(.73*p.y)+.2*sin(1.78*p.y));
    float radius=pin.x*mix(1.,.26+.74*exp(-dz*.0135),free*drag)+free*flute*min(1.65,pin.x*.13);
    float tip=18.+118.*smoothstep(.82,3.2,t)+300.*smoothstep(4.4,5.9,t)-abs(p.y-65.);
    tip-=abs(p.x)*.65+4.9*sin(p.x*.22)+2.3*cos(p.x*.77);
    return min(radius-side,tip);
}
