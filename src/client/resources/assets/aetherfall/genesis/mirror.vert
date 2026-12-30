#version 330 core
// Coordinates are expressed in screen heights about the puncture.
// All vertices on a facet undergo the same rigid transform in three dimensions.
layout(location=0) in vec4 vertex;
layout(location=1) in vec4 surface;
uniform float t,aspect,radius;
uniform int ground;
uniform vec2 origin;
out vec2 source;
out float bevel;
flat out vec3 face;
flat out vec3 property;
//CUES
void main(){
    if(ground==1){
        source=vec2((gl_VertexID<<1)&2,gl_VertexID&2);
        face=vec3(0.,0.,1.);
        property=vec3(0.);
        bevel=0.;
        gl_Position=vec4(source*2.-1.,0.,1.);
        return;
    }
    vec2 dim=vec2(aspect,1.);
    vec2 u=vertex.xy, hub=vertex.zw;
    float len=length(hub);
    float k=surface.y;
    vec2 axis=surface.zw;
    vec2 across=vec2(-axis.y,axis.x);
    bool burst=t>=BANG;
    float age=t-CRACK;
    float spread=smoothstep(.107,.56,age-min(.42,len*.31)-k*.062)*smoothstep(radius*.75,radius*1.59+.066,len);
    float sweep=smoothstep(.55,1.309,age+.048*(1.-k));
    float drive=smoothstep(.015,1.09,t-BANG+.045*k);
    float free=burst?drive:spread;
    float tilt=burst?drive*(2.7+4.71*k):spread*(.108+.57*k)+sweep*(1.4+1.6*k);
    vec2 q=u-hub;
    float h=dot(q,across);
    vec2 plane=q+across*h*(cos(tilt)-1.);
    float curl=burst?drive*(k-.5)*2.31:spread*(k-.57)*.176+sweep*1.71;
    mat2 rot=mat2(cos(curl),sin(curl),-sin(curl),cos(curl));
    face=vec3(rot*across*(-sin(tilt)),cos(tilt));
    float z=h*sin(tilt);
    vec2 center=hub;
    if(!burst){
        float a=sweep*(.77+1.41*k);
        center=mat2(cos(a),sin(a),-sin(a),cos(a))*hub;
        center*=max(.0001,1.-sweep*(.89+.11*k));
        center+=axis*spread*(.008+.016*k)*(1.-sweep);
        plane*=1.-sweep*.97;
        z-=(.042+.048*k)*spread+sweep*.39;
    }else{
        center*=1.+drive*(.55+1.54*k);
        center+=drive*(axis*vec2(.1,.12)+hub/max(len,1e-5)*(.21+.33*k));
        plane*=1.-drive*.36;
        z+=drive*(.13+.395*k);
    }
    float depth=max(.28,1.-z);
    vec2 proj=(origin*2.-1.)*depth+(center+rot*plane)*2./dim;
    gl_Position=vec4(proj,0.,depth);
    source=origin+u/dim;
    property=vec3(free,k,burst?drive:sweep);
    bevel=surface.x;
}

