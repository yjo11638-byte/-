#include common.glsl
// The path of the edge. Kinds: 0 plain steel, 1 aura, 2 the one draw that cuts the world, 3 electric arc.
in vec3 P;
in vec4 D;
out vec4 o;
uniform float gain, near;

void main() {
    vec2 u = gl_FragCoord.xy / res; float d = texture(depthMap, u).r;
    float back = d < 1e-7 || near > 0. ? 9. : length(recon(u, d) - eye) - length(P - eye);
    int kind = int(D.w + .5);
    if(kind>=4){
        float v=abs(D.y),s=D.x;
        float hot=exp(-sq(v*8.)),wall=exp(-v*3.8);
        vec3 color;
        if(kind==13){
            float fire=nz(vec3(6.*s+time*2.,2.*v,P.z*.07)).r;
            color=vec3(1.9,.061,.003)*(.4+fire)*(1.-v)+EDGE*wall*1.8+PEAK*hot*1.75;
        }else if(kind>=10){
            float blade=pow(max(0.,sin(3.14159*s)),.37);
            float flow=nz(vec3(s*5.-time*1.6,D.y*1.9,P.y*.11)).r;
            float rim=exp(-abs(v-.68-.09*sin(29.*s+time*5.))*33.);
            float glint=pow(.5+.5*cos(s*50.-time*12.),8.);
            vec3 hue=kind==10?vec3(.14,.32,1.7):kind==11?vec3(.012,.74,1.26):vec3(.28,.084,1.8);
            vec3 spark=kind==10?vec3(1.7,1.3,.82):kind==11?vec3(.64,1.6,1.7):vec3(.91,.72,1.6);
            color=blade*(hue*(.16+flow*.62)*(1.-v)+spark*(hot*(1.2+glint)+rim*.57)+EDGE*wall*.34);
        }else if(kind==9){
            float a=nz(vec3(2.3*s-1.8*time,v*3.,.13)).b;
            float n=nz(vec3(4.*s-3.*time,14.*v+.65*a,P.y*.15)).r;
            float filament=smoothstep(.47,.79,n+.15*a)*(.2+.8*pow(1.-v,1.2));
            float base=exp(-4.*v);
            color=(vec3(.006,.12,1.)*(.45+.6*a)*(1.-v)+vec3(.08,.55,1.7)*filament+EDGE*.62*base)*smoothstep(.0,.08,s);
        }else if(kind==7){
            float shiver=nz(vec3(4.*s,v*1.3-time*2.,P.y*.27)).g;
            float fog=nz(vec3(17.*s+shiver*.74,v*.92-time*3.,P.z*.27)).r;
            float taper=pow(max(.0,sin(s*3.14159)),.42);
            float body=smoothstep(.23,.65,shiver*.38+fog*.68-.32*v);
            float threads=smoothstep(.55,.76,fog+.095*shiver);
            color=(vec3(.012,.135,.95)*(.2+body)+vec3(.047,.52,1.35)*threads)*taper*pow(max(0.,1.-v),1.5);
        }else if(kind==8){
            color=mix(vec3(.075,.39,1.35),vec3(2.2,1.48,.55),hot)*exp(-v*2.5);
        }else if(kind==4){
            float fil=exp(-sq((D.y+.40+.12*sin(s*18.-time*12.))*22.));
            float haze=nz(vec3(s*4.-time*.8,D.y*1.3,P.y*.38)).r;
            color=(vec3(.004,.061,.55)*(1.-v)*(.55+1.55*haze)+EDGE*(wall+.4*fil)+PEAK*hot*2.7)*sin(3.14159*s);
        }else if(kind==5){
            color=vec3(.02,.19,1.)*(1.-v)+EDGE*wall*1.55+PEAK*hot*2.;
        }else{
            color=mix(vec3(.015,.13,.84),vec3(.31,.93,1.8),wall)*(1.-v)+vec3(1.,.88,.57)*hot;
        }
        if(kind!=13 && color.b>color.r)color=vec3(color.b,color.g*.62,color.r*.35);
        o=vec4(color*D.z*gain*smoothstep(.0,.12,back)*smoothstep(.38,1.35,distance(eye,P)),0.);
        return;
    }
    if (kind == 3) {
        float x = abs(D.y), core = exp(-x * x * 42.), halo = exp(-x * 3.6) * (1. - x);
        o = vec4((PEAK * core * 2.8 + ramp(.46) * halo * .75) * D.z * gain * smoothstep(-.02, .05, back), 0.);
        return;
    }
    float age = D.x, v = D.y, sp = D.z, life = pow(1. - age, kind == 2 ? 1.1 : 1.7);
    vec4 n = nz(vec3(v * 1.3, age * .9 - time * .15, P.y * .2)), m = nz(vec3(v * 7.5, age * .55, .4));
    float edge = exp(-sq((1. - v) / .045)), body = smoothstep(.05, .95, v), streak = smoothstep(.40, .80, m.r);
    vec3 c; float a;
    if (kind == 0) { a = (.10 * body * streak + .42 * edge) * life; c = mix(vec3(.75, .85, 1.), EDGE, .25) * a; }
    else if (kind == 1) {
        float tear = smoothstep(age * .85, age * .85 + .25, n.r * .75 + .30 * v);
        a = (.20 * body + .55 * body * streak + 1.6 * edge) * life * tear;
        c = ramp(sat(.26 + .30 * v + .45 * edge + .25 * streak * (1. - age))) * a * 1.7;
    } else {
        float hair = exp(-sq((1. - v) / .012));                     // almost no width: only the very edge is bright
        a = (.10 * body * streak * streak + 3.6 * hair + .5 * edge) * life; c = mix(ramp(.55), PEAK, sat(hair + edge * .4)) * a;
    }
    if(kind<2){
        float fine=exp(-sq((v-.82-.035*sin(11.*age+P.y*3.))/.017));
        float strand=exp(-sq((v-.61-.065*sin(13.*age+v*4.))/.009));
        float frost=exp(-sq((v-.973)/.013));
        c+=life*(EDGE*(.65*fine+.47*strand)+PEAK*1.26*frost+vec3(.008,.09,.54)*body*(.35+.65*n.r));
    }
    o = vec4(c * gain * sat(sp) * smoothstep(-.02, .10, back), 0.);
}
