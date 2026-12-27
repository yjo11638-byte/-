"""The swordsman: fitted plate over mail, closed visor, cape. Built on the left side and mirrored."""
from forge import *
from skeleton import BONES
sin, cos, pi, rad = math.sin, math.cos, math.pi, math.radians

def lerp(a, b, t): return a + (b - a) * t
def curve(points):
    X = [p[0] for p in points]; Y = [p[1] for p in points]
    return lambda x: float(np.interp(x, X, Y))
def curve_s(points):
    """Smooth interpolation, for silhouettes."""
    X = np.array([p[0] for p in points], float); Y = np.array([p[1] for p in points], float); m = np.gradient(Y, X)
    def f(x):
        x = min(X[-1], max(X[0], x)); i = min(len(X) - 2, int(np.searchsorted(X, x, 'right')) - 1); i = max(0, i)
        h = X[i + 1] - X[i]; t = (x - X[i]) / h
        return float((2*t**3-3*t*t+1)*Y[i] + (t**3-2*t*t+t)*h*m[i] + (-2*t**3+3*t*t)*Y[i+1] + (t**3-t*t)*h*m[i+1])
    return f

def spine_w(p):
    z = p[2]
    a, b, c = smooth(1.03, 1.12, z), smooth(1.17, 1.27, z), smooth(1.485, 1.54, z)
    return (('Pelvis', 1 - a), ('Spine', a * (1 - b)), ('Chest', b * (1 - c)), ('Neck', c))

# ---- limb space -----------------------------------------------------------------------------------
def limb(bone, front=(0, -1, 0)):
    _, h, t, _ = BONES[bone]; ax = unit(t - h); L = np.linalg.norm(t - h); f = np.asarray(front, float); f = unit(f - ax * (f @ ax)); s = np.cross(ax, f)
    if s[0] < 0: s = -s                      # +side is outward (left limb)
    return lambda a, r, k: h + ax * (k * L) + r * (cos(a) * f + sin(a) * s)

def torso(theta, z, rx, ry, cy, n=.86):
    s, c = sin(theta), cos(theta)
    return np.array([rx * math.copysign(abs(s) ** n, s), cy - ry * math.copysign(abs(c) ** n, c), z])

def under():
    k = 26; rings = []
    for z, rx, ry, cy in ((.88, .150, .108, .005), (.94, .158, .112, .004), (1.02, .146, .104, .002), (1.10, .130, .096, 0), (1.20, .134, .100, 0), (1.32, .160, .114, .004),
                          (1.42, .158, .104, .010), (1.475, .105, .082, .012), (1.52, .066, .066, .010), (1.62, .060, .062, .002)):
        rings.append([torso(a, z, rx, ry, cy) for a in np.arange(k) * 2 * pi / k])
    p = loft(rings, 'mail', spine_w)
    side = group()
    def line(a, b, c, r, n, w, mat):
        A, B_, C = (np.asarray(q) for q in (a, b, c)); path = []; rr = []
        for t in np.linspace(0, 1, n):
            u = t * 2; path.append(lerp(A, B_, u) if u < 1 else lerp(B_, C, u - 1)); rr.append(r(t))
        return tube(path, rr, mat, w, 16)
    s, e, w_ = BONES['UpperArm.L'][1], BONES['UpperArm.L'][2], BONES['Forearm.L'][2]
    ax = unit(w_ - s); se = (e - s) @ ax
    def arm_w(p):
        t = (np.asarray(p) - s) @ ax; a = smooth(-.03, .035, t); b = smooth(se - .035, se + .035, t)
        return (('Shoulder.L', 1 - a), ('UpperArm.L', a * (1 - b)), ('Forearm.L', b))
    side.add(line(s - (.045, 0, 0), e, w_, curve_s(((0, .066), (.12, .060), (.45, .046), (.55, .046), (.75, .042), (1, .030))), 27, arm_w, 'mail'))
    h, kn, an = BONES['Thigh.L'][1], BONES['Thigh.L'][2], BONES['Shin.L'][2]
    def leg_w(p):
        z = p[2]; a = smooth(1.0, .90, z); b = smooth(.555, .485, z); return (('Pelvis', 1 - a), ('Thigh.L', a * (1 - b)), ('Shin.L', b))
    side.add(line(h + (0, 0, .04), kn, an, curve_s(((0, .094), (.2, .090), (.45, .062), (.55, .060), (.72, .062), (1, .040))), 31, leg_w, 'mail'))
    return p.add(side, side.mirror())

def cuirass(t):
    plate = 'steel' if t == 1 else 'darksteel'; trim = ('steel' if t == 1 else 'silver', .0036)
    RX = curve_s(((1.10, .143), (1.18, .150), (1.30, .178), (1.38, .178), (1.48, .150))); RY = curve_s(((1.10, .112), (1.18, .122), (1.30, .152), (1.38, .146), (1.48, .108)))
    def front(u, v):
        th = rad(lerp(-101, 101, u)); a = abs(th)
        top = 1.452 - .030 * math.exp(-(a / .42) ** 2) - .100 * smooth(.95, 1.62, a) + .018 * math.exp(-((a - .72) / .2) ** 2)
        z = lerp(1.128 - .030 * math.exp(-(a / .30) ** 2), top, v)
        q = torso(th, z, RX(z) + .006, RY(z) + .008, .004)
        q[1] -= .020 * math.exp(-(a / .16) ** 2) * smooth(1.10, 1.24, z) + .010 * math.exp(-((a - .52) / .30) ** 2) * math.exp(-((z - 1.345) / .075) ** 2)
        return q
    def back(u, v):
        th = rad(lerp(82, 278, u)); a = abs(th - pi)
        z = lerp(1.128, 1.470 - .085 * smooth(.9, 1.55, a), v); q = torso(th, z, RX(z) + .003, RY(z) * .90, .008)
        q[1] += .012 * math.exp(-((a - .45) / .3) ** 2) * math.exp(-((z - 1.37) / .08) ** 2); return q
    p = group(shell(front, 44, 18, .0055, plate, spine_w, trim), shell(back, 36, 14, .005, plate, spine_w, trim))
    if t >= 2:
        # aura channels: a line down the keel that opens into the collar bones
        for s in (-1, 1):
            p.add(trace(front, [(.5 + s * (.018 + .235 * smooth(.42, 1, v) ** 1.25), lerp(.10, .90, v)) for v in np.linspace(0, 1, 26)], .0024, 'glow', spine_w, .0012, 5))
            p.add(trace(front, [(.5 + s * (.040 + .262 * smooth(.42, 1, v) ** 1.25), lerp(.08, .88, v)) for v in np.linspace(0, 1, 26)], .0021, 'silver', spine_w, .0008, 5))
    if t == 3:
        c = front(.5, .66); p.add(gem(c - (0, .004, 0), (0, -1, 0), .0165, .0125, 'crystal', 'Chest', 6, .004))
        p.add(tube([c + (.0205 * cos(a), -.002 + .003 * abs(cos(a)), .0245 * sin(a)) for a in np.arange(24) * pi / 12], .0030, 'silver', 'Chest', 6, True))
    # layered waist, then the fauld
    n = 5; bands = ((1.150, 1.105, .138, .108, .006), (1.118, 1.066, .141, .110, .010), (1.080, 1.020, .149, .114, .016), (1.034, .968, .160, .122, .022), (.982, .908, .173, .131, .028))
    for i, (z0, z1, rx, ry, fl) in enumerate(bands[:n if t > 1 else 4]):
        def hoop(u, v, z0=z0, z1=z1, rx=rx, ry=ry, fl=fl, i=i):
            th = rad(lerp(-178, 178, u)); f = math.exp(-(th / .30) ** 2)
            z = lerp(z0, z1 - (.010 + .004 * i) * f, v); g = fl * v ** 1.6
            q = torso(th, z, rx + g, ry + g, .004); q[1] -= .010 * f; return q
        p.add(shell(hoop, 60, 4, .0040, plate if (i % 2 == 0 or t < 3) else 'blackiron', spine_w, (trim[0], .0026)))
    belt = [torso(a, 1.012 - .022 * sin(a), .164, .128, .003) for a in np.arange(64) * 2 * pi / 64]
    p.add(tube(belt, .0085, 'leather' if t > 1 else 'brown', 'Pelvis', 8, True, .45))
    p.add(gem((0, -.137, 1.012), (0, -1, 0), .021, .008, 'silver' if t > 1 else 'steel', 'Pelvis', 6, .004))
    return p

def tassets(t):
    plate = 'steel' if t == 1 else 'darksteel'; trim = ('steel' if t == 1 else 'silver', .0030); p = group()
    for c, half, z0, z1, off in ((38, 25, .965, .690, .010), (98, 25, .965, .745, .006)) if t > 1 else ((38, 24, .965, .760, .010),):
        def f(u, v, c=c, half=half, z0=z0, z1=z1, off=off):
            e = (u - .5) * 2; w = half * (1 - .30 * v ** 3); th = rad(c + e * w)
            z = lerp(z0, z1 + .055 * abs(e) ** 1.6, v); g = off + .040 * v ** .8
            q = torso(th, z, .180 + g, .140 + g, .004); r = unit((q[0], q[1], 0)); return q + r * .012 * (1 - e * e)
        def w(q):
            k = .30 + .55 * smooth(.95, .72, q[2]); return (('Thigh.L', k), ('Pelvis', 1 - k))
        p.add(shell(f, 14, 12, .0048, plate, w, trim))
        if t > 1:
            p.add(trace(f, [(.5, v) for v in np.linspace(.10, .88, 14)], .0022, 'glow' if c == 38 else 'silver', w, .001, 5))
            for s in (-1, 1): p.add(trace(f, [(.5 + s * .30 * (1 - v ** 2 * .8), lerp(.08, .86, v)) for v in np.linspace(0, 1, 14)], .0018, 'silver', w, .0006, 5))
    return p.add(p.mirror())

def pauldron(t):
    plate = 'steel' if t == 1 else 'darksteel'; trim = ('steel' if t == 1 else 'silver', .0032); S = np.array([.204, .014, 1.440]); p = group()
    lames = ((-38, 58, 82, .118, .30), (48, 80, 76, .1215, .62), (72, 102, 68, .1180, .88), (93, 122, 58, .1110, 1.0))[:4 if t > 1 else 3]
    for i, (a0, a1, bmax, R, wa) in enumerate(lames):
        def f(u, v, a0=a0, a1=a1, bmax=bmax, R=R, i=i):
            e = (u - .5) * 2; b = rad(bmax * e); point = (10 if i else 4) * math.exp(-(e / .30) ** 2)
            a = rad(lerp(a0 + (12 * e * e if i == 0 else 0), a1 + point - 7 * e * e, v)); r = R * (1 + .05 * v)
            r += .0055 * math.exp(-(e / .11) ** 2) + (.0035 * math.exp(-((v - .55) / .10) ** 2) if i == 0 else 0)
            return S + np.array([1.10 * r * sin(a) * cos(b), -1.08 * r * sin(b), r * cos(a) * cos(b)])
        w = (('Shoulder.L', 1 - wa), ('UpperArm.L', wa)); p.add(shell(f, 28, 12 if i == 0 else 6, .005, plate, lambda q, w=w: w, trim))
        if t > 1 and i == 0:
            p.add(trace(f, [(u, .70) for u in np.linspace(.10, .90, 26)], .0022, 'glow', lambda q, w=w: w, .001, 5))
            for v in (.62, .78): p.add(trace(f, [(u, v) for u in np.linspace(.08, .92, 26)], .0017, 'silver', lambda q, w=w: w, .0008, 5))
    if t > 1:      # upright guard beside the neck
        def g(u, v):
            e = (u - .5) * 2; h = .052 * (1 - abs(e) ** 2.4); b = rad(62 * e); base = S + np.array([-.066 + .012 * e * e, -.120 * sin(b), .098 * cos(b) + .004])
            return base + np.array([.020 * v - .012 * v * v, 0, h * v])
        p.add(shell(g, 24, 6, .0045, plate, lambda q: (('Shoulder.L', .45), ('Chest', .55)), (trim[0], .0028)))
    return p

def arm(t):
    plate = 'steel' if t == 1 else 'darksteel'; tm = 'steel' if t == 1 else 'silver'; trim = (tm, .0026); p = group()
    U, F = limb('UpperArm.L'), limb('Forearm.L')
    p.add(shell(lambda u, v: U(rad(lerp(-176, 176, u)), .0555 - .006 * v + .003 * cos(rad(lerp(-176, 176, u))) , lerp(.30, .84, v)), 26, 6, .004, plate, 'UpperArm.L', trim))
    e = BONES['Forearm.L'][1]; ax = unit(BONES['Forearm.L'][2] - BONES['UpperArm.L'][1]); bk = np.array([0, 1., 0]); out = np.cross(ax, bk); out = out if out[0] > 0 else -out
    # couter: a cup on the point of the elbow with one swept wing
    def cup(u, v):
        a = 2 * pi * u; r = rad(lerp(3, 78, v)); d = cos(r) * bk + sin(r) * (cos(a) * ax + sin(a) * out); k = 1 + .10 * math.exp(-(sin(a) / .25) ** 2)
        return e + d * .0610 * k + bk * .004
    p.add(shell(cup, 28, 8, .004, plate, lambda q: (('UpperArm.L', .5), ('Forearm.L', .5)), trim, True))
    def wing(u, v):
        a = lerp(-1, 1, u); return e + out * (.050 + .034 * v * (1 - a * a)) + ax * (.054 * a * (1 - .35 * v)) + bk * (.014 - .034 * v)
    p.add(shell(wing, 16, 6, .0038, plate, lambda q: (('UpperArm.L', .5), ('Forearm.L', .5)), trim))
    def vam(u, v):
        a = rad(lerp(-177, 177, u)); r = lerp(.0530, .0385, v ** .9) + .0045 * sin(pi * v); return F(a, r + .004 * math.exp(-((abs(a) - pi / 2) / .20) ** 2) * (a > 0), lerp(.17, .93, v))
    p.add(shell(vam, 32, 10, .0042, plate, 'Forearm.L', trim))
    if t > 1:
        for du in (-.055, .055): p.add(trace(vam, [(.755 + du * (1 - .4 * v), v) for v in np.linspace(.08, .92, 16)], .0017, tm, 'Forearm.L', .0008, 5))
        p.add(trace(vam, [(.755, v) for v in np.linspace(.12, .90, 16)], .0023, 'glow', 'Forearm.L', .0012, 5))
    return p

def gauntlet(t):
    plate = 'steel' if t == 1 else 'darksteel'; tm = 'steel' if t == 1 else 'silver'; p = group()
    _, wr, kn, n = BONES['Hand.L']; d = unit(kn - wr); lat = np.array([0, 1., 0]); F = limb('Forearm.L')
    def cuff(u, v):      # flared cuff, open on the palm side only at the very edge
        a = rad(lerp(-178, 178, u)); return F(a, .0400 + .0195 * (1 - v) ** 1.5 + .003 * math.exp(-((a - pi / 2) / .5) ** 2), lerp(.70, 1.06, v))
    p.add(shell(cuff, 30, 7, .0038, plate, lambda q: (('Forearm.L', .45), ('Hand.L', .55)), (tm, .0026)))
    rings = []
    for s, w, h in ((-.10, .029, .024), (.12, .034, .022), (.45, .040, .0205), (.80, .042, .0190), (1.02, .040, .0165)):
        rings.append([wr + d * (s * .092) + lat * (w * math.copysign(abs(cos(a)) ** .7, cos(a))) + n * (h * math.copysign(abs(sin(a)) ** .8, sin(a)) - .003) for a in np.arange(20) * pi / 10])
    p.add(loft(rings, 'leather', 'Hand.L'))
    for i in range(3):   # overlapping plates across the back of the hand
        def lame(u, v, i=i):
            e_ = (u - .5) * 2; s = lerp(.02 + .30 * i, .40 + .30 * i, v) + .05 * (1 - e_ * e_); return wr + d * (s * .092) + lat * (.044 * e_) + n * (.0265 - .0010 * i - .016 * abs(e_) ** 2.6)
        p.add(shell(lame, 14, 4, .0030, plate, 'Hand.L', (tm, .0017)))
    for f in ('Index', 'Middle', 'Ring', 'Pinky', 'Thumb'):
        for k in '12':
            name = f + k + '.L'; _, h, tl, _ = BONES[name]; ax = unit(tl - h); L = np.linalg.norm(tl - h); r = (.0112 if f in ('Thumb', 'Middle') else .0102 if f != 'Pinky' else .0092) * (1 if k == '1' else .92)
            nn = unit(n - ax * (n @ ax)); sd = np.cross(ax, nn)
            segs = [(-.12, .80), (.05, 1), (.55, .96), (.92, .92), (1.06, .55)] if k == '2' else [(-.10, .85), (.1, 1), (.6, .97), (1.04, .92)]
            p.add(loft([[h + ax * (s * L) + r * q * (cos(a) * sd + .95 * sin(a) * nn) for a in np.arange(10) * pi / 5] for s, q in segs], 'leather', name))
            def scale(u, v, h=h, ax=ax, nn=nn, sd=sd, r=r, L=L, k=k):
                a = rad(lerp(-74, 74, u)); s = lerp(-.05, .96 if k == '1' else 1.10, v); q = r * (1.20 - (.30 * v ** 3 if k == '2' else .06 * v)); return h + ax * (s * L) + q * (sin(a) * sd + cos(a) * nn)
            p.add(shell(scale, 8, 4, .0018, plate, name, (tm, .0010) if k == '1' else None))
    return p

def leg(t):
    plate = 'steel' if t == 1 else 'darksteel'; tm = 'steel' if t == 1 else 'silver'; trim = (tm, .0028); p = group(); T, S = limb('Thigh.L'), limb('Shin.L')
    def cuisse(u, v): a = rad(lerp(-128, 128, u)); return T(a, lerp(.1000, .0730, v ** .85) + .006 * sin(pi * v) + .0045 * math.exp(-(a / .12) ** 2), lerp(.20, .88, v))
    p.add(shell(cuisse, 30, 9, .0045, plate, 'Thigh.L', trim))
    kn = BONES['Shin.L'][1]; fr = np.array([0, -1., 0]); up = np.array([0, 0, 1.]); ot = np.array([1., 0, 0]); kw = lambda q: (('Thigh.L', .5), ('Shin.L', .5))
    def cup(u, v):
        a = 2 * pi * u; r = rad(lerp(2, 84, v)); d = cos(r) * fr * 1.12 + sin(r) * (cos(a) * up * 1.10 + sin(a) * ot * .98); return kn + d * .0705 * (1 + .09 * math.exp(-(sin(a) / .16) ** 2) * cos(r))
    p.add(shell(cup, 32, 9, .0045, plate, kw, trim, True))
    def fan(u, v): a = lerp(-1, 1, u); return kn + ot * (.060 + .036 * v * (1 - a * a)) + up * (.066 * a * (1 - .3 * v)) - fr * (-.012 + .040 * v)
    p.add(shell(fan, 16, 6, .004, plate, kw, trim))
    for s, r0, ww in ((-1, .0755, 'Thigh.L'), (1, .0705, 'Shin.L')):
        def lame(u, v, s=s, r0=r0): a = rad(lerp(-112, 112, u)); return kn + (fr * cos(a) + ot * sin(a)) * (r0 + .002 * v) + up * (-s * (.058 + .034 * v) - s * .010 * math.exp(-(a / .3) ** 2)) + fr * (.006 if s < 0 else .002)
        p.add(shell(lame, 22, 3, .0036, plate, ww, (tm, .0020)))
    R = curve_s(((0, .0690), (.28, .0735), (.60, .0580), (1, .0500)))
    def greave(u, v): a = rad(lerp(-168, 168, u)); return S(a, R(v) + .0080 * math.exp(-(a / .13) ** 2) * (1 - .4 * v), lerp(.20, .96, v))
    p.add(shell(greave, 36, 11, .0045, plate, 'Shin.L', trim))
    if t > 1:
        for q in (-1, 1): p.add(trace(greave, [(.5 + q * (.045 + .03 * sin(pi * v)), v) for v in np.linspace(.08, .90, 18)], .0020, 'glow', 'Shin.L', .0012, 5))
        p.add(trace(cuisse, [(.5, v) for v in np.linspace(.08, .92, 14)], .0019, tm, 'Thigh.L', .0008, 5))
    # sabaton: a pointed shoe under five running lames
    x = .114; W = curve_s(((-.180, .010), (-.150, .030), (-.09, .046), (-.02, .043), (.045, .038), (.078, .020))); H = curve_s(((-.180, .020), (-.14, .042), (-.07, .070), (0, .098), (.045, .100), (.078, .070)))
    rings = [[(x + W(y) * math.copysign(abs(cos(a)) ** .75, cos(a)), y, max(.0, .008 + H(y) * max(0, sin(a)) ** .9)) for a in np.linspace(-.25, pi + .25, 18)] for y in np.linspace(-.180, .078, 16)]
    p.add(loft(rings, 'blackiron' if t > 1 else 'leather', 'Foot.L'))
    for i in range(5):
        y0 = .040 - .040 * i
        def shoe(u, v, y0=y0): a = lerp(-.05, pi + .05, u); y = y0 - .052 * v - .010 * sin(a); return np.array([x + (W(y) + .0055) * math.copysign(abs(cos(a)) ** .75, cos(a)), y, .012 + (H(y) + .0060) * max(0, sin(a)) ** .9])
        p.add(shell(shoe, 18, 3, .0032, plate, 'Foot.L', (tm, .0018)))
    return p

def helm(t):
    plate = 'steel' if t == 1 else 'darksteel'; tm = 'steel' if t == 1 else 'silver'; C = np.array([0, .000, 1.672]); w = 'Head'; p = group(ellipsoid(C - (0, -.002, .010), (.086, .104, .118), 'void', w, 24, 14))
    def pt(th, ph, k=1., out=0.):
        s = sin(ph); return C + np.array([(.1045 * k + out) * s * sin(th), -(.1290 * k + out) * s * cos(th), (.1370 * k + out) * cos(ph)])
    def skull(u, v):
        th = rad(lerp(-180, 180, u)); f = math.exp(-(th / .62) ** 4); b = 1 - cos(th); lo = rad(lerp(82 + 9 * math.exp(-(th / .13) ** 2) - 2.5 * math.exp(-((abs(th) - .42) / .16) ** 2), 126, smooth(.72, 1.40, abs(th)) ** 1.5) + 13 * smooth(1.6, 2.9, abs(th)))
        ph = lerp(.03, lo, v); comb = .0085 * math.exp(-(sin(th) / .085) ** 2) * sin(ph); tail = .034 * smooth(rad(96), rad(141), ph) ** 1.5 * smooth(1.2, 2.6, abs(th))
        return pt(th, ph, 1.02, comb + tail)
    p.add(shell(skull, 72, 20, .0048, plate, w, (tm, .0031), True))
    def visor(u, v):
        th = rad(lerp(-93, 93, u)); a = abs(th); top = rad(90.5 + 4 * math.exp(-(a / .10) ** 2) - 8 * smooth(.62, 1.35, a)); bot = rad(154 - 24 * smooth(.25, 1.6, a)); ph = lerp(top, bot, v)
        jut = (.046 * math.exp(-a / .40) + .008 * math.exp(-(a / .10) ** 2)) * math.exp(-((v - .30) / .46) ** 2) + .004
        q = pt(th, ph, 1.04, 0); q[1] -= jut; q[:2] *= 1 + .10 * smooth(.5, 1, v) * .4; return q
    p.add(shell(visor, 52, 14, .0045, plate, w, (tm, .0028)))
    for s in (-1, 1):
        for i in range(5): p.add(trace(visor, [(.5 + s * (.085 + .040 * i + .020 * q), lerp(.34 + .03 * i, .66 - .01 * i, q)) for q in np.linspace(0, 1, 7)], .0017, 'void', w, .0014, 5, 1))
        # eyes: narrow lights well inside the sight
        e = [np.array([s * lerp(.017, .058, q), -.1035 + .022 * q ** 1.6, 1.6735 + .0060 * q]) for q in np.linspace(0, 1, 9)]
        p.add(tube(e, [.0030 * sin(pi * (q * .86 + .10)) for q in np.linspace(0, 1, 9)], 'eye', w, 8))
        p.add(ellipsoid(pt(s * 1.50, rad(92), 1.08), (.0085, .0125, .0125), tm, w, 14, 8))
    if t >= 2:
        n = 26
        for s in (-1, 1):   # swept brow bands with the aura between them
            for o, m, r in ((0, tm, .0027), (.040, 'glow', .0021), (.080, tm, .0019)):
                p.add(trace(skull, [(.5 + s * (.020 + .30 * q), (.945 - o - .20 * q ** 1.3)) for q in np.linspace(0, 1, 18)], r, m, w, .0012, 5))
        def crest(u, v):    # thin blade of a crest, highest behind the crown
            ph = lerp(rad(-70), rad(112), u); h = (.022 if t == 3 else .018) * sin(pi * u ** 1.75) ** .9; base = C + np.array([0, .1290 * 1.02 * sin(ph), .1370 * 1.02 * cos(ph)]) ; nrm = unit((0, sin(ph), cos(ph)))
            return base + nrm * (.004 + h * v) + np.array([.0008 * (v - .5), 1.5 * h * v ** 1.4 * (t == 3), 0])
        p.add(shell(crest, n, 5, .0066, plate, w, (tm, .0018)))
    for i, (z0, z1, r0, r1, wn) in enumerate(((1.590, 1.545, .080, .090, .75), (1.556, 1.508, .088, .106, .40), (1.520, 1.452, .102, .146, 0.))):
        def ring(u, v, z0=z0, z1=z1, r0=r0, r1=r1): th = rad(lerp(-180, 180, u)); r = lerp(r0, r1, v ** 1.3); return np.array([r * sin(th), .006 - r * .98 * cos(th), lerp(z0, z1, v) - .012 * v * math.exp(-(th / .35) ** 2)])
        p.add(shell(ring, 48, 4, .0040, plate, lambda q, wn=wn: (('Neck', wn), ('Chest', 1 - wn)), (tm, .0022), True))
    return p

def cape(t):
    """Heavy cloth on three bone chains; the game simulates the chains."""
    nu, nv = 56, 46; p = group()
    def f(u, v):
        e = (u - .5) * 2; k = v * 5; W = lerp(.205, .365, v ** .9); fold = .017 * sin(e * 11.5 + .7) * smooth(.04, .75, v) + .007 * sin(e * 23) * v
        y = .158 + .027 * k + fold - .085 * abs(e) ** 2.6 * (1 - .60 * v); drop = 1.470 - .034 * abs(e) ** 2 * (1 - v) - 1.165 * v - .030 * v * cos(e * 2.6) * -1
        return np.array([W * e, y, drop])
    def w(q):
        k = min(4.999, max(0, (1.455 - q[2]) / .232)); W = lerp(.205, .365, (k / 5) ** .9); e = q[0] / max(.01, W) / .74; e = min(1, max(-1, e)); i = int(k); a = smooth(0, 1, k - i); out = []
        for c, x in (('C', 1 - abs(e)), ('L', max(0, e)), ('R', max(0, -e))):
            if x > .001:
                out.append(('Cape%s%d' % (c, i + 1), x * (1 - a * .5 if i < 4 else 1)));
                if i < 4: out.append(('Cape%s%d' % (c, i + 2), x * a * .5))
        return out
    s = shell(f, nu, nv, .0060, 'cloth', w)
    k = 0
    for i in range(nu):
        for j in range(nv):
            edge = min(i, nu - 1 - i); low = nv - 1 - j
            if (edge == 1 or low == 1 or (t == 3 and (low in (4, 5) or (edge == 3 and low > 3)))) and low > 0: s.M[k] = 'hem' ; s.M[k + 1] = 'hem' if edge else 'cloth'
            k += 2
    p.add(s)
    for x in (-1, 1):
        c = np.array([x * .128, -.098, 1.444]); p.add(gem(c, (x * .25, -1, .45), .0215, .0090, 'silver', 'Chest', 10, .005), gem(c + (x * .003, -.009, .004), (x * .25, -1, .45), .0125, .0075, 'crystal', 'Chest', 6, .003))
        strap = [np.array([x * lerp(.128, .185, q), lerp(-.096, .130, q), 1.446 + .070 * sin(pi * q) + .010 * q]) for q in np.linspace(0, 1, 16)]
        p.add(tube(strap, .0085, 'cloth', 'Chest', 8, False, .55))
    if t == 3:
        for x in (-1, 1): p.add(trace(lambda u, v: f(u, v) + np.array([0, .007, 0]), [(.5 + x * .115 * sin(pi * q) * (1 - .35 * q), lerp(.30, .60, q)) for q in np.linspace(0, 1, 24)], .0040, 'hem', w, 0, 5, .5))
        p.add(trace(lambda u, v: f(u, v) + np.array([0, .007, 0]), [(.5, lerp(.235, .70, q)) for q in np.linspace(0, 1, 24)], .0046, 'hem', w, 0, 5, .5))
    ch = [np.array([lerp(-.118, .118, q), -.112 - .040 * sin(pi * q), 1.436 - .040 * sin(pi * q)]) for q in np.linspace(0, 1, 30)]
    return p.add(tube(ch, [.0024 + .0010 * (i % 2) for i in range(30)], 'silver', 'Chest', 6))

def tabard(t):
    def f(u, v):
        e = (u - .5) * 2; W = lerp(.066, .082, v); return np.array([W * e, -.136 - .040 * v ** .7 + .012 * e * e + .004 * sin(e * 8) * v, 1.005 - .40 * v - .035 * (1 - abs(e)) * v ** 2])
    def w(q):
        k = smooth(.98, .70, q[2]) * .62; s = min(1, max(0, .5 + q[0] / .16)); return (('Pelvis', 1 - k), ('Thigh.L', k * s), ('Thigh.R', k * (1 - s)))
    s = shell(f, 16, 22, .005, 'cloth', w); k = 0
    for i in range(16):
        for j in range(22):
            if min(i, 15 - i) == 1 or 21 - j == 1: s.M[k] = 'hem'
            k += 2
    return s

def knight(tier):
    p = group(under(), cuirass(tier), tassets(tier), helm(tier))
    for half in (pauldron(tier), arm(tier), gauntlet(tier), leg(tier)): p.add(half, half.mirror())
    if tier >= 2: p.add(cape(tier), tabard(tier))
    return p
