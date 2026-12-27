"""Three swords and the scabbard. Sword space: grip centre at 0, blade along +Y, edges on X, flats on Z."""
from forge import *

BLADE0, BLADE1 = .150, 1.320      # shoulder and point of the blade
SEAT = .155                       # grip centre to scabbard mouth when fully sheathed

def blade(tier):
    wide = {1: .0270, 2: .0255, 3: .0240}[tier]; thick = {1: .0052, 2: .0056, 3: .0060}[tier]
    full = {1: .66, 2: .74, 3: .80}[tier]        # how far the fuller runs
    rings = []; ys = np.concatenate([np.linspace(0, .84, 30), np.linspace(.86, 1, 15)])
    for s in ys:
        y = BLADE0 + s * (BLADE1 - BLADE0)
        tip = max(0, (s - .86) / .14)
        w = wide * (1 - .26 * s) * math.sqrt(max(0, 1 - tip ** 1.7)) + .0004
        # a subtle swell below the guard, then a clean taper
        w *= 1 + .10 * math.exp(-(s / .045) ** 2)
        h = thick * (1 - .35 * s) * (1 - .75 * tip) + .0004
        f = smooth(full + .05, full - .03, s) * smooth(.012, .03, s); fw = min(w * .30, .0068)
        deep = h * (1 - .74 * f)
        half = [(w, 0), (w * .93, h * .16), (w * .56, h * .86), (fw * 1.45, h), (fw, h * (1 - .30 * f)), (fw * .55, deep), (0, deep)]
        up = half + [(-x, z) for x, z in half[-2::-1]]
        ring = up + [(x, -z) for x, z in up[-2:0:-1]]
        rings.append([(x, y, z) for x, z in ring])
    k = len(rings[0]); p = loft(rings, 'blade'); groove = {5, 6, 17, 18}
    if tier >= 2:
        for i in range(len(ys) - 1):
            if .02 < ys[i] < full + .01:
                for j in groove: p.M[i * k + j] = 'glow'
    return p

def grip(tier):
    wrap = {1: 'brown', 2: 'leather', 3: 'leather'}[tier]; rings = []
    for y in np.linspace(-.128, .122, 26):
        s = (y + .128) / .25; r = .0138 + .0028 * math.sin(math.pi * s) + .0012 * math.sin(2 * math.pi * s)
        rings.append([(r * 1.16 * math.cos(a), y, r * .92 * math.sin(a)) for a in np.arange(18) * 2 * math.pi / 18])
    p = loft(rings, wrap); path = []; turns = 15
    for i in range(turns * 14 + 1):
        s = i / (turns * 14); y = -.122 + .238 * s
        r = .0145 + .0028 * math.sin(math.pi * s) + .0012 * math.sin(2 * math.pi * s); a = s * turns * 2 * math.pi
        path.append((r * 1.16 * math.cos(a), y, r * .92 * math.sin(a)))
    p.add(tube(path, .0026, wrap, None, 5))
    for y, r in ((-.126, .0172), (-.002, .0182), (.118, .0178)) if tier > 1 else ((-.126, .0168), (.118, .0172)):
        ring = [(r * 1.14 * math.cos(a), y, r * .94 * math.sin(a)) for a in np.arange(24) * 2 * math.pi / 24]
        p.add(tube(ring, .0030, 'silver' if tier > 1 else 'steel', None, 6, True))
    return p

def guard(tier):
    p = group()
    if tier == 1:
        path = [(x, .137 + .010 * (abs(x) / .105) ** 2, 0) for x in np.linspace(-.105, .105, 21)]
        p.add(tube(path, [.0078 + .0030 * (abs(q[0]) / .105) ** 3 for q in path], 'steel', None, 10, False, .85))
        for s in (-1, 1): p.add(ellipsoid((s * .110, .148, 0), (.0112, .0112, .0112), 'steel', None, 14, 8))
        p.add(loft([[(rx * math.cos(a), y, rz * math.sin(a)) for a in np.arange(16) * math.pi / 8]
                    for y, rx, rz in ((.122, .017, .012), (.130, .031, .0135), (.146, .030, .0130), (.158, .022, .0085))], 'steel'))
        return p
    core = 'blackiron' if tier == 3 else 'darksteel'
    p.add(loft([[(rx * math.copysign(abs(math.cos(a)) ** .8, math.cos(a)), y, rz * math.copysign(abs(math.sin(a)) ** .8, math.sin(a)))
                 for a in np.arange(20) * math.pi / 10]
                for y, rx, rz in ((.119, .0165, .0125), (.127, .030, .0160), (.141, .034, .0175), (.156, .029, .0130), (.176, .017, .0092), (.196, .0070, .0078))], core))
    span = .122 if tier == 3 else .108
    for s in (-1, 1):
        # main quillon: swept toward the point, thinning to an edge
        path = [(s * (.018 + (span - .018) * t), .137 + (.052 if tier == 3 else .026) * t ** 2.4 - .008 * math.sin(math.pi * t), 0) for t in np.linspace(0, 1, 18)]
        p.add(tube(path, [.0115 * (1 - t) ** .75 + .0012 for t in np.linspace(0, 1, 18)], core, None, 10, False, .72))
        edge = [(x, y + .0098 * (1 - i / 17) ** .7, z) for i, (x, y, z) in enumerate(path)]
        p.add(tube(edge, [.0032 * (1 - .75 * i / 17) for i in range(18)], 'silver', None, 6))
        if tier == 3:
            low = [(s * (.024 + .046 * t), .130 - .026 * math.sin(math.pi * .62 * t), 0) for t in np.linspace(0, 1, 12)]
            p.add(tube(low, [.0062 * (1 - t) ** .8 + .0008 for t in np.linspace(0, 1, 12)], 'silver', None, 8, False, .7))
        lang = [(s * .0135 * (1 - t * .7), .160 + .062 * t, 0) for t in np.linspace(0, 1, 8)]
        for z in (-1, 1): p.add(tube([(x, y, z * (.0098 - .004 * i / 7)) for i, (x, y, _) in enumerate(lang)], .0019, 'silver', None, 5))
    for z in (-1, 1):
        p.add(gem((0, .143, z * .0172), (0, 0, z), .0092 if tier == 3 else .0068, .0062, 'crystal', None, 8, .002))
        p.add(tube([(.0105 * math.cos(a), .143 + .0125 * math.sin(a), z * .0168) for a in np.arange(20) * math.pi / 10], .0017, 'silver', None, 5, True))
    return p

def pommel(tier):
    if tier == 1:
        p = ellipsoid((0, -.152, 0), (.0255, .0235, .0120), 'steel', None, 22, 12)
        for z in (-1, 1): p.add(ellipsoid((0, -.152, z * .0085), (.0135, .0125, .0065), 'steel', None, 16, 8))
        return p.add(ellipsoid((0, -.178, 0), (.0055, .0050, .0055), 'steel', None, 10, 6))
    prof = ((-.130, .0135), (-.139, .0175), (-.146, .0165), (-.152, .0125))
    p = loft([[(r * math.cos(a), y, r * .86 * math.sin(a)) for a in np.arange(18) * math.pi / 9] for y, r in prof], 'blackiron' if tier == 3 else 'darksteel')
    if tier == 2:
        return p.add(loft([[(r * math.cos(a), y, r * .86 * math.sin(a)) for a in np.arange(12) * math.pi / 6]
                           for y, r in ((-.150, .0105), (-.160, .0175), (-.176, .0165), (-.190, .0070))], 'silver'))
    p.add(gem((0, -.170, 0), (0, -1, 0), .0135, .0215, 'crystal', None, 8, .017))
    for i in range(4):
        a = math.pi / 4 + i * math.pi / 2; pr = []
        for t in np.linspace(0, 1, 10):
            r = .0125 + .0060 * math.sin(math.pi * min(1, t * 1.15)) - .0030 * t
            pr.append((r * math.cos(a), -.147 - .036 * t, r * math.sin(a)))
        p.add(tube(pr, [.0028 * (1 - .6 * t) for t in np.linspace(0, 1, 10)], 'silver', None, 6))
    return p

def sword(tier):
    return group(blade(tier), grip(tier), guard(tier), pommel(tier))

def scabbard(tier=3):
    """Hollow: the inner wall is modelled so the blade really slides into it. Mouth at 0, chape along +Y."""
    skin = {1: 'brown', 2: 'darksteel', 3: 'darksteel'}[tier]; bright = 'steel' if tier == 1 else 'silver'
    L = 1.205; k = 24
    def ring(y, grow=0., inner=False):
        s = y / L; tip = smooth(.93, 1.0, s)
        rx = (.0335 - .0115 * s) * (1 - .72 * tip) + grow; rz = (.0130 - .0030 * s) * (1 - .55 * tip) + grow
        if inner: rx -= .0032; rz -= .0032
        return [(rx * math.copysign(abs(math.cos(a)) ** .85, math.cos(a)), y, rz * math.copysign(abs(math.sin(a)), math.sin(a)))
                for a in np.arange(k) * 2 * math.pi / k]
    ys = np.concatenate([np.linspace(0, .16, 6), np.linspace(.2, 1.08, 22), np.linspace(1.1, L, 9)])
    out = [ring(y) for y in ys]; ins = [ring(y, 0, True) for y in ys[:-1]]
    p = loft(ins[::-1] + out, skin, None, True, True)
    n = len(ins)
    for i in range(n):
        for j in range(k): p.M[i * k + j] = 'void'
    def sleeve(y0, y1, grow, mat, bump=0.):
        rs = [ring(y0, .0003)] + [ring(y, grow + bump * math.sin(math.pi * (y - y0) / (y1 - y0))) for y in np.linspace(y0, y1, 7)] + [ring(y1, .0003)]
        p.add(loft(rs, mat, None, False, False))
    sleeve(0, .052, .0032, bright, .0012); sleeve(.058, .150, .0018, 'blackiron' if tier == 3 else skin)
    sleeve(.156, .172, .0030, bright, .0012); sleeve(.330, .346, .0028, bright, .001)
    sleeve(1.020, 1.034, .0024, bright, .001); sleeve(1.048, 1.150, .0020, 'blackiron' if tier == 3 else bright)
    p.add(ellipsoid((0, L + .004, 0), (.0085, .0100, .0065), bright, None, 14, 8))
    for y in (.110, .338):     # hangers
        c = np.array([.0385 - .010 * y, y, 0])
        p.add(tube([c + (.0085 * math.cos(a), .0105 * math.sin(a), 0) for a in np.arange(16) * math.pi / 8], .0021, bright, None, 6, True))
    if tier >= 2:
        for z in (-1, 1):      # seams that leak light while the aura is packed inside
            seam = [(.0052 * math.sin(y * 9), y, z * ((.0130 - .0030 * y / L) + .0004)) for y in np.linspace(.19, .99, 40)]
            p.add(tube(seam, .0011 if tier == 2 else .0015, 'glow', None, 5))
    if tier == 3:
        for z in (-1, 1):
            p.add(gem((0, .102, z * .0142), (0, 0, z), .0085, .0052, 'crystal', None, 8, .002))
            for s in (-1, 1):
                v = [(s * (.0045 + .017 * t), .066 + .070 * t ** 1.4, z * .0148 * (1 - .20 * t)) for t in np.linspace(0, 1, 9)]
                p.add(tube(v, [.0017 * (1 - .5 * t) for t in np.linspace(0, 1, 9)], 'silver', None, 5))
                c = [(s * (.0175 * (1 - t) + .001), 1.052 + .085 * t, z * (.0108 - .002 * t)) for t in np.linspace(0, 1, 9)]
                p.add(tube(c, [.0016 * (1 - .4 * t) for t in np.linspace(0, 1, 9)], 'silver', None, 5))
    return p
