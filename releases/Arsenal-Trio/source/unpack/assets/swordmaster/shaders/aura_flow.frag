#include common.glsl
// Energy that runs along the blade. mode 0: stacked shells over steel or armour. mode 1: the forty block aura blade.
in vec3 P, N, R;
in vec4 C;
flat in vec4 M;
in float layer;
out vec4 o;
uniform int mode;
uniform float gain, heat, pull, len;
uniform vec3 axis;
uniform float near;

float behind() {
    if (near > 0.) return 99.;
    vec2 u = gl_FragCoord.xy / res; float d = texture(depthMap, u).r;
    return d < 1e-7 ? 99. : length(recon(u, d) - eye) - length(P - eye);
}
void main() {
    vec3 v = normalize(eye - P), n = normalize(N);
    float nv = abs(dot(n, v));
    if(mode==4){
        vec3 hue[6]=vec3[6](vec3(.002,.014,.085),vec3(.006,.068,.36),vec3(.019,.31,1.21),vec3(.14,.87,2.1),vec3(1.6,2.8,3.9),vec3(1.45,.64,.175));
        float r=length(R.xy);
        float fire=nz(vec3(R.xy*.045,time*.22)).b;
        float sweep=pow(.5+.5*cos(r*.17+time*(pull*9.-3.5)+fire*1.3),7.);
        vec3 color=hue[clamp(int(C.r*255./40.+.5),0,5)];
        o=vec4(color*(.52+fire*.61+sweep*.74+pull*.86)*gain,.69*gain);
        return;
    }
    if(mode==3){
        int metal=int(floor(C.r*255./32.+.5));
        vec3 colors[7]=vec3[7](vec3(.002,.009,.046),vec3(.006,.055,.29),vec3(.02,.22,.86),
           vec3(.024,.75,2.15),vec3(1.2,2.6,4.1),vec3(1.45,.81,.26),vec3(.008,.029,.135));
        float z=-R.z;
        float pulse=exp(-sq((fract(z*.83-time*.57)-.5)*10.));
        float edge=pow(1.-nv,3.);
        vec3 base=colors[clamp(metal,0,6)];
        float ice=nz(vec3(R.xy*29.,z*4.-time*.54)).r;
        float flare=exp(-sq((z-.127)*30.))*exp(-sq(R.x*24.));
        vec3 light=base*(.78+.29*ice+.48*pulse+.42*pull)+vec3(.015,.12,.45)*edge;
        light+=vec3(.13,.55,1.)*flare*(.45+.35*sin(time*6.));
        light+=vec3(.12,.6,1.4)*exp(-sq((z-pull)*34.))*pull;
        float alpha=smoothstep(.0,.38,gain);
        o=vec4(light*gain,alpha*.94);
        return;
    }
    if(mode==2){
        float run=-R.z;
        float edge=pow(1.-C.r,5.);
        float rune=exp(-abs(abs(R.x)-.012-.007*sin(54.*run))*650.);
        float sweep=pow(.5+.5*cos(14.*run-time*6.),8.);
        vec3 glass=mix(vec3(.008,.045,.35),vec3(.018,.43,1.6),C.r);
        vec3 shine=glass*(.68+sweep)+vec3(.27,1.32,2.4)*(edge+.7*rune)+vec3(1.2,1.5,1.9)*pow(C.r,12.);
        o=vec4(shine*gain*smoothstep(0.,.065,behind()),.45*min(1.,gain));
        return;
    }
    if (mode == 0) {
        float s = mix(2.6, 1.5, layer);
        vec3 q = R * s - axis * time * 1.15;
        q += curl(R * .8 - axis * time * .5 + vec3(time * .13, 0., 0.)) * .35 * (1. + layer);
        float a = nz(q * .55).r, b = nz(q * 1.6 + .4).g;
        float body = a * .72 + b * .38;
        float cut = mix(.50, .94, pow(layer, .8));                      // tongues thin out with height
        float dens = smoothstep(cut, cut + .16, body) * (1. - layer * .55);
        float x = dens * (1. - layer) * .75 + .22 + heat * .5;
        o = vec4(ramp(sat(x)) * dens * gain * (.35 + 1.3 * (1. - layer)), dens * gain * .10);
        o.rgb *= smoothstep(0., .05, behind());
        return;
    }
    float s = -R.z, part = floor(C.b * 6.375 + .5);                       // param layer: 0 hull, 1 core, 2.. currents
    float dir = mix(1., -1., pull), run = s * len;
    vec3 q = vec3(R.x * 9., run * .11 - time * dir * (1.7 + 2.5 * heat), R.y * 9.);
    float a = nz(q).r, b = nz(q * vec3(1., 2.7, 1.) + .37).g, tipFade = 1. - smoothstep(.90, 1., s);
    vec3 c;
    if (part < .5) {
        float edge = pow(1. - nv, 1.6), razor = smoothstep(.55, 1., abs(cos(C.g * 6.2831853)));   // both cutting edges burn
        float d = .16 + .75 * edge + .55 * razor * (.5 + .7 * b) + .35 * smoothstep(.45, .8, a);
        c = ramp(sat(.20 + .44 * d + .30 * heat)) * d * (.42 + .40 * a);
    } else if (part < 1.5) {
        c = mix(DENSE, PEAK, sat(.10 + .75 * b + heat)) * (.75 + 1.1 * a + 4. * heat);
    } else {
        float w = smoothstep(.25, .75, fract(run * .09 - time * dir * .9 + part * .37)) ;
        c = ramp(.36 + .28 * w) * (.18 + 1.0 * w * b);
    }
    o = vec4(c * gain * (.35 + .65 * tipFade) * smoothstep(0., .12, behind()), .06 * gain);
}
