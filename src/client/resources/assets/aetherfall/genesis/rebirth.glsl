// 재창세. After the blast there is nothing. The world is written again: first as constellations that lie
// over the land, then every star opens into the land around it, and last the sky comes back, from the horizon to the wound.
uniform mat3 axes;          // stage to the axes of the world
uniform vec3 corner;        // the place of the caster within a block
uniform float pixel;        // blocks per pixel at a distance of one block
float mark(vec3 p){p=fract(p*vec3(.1031,.1030,.0973));p+=dot(p,p.yzx+33.33);return fract((p.x+p.y)*p.z);}
/** Seconds between the blast and the pen reaching a place this far from the caster. */
float arrival(float d){return .24+1.36*pow(min(d/200.,1.4),.80);}
/** A star of the chart: one in every cell, never quite in the middle. */
vec2 knot(vec2 id){return id+.12+.76*vec2(mark(vec3(id,1.7)),mark(vec3(id.yx,8.3)));}
/** How many pixels away the line from star a to star b passes, as light. It is drawn from one to the other. */
float thread(vec2 q,vec2 qx,vec2 qy,vec2 a,vec2 b,float h,float age,float thick){
    if(a.x+a.y>b.x+b.y){vec2 c=a;a=b;b=c;}
    vec2 e=b-a;float u=dot(q-a,e)/dot(e,e);
    vec2 m=vec2(-e.y,e.x)/length(e);
    float off=abs(dot(q-a,m))/max(1e-7,length(vec2(dot(m,qx),dot(m,qy))));
    return (1.-smoothstep(.40*thick,1.35*thick,off))*step(0.,u)*step(u,min(1.,(age-.30*fract(h*7.3))*4.2));
}
/** rgb the light of the lines, a how much of the land here already has its own colours.
    at, ax, ay: place in the world and how it changes from pixel to pixel. */
vec4 chart(vec3 at,vec3 ax,vec3 ay,vec3 n,float far_,float age,float crease){
    // One slanting projection for every side of a block: the net lies over steps and walls like cloth, without a seam.
    const vec2 slant=vec2(.56,.71);
    float thick=max(1.,.00195/pixel),lines=0.,star=0.;
    float net=exp2(clamp(ceil(log2(30.*thick*far_*pixel)),1.,5.));
    vec2 q=(at.xz+at.y*slant)/net,qx=(ax.xz+ax.y*slant)/net,qy=(ay.xz+ay.y*slant)/net;
    float dense=1.-smoothstep(.14,.40,max(length(qx),length(qy))),near_=.55;
    if(dense>0.&&age>0.&&age<2.2){
        near_=9.;
        vec2 id=floor(q),p[9];
        for(int k=0;k<9;k++)p[k]=knot(id+vec2(k%3-1,k/3-1));
        for(int k=0;k<9;k++){
            vec2 step_=vec2(k%3-1,k/3-1);
            if(k!=4){
                float h=mark(vec3(2.*id+step_,4.1));   // the same from either end
                bool there=k%2==1?h>.34:(step_.x*step_.y>0.?h<.21:h>.79);
                if(there)lines=max(lines,thread(q,qx,qy,p[4],p[k],h,age,thick));
            }
            vec2 d=q-p[k];near_=min(near_,length(d));float det=qx.x*qy.y-qx.y*qy.x;
            vec2 s=vec2(d.x*qy.y-d.y*qy.x,d.y*qx.x-d.x*qx.y)/(abs(det)<1e-9?1e-9:det)/thick;   // in pixels
            float big=mark(vec3(id+step_,6.6)),r=length(s);
            float shine=exp(-r*r*.42)+step(.70,big)*(exp(-abs(s.x)*1.3-abs(s.y)*.21)+exp(-abs(s.y)*1.3-abs(s.x)*.21))*.62;
            star=max(star,shine*(.35+big)*smoothstep(0.,.08,age-.2*fract(big*5.1)));
        }
        // Lines across the corners of the cell.
        for(int k=0;k<4;k++){
            int i=k<2?1:7,j=k%2==0?3:5;
            vec2 u=vec2(i%3-1,i/3-1),v=vec2(j%3-1,j/3-1);
            float h=mark(vec3(2.*id+u+v,4.1));vec2 w=u-v;
            if(w.x*w.y>0.?h<.21:h>.79)lines=max(lines,thread(q,qx,qy,p[i],p[j],h,age,thick));
        }
        lines*=dense;star*=dense;
    }
    // Colour runs out of the stars like ink on wet paper, and has a burning edge while it runs.
    float grainy=textureLod(ink,q*.173,0.).r*.62+textureLod(ink,q*.71+.37,0.).r*.38;
    float turn=.44+.74*near_+.52*(grainy-.5),run_=age-turn;
    float laid=smoothstep(0.,.05,run_), fresh=exp(-max(0.,run_)*5.2);
    float pen=exp(-max(0.,age)*7.);
    vec3 light=vec3(1.,.70,.31)*(lines*(.70+2.0*pen)+crease*(.26+1.5*pen))+vec3(1.,.90,.70)*star*(1.5+2.4*pen);
    light+=vec3(1.,.74,.36)*pen*.12;
    light*=smoothstep(0.,.03,age)*mix(1.,.38*fresh,laid);
    light+=vec3(1.,.76,.38)*laid*(fresh*.16+.62*exp(-run_*run_*900.));
    return vec4(light,laid);
}
