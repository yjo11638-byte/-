#include common.glsl
// First pass: the vanilla frame becomes linear HDR, and sky, cloud, haze and ground answer to the aura.
in vec2 uv;
out vec4 o;
uniform sampler2D scene;
uniform int style;
uniform float forceFx,front,elapsed;
uniform vec3 sourceAt,aimAxis;
uniform vec4 lightPos[6];
uniform vec3 lightCol[6];
uniform int lights, sky;
uniform vec3 sunDir, sunCol, skyCol, cloudCol;
uniform float drain, dim, glow, haze, cracks, crackLit, pull, hole, split, clouds, cloudY, riftLit, cutY, ring, wake;

float cloud(vec2 p, out float shade) {
    vec2 q = p * .0021;
    vec4 a = nz(vec3(q, time * .0021)), b = nz(vec3(q * 3.7, .4 + time * .004));
    float d = a.r * .68 + b.r * .30 + (a.g - .5) * .20;
    shade = nz(vec3(q + sunDir.xz * .012, time * .0021)).r - a.r;
    float r = length(p) + (b.r - .5) * 46.;
    d -= 1.2 * smoothstep(hole, hole * .72 - 12., r) * step(1., hole);         // pressed outward from the column
    d += .32 * exp(-sq((r - hole) / 26.)) * step(1., hole);
    return smoothstep(.50, .70, d);
}
/** Broken ground: cells in log-polar space, so the plates are small at the feet and large at the rim. x: distance to the nearest break in blocks. */
vec2 plates(vec2 p) {
    const float K = 11.;
    float r = length(p), jag = nz(vec3(p * .23, .6)).g - .5;
    vec2 q = vec2(atan(p.x, p.y) / 6.2831853 * K + jag * .16, log(r + .6) * 1.25 + jag * .10), c = floor(q), f = q - c, near = vec2(0.), at = vec2(0.); float m = 9.;
    for (int j = -1; j <= 1; j++) for (int i = -1; i <= 1; i++) { vec2 g = vec2(i, j), k = vec2(mod(c.x + g.x, K), c.y + g.y); vec2 h = .14 + .72 * hash3(k.x * 7.13 + k.y * 31.7 + 3.).xy, d = g + h - f; float l = dot(d, d); if (l < m) { m = l; near = d; at = g; } }
    float e = 9.;
    for (int j = -2; j <= 2; j++) for (int i = -2; i <= 2; i++) { vec2 g = at + vec2(i, j), k = vec2(mod(c.x + g.x, K), c.y + g.y); vec2 h = .14 + .72 * hash3(k.x * 7.13 + k.y * 31.7 + 3.).xy, d = g + h - f; if (dot(d - near, d - near) > 1e-4) e = min(e, dot(.5 * (near + d), normalize(d - near))); }
    return vec2(e * r * 6.2831853 / K, jag);
}
vec3 facing(vec3 p, vec3 ray) {
    vec2 e = 1. / res;
    float l = texture(depthMap, uv - vec2(e.x, 0.)).r, r = texture(depthMap, uv + vec2(e.x, 0.)).r, b = texture(depthMap, uv - vec2(0., e.y)).r, a = texture(depthMap, uv + vec2(0., e.y)).r, c = texture(depthMap, uv).r;
    // a neighbour that is open sky has no position and must never be chosen
    float L = l < 1e-7 ? 9. : abs(l - c), Q = r < 1e-7 ? 9. : abs(r - c), B = b < 1e-7 ? 9. : abs(b - c), A = a < 1e-7 ? 9. : abs(a - c);
    if (min(L, Q) > 8. || min(B, A) > 8.) return vec3(0., 1., 0.);
    vec3 x = L < Q ? p - recon(uv - vec2(e.x, 0.), l) : recon(uv + vec2(e.x, 0.), r) - p;
    vec3 y = B < A ? p - recon(uv - vec2(0., e.y), b) : recon(uv + vec2(0., e.y), a) - p;
    vec3 n = cross(x, y); float m = length(n); if (!(m > 1e-12)) return vec3(0., 1., 0.); n /= m;
    return dot(n, ray) > 0. ? -n : n;
}
void main() {
    float d = texture(depthMap, uv).r;
    gl_FragDepth = d;
    vec3 c = pow(texture(scene, uv).rgb, vec3(2.2));
    vec3 ray = normalize(recon(uv, .01) - eye);
    bool open = d < 1e-7;
    vec3 p = open ? eye + ray * 700. : recon(uv, d);
    float dist = length(p - eye);
    vec3 add = vec3(0.);

    if (sky == 1 && clouds > .002 && ray.y > .004 && cloudY > eye.y) {
        float s = (cloudY - eye.y) / ray.y;
        if (s < dist || open) {
            vec2 q = eye.xz + ray.xz * s; float sh, a = cloud(q, sh) * clouds * exp(-s * .0016) * smoothstep(.004, .05, ray.y);
            vec3 k = cloudCol * (.80 + 1.1 * sh) + sunCol * .06 * pow(sat(dot(ray, sunDir)), 6.);
            float under = exp(-length(q) * .010);
            k += ramp(.36) * glow * under * 1.5;
            c = mix(c, k, a);
        }
    }
    if (!open) {
        vec3 albedo = c / (lum(c) + .16) * .34 + .035;
        bool lit = lights > 0 || riftLit > 0. || (cracks > .5 && length(p.xz) < 60.);
        vec3 n = lit ? facing(p, ray) : vec3(0., 1., 0.);
        for (int i = 0; i < lights; i++) {
            vec3 l = lightPos[i].xyz - p; float q = length(l), w = lightPos[i].w; if (q > w * 7.) continue;
            add += albedo * lightCol[i] * (.30 + .70 * sat(dot(n, l / max(q, .01)))) / (1. + sq(q / w)) * smoothstep(w * 7., w * 4., q);
        }
        if (riftLit > 0. && p.z > -6.) {
            float h = abs(p.y - cutY), fan = 1. - smoothstep(.9, 1.45, atan(abs(p.x), max(p.z, .01)));
            add += albedo * mix(MAIN, DENSE, .6) * riftLit * fan * 1.5 / (1. + h * h * .06) * (.35 + .65 * abs(n.y)) * smoothstep(-6., 4., p.z) * exp(-max(p.z, 0.) * .007);
        }
        float r = length(p.xz);
        if (cracks > .5 && r < cracks + 6. && n.y > .35 && abs(p.y) < 14.) {
            // fissures: radial breaks joined by ragged cross breaks
            vec4 a = nz(vec3(p.xz * .045, .2)), b = nz(vec3(p.xz * .16, .6));
            float cell = plates(p.xz).x, wide = (.035 + .075 * smoothstep(1., 7., r) * b.r) * (1.05 - smoothstep(cracks * .25, cracks, r));
            float line = 1. - smoothstep(wide * .45, wide + .012 + dist * .0012, cell);
            float reach = smoothstep(cracks, cracks - 3.5, r) * smoothstep(.7, 1.8, r);
            float pulse = .45 + .55 * pow(.5 + .5 * sin(r * 1.15 + (pull > .5 ? time * 13. : -time * 7.) + a.r * 5.), 2.);
            c *= 1. - .78 * line * reach * min(1., crackLit * 1.5 + wake);
            add += ramp(.30 + .34 * pulse) * line * reach * pulse * crackLit * 2.6;
            add += albedo * MAIN * reach * crackLit * .55 * exp(-cell * 3.2);
        }
        if (ring > .5) { float w = 1.2 + ring * .05, k = exp(-sq((r - ring) / w)) * exp(-ring * .055); add += albedo * EDGE * k * 5. * smoothstep(10., 2., abs(p.y)); c *= 1. - .35 * exp(-sq((r - ring + w * 2.4) / (w * 1.8))) * exp(-ring * .04); }
    } else if (sky == 1) {
        float up = sat(1. - abs(ray.y - .25) * 1.1);
        vec3 toward = normalize(vec3(0., 32., 0.) - eye); add += ramp(.24) * glow * (.05 * up + .45 * pow(sat(dot(ray, toward)), 9.));
        // Stereographic sky dome. The front travels out from the zenith.
        if(t>1.42 && t<8.2 && ray.y>-.14){
            vec3 dir=normalize(ray+eye*.0028);
            vec2 q=dir.xz/max(.75,1.+dir.y);
            float r=length(q);
            vec2 wind=vec2(-q.y,q.x)*sin(t*.62)*.24;
            vec2 field=q+wind;
            vec3 warp=nz(vec3(field*.57,t*.036)).rgb-.5;
            float billow=nz(vec3(field*1.9+warp.rg*.24,-t*.05)).r;
            float silk=nz(vec3(field*6.+warp.gb*.57,t*.063)).g;
            float offset=.12*warp.b+.074*(billow-.5)+.024*(silk-.5);
            float reach=1.4*smoothstep(1.42,3.65,t)*(1.-smoothstep(6.45,8.2,t));
            float delta=r+offset-reach;
            float mask=smoothstep(-.14,.05,ray.y)*smoothstep(1.42,1.68,t)*(1.-smoothstep(7.63,8.2,t));
            float fill=mask*(1.-smoothstep(-.11,.045,delta));
            float waves=pow(.5+.5*cos(47.*(r+offset)-t*5.),5.);
            float fold=exp(-abs(billow+.23*silk-.62)*16.);
            float crown=exp(-abs(delta)*25.)+.72*exp(-abs(delta+.072)*120.);
            vec3 sea=mix(DEEP,OUTER*.52,smoothstep(.26,.76,billow));
            sea+=MAIN*(.16+waves*.38+silk*.25)+DENSE*fold*(.12+.68*silk);
            c=mix(c,DEEP,.94*fill);
            add=add*(1.-.64*fill)+(soft==1?.54:1.)*(sea*fill+mask*crown*(EDGE+MAIN*.52));
        }
        if(split>0. && ray.z>0.){
            float a=atan(ray.x,ray.z);
            float strength=split*(1.-smoothstep(1.02,1.4,abs(a)))*smoothstep(11.,11.14,t+.055*a);
            float y=(ray.y-(cutY-eye.y)*ray.z/320.)/max(ray.z,.12);
            float grit=nz(vec3(a*3.,y*5.,t*.12)).r-.5;
            float rim=abs(y)-split*(.126+.014*grit+.006*sin(21.*a+t*3.));
            c*=1.-.93*strength*(1.-smoothstep(-.01,.01,rim));
            add+=strength*(soft==1?.5:1.)*(EDGE*1.8*exp(-abs(rim)*320.1)
                +MAIN*.95*exp(-abs(rim)*25.)+vec3(1.6,2.,2.4)*exp(-abs(y)*430.));
        }

    }
    float mist = haze * (1. - exp(-dist * .0085)) * smoothstep(.9, -.1, ray.y);
    float g = lum(c);
    c = mix(c, vec3(g) * vec3(.93, .98, 1.08), drain) * dim;
    c = mix(c, (skyCol * .16 + MAIN * .05) * dim, mist);
    if(style>0){
        vec3 local=p-sourceAt;
        float radius=length(local.xz),ahead=dot(local.xz,aimAxis.xz);
        float side=dot(local.xz,vec2(aimAxis.z,-aimAxis.x));
        float force=forceFx*(1.-smoothstep(52.,145.,distance(eye,sourceAt)));
        float rise=smoothstep(.0,.13,elapsed)*(1.-smoothstep(.33,1.5,elapsed));
        c*=1.-force*rise*(open?.37:.14);
        if(!open && radius<front+5. && abs(local.y)<10.){
            float rayAngle=atan(side,ahead+.0001);
            float reach=style==3?radius:ahead;
            float path=abs(side);
            if(style==2){
                float index=clamp(round(rayAngle/.20944),-3.,3.);
                path=abs(sin(rayAngle-index*.20944))*radius;
                reach=radius;
            }
            if(style==3)path=abs(sin(rayAngle*12.+.55*sin(radius*1.75)))*max(.4,radius*.13);
            if(style==1)path=abs(abs(side)-min(1.6,radius*.15));
            float limit=smoothstep(.65,2.4,reach)*(1.-smoothstep(front-.48,front+1.15,reach));
            float vertical=1.-smoothstep(2.,9.,abs(local.y+1.22));
            float grit=nz(vec3(local.xz*.38,.41)).r;
            float cut=abs(path+.37*(grit-.5));
            float core=exp(-sq(cut/(.07+.002*dist)));
            float spill=exp(-cut*1.3)*(.3+.9*grit);
            float shock=exp(-sq((radius-front)/.72))*(style==3?1.:exp(-path*.36));
            float rune=style==3?exp(-sq((radius-front*.62)/.12))+exp(-sq((radius-front*.55)/.09)):0.;
            add+=force*vertical*(limit*(EDGE*core*1.36+MAIN*spill*.72)+DENSE*(shock*.8+rune));
        }
        if(open){
            vec2 look=vec2(dot(ray.xz,vec2(aimAxis.z,-aimAxis.x)),dot(ray.xz,aimAxis.xz));
            float angle=atan(look.x,look.y+.00001);
            float gap=abs(abs(look.x)-abs(ray.y-.18)*.86);
            if(style==2)gap=abs(angle-clamp(round(angle/.20944),-3.,3.)*.20944);
            if(style==3)gap=abs(ray.y-.135-.045*sin(6.*angle+elapsed*3.));
            float mask=style==3?1.:smoothstep(.38,.92,look.y);
            float mistFx=nz(vec3(ray*4.+vec3(0.,-elapsed*.43,0.))).r;
            add+=force*rise*mask*smoothstep(-.08,.05,ray.y)*(.65+.55*mistFx)*
                 (MAIN*.24*exp(-gap*14.)+EDGE*.57*exp(-gap*230.));
        }
    }
    c += add; if (any(isnan(c)) || any(isinf(c))) c = pow(texture(scene, uv).rgb, vec3(2.2)) * dim;
    o = vec4(c, 1.);
}
