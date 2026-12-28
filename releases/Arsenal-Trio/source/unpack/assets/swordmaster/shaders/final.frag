#include common.glsl
// Refraction, glow and the way back to the display. Values below .9 return unchanged so the vanilla look survives.
in vec2 uv;
out vec4 o;
uniform sampler2D src, bloom, bend;
uniform float glowGain, vignette, exposure, shoulder;
float curve(float x) { return x < .9 ? x : .9 + .1 * (1. - exp(-(x - .9) / .55)); }
void main() {
    vec2 rimmed = smoothstep(vec2(0.), vec2(.07), min(uv, 1. - uv)), k = textureLod(bend, uv, 0.).xy * rimmed.x * rimmed.y, u = clamp(uv + k, vec2(.001), vec2(.999)); float l = length(k);
    vec3 c = textureLod(src, u, 0.).rgb;
    if (l > .0006) { c.r = textureLod(src, clamp(uv + k * 1.09, vec2(.001), vec2(.999)), 0.).r; c.b = textureLod(src, clamp(uv + k * .92, vec2(.001), vec2(.999)), 0.).b; }
    c = c * exposure + textureLod(bloom, u, 0.).rgb * glowGain * (soft == 1 ? .55 : 1.);
    vec2 q = uv - .5; c *= 1. - vignette * smoothstep(.12, .62, dot(q, q) * 1.6);
    // The horizon splits first; the escapement holds until the scabbard closes.
    if(t>9.56 && t<11.7){
        float held=smoothstep(9.56,9.77,t)*(1.-smoothstep(11.,11.14,t));
        float snap=smoothstep(10.995,11.04,t)*(1.-smoothstep(11.055,11.63,t));
        vec4 horizon=clip*vec4(0.,1.12,1.5,1.);
        float cut=horizon.w>.001?clamp(.5+.5*horizon.y/horizon.w,.22,.75):.5;
        vec2 p=(uv-vec2(.5,cut))*vec2(res.x/res.y,1.);
        float signY=sign(p.y);
        float safe=soft==1?.36:1.;
        float drift=smoothstep(9.78,10.98,t);
        p.x+=signY*(.018*drift+.11*snap);
        float r=length(p),a=atan(p.y,p.x);
        float sweep=min(.18,max(t-9.58,0.))*1.8;
        float dial=.333+snap*.23;
        float scalePx=max(.0007,1./res.y);
        float rim=exp(-abs(r-dial)/scalePx)+.48*exp(-abs(r-dial-.014)/scalePx);
        float ticks=abs(fract((a+sweep)*9.549297+.5)-.5);
        float marks=abs(fract((a+sweep)*1.90986+.5)-.5);
        float major=(1.-smoothstep(.002,.012,marks))*smoothstep(dial-.055,dial-.05,r)*(1.-smoothstep(dial,dial+.004,r));
        float minor=(1.-smoothstep(.009,.07,ticks))*smoothstep(dial-.02,dial-.018,r)*(1.-smoothstep(dial,dial+.001,r));
        float lit=smoothstep(.06,.42,abs(p.x))+.27;
        float grey=lum(c);
        c=mix(c,vec3(.52,.64,.78)*grey*.62,held*.82*safe);
        c+=safe*(held+.46*snap)*lit*(vec3(.11,.45,.82)*(.55*rim+.6*minor)+vec3(.85,.68,.38)*major);
        float section=abs(p.y);
        float reveal=1.-smoothstep(.0,.12,abs(p.x)-smoothstep(9.57,9.71,t));
        c+=safe*reveal*(EDGE*.44*exp(-section*138.)+PEAK*1.32*exp(-section/scalePx))*(held+.95*snap);
        c+=safe*snap*vec3(.08,.24,.46)*exp(-section*12.);
    }

    // bright blue walks toward white only when it is really bright, so the hue holds
    float m = max(c.r, max(c.g, c.b)); if (m > 1.) c = mix(c, vec3(m), .30 * (1. - exp(-(m - 1.) * .22)));
    c = mix(min(c, vec3(1.)), vec3(curve(c.r), curve(c.g), curve(c.b)), shoulder); if (soft == 1) c = min(c, vec3(.82));
    o = vec4(pow(max(c, 0.), vec3(1. / 2.2)) + (ign(gl_FragCoord.xy) - .5) / 255., 1.);
}
