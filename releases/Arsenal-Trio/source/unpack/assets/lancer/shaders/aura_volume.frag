#include common.glsl
// The released aura: ray marched, five outer currents and three inner ones turning against each other.
in vec2 uv;
out vec4 o;
uniform float rise, girth, gain, pull, spin, inside;
uniform int steps;

float field(vec3 p, out float hot) {
    float y = p.y, up = smoothstep(2., 46., y);
    vec2 sway = vec2(sin(y * .043 + time * .61), cos(y * .037 - time * .47)) * 2.3 * up + vec2(sin(y * .11 - time * 1.3), cos(y * .09 + time)) * .6 * up;
    vec2 xz = p.xz - sway;
    float r = length(xz), ang = atan(xz.x, xz.y);
    // foot flares over the ground, the column narrows, then opens again as it frays
    float R = girth * (.42 + .62 * exp(-y * .16) + .30 * smoothstep(55., 165., y));
    float flow = mix(-1., 1.35, pull) * time;
    vec3 q = vec3(xz * .046, y * .017 + flow * .52);
    vec3 w = curl(q * 1.3) * .22;
    vec4 a = nz(q + w), b = nz(q * 2.7 + w * 2. + .3);
    float outer = .5 + .5 * cos(5. * (ang + y * .050 - spin) + (a.r - .5) * 5.);
    float inner = .5 + .5 * cos(3. * (ang - y * .085 + spin * 1.8) + (a.b - .5) * 4.);
    float reach = R * (.50 + .52 * outer * smoothstep(1.5, 9., y + 4.) + .22 * (a.g - .4));
    float shell = 1. - smoothstep(reach * .30, reach, r);
    float n = a.r * .62 + b.r * .40 + (b.g - .5) * .28;
    float d = shell * smoothstep(.40, .82, n + .22 * outer);
    float core = exp(-sq(r / (R * .20 + .35))) * (.45 + .75 * inner) * (.5 + n);
    float ends = (1.-smoothstep(rise*.72-2.,rise,y+(a.g-.5)*26.)) * smoothstep(-.6, .8, y);
    float phase=ang*3.-y*.23+spin*3.+w.y*2.;
    float crest=pow(.5+.5*cos(phase),9.);
    float strand=exp(-sq((r-R*(1.04+.12*sin(phase*.333+y*.14)))/(.30+.064*R)));
    float ribbon=strand*(.12+1.65*crest)*smoothstep(0.,4.,y);
    d+=ribbon;
    hot=core+ribbon*.85;
    return (d * .85 + core * 1.1) * ends;
}
void main() {
    float d = texture(depthMap, uv).r;
    vec3 ray = normalize(recon(uv, .01) - eye);
    float far = d < 1e-7 ? 900. : length(recon(uv, d) - eye);
    float R = girth * 1.35 + 4.5;
    vec2 e = eye.xz, k = ray.xz;
    float A = dot(k, k), B = dot(e, k), D = B * B - A * (dot(e, e) - R * R);
    o = vec4(0.);
    if (D <= 0. || rise < 1.) return;
    float q = sqrt(D), a = (-B - q) / A, b = (-B + q) / A;
    float y0 = (-.6 - eye.y) / ray.y, y1 = (rise + 6. - eye.y) / ray.y;
    a = max(max(a, min(y0, y1)), .1); b = min(min(b, max(y0, y1)), far);
    if (b <= a) return;
    float st = (b - a) / float(steps), s = a + st * ign(gl_FragCoord.xy), T = 1.;
    vec3 c = vec3(0.);
    vec3 hero=vec3(0.,1.,0.)-eye;
    float focus=mix(.14,1.,smoothstep(.55,2.3,length(cross(hero,ray))));
    if(dot(hero,ray)<0.) focus=1.;
    for (int i = 0; i < steps && T > .02; i++, s += st) {
        float hot, den = field(eye + ray * s, hot);
        den *= focus * .78 * mix(1., smoothstep(3.5, 13., s) * .42, inside);          // the caster looks out through the walls of the column
        if (den < .004) continue;
        float al = 1. - exp(-den * st * .42 * gain);
        float x = sat(.12 + den * .34 + hot * .30);
        c += T * al * ramp(x) * (.60 + 1.25 * x * x) * smoothstep(0., 1.5, far - s);
        T *= 1. - al * .72;
    }
    o = vec4(c, 1. - T);
}
