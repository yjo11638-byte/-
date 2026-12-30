// What stays when it is over: the sky above the place keeps a hole with another sky in it, and closes as the overload runs out.
/** How the rim is torn: its radius around the hole as a share of the mean, the same for the closing sky and for the hole that is left. */
float torn_(vec2 q){
    float a=atan(q.y,q.x+1e-6)*.15915494;
    float n=textureLod(ink,vec2(a*2.,.31),2.).r+.55*textureLod(ink,vec2(a*7.,.77),2.).r+.22*textureLod(ink,vec2(a*23.,.13),1.).r;
    return 1.+.34*(n-.93);
}
vec3 suns(vec2 p,float scale,float rare,float size){
    vec2 xy=p*scale,i=floor(xy);
    vec3 u=fract(vec3(i.xyx)*vec3(.1031,.1030,.0973));u+=dot(u,u.yzx+33.33);
    vec3 s=fract((u.xxy+u.yxx)*u.zyx);
    if(s.z<rare)return vec3(0.);
    vec2 d=(fract(xy)-(.2+.6*s.xy))/scale;                                   // in blocks
    float bright=.25+1.6*s.y*s.y*s.y,r=length(d)/size;
    float cross_=step(.80,s.y)*(exp(-abs(d.x)/size*4.5-abs(d.y)/size*.42)+exp(-abs(d.y)/size*4.5-abs(d.x)/size*.42));
    return mix(vec3(.66,.79,1.),vec3(1.,.86,.62),s.x)*bright*(exp(-r*r*1.7)*1.5+.55*cross_);
}
/** Light and cover over the finished picture. q: where the ray meets the plane of the rim, wide: its radius now, edge: how much of the rim burns. */
vec4 wound(vec2 q,float wide,vec3 ray,float s,float dim,float edge){
    if(wide<.5)return vec4(0.);
    float r=length(q),torn=torn_(q),sd=wide*torn-r;
    // While the old dark is still around it, it has no edge of its own: it only deepens towards the middle.
    float cover=mix(smoothstep(0.,.62*wide,sd),smoothstep(-.5,.7,sd),edge),halo=exp(-max(0.,-sd)/(3.5+.085*wide));
    if(cover+halo<.01)return vec4(0.);
    vec3 light=vec3(0.);
    if(cover>0.){
        vec2 deeper=ray.xy/max(.10,ray.z);
        vec3 deep=vec3(.0022,.0036,.0105);
        // Three sheets of cloud, one far behind the other, all wound up around the middle and turning slowly.
        for(int j=0;j<3;j++){
            float k=float(j);
            vec2 p=q+deeper*(16.+58.*k+18.*k*k);
            float w=length(p)/140.,turn=(.016-.003*k)*s+k*2.1+1.5*log(.22+w);
            p=mat2(cos(turn),-sin(turn),sin(turn),cos(turn))*p;
            float cloud=textureLod(ink,p*(.0042-.0009*k)+vec2(.37*k,.11),.8).r;
            float veil=textureLod(ink,p*(.0116-.002*k)+vec2(.24*cloud,.41*k),1.).r;
            float gas=smoothstep(.58,1.18,.64*cloud+.62*veil);
            vec3 hue=mix(vec3(.050,.105,.33),vec3(.23,.12,.40),smoothstep(.35,.75,veil));
            hue=mix(hue,vec3(1.05,.56,.20),smoothstep(.60,.95,cloud)*(.62-.16*k));
            deep=deep*(1.-.38*gas*(1.-.3*k))+hue*gas*gas*(1.12-.22*k);
        }
        deep+=suns(q+deeper*70.,.085,.72,.34)+suns(q+deeper*125.,.13,.66,.27)*.8+suns(q+deeper*190.,.21,.60,.22)*.45;
        // Close behind the edge the light of this world still falls in.
        deep+=vec3(1.,.66,.30)*(.30*exp(-max(0.,sd)*.20)+.050*exp(-max(0.,sd)*.045))*edge;
        light=sqrt(max(deep,vec3(0.)))*cover;
    }
    float rim=exp(-abs(sd)*1.1)+.40*exp(-abs(sd-1.4)*.24)*step(0.,sd);
    float flow=.60+.75*textureLod(ink,vec2(atan(q.y,q.x+1e-6)*.4774648-.035*s,.5+.004*r),1.5).r;
    light+=(vec3(1.,.83,.52)*rim*.66+vec3(1.,.63,.27)*halo*(1.-cover)*.24)*flow*edge;
    return vec4(light,cover)*dim;
}
