"""The second half of the giants."""
from grand import *
from bosses import star, crescent, HULK, STAG, PRISM, EYE


def wail(s, mat, bone='head', faces=1500):
    """A small screaming face, for robes and walls."""
    c = Clay(.0062, .022)
    c.ball((0, -.01, 1.85), (.074, .080, .080)).ball((0, -.03, 1.745), (.054, .062, .085))
    c.both('path', [(.004, -.090, 1.835), (.030, -.092, 1.848), (.060, -.066, 1.838)], .011, k=.016)
    c.path([(0, -.092, 1.83), (0, -.108, 1.79)], [.008, .013], k=.012)
    c.both('ball', (.030, -.098, 1.812), (.019, .026, .021), cut=True, k=.010)
    c.ball((0, -.092, 1.712), (.024, .040, .042), cut=True, k=.010)
    c.wrinkle(.0028, 26, (1, 1, .5), 3)
    c.put(s, bone, mat, faces, True)
    for q in (-1, 1):
        s.ball(bone, 'void', (q * .030, -.074, 1.812), .019, 8, 5)
    s.ball(bone, 'void', (0, -.066, 1.712), .032, 8, 6, (.8, .6, 1.3))


def bust(s, bone, mat, m, size=1.0, faces=6500, arms_=None):
    """A starved torso, the pit of the throat at the origin of m."""
    with place(s, m @ Matrix.Scale(size, 4)):
        c = Clay(.0115, .028)
        c.ball((0, .01, -.17), (.170, .118, .20)).ball((0, .02, -.40), (.098, .078, .17)).ball((0, .02, -.60), (.130, .100, .10))
        c.cap((0, .02, -.05), (0, .0, .12), .058, .050)
        for q in (-1, 1):
            c.cap((q * .02, -.05, -.015), (q * .20, -.02, .0), .014, .017, k=.014)
            c.ball((q * .21, .0, -.03), .062)
            c.cap((q * .015, -.03, -.02), (q * .048, .0, .11), .013, .012, k=.012)
            c.cap((q * .10, .06, -.10), (q * .19, .02, -.04), .045, .05)
            for i in range(8):
                z = -.09 - .047 * i
                f = 1 - .055 * i
                c.path([(q * .016, -.112 * f, z - .03), (q * .090 * f, -.098 * f, z - .010), (q * .158 * f, -.010, z + .02), (q * .125 * f, .085 * f, z + .05)], .0120, k=.010, seg=9)
        c.ball((0, -.09, -.50), (.075, .050, .11), cut=True, k=.05)
        c.wrinkle(.004, 14, (1, 1, .6), 3)
        c.put(s, bone, mat, faces)


# ---------------------------------------------------------------- 9 the bishop who ate the choir
@titan('malakai', 8.8, 'spine 8 0 0; chest 8 0 0; head -10 0 0;', lift=.10, stand=dict(hip=(0, 0, .08), float=.02, body='spine 6 0 0; chest 7 0 0; neck -6 0 0; head -6 0 -6;', R=((-.60, -.42, 1.06), (-.09, -.04, 1), 90), L=((.58, -.46, 1.10), (.5, -.9, .1), 0)), leg=1.42, torso=1.18, shoulder=1.34, arm=1.34, chest=1.46, waist=1.60, limb=1.05, hand=1.55, head=1.20, hunch=.15, held=1.75, halo=1.95, pad=1.3)
def malakai(s):
    drop(s, 'head', 'halo', 'held.R')
    c, h, p, o = s.j('chest'), s.j('head'), s.j('pelvis'), s.j('halo')
    paint('b_robe', '#020103', '#0f0a16', '#33264a', 'cloth', 10, .35)
    paint('b_violet', '#070210', '#260d40', '#5d3488', 'cloth', 10, .35)
    paint('b_mask', '#3d3a38', '#a8a196', '#eae5da', 'bone', 8, .3)
    paint('b_flesh', '#26222a', '#7d737d', '#c4bac0', 'skin', 8, .15)
    s.body.update(hand='b_flesh', gaunt=.6, claws='black')
    s.capes.append(dict(mat='b_robe', back='b_violet', deep=.3, seed=6, long=1.62, flare=1.5, holes=2, trim='oldgold'))
    # a mask of saintly porcelain, crying ink; nobody has seen it taken off
    with place(s, onhead(s, 1.02)):
        face(s, 'b_mask', 'void', 'b_glow', w=1.0, old=.05, stern=-.5, nose=.9)
        with both(s):
            for x, l in ((.022, .10), (.031, .135), (.040, .085)):
                s.tube('head', 'void', [(x, -.0985, 1.797), (x, -.0975 + (x - .02) * .6, 1.76), (x * .96, -.088 + (x - .02) * .5, 1.797 - l)], .0036, 6, 9)
        for i in range(6):                                 # the mouth is sewn shut with gold
            x = -.020 + .008 * i
            s.tube('head', 'gold', [(x - .003, -.1070 + abs(x) * .22, 1.745), (x, -.1130 + abs(x) * .22, 1.735), (x + .003, -.1070 + abs(x) * .22, 1.724)], .0018, 5, 5)
        # the mitre: two tall blades with a fire between them
        for y, q in ((-.075, -1), (.075, 1)):
            for m, k, d in (('oldgold', 1.0, 0), ('b_robe', .86, .006)):
                s.slab('head', m, [(-.090 * k, .0), (-.108 * k, .16), (-.080 * k, .34 * k), (0, .50 * k), (.080 * k, .34 * k), (.108 * k, .16), (.090 * k, .0)], (0, y + q * d, 1.868), (1, 0, 0), (0, .12 * q, 1), .013, .004, .02)
            s.box('head', 'oldgold', (0, y * 1.27, 2.05), (.018, .012, .30), (-7 * q, 0, 0), bevel=.004)
            s.box('head', 'oldgold', (0, y * 1.27, 2.09), (.12, .012, .018), (-7 * q, 0, 0), bevel=.004)
        s.sweep('head', 'oldgold', [(0, .006, z) for z in (1.852, 1.862, 1.895, 1.905)], [(.090, .112), (.097, .119), (.097, .119), (.092, .114)], 32, up=(1, 0, 0), smooth='plate')
        flames(s, 'head', 'b_glow', [(-.04, 0, 2.02), (.04, 0, 2.02), (0, 0, 2.08)], .34, .034, 5, 3, (0, .05, 1))
        s.gem('head', 'b_glow', (0, -.122, 1.880), .013, .020, 6)
    # six more arms: two pray, four carry what is left of the choir
    with both(s):
        a, b, d = c + V((.22, -.15, .06)), c + V((.40, -.34, -.24)), c + V((.045, -.52, -.05))
        arm_(s, 'chest', 'b_flesh', a, b, d, .050, (.0, .5, -.9), .08, .9, None, 2600, 1.25, .5)
        for i, (el, ha, sd) in enumerate((((.66, .34, .56), (1.02, -.12, .74), (0, .4, 1)), ((.72, .28, .08), (1.10, -.24, -.02), (0, 1, .2)))):
            a, b, d = c + V((.20, .18, .24 - .12 * i)), c + V(el), c + V(ha)
            e = arm_(s, 'chest', 'b_flesh', a, b, d, .060, sd, (.25, .8)[i], .9, 'black', 3000, 1.15)
            hang(s, 'chest', 'b_robe', [a + V((0, .02, .02)), a.lerp(b, .55) + V((0, .02, .05)), b + V((.01, .02, .03)), b.lerp(d, .55) + V((0, .02, .01))], (1.15, 1.35)[i], 1.25, .35, (.02, .14, 0), seed=12 + i, deep=.45, back='b_violet', cols=34, rows=28, steps=90, holes=1, solid=False)
            if i:
                chains(s, 'chest', 'oldgold', [e, e + V((.01, 0, -.52))], .022, .044)
                l = e + V((.01, 0, -.68))
                s.sweep('chest', 'oldgold', [l + V((0, 0, z)) for z in (.17, .13, .09, .03, -.04, -.10, -.15)], [.012, .035, .080, .118, .118, .075, .020], 18, smooth='plate')
                s.ring('chest', 'b_glow', l + V((0, 0, -.005)), (0, 0, 1), .118, .013, 30, 7)
                flames(s, 'chest', 'b_glow', [l + V((0, 0, .06))], .28, .035, 8, 3, (0, .3, 1))
            else:
                flames(s, 'chest', 'b_glow', [e + V((0, 0, .05))], .34, .05, 7, 5, (0, .1, 1))
        a = s.j('armU.L')                                  # candles burn on the shoulders and drip
        for k in range(9):
            q = a + V((-.14 + .040 * k, .05 * math.sin(k * 2.4), .125 - .009 * k))
            l = (.20, .12, .28, .15, .09, .24, .13, .18, .08)[k]
            s.sweep('clav.L', 'bone', [q + V((0, 0, -.05)), q + V((0, 0, l * .6)), q + V((0, 0, l))], [.034, .026, .024], 10, smooth='soft', wave=lambda e, t: .14 * math.sin(e * 3 + t * 5))
            s.horn('clav.L', 'b_glow', [q + V((0, 0, l)), q + V((.006, 0, l + .03)), q + V((0, .01, l + .075))], .013, .001, 7, 7)
    rnd = random.Random(3)
    spots = []                                             # the choir still sings under the cloth
    for k in range(17):
        a = math.radians(-75 + 150 * ((k * .618) % 1))
        z = -.16 - .050 * k
        r = .27 + .42 * (-z)
        spots.append(('skirtF', at(p + V((math.sin(a) * r, -math.cos(a) * r * .95, z)), rnd.uniform(.80, 1.15), (rnd.uniform(-25, -5), rnd.uniform(-20, 20), math.degrees(a)), (0, -.02, 1.78))))
    repeat(s, lambda t: wail(t, 'b_flesh'), spots)
    o = o + V((0, .10, .20))
    sunburst(s, 'halo', 'black', o, .74, 1.45, 28, .042, .012, 'oldgold', broken=(4, 5, 15, 16))
    s.ring('halo', 'oldgold', o, (0, 1, 0), .72, .034, 72, 9, .7, x=(1, 0, 0))
    s.ring('halo', 'b_glow', o + V((0, -.01, 0)), (0, 1, 0), .64, .009, 64, 6, x=(1, 0, 0))
    for k in range(12):
        a = TAU * k / 12
        e = V((math.sin(a), 0, math.cos(a)))
        s.gem('halo', 'oldgold', o + e * .72, .040, .10, 6, e, low=.05)
    with hold(s) as b:                                     # a crozier that closes like a claw
        s.sweep(b, 'black', [(0, 0, -1.10), (0, 0, 0), (0, 0, 1.10)], [.016, .023, .024], 12, smooth='soft')
        for z in (-.8, -.35, .3, .7, 1.02):
            s.ring(b, 'oldgold', (0, 0, z), (0, 0, 1), .030, .011, 18, 7)
        hook = [V((-.20 + math.cos(t) * r, 0, 1.38 + math.sin(t) * r)) for t, r in ((math.radians(-20 + 24 * k), .235 * (1 - .042 * k)) for k in range(17))]
        s.horn(b, 'oldgold', [(0, 0, 1.06), (.02, 0, 1.20)] + hook, .032, .006, 10, 50, ridges=.10)
        for k in range(1, 12, 2):
            q = hook[k]
            e = (q - V((-.20, 0, 1.38))).normalized()
            s.horn(b, 'black', [q, q + e * .06, q + e * .12 + V((-e.z, 0, e.x)) * .04], .015, .001, 7, 6)
        s.gem(b, 'b_glow', (-.20, 0, 1.38), .052, .085, 8)
        s.horn(b, 'black', [(0, 0, -1.08), (0, 0, -1.24), (0, 0, -1.40)], .024, .001, 8, 6)


# ---------------------------------------------------------------- 10 the champion nobody came to free
@titan('bron', 9.4, 'spine 6 0 0; chest 6 0 0; head -14 0 0;', stand=dict(hip=(0, 0, -.07), body='pelvis 5 0 7; spine 7 0 5; chest 8 0 6; neck -6 0 0; head -14 0 -12;', feet=((.33, -.20, 16), (-.35, .18, -32)), R=((-.72, -.38, .92), (-.10, -.08, 1), 0), L=((.70, -.34, .70), (.3, -1, -.3), 0)), leg=1.02, torso=1.12, shoulder=1.80, arm=1.28, chest=1.52, waist=1.20, limb=1.42, fore=1.34, thigh=1.45, hand=1.45, head=1.04, foot=1.7, stance=1.65, hunch=.15, held=1.55, pad=1.15)
def bron(s):
    c, h, p = s.j('chest'), s.j('head'), s.j('pelvis')
    drop(s, 'held.R')
    paint('r_skin', '#1c0d09', '#6a4334', '#b98a70', 'skin', 7, .25)
    paint('r_crest', '#0c0202', '#4d0c0a', '#9c3a2a', 'cloth', 36, .3)
    s.body.update(veins=.0035, bulk=1.06, gaunt=0)
    rnd = random.Random(10)
    for k in range(17):                                    # spears of the last hundred challengers
        q = c + V((rnd.uniform(-.34, .34), .20, rnd.uniform(-.06, .36)))
        d = V((rnd.uniform(-.65, .65), 1, rnd.uniform(.15, 1.1))).normalized()
        l = rnd.uniform(.75, 1.7)
        s.tube('chest', 'wood', [q - d * .08, q + d * l], .021, 9)
        if k % 2:
            for i in range(3):
                e = d.orthogonal().normalized()
                e = Quaternion(d, TAU * i / 3) @ e
                s.horn('chest', 'wood', [q + d * (l - .02) + e * .010, q + d * (l + .05) + e * .014, q + d * (l + .08 + .04 * i) + e * .02], .012, .001, 5, 4)
        else:
            s.ring('chest', 'iron', q + d * l * .97, d, .022, .009, 12, 7)
            s.sweep('chest', 'r_crest', [q + d * l * .90, q + d * l * .90 + V((.02, .06, -.16)), q + d * l * .90 + V((-.02, .08, -.36))], [(.05, .006), (.07, .005), (.03, .003)], 8, smooth='soft')
    for q, n in ((-1, '.R'), (1, '.L')):                    # broken shackles, chains as thick as an arm
        a, b = s.j('armL' + n), s.j('hand' + n)
        s.sweep('armL' + n, 'iron', [a.lerp(b, t) for t in (.74, .76, .92, .94)], [.115, .135, .125, .108], 28, smooth='plate')
        for k in range(6):
            e = TAU * k / 6
            x = (b - a).normalized().orthogonal().normalized()
            x = Quaternion((b - a).normalized(), e) @ x
            s.horn('armL' + n, 'iron', [a.lerp(b, .84) + x * .12, a.lerp(b, .84) + x * .20], .026, .002, 8, 4)
        chains(s, 'armL' + n, 'iron', [a.lerp(b, .84) + V((q * .14, .0, 0)), a.lerp(b, .9) + V((q * .20, .04, -.30)), a.lerp(b, .9) + V((q * .17, .06, -.86 if q > 0 else -.52))], .055, .104)
    chains(s, 'chest', 'iron', [c + V((-.50, -.06, .34)), c + V((-.14, -.40, .14)), c + V((.36, -.30, -.08)), c + V((.44, .04, -.18))], .056, .108)
    chains(s, 'chest', 'iron', [c + V((.50, -.06, .30)), c + V((.16, -.40, .04)), c + V((-.34, -.30, -.14)), c + V((-.42, .06, -.20))], .056, .108)
    # iron collar and a cage bolted over the helm
    s.sweep('chest', 'iron', [s.j('neck') + V((0, 0, z)) for z in (.07, .06, -.05, -.07)], [.165, .190, .215, .200], 32, smooth='plate')
    for k in range(9):
        a = TAU * k / 9
        o = V((math.cos(a), math.sin(a), 0))
        s.tube('chest', 'bronze', [s.j('neck') + o * .205 + V((0, 0, -.02)), s.j('neck') + o * .235 + V((0, 0, -.02))], .020, 8)
        s.tube('head', 'iron', [h + o * .175 + V((0, 0, -.05)), h + o * .205 + V((0, 0, .16)), h + o * .15 + V((0, 0, .32)), h + V((0, 0, .40))], .014, 9, 18)
        l = 1.35 if k % 2 else .8
        s.horn('head', 'iron', [h + o * .20 + V((0, 0, .18)), h + o * (.20 + .11 * l) + V((0, 0, .22)), h + o * (.20 + .15 * l) + V((0, 0, .22 + .12 * l))], .026, .001, 9, 9)
    for z, r in ((.06, .198), (.24, .186)):
        s.ring('head', 'iron', h + V((0, 0, z)), (0, 0, 1), r, .014, 40, 8, 1.4)
    skirt_(s, 'r_crest', p.z * .92, 2.0, .25, .21, p.z + .04, 'black', seed=3, deep=.65, slits=11, holes=5, cols=72, rows=26, steps=90)
    with place(s, Matrix.Translation(p + V((0, -.265, .02))) @ Euler((math.radians(-10), 0, 0)).to_matrix().to_4x4() @ Matrix.Scale(1.25, 4) @ Matrix.Translation((0, .10, -1.84))):
        beast(s, 'bronze', 'r_glow', 'oldgold', bone='pelvis', gape=12, faces=4200, ears=False)
    with both(s):
        for k in range(4):
            a = s.j('armU.L')
            s.horn('clav.L', 'iron', [a + V((.02, -.12 + .08 * k, .15)), a + V((.12, -.16 + .11 * k, .32)), a + V((.13, -.20 + .13 * k, .56 - .05 * abs(k - 1.5)))], .044, .002, 11, 13, ridges=.08)
    with hold(s) as b:                                     # the axe that hung over the arena gate
        s.sweep(b, 'darkleather', [(0, 0, -.62), (0, 0, .5), (0, 0, 1.28)], [.026, .031, .034], 12, smooth='soft')
        for k in range(12):
            s.ring(b, 'iron', (0, 0, -.52 + .13 * k), (.2, 0, 1), .034, .010, 16, 6)
        for q in (-1, 1):
            out = [(.03, .13), (.16, .22), (.30, .40), (.42, .52), (.50, .30), (.535, .02), (.50, -.28), (.40, -.52), (.27, -.36), (.15, -.18), (.03, -.13)]
            f = 1.0 if q > 0 else .82
            s.slab(b, 'iron', [(x * f, z * f) for x, z in out], (0, 0, 1.02), (q, 0, 0), (0, 0, 1), .034, .001, .055, 'steel')
            for y in (-1, 1):
                s.ring(b, 'r_plate', (q * .235 * f, y * .032, 1.02), (0, 1, 0), .085, .012, 30, 7)
                s.gem(b, 'r_glow', (q * .235 * f, y * .034, 1.02), .036, .040, 8)
        s.box(b, 'r_plate', (0, 0, 1.02), (.12, .115, .34), bevel=.030)
        s.horn(b, 'iron', [(0, 0, 1.24), (0, 0, 1.46), (0, 0, 1.72)], .044, .001, 10, 9)
        s.horn(b, 'iron', [(0, 0, -.60), (0, 0, -.74), (0, 0, -.90)], .036, .001, 9, 6)


# ---------------------------------------------------------------- 11 the sword that kept its ghost
@titan('hakuren', 7.4, 'spine 8 0 0; chest 8 0 0; head -12 0 0;', stand=dict(hip=(0, 0, -.12), body='pelvis 6 0 16; spine 8 0 6; chest 9 0 8; neck -7 0 -8; head -12 0 -20;', feet=((.30, -.28, 20), (-.34, .26, -52)), R=((-.58, -.30, .92), (-.86, -.34, -.16), 90), L=((.40, -.34, .92), (.4, -.8, -.4), 0)), leg=1.26, torso=1.08, shoulder=1.55, arm=1.36, chest=1.22, waist=1.06, limb=1.12, hand=1.45, head=1.16, foot=1.4, stance=1.3, hunch=.13, held=1.95, cape=1.1, pad=1.05)
def hakuren(s):
    c, h, p = s.j('chest'), s.j('head'), s.j('pelvis')
    drop(s, 'head', 'held.R')
    paint('h_white', '#1a1518', '#6f646a', '#c9bfc2', 'cloth', 10, .3)
    paint('h_pink', '#10030a', '#4a1226', '#a4506e', 'cloth', 10, .35)
    paint('h_hakama', '#030206', '#100c1b', '#372c50', 'cloth', 10, .35)
    paint('h_mask', '#2b0507', '#7a1a1c', '#d8705a', 'metal', 7, .7, orn=0, rough=.32)
    paint('h_hair', '#4b454c', '#b8b0b6', '#f6f2f4', 'fur', 30, .2)
    paint('h_lac', '#070304', '#1d0a0d', '#6d3036', 'metal', 9, .8, orn=.15, rough=.30)
    paint('h_glow', '#ff3c7c', '#ff86b4', '#ffffff', glow=True)
    paint('bone', '#2b2218', '#a5967b', '#ece3cd', 'bone', 14, .5)
    s.body.update(gaunt=.3, claws='black')
    s.capes[0].update(mat='h_pink', back='h_white', long=1.42, deep=.6, top=None, holes=6)
    with place(s, onhead(s, 1.12)):
        oni(s, 'h_mask', 'void', 'h_glow', 'bone', horns='h_lac')
    mane(s, 'h_hair', 1.45, 9, 30, .19, 1.12)
    with both(s):
        with place(s, onhead(s, 1.12)):                    # the horns of the helm, taller than the head
            s.horn('head', 'oldgold', [(.045, -.075, 1.93), (.14, -.12, 2.02), (.19, -.11, 2.20), (.14, -.05, 2.42)], .024, .001, 12, 26, ridges=.06)
        a = s.j('armU.L')                                  # laced shoulder boards, one row torn away
        for r in range(6):
            for k in range(8):
                if r == 5 and k in (1, 4, 5):
                    continue
                y = -.235 + .067 * k
                s.stamp = 'lame'
                leaf(s, 'clav.L' if r < 1 else 'armU.L', 'h_lac', 'oldgold', [a + V((.075 + .034 * r, y, .175 - .108 * r)), a + V((.118 + .034 * r, y, .115 - .108 * r)), a + V((.138 + .034 * r, y, .035 - .108 * r))], (0, 1, 0), (1, 0, .4), .036, 'tongue', 5, thick=.008)
            s.stamp = None
            s.tube('armU.L' if r else 'clav.L', 'h_pink', [a + V((.112 + .034 * r, -.27, .128 - .108 * r)), a + V((.122 + .034 * r, 0, .132 - .108 * r)), a + V((.112 + .034 * r, .26, .128 - .108 * r))], .0125, 7, 10)
        hang(s, 'armL.L', 'h_white', [s.j('armL.L') + V((.07, -.07, -.03)), s.j('armL.L') + V((.12, .01, -.03)), s.j('armL.L') + V((.07, .10, -.03))], .95, 1.7, .6, (.02, .10, 0), seed=14, deep=.65, back='h_pink', cols=26, rows=24, steps=80, solid=False)
    for k in range(9):                                     # the swords of those who came before stand in the back like a fan
        u = (k - 4) / 4
        a = math.radians(74 * u)
        d = V((math.sin(a), .44, math.cos(a))).normalized()
        impale(s, 'chest', 'steel', 'oldgold', 'h_pink', c + V((math.sin(a) * .16, .20, .14)), d, 1.45 - .42 * abs(u) - (.18 if k % 2 else 0), .030, 90 - 74 * u)
    skirt_(s, 'h_hakama', p.z * 1.04, 2.5, .21, .18, p.z + .03, 'h_pink', seed=9, deep=.40, slits=8, holes=2, cols=88, rows=30, steps=100, flare=.7)
    # a rope that once bound a god, paper wards still hanging from it
    rope = [p + V((math.cos(TAU * k / 40) * .27, math.sin(TAU * k / 40) * .235, .03 + .03 * math.sin(TAU * k / 40 * 2))) for k in range(41)]
    for q in range(3):
        s.tube('pelvis', 'h_white', [v + V((math.cos(k * 1.1 + q * 2.09) * .022, math.cos(k * 1.1 + q * 2.09) * .010, math.sin(k * 1.1 + q * 2.09) * .022)) for k, v in enumerate(rope)], .024, 7, 90)
    for k in range(4):
        a = math.radians(-78 + 52 * k)
        o = p + V((math.sin(a) * .29, -math.cos(a) * .26, 0))
        x = V((math.cos(a), math.sin(a), 0))
        for i in range(4):
            q = o + x * .035 * (-1) ** i + V((0, 0, -.06 - .085 * i))
            s.slab('skirtF' if o.y < 0 else 'skirtB', 'h_white', [(-.024, .045), (.024, .045), (.027, -.045), (-.021, -.045)], q, x, (0, 0, 1), .004, .001, .002)
    with hold(s, 'R', roll=-90) as b:                      # a blade too long to be drawn by anyone else
        grip(s, b, 'h_pink', 'oldgold', -.24, .16, .014)
        s.ring(b, 'oldgold', (0, 0, .17), (0, 0, 1), .040, .014, 24, 8, .5)
        for k in range(6):
            e = TAU * k / 6
            s.ball(b, 'oldgold', (math.cos(e) * .044, math.sin(e) * .044, .17), .012, 8, 5)
        n = 26
        prof = [(k / n, (.024 if k < n - 2 else (.016 if k == n - 2 else .008)) if k < n else .0005, -.26 * (k / n) ** 2) for k in range(n + 1)]
        s.blade(b, 'steel', (0, 0, .18), (0, 0, 1.75), (1, 0, 0), prof, .008, 'steel')
        for y in (-1, 1):
            s.tube(b, 'h_glow', [(-.26 * (k / 14) ** 2 + .006, y * .0055, .20 + 1.57 * k / 14) for k in range(13)], .0030, 5, 30)
        s.tube(b, 'h_pink', [(0, 0, -.24), (.06, .02, -.34), (.02, .04, -.52), (.09, .05, -.70)], .008, 6, 14)


# ---------------------------------------------------------------- 12 the lord whose fire went inward
@titan('ignis', 10.2, 'spine 8 0 0; chest 9 0 0; head -20 0 0;', stand=dict(hip=(0, 0, -.06), body='pelvis 5 0 5; spine 7 0 4; chest 8 0 5; neck -14 0 0; head -26 0 -2; wing.* 0 6 14;', feet=((.29, -.20, 16), (-.31, .18, -30)), R=((-.70, -.28, .98), (-.80, -.32, -.36), 80), L=((.68, -.42, 1.10), (.5, -.9, .1), 0)), leg=1.10, torso=1.10, shoulder=1.64, arm=1.30, chest=1.46, waist=1.12, limb=1.42, thigh=1.35, hand=1.6, head=1.12, foot=1.6, stance=1.5, hunch=.17, held=1.42, wing=1.55, pad=1.08)
def ignis(s):
    c, h, p = s.j('chest'), s.j('head'), s.j('pelvis')
    drop(s, 'head', 'held.R', 'wing.L', 'wing.R', 'wing2.L', 'wing2.R', 'clav.L', 'clav.R')
    paint('g_glow', '#ff2400', '#ff6a0c', '#ffb648', glow=True)
    paint('g_flesh', '#070303', '#1d0f0d', '#4e2c24', 'stone', 9, .5, ember=('#ff3a00', '#ffd070'), crack=3.4, much=.62, vein=.034, rough=.65)
    paint('g_plate', '#040304', '#141012', '#4c3f3e', 'metal', 11, .9, ember=('#ff3a00', '#ffc060'), crack=4.4, much=.34, vein=.014)
    paint('g_horn', '#030202', '#17110f', '#594238', 'bone', 14, .7)
    paint('g_bone', '#050303', '#201613', '#6a4a3c', 'bone', 10, .5, ember=('#ff3a00', '#ffd070'), crack=8, much=.50, vein=.020)
    paint('g_ash', '#030202', '#100c0d', '#3a3032', 'cloth', 11, .3)
    paint('g_wing', '#050202', '#1f0c09', '#5a2417', 'leather', 8, .3, ember=('#ff3000', '#ff9a30'), crack=3.0, much=.36, vein=.014)
    s.body.update(claws='g_horn', bulk=1.05, gaunt=.1, veins=.005)
    unlit(s, 'chest', 'spine', 'pelvis', 'skirtF')
    with place(s, onhead(s, 1.12)):
        skull(s, 'g_bone', 'g_glow', gape=17, fangs=True, brow=2.0, w=1.05)
        with both(s):
            s.horn('head', 'g_horn', [(.062, .0, 1.900), (.17, .05, 1.96), (.30, .03, 2.08), (.36, -.09, 2.27), (.29, -.21, 2.44), (.17, -.25, 2.52)], .046, .001, 14, 40, ridges=.17)
            s.horn('head', 'g_horn', [(.076, .01, 1.830), (.15, .05, 1.82), (.20, -.02, 1.73), (.17, -.14, 1.67), (.13, -.20, 1.70)], .027, .001, 12, 24, ridges=.14)
            s.horn('head', 'g_horn', [(.030, -.02, 1.935), (.070, .03, 2.05), (.085, .12, 2.15)], .024, .001, 10, 16, ridges=.14)
        flames(s, 'head', 'g_glow', [(0, .02, 1.93), (-.05, .03, 1.92), (.05, .03, 1.92), (0, .09, 1.90)], .27, .036, 5, 4, (0, .75, 1))
        s.gem('head', 'g_glow', (0, -.045, 1.735), .024, .035, 8)
    s.capes.append(dict(mat='g_ash', back=None, deep=.75, seed=4, long=1.45, holes=8, flare=.8))
    with both(s):
        a = s.j('armU.L')
        plate(s, 'clav.L', 'g_plate', 'g_horn', a + V((.02, 0, .08)), .29, 22, 4)
        for k in range(5):
            s.horn('clav.L', 'g_horn', [a + V((-.10 + .055 * k, -.02, .24)), a + V((-.04 + .085 * k, .06, .48 - .02 * k)), a + V((.08 + .10 * k, .02, .78 - .08 * abs(k - 1.5)))], .056 - .004 * k, .002, 12, 16, ridges=.14)
        flames(s, 'clav.L', 'g_glow', [a + V((-.05, .06, .22)), a + V((.08, .08, .20))], .42, .045, 9, 4, (.1, .4, 1))
        root = c + V((.16, .20, .24))
        el, wr = root + V((.52, .28, .62)), root + V((1.02, .22, 1.18))
        bat(s, 'wing.L', 'g_wing', 'g_bone', root, el, wr, [wr + V(q) for q in ((.42, .10, .74), (1.02, .20, .02), (.92, .28, -.86), (.46, .34, -1.42), (-.08, .36, -1.66))], .062, .42, 5, 'g_horn', .07)
    q = spline([p + V(v) for v in ((0, .16, .02), (0, .52, -.32), (.18, .98, -.68), (.52, 1.30, -.80), (.92, 1.24, -.70), (1.14, .98, -.52))], 30)
    k_ = Clay(.013, .04)
    k_.path(q, [.115 - .0032 * i for i in range(30)])
    for i in range(0, 28, 2):
        k_.ball(q[i], .125 - .0034 * i, k=.02)
    k_.wrinkle(.006, 9, seed=3, ridge=True)
    k_.put(s, 'pelvis', 'g_flesh', 4200)
    for i in range(0, 28, 2):
        s.horn('pelvis', 'g_horn', [q[i] + V((0, 0, .06)), q[i] + V((0, .05, .20)), q[i] + V((0, .13, .34 - .008 * i))], .042 - .0008 * i, .001, 9, 8)
    s.blade('pelvis', 'g_horn', q[-1], q[-1] + V((.24, -.34, .20)), (0, 0, 1), [(0, .03), (.35, .10), (1, .002)], .020, 'g_glow')
    skirt_(s, 'g_ash', p.z * .98, 1.9, .24, .20, p.z + .03, seed=5, deep=.75, slits=12, holes=6, cols=70, rows=28, steps=90)
    flames(s, 'chest', 'g_glow', [c + V((x, .10, .40)) for x in (-.24, -.12, .0, .12, .24)], .50, .050, 21, 4, (0, .45, 1))
    paint('g_blade', '#040304', '#191313', '#5a4a48', 'metal', 11, .9, ember=('#ff2a00', '#ffb040'), crack=4.0, much=.78, vein=.030, orn=0, heat=2.4)
    with hold(s) as b:                                     # a sword that was never quenched
        grip(s, b, 'darkleather', 'g_horn', -.34, .14, .024)
        s.gem(b, 'g_glow', (0, 0, -.40), .042, .060, 8)
        for q in (-1, 1):
            s.horn(b, 'g_horn', [(q * .02, 0, .18), (q * .16, 0, .17), (q * .30, 0, .26), (q * .34, 0, .44)], .042, .001, 12, 18, ridges=.12)
            s.horn(b, 'g_horn', [(q * .02, 0, .22), (q * .10, 0, .30), (q * .13, 0, .48)], .030, .001, 10, 12, ridges=.10)
        rnd = random.Random(12)
        n = 34
        wave = lambda z, q: (.150 + .026 * math.sin(z * 11 + q) * (z / 2.1) ** .5 - (.035 if (z * 5 + q) % 1.7 < .22 else 0)) * (1 - .62 * max(0, (z - 1.45) / .75) ** 1.6)
        zs = [.24 + 1.80 * k / n for k in range(n + 1)]
        out = [(-wave(z, 0), z) for z in zs] + [(.02, 2.30)] + [(wave(z, 2.1), z) for z in zs[::-1]]
        s.slab(b, 'g_blade', out, (0, 0, 0), (1, 0, 0), (0, 0, 1), .046, .001, .060, 'g_blade')
        for y in (-1, 1):                                  # the fuller is a crack that still runs with fire
            s.tube(b, 'g_glow', [(.020 * math.sin(z * 9), y * .0235, z) for z in zs[1:27:2]], .010, 6, 36)
        flames(s, b, 'g_glow', [(x, 0, .5 + .22 * k) for k in range(7) for x in (-.13, .13)], .20, .020, 6, 2, (0, .55, .7))


# ---------------------------------------------------------------- 13 the forest that died standing
@titan('stag_lord', 8.8, 'neck 4 0 0;', top=2.42, fresh=True, clips='stag', stand=dict(body='chest -3 0 -4; neck 8 0 -10; head -8 0 -14; legF.L -46 0 0; legF2.L 84 0 0; hoofF.L 26 0 0; legB.R 6 0 0; tail 10 0 6;'))
def stag_lord(s):
    s.joints = dict(STAG)
    s.k = dict(head=1)
    paint('d_hide', '#05070a', '#1b2229', '#56646c', 'fur', 15, .4)
    paint('d_mane', '#0b0f14', '#39464f', '#93a4aa', 'fur', 24, .3)
    paint('d_horn', '#17130f', '#5e5244', '#b9aa8e', 'bone', 10, .8)
    paint('d_moss', '#050807', '#1c2a24', '#51695a', 'cloth', 22, .2)
    paint('bone', '#2b2218', '#a09279', '#ebe2cb', 'bone', 14, .5)
    paint('d_glow', '#38c8ff', '#8ff0ff', '#ffffff', glow=True)
    h, rnd = s.j('head'), random.Random(13)
    ends = {'pelvis': ((0, .62, 1.34), (0, .16, 1.32)), 'chest': ((0, .06, 1.32), (0, -.46, 1.42)), 'neck': ((0, -.50, 1.46), tuple(h))}
    for q in ('.L', '.R'):
        for a, b in (('legF', 'legF2'), ('legF2', 'hoofF'), ('legB', 'legB2'), ('legB2', 'hoofB')):
            ends[a + q] = tuple(s.j(b + q))
        for a in ('hoofF', 'hoofB'):
            ends[a + q] = tuple(s.j(a + q) + V((0, -.03, -.14)))
    # a starved body, the chest torn open around a light
    k = Clay(.0145, .055)
    k.path([(0, .74, 1.36), (0, .60, 1.40), (0, .36, 1.36), (0, .10, 1.33), (0, -.18, 1.36), (0, -.42, 1.44)], [.09, .175, .155, .165, .215, .200], flat=((1, 0, 0), .86))
    k.ball((0, -.16, 1.27), (.185, .30, .26)).ball((0, .52, 1.32), (.185, .21, .20)).ball((0, -.46, 1.42), (.145, .15, .20))
    k.path([(0, -.40, 1.46), (0, -.54, 1.64), (0, -.66, 1.86), (0, -.74, 2.05)], [.175, .135, .105, .088], flat=((1, 0, 0), .84))
    for i in range(17):                                    # the spine stands out
        t = i / 16
        q = V((0, .70, 1.50)).lerp(V((0, -.36, 1.63)), t) + V((0, 0, -.05 * math.sin(t * math.pi)))
        k.ball(q, (.020, .026, .042), k=.02)
    for i in range(8):                                     # ribs under the hide
        y = .16 - .072 * i
        k.both('path', [(.02, y, 1.545), (.150, y - .01, 1.46), (.188, y - .03, 1.30), (.130, y - .06, 1.10), (.03, y - .08, 1.05)], .0145, k=.012, seg=11)
    k.ball((0, -.14, 1.20), (.135, .27, .20), cut=True, k=.02)
    k.both('ball', (.17, -.10, 1.24), (.075, .175, .085), cut=True, k=.012)
    k.ball((0, .28, 1.13), (.16, .20, .12), cut=True, k=.05)
    for q in (-1, 1):
        n = '.L' if q > 0 else '.R'
        for f, g, o, x in (('legF', 'legF2', 'hoofF', 0), ('legB', 'legB2', 'hoofB', 1)):
            a, b, d = s.j(f + n), s.j(g + n), s.j(o + n)
            k.cap(a + V((-q * .03, 0, .14)), a.lerp(b, .55), .100 + .035 * x, .060, mid=.105 + .03 * x, k=.04)
            k.cap(a.lerp(b, .3), b, .070, .046, k=.03).ball(b, .054, k=.03)
            k.cap(b, d + V((0, 0, .04)), .043, .030, k=.02)
            k.cap(b + V((0, .032, -.03)), d + V((0, .030, .06)), .018, .014, k=.012)
            k.ball(d + V((0, 0, .035)), (.042, .048, .040), k=.02)
    k.wrinkle(.007, 11, (1, 1, .6), 4, 3).wrinkle(.006, 6, seed=8, ridge=True)
    k.put(s, skin(s, *ends, sharp=7, tail=ends), 'd_hide', 17000, True)
    with both(s):
        for o in ('hoofF.L', 'hoofB.L'):
            d = s.j(o)
            for x in (-.022, .022):
                s.sweep(o, 'd_horn', [d + V((x * .7, .0, .02)), d + V((x, -.02, -.07)), d + V((x * 1.35, -.05, -.158))], [(.024, .040), (.031, .058), (.036, .076)], 14, up=(1, 0, 0), smooth='plate')
        for i in range(7):                                 # bare ribs across the wound
            y = .10 - .070 * i
            s.horn('chest', 'bone', [(.05, y, 1.50), (.195, y - .01, 1.42), (.225, y - .03, 1.25), (.13, y - .06, 1.06), (.05, y - .07, 1.02)], .019, .007, 10, 20)
    s.ball('chest', 'd_glow', (0, -.12, 1.25), .072, 18, 12)
    flames(s, 'chest', 'd_glow', [(0, -.12, 1.22), (0, -.02, 1.20), (0, -.22, 1.22)], .34, .042, 3, 5, (0, .3, 1))
    # the head is only bone; the jaw hangs by a thread of moss
    stagskull(s, 'bone', 'd_glow', m=Matrix.Translation(h + V((0, -.03, .06))) @ Matrix.Rotation(math.radians(38), 4, 'X') @ Matrix.Scale(2.05, 4), faces=8000)
    j = Clay(.009, .02)
    j.both('path', [(.085, -.80, 1.98), (.075, -.90, 1.86), (.035, -1.05, 1.67), (.012, -1.13, 1.57)], [.020, .024, .018, .014], seg=11)
    j.put(s, 'jaw', 'bone', 1500, True)
    with both(s):
        beam = spline([h + V(q) for q in ((.07, .0, .20), (.30, .18, .46), (.74, .24, .70), (1.12, .12, 1.10), (1.16, -.10, 1.62), (.92, -.22, 1.98))], 30)
        s.horn('head', 'd_horn', beam, .074, .004, 14, 52, ridges=.12)
        s.horn('head', 'd_horn', [h + V((.035, -.02, .06)), h + V((.052, -.01, .13)), beam[0], beam[1]], .078, .066, 12, 10)      # rooted in the skull
        for i, d in ((4, (.02, -.50, .26)), (6, (.10, .42, .36)), (9, (.10, -.52, .34)), (11, (.56, -.12, .10)), (13, (.10, .40, .42)), (15, (.18, -.46, .30)), (17, (.62, .02, .26)), (19, (-.26, -.30, .50)), (21, (.52, -.12, .36)), (23, (-.36, .06, .42)), (25, (.42, -.10, .38)), (27, (-.32, -.10, .34))):
            q = beam[i]
            e = q + V(d)
            s.horn('head', 'd_horn', [q, q.lerp(e, .5) + V((0, .03, -.07)), e], .040, .002, 10, 15, ridges=.10)
            m = q.lerp(e, .55) + V((0, .02, -.05))
            for r in (-1, 1):
                s.horn('head', 'd_horn', [m, m + V((d[1] * .25 * r, d[0] * .25 * r, .11)), m + V((d[1] * .36 * r, d[0] * .3 * r, .25))], .018, .001, 7, 9)
            if i % 2:
                l = rnd.uniform(.22, .62)
                s.tube('head', 'darkleather', [m, m + V((0, 0, -l))], .005, 5)
                s.sweep('head', 'd_horn', [m + V((0, 0, -l + z)) for z in (.01, -.02, -.03)], [.008, .034, .036], 8, smooth=False)
                s.gem('head', 'd_glow', m + V((0, 0, -l - .075)), .028, .060, 8)
                s.sweep('head', 'd_horn', [m + V((0, 0, -l + z)) for z in (-.125, -.135, -.155)], [.036, .032, .006], 8, smooth=False)
        hang(s, 'pelvis', 'd_moss', [(.03, .74, 1.56), (.06, .50, 1.585), (.06, .26, 1.545)], 1.05, 1.7, .5, (.24, .02, 0), (.1, .3, 0), 4, .85, 36, 30, None, 7, 90, slits=11)
        hang(s, 'chest', 'd_moss', [(.06, .18, 1.55), (.08, -.10, 1.60), (.07, -.36, 1.68)], .85, 1.6, .4, (.26, .06, 0), (.1, .3, 0), 6, .85, 34, 26, None, 7, 90, slits=11)
        hang(s, 'neck', 'd_moss', [(.05, -.40, 1.74), (.04, -.56, 1.98), (.03, -.66, 2.12)], .75, 1.5, .4, (.22, .06, 0), (.1, .3, 0), 8, .85, 26, 22, None, 5, 80, slits=9)
    roots = []
    for i in range(170):
        t = rnd.random()
        a = rnd.uniform(-2.6, 2.6)
        q = V((0, -.42, 1.52)).lerp(V((0, -.74, 2.06)), t)
        o = V((math.sin(a), math.cos(a) * .9, .1))
        r = lerp(.150, .085, t)
        l = rnd.uniform(.22, .52) * (1.25 - .5 * t)
        roots.append([q + o * r * .8, q + o * (r + .05) + V((0, .01, -.03)), q + o * (r + .07) + V((0, .02, -l * .6)), q + o * (r + .04) + V((rnd.uniform(-.04, .04), .02, -l))])
    strands(s, lambda v: ('chest', 'neck', max(0, min(1, (v.z - 1.36) / .30))), 'd_mane', roots, .026, 4, 8, 3, 10)
    tail = [[(rnd.uniform(-.03, .03), .74, 1.46), (rnd.uniform(-.06, .06), .86, 1.44), (rnd.uniform(-.10, .10), .95, 1.20), (rnd.uniform(-.14, .14), .96, rnd.uniform(.55, .85))] for _ in range(34)]
    strands(s, 'tail', 'd_mane', [[V(q) for q in r] for r in tail], .024, 4, 9, 5, 8)
    for i in range(22):                                    # what grew on it while it stood
        t = rnd.random()
        q = V((rnd.uniform(-.06, .06), .66 - 1.0 * t, 1.55 + .07 * t))
        l = rnd.uniform(.06, .14)
        s.sweep('pelvis' if q.y > .1 else 'chest', 'bone', [q, q + V((0, .01, l))], [.009, .007], 7, smooth='soft')
        s.sweep('pelvis' if q.y > .1 else 'chest', 'd_glow' if i % 4 == 0 else 'd_moss', [q + V((0, .01, l - .012)), q + V((0, .01, l + .008)), q + V((0, .01, l + .035))], [.045, .036, .006], 11, smooth='soft')


# ---------------------------------------------------------------- 14 the saint the crystal grew around
@titan('prism_lord', 8.8, top=2.35, fresh=True, clips='prism', stand=dict(body='core 5 0 0; ringA 0 0 14;', float=.02))
def prism_lord(s):
    s.joints = dict(PRISM)
    s.k = dict(head=1)
    c = V((0, 0, 1.55))
    rnd = random.Random(14)
    paint('p_a', '#140a28', '#4a2c86', '#cdb2ff', 'stone', 4, 1, rough=.12, ember=('#9a3cff', '#f0ccff'), crack=4.5, much=.42, vein=.016)
    paint('p_b', '#0a1230', '#2c4a92', '#b4d2ff', 'stone', 4, 1, rough=.12, ember=('#4a6cff', '#dfe8ff'), crack=4.5, much=.36, vein=.014)
    paint('p_c', '#1f0a22', '#7c3478', '#ffc6f2', 'stone', 4, 1, rough=.12, ember=('#ff4ac0', '#ffe0f6'), crack=4.5, much=.36, vein=.014)
    paint('p_skin', '#1a1618', '#6d6268', '#c6b9bc', 'skin', 8, .3, ember=('#9a3cff', '#f6dcff'), crack=5.5, much=.52, vein=.022)
    paint('p_bone', '#231d18', '#8f836f', '#e6dcc4', 'bone', 14, .5)
    paint('p_robe', '#050308', '#1d1430', '#54407c', 'cloth', 9, .3)
    paint('p_glow', '#8a4cff', '#d0a0ff', '#ffffff', glow=True)
    # someone is still inside: arms spread as if nailed to the light
    throat = c + V((0, -.24, .40))
    m = Matrix.Translation(throat) @ Euler((math.radians(10), 0, 0)).to_matrix().to_4x4()
    bust(s, 'core', 'p_skin', m, 1.42, 8000)
    with place(s, Matrix.Translation(throat + V((0, -.05, .26))) @ Euler((math.radians(24), math.radians(-9), math.radians(6))).to_matrix().to_4x4() @ Matrix.Scale(1.62, 4) @ Matrix.Translation((0, 0, -1.80))):
        face(s, 'p_skin', 'void', None, old=.8, stern=.4, closed=True, bone='core', neck=False, faces=8000)
        hair(s, 'p_robe', .62, 4, 14, .10, 'core')
        for k in range(15):
            u = (k - 7) / 7
            a = math.radians(105 * u)
            spire(s, 'core', ('p_a', 'p_c', 'p_b')[k % 3], (math.sin(a) * .085, .02, 1.85 + math.cos(a) * .085), (math.sin(a), .10, math.cos(a)), (.52 - .20 * abs(u)) * (1 if k % 2 == 0 else .55), .026 if k % 2 == 0 else .018, k + 50)
    with both(s):
        a, b, d = throat + V((.30, .02, -.02)), throat + V((.78, .02, .18)), throat + V((1.16, -.16, .56))
        e = arm_(s, 'core', 'p_skin', a, b, d, .076, (0, .8, .6), .45, .85, None, 3600, 1.2)
        spire(s, 'core', 'p_a', d + V((-.02, .10, -.02)), (-.3, -1, .1), .46, .034, 77)
        hang(s, 'core', 'p_robe', [a + V((.02, .03, .02)), a.lerp(b, .5) + V((0, .04, .06)), b + V((0, .04, .04)), b.lerp(d, .5) + V((0, .04, .02))], 1.5, 1.3, .4, (.04, .12, 0), seed=5, deep=.75, back='p_a' if False else None, cols=40, rows=30, steps=90, holes=6, solid=False)
        for k in range(8):                                 # crystal breaks out of shoulders and arms
            q = a.lerp(b, k / 7)
            spire(s, 'core', ('p_a', 'p_b', 'p_c')[k % 3], q + V((0, .03, .02)), (.2 - .1 * k, .35, 1), .50 - .045 * k + .1 * (k % 2), .050 - .003 * k, k + 90)
    hang(s, 'core', 'p_robe', [throat + V(q) for q in ((-.19, -.06, -.78), (-.10, -.16, -.82), (0, -.19, -.84), (.10, -.16, -.82), (.19, -.06, -.78))], 1.0, 1.5, .5, (0, -.04, 0), seed=7, deep=.7, cols=40, rows=26, steps=90, holes=4, solid=False)
    # the reef behind and below
    for k in range(52):
        a = k * 2.39996
        t = k / 51
        d = V((math.cos(a) * (1.05 - .45 * t), abs(math.sin(a)) * .55 + .18, -.35 + 1.65 * t)).normalized()
        l = rnd.uniform(.85, 1.25) * (.75 + .85 * t) * (1 if k % 3 else 1.25)
        spire(s, 'core', ('p_a', 'p_b', 'p_c', 'p_a')[k % 4], c + V((d.x * .16, .16, d.z * .20 - .05)), d, l, rnd.uniform(.070, .135), k)
    for k in range(22):                                    # roots of crystal instead of legs
        a = k * 2.39996
        r = math.sqrt(k / 22) * .30
        l = rnd.uniform(.55, 1.0) * (1.35 - r * 2.2)
        spire(s, 'core', ('p_b', 'p_a', 'p_c')[k % 3], c + V((math.cos(a) * r, .06 + math.sin(a) * r * .8, -.30)), (math.cos(a) * .22, math.sin(a) * .16, -1), l, rnd.uniform(.06, .11), k + 130)
    for i in range(6):                                     # the shards are blades now
        q = s.j('shard%d' % i)
        d = V((q.x, q.y, 0)).normalized()
        mt = ('p_a', 'p_b', 'p_c')[i % 3]
        o = q + d * .55
        spire(s, 'shard%d' % i, mt, o + V((0, 0, -.10)), (0, 0, 1), .85, .125, i + 160)
        spire(s, 'shard%d' % i, mt, o + V((0, 0, .10)), (0, 0, -1), 1.35, .125, i + 170)
        s.ring('shard%d' % i, 'oldgold', o, (0, 0, 1), .150, .018, 24, 8)
    for bone, r, ax, n, sz in (('ringC', 1.32, (-.16, .10, 1), 24, .36), ('ringB', 1.50, (.0, 1, -.10), 26, .34)):
        ax = V(ax).normalized()
        mid = c + (V((0, .40, .42)) if bone == 'ringB' else V((0, 0, -.62)))
        x = ax.orthogonal().normalized()
        y = ax.cross(x)
        s.ring(bone, 'oldgold', mid, ax, r, .022, 96, 8, .8, arc=(20, 320), x=x)
        for k in range(n):
            a = TAU * k / n
            if k % 8 in (4, 5):
                continue
            o = x * math.cos(a) + y * math.sin(a)
            spire(s, bone, 'p_b' if k % 2 else 'p_c', mid + o * (r - .04), o, sz * (1 if k % 2 else .6), .040, k + 190, 5)


# ---------------------------------------------------------------- 15 the mountain that would not cool
@titan('tyrant_lord', 10.6, '', clips='brute', fresh=True, stand=dict(hip=(0, 0, -.03), body='pelvis 4 0 5; spine 5 0 3; chest 6 0 4; head -6 0 -10;', feet=((.34, -.16, 14), (-.34, .16, -24)), R=((-.82, -.42, .56), (-.2, -1, -.2), 0), L=((.84, -.38, .60), (.2, -1, -.1), 0)))
def tyrant_lord(s):
    s.joints = dict(HULK)
    s.k = dict(head=1.0)
    paint('l_rock', '#050404', '#1d1918', '#5a504c', 'stone', 5, .7, ember=('#ff2400', '#ffa03a'), crack=2.6, much=.62, vein=.034, heat=2.2)
    paint('l_basalt', '#040404', '#171516', '#4d4847', 'stone', 7, .9, ember=('#ff3200', '#ffb040'), crack=5, much=.30, vein=.014)
    paint('l_glow', '#ff2000', '#ff6208', '#ffa83c', glow=True)
    rnd = random.Random(15)
    P, C, H = s.j('pelvis'), s.j('chest'), s.j('head')
    k = Clay(.0165, .07)                                   # a torso like a landslide
    k.ball((0, .06, 1.46), (.47, .33, .33)).ball((0, .20, 1.62), (.36, .26, .24)).ball((0, .03, 1.12), (.35, .27, .27)).ball((0, .05, .92), (.31, .25, .17))
    k.both('ball', (.21, -.21, 1.46), (.215, .14, .17), rot=(0, 0, 12), k=.03)
    k.both('ball', (.34, .02, 1.72), (.20, .20, .17), k=.05)
    for i in range(3):
        k.both('ball', (.095, -.235 + .012 * i, 1.24 - .125 * i), (.100, .060, .066), k=.022)
    k.ball((0, -.28, 1.35), (.105, .13, .115), cut=True, k=.035)
    k.wrinkle(.030, 3.6, seed=2, ridge=True, octaves=5).wrinkle(.010, 12, seed=5, ridge=True, octaves=3)
    k.put(s, skin(s, 'pelvis', 'spine', 'chest', sharp=6), 'l_rock', 13000)
    s.ball('chest', 'l_glow', (0, -.20, 1.35), .10, 18, 12)
    flames(s, 'chest', 'l_glow', [(0, -.24, 1.32), (-.04, -.25, 1.30), (.04, -.25, 1.30)], .26, .035, 4, 3, (0, -.2, 1))
    # the head is all jaw
    k = Clay(.0105, .035)
    k.path([(0, -.10, 1.72), (0, -.26, 1.86), (0, -.40, 1.88)], [.20, .175, .150])
    k.both('path', [(.015, -.545, 1.885), (.085, -.545, 1.915), (.160, -.440, 1.945)], [.036, .046, .036], k=.03, seg=8)
    k.ball((0, -.50, 1.80), (.115, .090, .075)).both('ball', (.115, -.44, 1.80), (.070, .080, .060))
    k.both('ball', (.078, -.560, 1.838), (.046, .055, .026), rot=(0, 18, -14), cut=True, k=.014)
    k.both('ball', (.022, -.600, 1.795), (.013, .03, .018), cut=True, k=.008)
    k.wrinkle(.016, 8, seed=4, ridge=True, octaves=4)
    k.put(s, 'head', 'l_basalt', 6500)
    k = Clay(.0105, .035)
    k.both('path', [(.170, -.24, 1.76), (.185, -.36, 1.64), (.120, -.54, 1.585), (0, -.615, 1.575)], [.060, .075, .066, .072], seg=12)
    k.ball((0, -.42, 1.59), (.13, .16, .055))
    k.wrinkle(.016, 8, seed=9, ridge=True, octaves=4)
    k.put(s, 'head', 'l_rock', 4000)
    s.ball('head', 'l_glow', (0, -.42, 1.70), .115, 16, 10, (1.05, 1.25, .60))
    for i in range(-4, 5):
        a = i * .30
        x, y = math.sin(a) * .135, -.44 - math.cos(a) * .145
        s.horn('head', 'l_basalt', [(x, y, 1.625), (x, y - .012, 1.70), (x * .96, y, 1.755 + .035 * (abs(i) == 3))], .025, .003, 6, 5, power=1.4)
        s.horn('head', 'l_basalt', [(x * .92, y + .02, 1.785), (x * .92, y + .010, 1.735), (x * .9, y + .02, 1.695 - .03 * (abs(i) == 2))], .021, .003, 6, 5, power=1.4)
    for x, l in ((-.05, .20), (.03, .34), (.075, .16)):     # it drools fire
        s.horn('head', 'l_glow', [(x, -.60, 1.63), (x, -.655, 1.56), (x, -.660, 1.56 - l)], .017, .008, 8, 9)
    with both(s):
        s.ball('head', 'l_glow', (.078, -.525, 1.838), .021, 12, 8, (1.4, .7, .7))
        a, b, d, g = s.j('armU.L'), s.j('armL.L'), s.j('hand.L'), s.j('held.L')
        k = Clay(.0165, .06)
        k.ball(a + V((.02, .0, .05)), (.275, .265, .25)).cap(a, b, .20, .165, mid=.215).ball(b, .185)
        k.cap(b, d + V((0, 0, .02)), .185, .215, mid=.265)
        k.wrinkle(.030, 4.0, seed=6, ridge=True, octaves=5).wrinkle(.010, 12, seed=2, ridge=True, octaves=3)
        k.put(s, skin(s, 'clav.L', 'armU.L', 'armL.L', 'hand.L', sharp=8), 'l_rock', 8500)
        k = Clay(.0125, .035)                              # a fist like a boulder
        k.box(g + V((.02, -.01, .10)), (.27, .36, .26), round_=.07)
        for i in range(4):
            y = -.150 + .098 * i
            k.path([g + V((.10, y, .10)), g + V((.155, y, -.01)), g + V((.085, y, -.105)), g + V((-.045, y, -.085)), g + V((-.080, y, .0))], [.056, .060, .056, .050, .044], k=.016, seg=9)
        k.path([g + V((-.06, -.17, .14)), g + V((-.13, -.21, .02)), g + V((-.06, -.215, -.08))], [.058, .056, .046], k=.02, seg=7)
        k.wrinkle(.014, 9, seed=3, ridge=True, octaves=4)
        k.put(s, 'hand.L', 'l_rock', 5000)
        a, b, d = s.j('thigh.L'), s.j('shin.L'), s.j('foot.L')
        k = Clay(.0165, .055)
        k.cap(a, b, .185, .155, mid=.205).ball(b + V((0, -.05, 0)), .150).cap(b, d + V((0, 0, .02)), .150, .165, mid=.175)
        k.ball(d + V((0, -.07, -.03)), (.185, .27, .100)).both('ball', (99, 99, 99), .001) if False else k.ball(d + V((0, -.07, -.03)), (.185, .27, .100))
        for x in (-.10, 0, .10):
            k.ball(d + V((x, -.30, -.055)), (.055, .075, .060), k=.02)
        k.wrinkle(.024, 4.5, seed=8, ridge=True, octaves=5)
        k.put(s, skin(s, 'pelvis', 'thigh.L', 'shin.L', 'foot.L', sharp=8), 'l_rock', 6500)
        # basalt organ pipes out of shoulder and forearm
        a, b, d = s.j('armU.L'), s.j('armL.L'), s.j('hand.L')
        for i in range(16):
            e = i * 2.39996
            r = .20 * math.sqrt(i / 16)
            q = a + V((-.02 + math.cos(e) * r, .06 + math.sin(e) * r, .18))
            t = V((.20 + math.cos(e) * r * 1.2, .16 + math.sin(e) * r, 1)).normalized()
            l = rnd.uniform(.28, .62) * (1.15 - r * 2)
            s.sweep('clav.L', 'l_basalt', [q - t * .08, q + t * l], [.068, .064], 6, up=(1, 0, 0), smooth=False)
        for i in range(9):
            q = b.lerp(d, .10 + .085 * i) + V((.16, .08 * math.sin(i * 2), 0))
            s.sweep('armL.L', 'l_basalt', [q, q + V((.55, .18 * math.sin(i * 3), .55)).normalized() * rnd.uniform(.16, .30)], [.050, .044], 6, up=(0, 1, 0), smooth=False)
    for i in range(34):                                    # a mountain range along the back
        t = (i % 12) / 11
        x = rnd.uniform(-.30, .30) * (1 - .3 * t)
        q = V((x, .26 + .08 * math.sin(t * 3) + rnd.uniform(-.04, .04), lerp(1.74, 1.10, t)))
        e = V((x * 1.0, .75, .95 - .75 * t)).normalized()
        l = rnd.uniform(.26, .66) * (1.1 - .5 * t)
        s.sweep('chest' if t < .65 else 'spine', 'l_basalt', [q - e * .10, q + e * l], [.072, .066], 6, up=(1, 0, 0), smooth=False)
    for i in range(13):                                    # a crown of the same stone
        u = (i - 6) / 6
        a = math.radians(88 * u)
        l = (.66 - .26 * abs(u)) * (1 if i % 2 == 0 else .62)
        q = V((math.sin(a) * .165, -.24, 1.90 + .06 * math.cos(a)))
        t = V((math.sin(a) * .75, .28, 1)).normalized()
        s.sweep('head', 'l_basalt', [q - t * .06, q + t * l], [.043, .036], 6, up=(1, 0, 0), smooth=False)
    for x, y, z, l in ((.17, .34, 1.78, .5), (-.20, .32, 1.76, .42), (.0, .40, 1.66, .58)):
        flames(s, 'chest', 'l_glow', [(x, y, z + .10), (x + .05, y + .02, z + .08)], l, .06, int(l * 100), 5, (0, .35, 1))


# ---------------------------------------------------------------- 16 the thing the marsh prays to
@titan('eye_lord', 9.0, top=2.40, fresh=True, clips='eye', stand=dict(body='lidU -17 0 0; lidD 13 0 0; iris 3 0 7;', float=.02))
def eye_lord(s):
    s.joints = dict(EYE)
    s.k = dict(head=1)
    c = V((0, 0, 1.75))
    rnd = random.Random(16)
    paint('o_flesh', '#050607', '#1e2a2b', '#5b7470', 'skin', 6, .5, ember=('#0aa894', '#b8fff0'), crack=3.4, much=.34, vein=.020)
    paint('o_pale', '#171416', '#6f6262', '#bfb0a8', 'skin', 9, .15)
    paint('o_white', '#3a2f2c', '#a89c8c', '#e6dfd0', 'skin', 9, .1, rough=.14, ember=('#5a0a0a', '#9a1414'), crack=5.0, much=.60, vein=.012)
    paint('o_iris', '#02201d', '#0c7a6c', '#8affea', 'skin', 9, .1, rough=.10, ember=('#00c8b0', '#d0fff6'), crack=18, much=.80, vein=.05, grainy=(1, 1, 1))
    paint('o_tooth', '#241e16', '#8d8068', '#e2d7bc', 'bone', 14, .6)
    paint('o_weed', '#030504', '#121c18', '#3a5144', 'cloth', 14, .3)
    paint('o_glow', '#00d0c0', '#5affe0', '#ffffff', glow=True)
    s.ball('iris', 'o_white', c, .50, 44, 26, smooth='soft')
    s.sweep('iris', 'o_iris', [c + V((0, y, 0)) for y in (-.375, -.428, -.462, -.478, -.470)], [.318, .262, .195, .150, .110], 44, up=(1, 0, 0), cap=(False, True), smooth='soft')
    s.ring('iris', 'o_glow', c + V((0, -.440, 0)), (0, 1, 0), .245, .008, 56, 7)
    for k in range(40):                                    # fibres of the iris
        a = TAU * k / 40
        o = V((math.cos(a), 0, math.sin(a)))
        s.tube('iris', 'o_glow' if k % 4 == 0 else 'o_iris', [c + o * .125 + V((0, -.484, 0)), c + o * .19 + V((0, -.472, 0)), c + o * .245 + V((0, -.446, 0))], .0042, 4)
    s.sweep('iris', 'void', [c + V((0, y, 0)) for y in (-.455, -.492, -.500)], [(.060, .165), (.046, .150), (.018, .090)], 26, up=(1, 0, 0), smooth='soft')
    for bone, sign in (('lidU', 1), ('lidD', -1)):         # lids of old leather
        k = Clay(.0145, .035)
        k.ball(c, .610)
        k.path([c + V((math.sin(math.radians(a)) * .575, -math.cos(math.radians(a)) * .52 * .93, sign * (.30 - .10 * abs(a) / 80))) for a in range(-80, 81, 20)], .052, k=.03)
        k.ball(c, .520, cut=True, k=.006)
        k.box(c + V((0, 0, -sign * .72)), (3, 3, 2.0), cut=True, k=.03)      # keeps only the part beyond .28
        k.box(c + V((0, .80, 0)), (3, 1.5, 3), cut=True, k=.01)
        k.wrinkle(.014, 7, (1, 1, 2.2), 3 + sign).wrinkle(.006, 20, (1, 1, 2), 9)
        k.put(s, bone, 'o_flesh', 5200)
        for i in range(-6, 7):                             # lashes are teeth
            a = math.radians(i * 12.5)
            o = c + V((math.sin(a) * .575, -math.cos(a) * .520, sign * (.285 - .10 * abs(i * 12.5) / 80)))
            l = .13 + .05 * (i % 2 == 0)
            s.horn(bone, 'o_tooth', [o, o + V((math.sin(a) * .07, -.09, sign * .03)), o + V((math.sin(a) * .13, -.12 - l * .5, sign * l * .15))], .034, .001, 9, 11)
    k = Clay(.0185, .06)                                   # a hood of flesh around it
    k.ball(c + V((0, .06, 0)), (.665, .640, .660)).ball(c + V((0, .30, .24)), (.44, .40, .42)).ball(c + V((0, .26, -.36)), (.42, .38, .36))
    for i in range(14):
        e = i * 2.39996
        d = V((math.cos(e), abs(math.sin(e)) * .8 + .1, rnd.uniform(-.8, .8))).normalized()
        k.ball(c + d * .62, rnd.uniform(.08, .16))
    k.ball(c + V((0, -.02, 0)), .585, cut=True, k=.02)
    k.box(c + V((0, -.90, 0)), (3, 1.55, 3), cut=True, k=.05)
    k.wrinkle(.030, 4, seed=3, ridge=True, octaves=5).wrinkle(.008, 16, seed=7)
    k.put(s, 'body', 'o_flesh', 14000)
    for i in range(27):                                    # it has been watching for longer than there were people
        e = i * 2.39996
        d = V((math.cos(e), abs(math.sin(e)) * .9 + .10, rnd.uniform(-.75, .95))).normalized()
        q = c + V((0, .06, 0)) + d * .66
        r = rnd.uniform(.040, .100)
        s.ball('body', 'o_white', q, r, 16, 10, smooth='soft')
        s.ball('body', 'o_iris', q + d * r * .42, r * .70, 14, 8, smooth='soft')
        s.ball('body', 'void', q + d * r * .92, r * .26, 9, 6)
        s.ring('body', 'o_flesh', q + d * r * .15, d, r * 1.06, r * .36, 18, 8)
    for i in range(15):                                    # a crown of drowned antlers
        u = (i - 7) / 7
        a = math.radians(104 * u)
        o = c + V((math.sin(a) * .58, .16, math.cos(a) * .58))
        l = (1.42 - .55 * abs(u)) * (1 if i % 2 == 0 else .68)
        e = o + V((math.sin(a) * l * .80, .14, math.cos(a) * l * .80 + .24))
        s.horn('body', 'o_tooth', [o, o.lerp(e, .5) + V((math.sin(a) * .16, .12, -.06)), e], .076, .002, 13, 26, ridges=.13)
        for t, q in ((.40, 1), (.62, -1)):
            m = o.lerp(e, t) + V((math.sin(a) * .13, .10, -.05))
            s.horn('body', 'o_tooth', [m, m + V((math.cos(a) * .15 * q, -.06, .12)), m + V((math.cos(a) * .20 * q, -.09, .34))], .030, .001, 9, 12, ridges=.08)
    with both(s):                                          # the hands of the drowned pull the lids apart
        for i, (ang, reach) in enumerate(((28, .52), (62, .62), (96, .66), (130, .58))):
            a = math.radians(ang)
            o = c + V((math.sin(a) * .60, .04, math.cos(a) * .60))
            b = c + V((math.sin(a) * (.98 + reach * .55), .10, math.cos(a) * (.90 + reach * .40) + .06))
            d = c + V((math.sin(a) * 1.16, -.66 - .10 * (i % 2), math.cos(a) * .98 - .04))
            arm_(s, 'body', 'o_pale', o, b, d, .072, (math.cos(a), 0, -math.sin(a)), .70, .95, 'o_tooth', 2800, 1.55)
    for i in range(8):
        names = ['arm%d_%d' % (i, q) for q in range(4)]
        pts = [s.j(n) for n in names]
        d = V((pts[1].x - pts[0].x, pts[1].y - pts[0].y, 0)).normalized()
        path = spline([pts[0] + V((-d.x * .16, -d.y * .16, .22))] + pts + [pts[3] + d * .16 + V((0, 0, -.26)), pts[3] + d * .34 + V((0, 0, -.22))], 20)
        w = chain(names, s.joints)
        k = Clay(.0145, .03)
        k.path(path, [lerp(.150, .014, (q / 19) ** .8) for q in range(20)])
        k.wrinkle(.012, 8, (1, 1, 1.6), i).wrinkle(.004, 26, seed=i)
        k.put(s, w, 'o_flesh', 2600)
        for q in range(2, 18):                             # suckers
            u = path[q]
            t = (path[q + 1] - path[q - 1]).normalized()
            n = (V((-d.x, -d.y, .25)) - t * V((-d.x, -d.y, .25)).dot(t)).normalized()
            r = lerp(.150, .014, (q / 19) ** .8)
            s.stamp = 'sucker'
            s.ring(w, 'o_pale', u + n * r * .95, n, r * .30, r * .13, 12, 6)
        s.stamp = None
    for q in range(5):
        a = math.radians(-64 + 32 * q)
        o = c + V((math.sin(a) * .50, .10 + .16 * math.cos(a), -.42))
        t = V((math.cos(a), math.sin(a) * .4, 0))
        hang(s, 'body', 'o_weed', [o - t * .17, o + V((0, 0, .02)), o + t * .17], rnd.uniform(1.05, 1.5), 1.5, .2, (math.sin(a) * .06, .05, 0), seed=q + 3, deep=.9, slits=8, holes=7, cols=26, rows=30, steps=80, solid=False)


# ---------------------------------------------------------------- 17 the bride of a dead moon
@titan('empress_lord', 9.8, 'spine 3 0 0; chest 2 0 0; head 12 0 0;', lift=.18, stand=dict(hip=(0, 0, .16), float=.03, body='spine 1 0 0; chest 0 0 0; neck 2 0 0; head 8 0 5; thigh.L 3 0 0; shin.L 10 0 0; thigh.R -3 0 0; shin.R 14 0 0;', R=((-.64, -.34, 1.12), (-.14, -.04, 1), 90), L=((.60, -.44, 1.24), (.6, -.6, .5), 0)), leg=1.56, torso=1.06, shoulder=1.18, arm=1.46, chest=1.04, waist=1.12, limb=.92, hand=1.5, head=1.06, held=1.95, halo=1.75, wing=1.55, cape=1.35, pad=1.1)
def empress_lord(s):
    c, h, p, o = s.j('chest'), s.j('head'), s.j('pelvis'), s.j('halo')
    drop(s, 'halo', 'head', 'held.R', 'wing.L', 'wing.R', 'wing2.L', 'wing2.R')
    paint('e_moon', '#1a1c28', '#6d7386', '#d6dbe8', 'metal', 5, .9, orn=.2)
    paint('e_disc', '#1d1e26', '#85848e', '#e6e2de', 'stone', 3.2, .6, ember=('#6c8cff', '#f0f4ff'), crack=2.2, much=.48, vein=.018)
    paint('e_gown', '#121523', '#59607e', '#bcc3da', 'cloth', 9, .4)
    paint('e_night', '#020309', '#0c1230', '#33427e', 'cloth', 9, .4)
    paint('e_skin', '#2a2836', '#928e9f', '#dcd8e0', 'skin', 8, .12, ember=('#6c8cff', '#f0f4ff'), crack=7, much=.36, vein=.014)
    paint('e_hair', '#0c0f22', '#36406e', '#8f9ccc', 'fur', 28, .2)
    paint('e_wing', '#10121f', '#4d5274', '#c0c4dc', 'fur', 12, .3)
    s.body.update(hand='e_skin', arm='e_skin', gaunt=.3)
    s.capes[0].update(long=1.95, flare=2.0, deep=.25, holes=2, trim='e_moon')
    for r in s.robes:
        r['wide'] = r['wide'] * .85
    with place(s, onhead(s, 1.02)):
        face(s, 'e_skin', 'void', None, w=.93, old=.02, stern=-.4, nose=.6, closed=True)
        with both(s):
            for x, l in ((.022, .085), (.032, .115)):
                s.tube('head', 'e_moon', [(x, -.0975, 1.797), (x, -.0965 + (x - .02) * .6, 1.76), (x * .96, -.088 + (x - .02) * .5, 1.797 - l)], .0020, 5, 8)
    mane(s, 'e_hair', 1.65, 7, 32, .20, 1.02)
    # a wedding veil gone to threads
    hang(s, lambda v: ('head', 'cape1', max(0, min(1, (h.z - v.z) / .45))), 'e_gown', [h + V(q) for q in ((-.125, -.02, .20), (-.115, .09, .25), (0, .155, .27), (.115, .09, .25), (.125, -.02, .20))], 2.5, 2.0, 1.2, (0, .20, 0), seed=5, deep=.65, cols=56, rows=46, steps=110, holes=9, slits=9)
    # the moon itself hangs behind her, broken
    m = o + V((0, .30, .10))
    k = Clay(.0235, .02)
    k.ball(m, (1.42, .26, 1.42))
    for i in range(46):
        a, r = i * 2.39996, 1.30 * math.sqrt(i / 46)
        q = rnd_ = random.Random(i).uniform(.05, .21) * (1 if i % 5 else 1.5)
        y = .20 * math.sqrt(max(0, 1 - (r / 1.42) ** 2))
        k.ball(m + V((math.cos(a) * r, -y - q * .45, math.sin(a) * r)), (q, q * .72, q), cut=True, k=.018)
    k.ball(m + V((1.25, 0, .72)), (.62, .6, .55), cut=True, k=.02).ball(m + V((1.42, 0, .10)), (.32, .6, .40), cut=True, k=.02)
    k.wrinkle(.024, 3.5, seed=4, ridge=True, octaves=5)
    k.put(s, 'halo', 'e_disc', 13000)
    for i in range(15):                                    # the missing piece never fell
        a = math.radians(4 + 4.2 * i)
        r = 1.36 + .30 * ((i * .618) % 1)
        rock(s, 'halo', 'e_disc', m + V((math.cos(a) * r, -.03 + .1 * math.sin(i), math.sin(a) * r)), .05 + .085 * ((i * .37) % 1), i, 260, (1, .6, 1), .35)
    s.ring('halo', 'e_moon', m + V((0, -.24, 0)), (0, 1, 0), 1.52, .022, 110, 8, .8, arc=(62, 385), x=(1, 0, 0))
    for i in range(24):
        a = math.radians(66 + 13.6 * i)
        e = V((math.cos(a), 0, math.sin(a)))
        s.blade('halo', 'e_moon', m + V((0, -.24, 0)) + e * 1.52, m + V((0, -.24, 0)) + e * (1.86 if i % 3 == 0 else 1.66), (-e.z, 0, e.x), [(0, .004), (.35, .026), (1, .001)], .008)
    for k in range(15):                                    # a crown like frost on a window
        u = (k - 7) / 7
        a = math.radians(80 * u)
        l = (.92 - .50 * abs(u)) * (1 if k % 2 == 0 else .55)
        q = h + V((math.sin(a) * .105, -.03, .215))
        s.blade('head', 'e_moon', q, q + V((math.sin(a) * l * .5, .03, l)), (1, 0, 0), [(0, .009), (.3, .019), (1, .001)], .007)
        if k % 4 == 3:
            star(s, 'head', 'e_glow', q + V((math.sin(a) * l * .52, .03, l + .03)), .045, 4, .28, thick=.010)
    s.ring('head', 'e_moon', h + V((0, .01, .215)), (0, -.15, 1), .112, .012, 40, 8, 1.3)
    crescent(s, 'head', 'e_moon', h + V((0, -.128, .262)), .050, .012, 'e_moon', 180)
    with both(s):
        a, b, d = s.j('armU.L'), s.j('armL.L'), s.j('hand.L')
        hang(s, skin(s, 'armU.L', 'armL.L'), 'e_night', [a + V((.03, .04, -.02)), b + V((.02, .05, 0)), d + V((0, .04, .05))], 1.55, 1.35, .6, (.03, .22, 0), seed=6, deep=.5, back='e_gown', cols=28, rows=30, solid=False, steps=80)
        r = s.j('wing.L')                                  # wings of a moth that died in winter
        for i, (x, z, l, w, y) in enumerate(((.86, .52, 1.85, .52, .16), (.92, -.38, 1.45, .44, .24))):
            f = V((x, y, z)).normalized()
            n = V((-f.z, 0, f.x)).normalized()
            hem = ragged(20 + i, .34, 15, 5)

            def fn(u, v, f=f, n=n, l=l, w=w, r=r):
                t = u ** .85
                half_ = w * (math.sin(min(1, t * 1.02) * math.pi) ** .62 * .55 + .52 * t * (1 - t) * 2 + .05 * (1 - t))
                q = r + f * l * t + n * (half_ * (1 - 2 * v) - .10 * w * t)
                return q + V((0, .05 * math.sin(v * 5 + t * 7) * t - .16 * (v - .5) ** 2, 0))
            s.sheet('wing.L', 'e_wing', fn, 26, 16, .010, smooth='soft', back='e_night', fringe=lambda u, hem=hem: (1 - hem(u)) * .8)
            for k in range(6):
                v = .06 + .16 * k
                s.horn('wing.L', 'e_moon', [fn(t, .5 + (v - .5) * min(1, .15 + t * 1.5)) + V((0, -.012, 0)) for t in (.0, .25, .5, .75, .94 - .12 * abs(v - .5))], .019 - .002 * k, .001, 7, 14)
            e = fn(.64, .46) + V((0, -.030, 0))
            for lay, (rad, mt) in enumerate(((.170, 'e_night'), (.125, 'e_moon'), (.085, 'e_glow'), (.045, 'void'))):
                s.ball('wing.L', mt, e + V((0, -.014 * lay, 0)), rad * (1.1 - .25 * i), 22, 8, (1, .10 + .05 * (.17 / rad), 1.15), smooth='soft')
    with hold(s) as b:                                     # a sceptre holding the last sliver of moonlight
        s.sweep(b, 'e_moon', [(0, 0, -1.10), (0, 0, 0), (0, 0, 1.02)], [.011, .017, .016], 10, smooth='soft')
        for z in (-.7, -.2, .35, .75, .98):
            s.ring(b, 'gold', (0, 0, z), (0, 0, 1), .021, .007, 16, 7)
        crescent(s, b, 'e_moon', (0, 0, 1.30), .30, .034, 'steel', 180)
        star(s, b, 'e_glow', (0, 0, 1.34), .110, 8, .30, thick=.05)
        for q in (-1, 1):
            chains(s, b, 'e_moon', [(q * .27, 0, 1.20), (q * .28, .01, .98), (q * .26, .02, .82)], .010, .022)
            s.gem(b, 'e_glow', (q * .26, .02, .77), .016, .038, 6)
        s.horn(b, 'e_moon', [(0, 0, -1.08), (0, 0, -1.26), (0, 0, -1.42)], .018, .001, 8, 6)


# ---------------------------------------------------------------- 18 the star that chose to be a knight
@titan('fallen_lord', 13.0, 'spine 5 0 0; chest 5 0 0; head -8 0 0;', stand=dict(hip=(0, 0, -.03), body='pelvis 3 0 5; spine 4 0 3; chest 4 0 5; neck -4 0 0; head -6 0 -9; wing.* 0 4 6;', feet=((.24, -.15, 14), (-.26, .15, -28)), R=((-.60, -.28, 1.02), (-.74, -.36, -.42), 80), L=((.58, -.36, 1.02), (.5, -.9, .0), 0)), leg=1.28, torso=1.10, shoulder=1.56, arm=1.28, chest=1.36, waist=1.08, limb=1.26, hand=1.45, head=1.04, foot=1.4, stance=1.35, hunch=.08, held=1.42, halo=1.95, wing=1.9, pad=1.05, cape=1.15)
def fallen_lord(s):
    c, h, o, p = s.j('chest'), s.j('head'), s.j('halo'), s.j('pelvis')
    drop(s, 'wing2.R', 'wingD.R', 'wingD.L', 'wing2.L', 'halo', 'held.R', 'clav.L', 'clav.R')
    unlit(s, 'chest', 'spine', 'pelvis', 'skirtF', 'head')
    pale = {'black': 'f_ivory', 'steel': 'f_ivory', 'iron': 'f_ivory', 'silver': 'f_ivory', 'gold': 'f_plate', 'oldgold': 'f_plate'}
    s.parts = [(w, pale.get(m, m), *q) for w, m, *q in s.parts]
    paint('f_ivory', '#2a2a32', '#a3a1a6', '#f4f0ec', 'metal', 11, 1, ember=('#ff8a10', '#ffd890'), crack=3.6, much=.40, vein=.014, orn=.30, metal=.30, rough=.40)
    paint('f_plate', '#241606', '#8a6524', '#f2d68c', 'metal', 11, 1)
    paint('f_night', '#010208', '#0a1130', '#364a96', 'cloth', 5, .6)
    paint('f_burnt', '#050404', '#1c1512', '#5e463a', 'bone', 9, .6, ember=('#ff7a10', '#ffe0a0'), crack=6, much=.50, vein=.020)
    paint('f_glow', '#ffb030', '#ffd880', '#ffffff', glow=True)
    paint('f_star', '#4aa8ff', '#a8e0ff', '#ffffff', glow=True)
    s.body.update(torso='mail', arm='mail', fore='mail', leg='mail', calf='mail')
    paint('mail', '#08090b', '#3a3d44', '#a9afb8', 'mail', 9, .2)
    s.capes[0].update(long=1.75, flare=1.6, deep=.45, holes=6, trim='f_plate')
    # the right wing burnt down to its bones
    r, t = s.j('wing.R'), s.j('wing2.R')
    k = Clay(.013, .03)
    k.path([r, r.lerp(t, .5) + V((0, .04, .12)), t], [.075, .062, .055]).ball(t, .080)
    k.wrinkle(.008, 12, seed=3, ridge=True)
    k.put(s, 'wing.R', 'f_burnt', 1500)
    for i in range(11):
        a = math.radians(4 + 12.5 * i)
        d = V((-math.sin(a), .10 + .02 * (i % 3), math.cos(a)))
        l = 1.88 * (.60 + .40 * math.sin(math.pi * (.22 + i / 14))) * (1 if i % 3 else .62)
        q = t + d * l
        s.horn('wing2.R', 'f_burnt', [t, t + d * l * .5 + V((-.04, .05, .07)), q], .046, .003, 11, 20, ridges=.10)
        if i % 2:
            for u in (.45, .62, .80):
                w = t + d * l * u + V((-.03, .04, .05))
                leaf(s, 'wing2.R', 'f_burnt', 'f_plate', [w, w + d * .16 + V((-.05, .03, -.04)), w + d * .30 + V((-.13, .05, -.10))], (d.z, 0, -d.x), (0, -1, 0), .030, 'feather', 5, thick=.006)
        flames(s, 'wing2.R', 'f_glow', [t + d * l * u for u in ((.55, .85) if i % 2 else (.95,))], .16, .018, i, 2, (-.1, .5, .8))
    wing(s, 'wing2.L', 'f_ivory', 'f_plate', s.j('wing2.L') + V((-.03, .02, .0)), 1, 2.10, 10, (2, 128), tip='f_ivory', wide=2.05)
    with both(s):
        a = s.j('armU.L')
        plate(s, 'clav.L', 'f_ivory', 'f_plate', a + V((.02, 0, .10)), .26, 20, 4)
        for k in range(0, 6, 2):
            leaf(s, 'clav.L', 'f_plate', 'f_ivory', [a + V((-.02, -.14 + .055 * k, .20)), a + V((.12 + .02 * k, -.17 + .08 * k, .42)), a + V((.27 + .03 * k, -.19 + .10 * k, .62 - .04 * k)), a + V((.40 + .04 * k, -.20 + .12 * k, .88 - .08 * k))], (0, 1, 0), (-1, 0, .4), .066, 'feather', 8, ridge=.3, thick=.012)
    # a star still burns where the heart was
    q = c + V((0, -.245, .15))
    star(s, 'chest', 'f_glow', q + V((0, -.075, 0)), .165, 8, .30, thick=.06)
    s.ring('chest', 'f_plate', q, (0, 1, .05), .150, .018, 44, 8)
    # crown of the fallen: long uneven rays
    for k in range(9):
        u = (k - 4) / 4
        a = math.radians(80 * u)
        l = (1.10 - .50 * abs(u)) * (1 if k % 2 == 0 else .62) * (.45 if k == 6 else 1)
        q = h + V((math.sin(a) * .115, .02, .19 + .08 * math.cos(a)))
        s.blade('head', 'f_plate', q, q + V((math.sin(a) * l * .62, .06, math.cos(a) * l)), (math.cos(a), 0, -math.sin(a)), [(0, .020), (.25, .040), (1, .001)], .012, 'f_ivory')
    skirt_(s, 'f_night', p.z * 1.02, 2.1, .23, .19, p.z + .03, seed=18, deep=.55, slits=9, holes=4, cols=80, rows=32, steps=100)
    o = o + V((0, .10, .08))
    s.ring('halo', 'f_plate', o, (0, 1, 0), .92, .040, 90, 10, .7, arc=(-60, 215), x=(1, 0, 0))
    s.ring('halo', 'f_glow', o + V((0, -.01, 0)), (0, 1, 0), .83, .010, 80, 6, arc=(-48, 205), x=(1, 0, 0))
    sunburst(s, 'halo', 'f_plate', o, .98, 2.05, 18, .088, .016, 'f_ivory', arc=(-138, 122), broken=(2, 3, 10, 15))
    rnd = random.Random(8)
    for k in range(9):                                     # pieces of it still fall
        a = math.radians(128 + 11 * k)
        r = rnd.uniform(.95, 1.45)
        d = V((math.sin(a), 0, math.cos(a)))
        s.blade('halo', 'f_plate', o + d * r, o + d * r + V((rnd.uniform(-.1, .1), 0, -rnd.uniform(.12, .30))), (1, 0, 0), [(0, .004), (.4, .030), (1, .001)], .010, 'f_glow')
    with hold(s) as b:                                     # the sword he fell with, split along its length by light
        grip(s, b, 'darkleather', 'f_plate', -.36, .13, .020)
        star(s, b, 'f_star', (0, 0, -.44), .070, 8, .34, thick=.04)
        for q in (-1, 1):
            for i, (x, z, w) in enumerate(((.34, .34, .046), (.27, .52, .038), (.20, .70, .030))):
                leaf(s, b, 'f_plate', 'f_ivory', [(q * .015, 0, .13 + .03 * i), (q * x * .45, 0, .14 + .05 * i), (q * x * .85, 0, .16 + (z - .16) * .45), (q * x, 0, z)], (0, 1, 0), (0, 0, -1), w, 'feather', 8, ridge=.35, thick=.010)
        n = 22
        for q in (-1, 1):                                  # two halves that never touch
            prof = [(q * (.016 + .010 * math.sin(k * 1.3)), .20 + 1.95 * k / n) for k in range(n)] + [(0, 2.34)] + [(q * (.112 + .012 * math.cos(k * .7)) * (1 - .55 * (k / n) ** 4), .20 + 1.95 * k / n) for k in range(n - 1, -1, -1)]
            s.slab(b, 'f_ivory', prof if q < 0 else prof[::-1], (0, 0, 0), (1, 0, 0), (0, 0, 1), .026, .001, .020, 'f_ivory')
        s.tube(b, 'f_glow', [(0, 0, .18 + 2.0 * k / 12) for k in range(13)], .015, 7, 30)
        s.box(b, 'f_plate', (0, 0, .16), (.12, .085, .11), bevel=.028)
        for y in (-1, 1):
            star(s, b, 'f_star', (0, y * .050, .16), .046, 4, .32, thick=.012)