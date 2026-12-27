"""What makes each boss a giant: its build, its bearing and the pieces that draw its outline.
The mood is withered grandeur: noble things gone to rust, rot and ash, and light only where something still burns."""
from grand import *
from bosses import star, crescent, HULK


# ---------------------------------------------------------------- 0 a statue that stood up to guard its own grave
@titan('sentinel', 8.6, 'spine 8 0 0; chest 9 0 0; head -20 0 0;', stand=dict(hip=(0, 0, -.05), body='pelvis 4 0 6; spine 7 0 4; chest 8 0 6; neck -4 0 0; head -12 0 -10;', feet=((.30, -.16, 14), (-.32, .16, -26)), R=((-.80, -.26, .98), (-.17, -.08, 1), 0), L=((.68, -.26, .60), (.2, -1, -.2), 0)), fresh=True, leg=.96, torso=1.14, shoulder=1.72, arm=1.34, chest=1.58, waist=1.34, limb=1.62, fore=1.85, thigh=1.55, hand=2.0, head=1.22, foot=1.75, stance=1.65, hunch=.18, held=1.6, right=1.15)
def sentinel(s):
    paint('s_rock', '#0f100f', '#42443f', '#8f8f84', 'stone', 6, .8, wear=.6, ember=('#0f8f7a', '#a8ffe8'), crack=3.6, much=.46, vein=.026)
    paint('s_marble', '#171817', '#5c5d57', '#aeac9f', 'stone', 5, .8, wear=.5)
    paint('s_bronze', '#14231f', '#55806d', '#d0b070', 'metal', 9, .8, wear=.7)
    paint('s_moss', '#0a0f06', '#2b381b', '#5d6c36', 'cloth', 24, .2)
    paint('s_glow', '#1a9a84', '#6fe6c8', '#eafff4', glow=True)
    s.body.update(torso='s_rock', arm='s_rock', fore='s_rock', leg='s_rock', calf='s_rock', hand='s_rock', foot='s_rock', bulk=1.34, gaunt=0, veins=.008)
    c, h, p, n = s.j('chest'), s.j('head'), s.j('pelvis'), s.j('neck')
    # the skull is raw rock; half of a serene bronze face still clings to it
    with place(s, onhead(s)):
        k = Clay(.0055, .02)
        k.ball((0, .02, 1.85), (.088, .106, .100)).ball((0, -.04, 1.76), (.066, .070, .070)).cap((0, .02, 1.6), (0, .01, 1.8), .085, .075)
        k.ball((.034, -.105, 1.812), (.024, .030, .017), cut=True, k=.008)
        k.wrinkle(.012, 12, seed=4, ridge=True, octaves=4)
        k.put(s, 'head', 's_rock', 5200)
        face(s, 's_bronze', 'void', None, w=1.07, old=0, stern=0, closed=True, neck=False, half=-1)
        s.ball('head', 'void', (.034, -.078, 1.812), .018, 10, 7)
        s.ball('head', 's_glow', (.034, -.094, 1.811), .0085, 10, 7)
    # a tower for a crown
    for i, (r, z, t) in enumerate(((.150, .262, .070), (.128, .318, .060), (.150, .374, .060))):
        s.sweep('head', 's_marble', [h + V((0, .02, z - t / 2)), h + V((0, .02, z + t / 2))], [(r, r * 1.08)] * 2, 8, up=(1, 0, 0), smooth=False)
    for k in range(8):
        a = TAU * (k + .5) / 8
        if k in (1, 6):
            continue
        s.box('head', 's_marble', h + V((math.cos(a) * .135, .02 + math.sin(a) * .145, .442)), (.075, .060, .095 - .03 * (k % 2)), (0, 0, math.degrees(a) + 90), bevel=.012)
    # an alcove in the chest where an oil light still burns
    s.ball('chest', 'void', c + V((0, -.155, .16)), .115, 12, 8, (.85, .60, 1.25))
    s.ring('chest', 's_bronze', c + V((0, -.215, .16)), (0, 1, -.12), .118, .020, 26, 8, 1.0, x=(1, 0, 0))
    for k in range(3):
        s.tube('chest', 's_bronze', [c + V(((k - 1) * .055, -.238, .05)), c + V(((k - 1) * .055, -.245, .27))], .008, 6)
    s.gem('chest', 's_glow', c + V((0, -.185, .15)), .036, .085, 8)
    flames(s, 'chest', 's_glow', [c + V((0, -.185, .17))], .12, .020, 3, 3, (0, 0, 1))
    for side, q, r in (('.L', 1, 1), ('.R', -1, 1.15)):
        a, b, d, g = s.j('armU' + side), s.j('armL' + side), s.j('hand' + side), s.j('held' + side)
        # shoulders are the capitals of fallen columns
        with place(s, Matrix.Translation(a + V((q * .02, 0, .07))) @ Matrix.Rotation(math.radians(q * 52), 4, 'Y')):
            s.sweep('clav' + side, 's_marble', [(0, 0, z * r) for z in (-.16, -.12, .12, .16, .23, .26)], [.17 * r, .205 * r, .205 * r, .265 * r, .285 * r, .255 * r], 40, smooth='plate', wave=lambda e, t: .055 * abs(math.cos(e * 10)) * (t < .55))
            s.ring('clav' + side, 's_bronze', (0, 0, .13 * r), (0, 0, 1), .218 * r, .020, 30, 8)
            for k in range(8):                              # acanthus leaves
                e = TAU * k / 8
                o = V((math.cos(e), math.sin(e), 0))
                leaf(s, 'clav' + side, 's_marble', 's_marble', [o * .20 * r + V((0, 0, .08 * r)), o * .26 * r + V((0, 0, .15 * r)), o * .31 * r + V((0, 0, .22 * r)), o * .37 * r + V((0, 0, .20 * r))], (-o.y, o.x, 0), o, .070 * r, 'petal', 6, thick=.016)
        for t, w in ((.34, .108), (.84, .082)):
            s.ring('armL' + side, 's_bronze', b.lerp(d, t), d - b, w * r * .92, .022, 26, 8)
        s.ring('shin' + side, 's_bronze', s.j('shin' + side).lerp(s.j('foot' + side), .86), (0, 0, 1), .098, .020, 26, 8)
    # what is left of a colonnade stands on the back
    for x, l, tilt in ((-.62, 1.10, -9), (-.21, 1.52, -3), (.22, .86, 3), (.63, 1.26, 10)):
        with place(s, Matrix.Translation(c + V((x, .30, .02))) @ Matrix.Rotation(math.radians(tilt), 4, 'Y') @ Matrix.Rotation(math.radians(-10), 4, 'X')):
            s.sweep('chest', 's_marble', [(0, 0, z) for z in (-.25, .0, l * .90, l)], [.090, .098, .086, .080], 32, smooth='plate', wave=lambda e, t: .07 * abs(math.cos(e * 8)))
            if l > 1.2:
                s.sweep('chest', 's_marble', [(0, 0, l + z) for z in (0, .05, .11, .15)], [.090, .13, .150, .140], 24, smooth='plate')
            else:
                rock(s, 'chest', 's_marble', (0, 0, l), .085, int(l * 10), 500, (1, 1, .7), .35)
    s.box('chest', 's_marble', c + V((-.42, .52, 1.38)), (.78, .24, .15), (0, -13, 0), bevel=.03)
    for x, l in ((-.62, .75), (.40, .62), (.70, .90)):
        chains(s, 'chest', 'iron', [c + V((x, .20, .62)), c + V((x * 1.02, .22, .62 - l))], .032, .062)
    rnd = random.Random(2)
    for r, z in ((.300, .02), (.285, .09)):                # a girdle of green bronze, the seal of the order on it
        s.sweep('pelvis', 's_bronze', [p + V((0, .0, z + q)) for q in (-.034, -.024, .024, .034)], [(r - .02, r * .84 - .02), (r, r * .84), (r, r * .84), (r - .02, r * .84 - .02)], 40, up=(1, 0, 0), cap=(False, False), smooth='plate')
    s.sweep('pelvis', 's_bronze', [p + V((0, y, .05)) for y in (-.235, -.275, -.290)], [.135, .130, .085], 8, up=(1, 0, 0), smooth='plate')
    s.gem('pelvis', 's_glow', p + V((0, -.292, .05)), .034, .060, 8)
    for k in range(9):                                     # slabs of its own tomb hang from it like tassets
        a = math.radians(-128 + 32 * k)
        o = V((math.sin(a), -math.cos(a) * .86, 0))
        if k in (4,):
            continue
        with place(s, Matrix.Translation(p + o * .315 + V((0, 0, -.02))) @ Matrix.Rotation(a, 4, 'Z') @ Matrix.Rotation(math.radians(-9), 4, 'X')):
            l = rnd.uniform(.30, .46)
            s.slab('skirtF' if o.y < 0 else 'skirtB', 's_marble', [(-.092, .0), (.092, .0), (.100, -l * .7), (.050, -l), (-.030, -l * .86), (-.098, -l * .94)], (0, 0, 0), (1, 0, 0), (0, 0, 1), .030, .006, .018)
            s.slab('skirtF' if o.y < 0 else 'skirtB', 's_bronze', [(-.050, -.05), (.050, -.05), (.050, -l * .52), (-.050, -l * .52)], (0, -.030, 0), (1, 0, 0), (0, 0, 1), .010, .002, .008)
    hang(s, 'chest', 's_moss', [c + V(q) for q in ((-.60, .16, .52), (-.25, .28, .50), (.10, .30, .52), (.62, .14, .46))], 1.35, 1.25, .1, (0, .10, 0), seed=3, deep=.75, slits=9, holes=6)
    skirt_(s, 's_moss', .98, 1.7, .27, .22, p.z + .06, seed=7, deep=.65, slits=9, holes=6, cols=64, rows=24, steps=90)
    with hold(s) as b:                                     # a column torn out of the floor
        s.sweep(b, 's_marble', [(0, 0, z) for z in (-.62, -.55, .20)], [.050, .060, .058], 14, smooth='plate')
        s.sweep(b, 's_marble', [(0, 0, z) for z in (.18, .24, .30, 1.62, 1.68)], [.09, .165, .140, .165, .15], 40, smooth='plate', wave=lambda e, t: .07 * abs(math.cos(e * 10)) * (.2 < t < .8))
        s.sweep(b, 's_marble', [(0, 0, z) for z in (1.66, 1.74, 1.86, 1.94)], [.17, .235, .275, .250], 8, smooth=False)
        for z in (.36, 1.55):
            s.ring(b, 's_bronze', (0, 0, z), (0, 0, 1), .168, .022, 26, 8)
        for k in range(8):
            e = TAU * k / 8
            o = V((math.cos(e), math.sin(e), 0))
            leaf(s, b, 's_marble', 's_marble', [o * .16 + V((0, 0, 1.52)), o * .24 + V((0, 0, 1.62)), o * .31 + V((0, 0, 1.74)), o * .38 + V((0, 0, 1.70))], (-o.y, o.x, 0), o, .070, 'petal', 6, thick=.018)


# ---------------------------------------------------------------- 1 a warlord welded into his own plate
@titan('valgar', 7.6, 'spine 9 0 0; chest 9 0 0; head -20 0 0;', stand=dict(hip=(0, 0, -.08), body='pelvis 6 0 8; spine 9 0 5; chest 10 0 6; neck -12 0 0; head -24 0 -8;', feet=((.30, -.22, 16), (-.34, .20, -34)), R=((-.62, -.26, .97), (-.86, -.30, -.285), 80), L=((.60, -.26, .74), (.2, -1, -.3), 0)), leg=.98, torso=1.10, shoulder=1.74, arm=1.18, chest=1.56, waist=1.24, limb=1.55, thigh=1.42, hand=1.6, head=1.04, foot=1.6, stance=1.6, hunch=.15, cape=1.12, pad=1.0, right=1.08)
def valgar(s):
    drop(s, 'held.R', 'clav.L', 'clav.R')
    paint('bone', '#2b2218', '#8f7f63', '#d8ccb0', 'bone', 14, .5)
    paint('v_plate', '#0c0d11', '#3a3d47', '#a6aebb', 'metal', 12, 1, wear=.5, metal=.72, rough=.40, orn=.5)
    c, p = s.j('chest'), s.j('pelvis')
    s.capes[0].update(long=1.50, flare=1.1, deep=.5, holes=6)
    al, ar = s.j('armU.L'), s.j('armU.R')
    plate(s, 'clav.R', 'v_plate', 'bronze', ar + V((-.03, 0, .07)), .30, 22, 4)
    plate(s, 'clav.L', 'v_plate', 'bronze', al + V((.03, 0, .03)), .25, 22, 3)
    # the skull of the thing that killed his father is his left shoulder
    with place(s, Matrix.Translation(al + V((.11, -.05, .20))) @ Euler((math.radians(16), math.radians(12), math.radians(38))).to_matrix().to_4x4() @ Matrix.Scale(2.05, 4) @ Matrix.Translation((0, 0, -1.83))):
        beast(s, 'bone', 'v_glow', 'bone', bone='clav.L', gape=30, faces=7000, skullish=True)
    with both(s):
        s.horn('head', 'bone', [s.j('head') + V(q) for q in ((.09, .0, .22), (.30, .03, .27), (.50, -.05, .46), (.47, -.24, .72), (.34, -.34, .84))], .078, .004, 14, 26, ridges=.14)
        s.horn('clav.R', 'bone', [ar + V(q) for q in ((-.10, .02, .20), (-.24, .02, .40), (-.24, -.08, .64), (-.14, -.16, .80))], .062, .003, 12, 18, ridges=.14) if False else None
    for y, l in ((-.14, .42), (0, .62), (.14, .48)):
        s.horn('clav.R', 'bone', [ar + V((-.06, y, .22)), ar + V((-.16, y * 1.4, .22 + l * .55)), ar + V((-.10, y * 1.8, .22 + l))], .046, .002, 11, 14, ridges=.12)
    knee = s.j('shin.L')
    mini = lambda t: skull(t, 'bone', None, jaw=False, faces=1500)
    spots = [('shin.L', at(knee + V((0, -.15, .03)), 1.15, (-8, 0, 0))), ('shin.R', at(s.j('shin.R') + V((0, -.15, .03)), 1.15, (-8, 0, 0)))]
    rnd = random.Random(8)
    for k in range(9):                                     # heads on the belt
        a = math.radians(-160 + 40 * k)
        o = V((math.sin(a), -math.cos(a), 0))
        spots.append(('skirtF' if o.y < 0 else 'skirtB', at(p + V((o.x * .27, o.y * .235, -.07 - .10 * rnd.random())), rnd.uniform(.72, .95), (rnd.uniform(-25, 10), rnd.uniform(-20, 20), math.degrees(a)))))
    repeat(s, mini, spots)
    banner_ = [V((.10, .30, 1.30)) + V((0, 0, .1)), V((.44, .50, 3.35))]
    s.tube('chest', 'iron', [banner_[0], banner_[1]], .024, 9)
    s.gem('chest', 'bronze', banner_[1] + V((.02, .01, .10)), .045, .17, 6, banner_[1] - banner_[0], low=.05)
    s.tube('chest', 'bronze', [banner_[1] + V((-.06, -.01, -.10)), banner_[1] + V((.68, .02, -.10))], .017, 8)
    hang(s, 'chest', 'v_red', [banner_[1] + V((x, .0, -.115)) for x in (-.02, .20, .42, .66)], 1.55, 1.12, .05, (.05, .16, 0), (.5, .7, 0), 4, .55, 28, 34, 'v_red', 4, 90, solid=False)
    s.tube('chest', 'iron', [(-.16, .30, 1.40), (-.44, .44, 2.62)], .026, 9)
    s.horn('chest', 'iron', [(-.44, .44, 2.60), (-.46, .44, 2.70), (-.52, .43, 2.80)], .026, .002, 6, 5)
    for q, d, l, r in (((.10, .22, .20), (.35, .9, .55), .75, 20), ((-.30, .16, .28), (-.55, .75, .70), .66, 70), ((-.05, .24, .02), (-.1, 1, .22), .70, 110)):
        impale(s, 'chest', 'steel', 'bronze', 'darkleather', c + V(q), d, l, .046, r)
    chains(s, 'chest', 'iron', [c + V((-.36, -.20, .26)), c + V((-.05, -.38, .02)), c + V((.34, -.24, .18))], .032, .062)
    skirt_(s, 'v_red', p.z * .98, 1.9, .23, .19, p.z + .03, 'black', seed=4, deep=.60, slits=9, arc=(20, 160), cols=40, rows=26, steps=90)
    cleaver(s, 'v_plate', 'steel', 'bronze', 'darkleather', 'v_glow', 2.55, .27, teeth=7)


# ---------------------------------------------------------------- 2 the seer who looked too long at the sky
@titan('seraphine', 7.2, 'spine 5 0 0; chest 4 0 0; head 4 0 0;', stand=dict(hip=(0, 0, .12), float=.03, body='spine 3 0 0; chest 2 0 0; neck -2 0 0; head 6 0 4; thigh.L 4 0 0; shin.L 14 0 0; foot.L 32 0 0; thigh.R -4 0 0; shin.R 20 0 0; foot.R 34 0 0;', R=((-.66, -.28, 1.14), (-.17, -.05, 1), 0), L=((.58, -.46, 1.30), (.55, -.6, .7), 0)), lift=.16, leg=1.42, torso=1.04, shoulder=1.16, arm=1.42, chest=1.04, waist=1.08, limb=.92, hand=1.45, head=1.04, hunch=.06, held=1.75, halo=2.35, cape=1.2, pad=1.0)
def seraphine(s):
    drop(s, 'head', 'halo', 'held.R')
    c, h, o, p = s.j('chest'), s.j('head'), s.j('halo'), s.j('pelvis')
    paint('se_robe', '#04060f', '#16204a', '#4a62a8', 'cloth', 9, .3)
    paint('se_white', '#23283a', '#7f89a4', '#d5dbe8', 'cloth', 9, .3)
    paint('se_skin', '#3a3640', '#a79fa8', '#e6e0e2', 'skin', 8, .15, ember=('#c98a1a', '#fff0b0'), crack=7, much=.40, vein=.020)
    paint('se_hair', '#2c3346', '#8d98b0', '#e8ecf4', 'fur', 30, .2)
    s.body.update(hand='se_skin', gaunt=.35)
    with place(s, onhead(s, 1.04)):
        face(s, 'se_skin', 'void', None, w=.96, old=.12, stern=0, closed=True, nose=.75)
        # her eyes are bound; gold runs out from under the cloth
        s.sweep('head', 'se_white', [(0, .006, 1.838), (0, .004, 1.812), (0, .004, 1.788)], [(.0830, .1080), (.0860, .1130), (.0820, .1090)], 32, up=(1, 0, 0), cap=(False, False), smooth='soft', wave=lambda e, t: .02 * math.sin(e * 5 + t * 9))
        with both(s):
            for x, l in ((.020, 1.0), (.036, .75)):
                s.tube('head', 'gold', [(x, -.103 + x * .3, 1.792), (x * 1.15, -.100 + x * .3, 1.758), (x * 1.0, -.090 + x * .2, 1.758 - .055 * l), (x * .9, -.078, 1.758 - .085 * l)], .0030, 6, 12)
        s.ring('head', 'gold', (0, .008, 1.872), (0, -.18, 1), .0915, .0060, 34, 8, 1.4)
    mane(s, 'se_hair', 1.05, 5, 26, .16, 1.04)
    hang(s, lambda v: ('head', 'cape1', max(0, min(1, (h.z - v.z) / .40))), 'se_white', [h + V(q) for q in ((-.115, .0, .20), (-.10, .10, .25), (0, .155, .26), (.10, .10, .25), (.115, .0, .20))], 1.9, 1.9, .9, (0, .16, 0), seed=11, deep=.45, back='se_robe', cols=48, rows=40, steps=110)
    with both(s):
        a, b, d = s.j('armU.L'), s.j('armL.L'), s.j('hand.L')
        hang(s, skin(s, 'armU.L', 'armL.L'), 'se_white', [a + V((.03, .03, -.02)), b + V((.02, .05, .0)), d + V((0, .04, .04))], 1.15, 1.3, .5, (.03, .22, 0), seed=5, deep=.6, back='se_robe', cols=26, rows=26, solid=False, steps=80)
        s.sweep('chest', 'gold', [c + V((.05, -.12, .30)), c + V((.13, -.10, .28)), c + V((.20, -.02, .30))], [.012, .018, .012], 9)
    with both(s):
        for r in range(3):                                 # shoulders of folded gold feathers
            for k in range(5):
                a = s.j('armU.L')
                y = -.13 + .065 * k
                leaf(s, 'clav.L', 'gold' if r % 2 == 0 else 'oldgold', 'silver', [a + V((-.06 + .035 * r, y, .13 - .035 * r)), a + V((.05 + .05 * r, y * 1.2, .14 - .07 * r)), a + V((.13 + .055 * r, y * 1.35, .08 - .11 * r)), a + V((.17 + .06 * r, y * 1.5, -.02 - .13 * r))], (0, 1, 0), (.4, 0, 1), .046, 'feather', 7, ridge=.25, thick=.007)
    hang(s, 'skirtF', 'se_white', [p + V((-.095, -.175, .16)), p + V((0, -.205, .16)), p + V((.095, -.175, .16))], 1.30, 1.05, .10, (0, -.05, 0), seed=21, deep=.25, back='se_robe', cols=24, rows=34, steps=80, holes=1, trim='gold')
    star(s, 'chest', 'gold', c + V((0, -.215, .10)), .130, 8, .30, thick=.030)
    star(s, 'chest', 'se_glow', c + V((0, -.235, .10)), .060, 8, .34, thick=.030)
    for z, w, l in ((.03, .150, .10), (-.05, .140, .12), (-.13, .128, .14)):
        for q in (-1, 1):
            leaf(s, 'spine', 'gold', 'silver', [c + V((q * .012, -.196, z)), c + V((q * w * .55, -.182, z + .03)), c + V((q * w, -.120, z + .07)), c + V((q * w * 1.10, -.03, z + l))], (0, 0, 1), (0, -1, 0), .024, 'feather', 7, ridge=.25, thick=.006)
    rnd = random.Random(31)
    for k in range(26):                                    # her own constellations, sewn into the robe
        a = math.radians(rnd.uniform(-160, 160))
        z = rnd.uniform(.25, .92)
        r = .225 + .20 * (1 - z)
        q = V((math.sin(a) * r, -math.cos(a) * r * .92, p.z * z))
        with place(s, Matrix.Translation(q) @ Matrix.Rotation(a, 4, 'Z')):
            star(s, 'skirtF' if q.y < 0 else 'skirtB', 'gold' if k % 3 else 'se_glow', (0, -.012, 0), .034 if k % 3 else .022, 4 if k % 2 else 8, .28, thick=.012)
    # a crown of needles, the light of a star caught between them
    for k in range(15):
        a = math.radians(-91 + 13 * k)
        l = (.62 if k % 2 == 0 else .36) * (1 - .35 * abs(k - 7) / 7)
        d = V((math.sin(a), .12, math.cos(a)))
        q = h + V((0, .06, .175)) + V((math.sin(a) * .125, 0, math.cos(a) * .125))
        s.blade('head', 'gold', q, q + d * l, (d.z, 0, -d.x), [(0, .010), (.25, .017), (1, .001)], .007)
    # the astrolabe broke and still turns
    o = o + V((0, .10, .04))
    for r, w, t, arc in ((1.02, .034, (.10, 1, .16), (-40, 232)), (.82, .020, (-.35, 1, .1), (10, 300)), (1.28, .020, (.30, 1, -.22), (60, 268)), (.62, .012, (.5, 1, .5), (0, 360))):
        s.ring('halo', 'oldgold', o, t, r, w, 72, 8, .8, arc=arc, x=(1, 0, 0))
    for k in range(36):
        a = math.radians(-38 + 7.6 * k)
        q = o + V((math.cos(a) * 1.02, -.02, math.sin(a) * 1.02))
        s.box('halo', 'oldgold', q, (.012, .020, .13 if k % 4 == 0 else .07), (0, 90 - math.degrees(a), 0), bevel=0)
    for k in range(11):                                    # star shards that never finished falling
        a = math.radians(-112 + 22.4 * k)
        d = V((math.sin(a), .10, math.cos(a)))
        s.blade('halo', 'silver', o + d * .42, o + d * (1.72 if k % 2 == 0 else 1.40), (d.z, 0, -d.x), [(0, .003), (.70, .044), (.78, .018), (1, .001)], .012, 'se_glow')
    for k, (a, r) in enumerate(((20, .82), (115, 1.02), (170, 1.28), (225, .82), (75, 1.28), (310, 1.02))):
        q = o + V((math.cos(math.radians(a)) * r, .0, math.sin(math.radians(a)) * r))
        s.ball('halo', ('silver', 'oldgold', 'gold')[k % 3], q, .062 + .018 * (k % 3), 18, 11)
    with hold(s) as b:                                     # a staff that ends in a caged star
        s.sweep(b, 'silver', [(0, 0, -1.05), (0, 0, -.4), (0, 0, .5), (0, 0, 1.05)], [.012, .019, .017, .021], 10, smooth='soft')
        for z in (-.7, -.2, .3, .7, 1.0):
            s.ring(b, 'gold', (0, 0, z), (0, 0, 1), .024, .008, 14, 7)
        s.horn(b, 'silver', [(0, 0, -1.03), (0, 0, -1.22), (0, 0, -1.36)], .020, .001, 8, 6)
        for k in range(6):
            e = TAU * k / 6
            f = V((math.cos(e), math.sin(e), 0))
            s.horn(b, 'gold', [f * .02 + V((0, 0, 1.04)), f * .17 + V((0, 0, 1.18)), f * .19 + V((0, 0, 1.40)), f * .05 + V((0, 0, 1.66))], .015, .002, 8, 16)
        star(s, b, 'se_glow', (0, 0, 1.34), .15, 8, .30, thick=.05)
        s.ring(b, 'gold', (0, 0, 1.33), (.3, 0, 1), .22, .008, 40, 7)


# ---------------------------------------------------------------- 3 lord of oblivion
@titan('morgas', 8.6, 'spine 12 0 0; chest 14 0 0; head -26 0 0;', stand=dict(hip=(0, 0, -.02), float=.02, body='pelvis 4 0 0; spine 10 0 0; chest 12 0 0; neck -8 0 0; head -14 0 -6;', feet=((.18, -.10, 12), (-.18, .10, -20)), R=((-.62, -.36, 1.02), (-.10, -.02, 1), 0), L=((.62, -.42, .96), (.4, -1, .2), 0)), leg=1.18, torso=1.12, shoulder=1.55, arm=1.40, chest=1.36, waist=1.08, limb=1.25, hand=1.65, head=1.28, foot=1.2, stance=1.2, hunch=.22, held=1.72, cape=1.30, halo=1.7, pad=1.25)
def morgas(s):
    drop(s, 'head', 'held.R', 'halo')
    paint('m_robe', '#010304', '#0b1b1e', '#2c5553', 'cloth', 10, .3)
    paint('m_bone', '#231f17', '#8a8069', '#ddd4ba', 'bone', 14, .6)
    c, h, p = s.j('chest'), s.j('head'), s.j('pelvis')
    s.body.update(gaunt=1, claws='m_bone', torso='m_bone')
    s.capes[0].update(long=1.55, flare=1.2, deep=.6, holes=7)
    with place(s, onhead(s, 1.10)):
        skull(s, 'm_bone', 'm_glow', gape=14, fangs=True, brow=1.4)
        s.sweep('neck', 'm_bone', [(0, .02, 1.58), (0, .012, 1.76)], [.034, .030], 10, smooth='soft', wave=lambda e, t: .16 * math.sin(t * 40))
    with both(s):
        # a second pair of arms, nothing on them but skin, holding out the lamps of the forgotten
        a, b, d = c + V((.16, .16, .26)), c + V((.62, .40, .62)), c + V((1.12, -.10, .44))
        e = arm_(s, 'chest', 'm_bone', a, b, d, .078, (0, 1, .2), .75, 1.0, 'm_bone', 3600, 1.15)
        hang(s, 'chest', 'm_robe', [a, a.lerp(b, .5) + V((0, .02, .04)), b + V((0, .02, .03)), b.lerp(d, .5), d + V((-.05, 0, .02))], 1.75, 1.15, .2, (.0, .16, 0), seed=6, deep=.75, slits=8, holes=7, back='black', cols=44, rows=34)
        l = e + V((.02, -.02, -.62))
        chains(s, 'chest', 'oldgold', [e + V((0, 0, -.02)), l + V((0, 0, .24))], .024, .046)
        s.sweep('chest', 'oldgold', [l + V((0, 0, z)) for z in (.27, .22, .19, .165)], [.02, .055, .118, .125], 8, smooth=False)
        s.sweep('chest', 'oldgold', [l + V((0, 0, z)) for z in (-.165, -.19, -.23)], [.125, .118, .04], 8, smooth=False)
        for k in range(8):
            t = TAU * k / 8 + .39
            s.tube('chest', 'oldgold', [l + V((math.cos(t) * .108, math.sin(t) * .108, -.17)), l + V((math.cos(t) * .118, math.sin(t) * .118, 0)), l + V((math.cos(t) * .108, math.sin(t) * .108, .17))], .009, 6, 8)
        flames(s, 'chest', 'm_glow', [l + V((0, 0, -.12))], .27, .058, 5, 4, (0, 0, 1))
        for k in range(3):
            s.horn('clav.L', 'm_bone', [s.j('armU.L') + V((.02, -.10 + .10 * k, .12)), s.j('armU.L') + V((.14, -.13 + .13 * k, .36)), s.j('armU.L') + V((.12, -.16 + .16 * k, .66 - .1 * (k != 1)))], .046, .002, 11, 14, ridges=.10)
        for k in range(6):                                 # the rib cage has opened like a door
            z = .24 - .072 * k
            s.horn('chest', 'm_bone', [c + V((.10, -.10, z + .03)), c + V((.27, -.22, z)), c + V((.27, -.38, z - .05)), c + V((.13 + .02 * (k % 2), -.44, z - .09))], .021, .004, 10, 16, flat=.7)
    # a crown of thorns and drowned kings
    s.ring('head', 'oldgold', h + V((0, .01, .255)), (0, -.16, 1), .148, .022, 40, 9, 1.5)
    for k in range(13):
        a = math.radians(-102 + 17 * k)
        l = (.98 if k % 2 == 0 else .58) * (1 - .32 * abs(k - 6) / 6)
        o = h + V((math.sin(a) * .15, .02 - .02 * math.cos(a), .27))
        s.horn('head', 'oldgold', [o, o + V((math.sin(a) * l * .50, .06, l * .22)), o + V((math.sin(a) * l * .66, .02, l * .62)), o + V((math.sin(a) * l * .48, -.04, l * 1.0))], .034, .002, 10, 20, ridges=.10)
        if k % 3 == 1:
            m = o + V((math.sin(a) * l * .55, .05, l * .35))
            s.horn('head', 'oldgold', [m, m + V((math.sin(a) * .10, 0, .02)), m + V((math.sin(a) * .16, 0, .10))], .016, .001, 7, 6)
    s.gem('head', 'm_glow', h + V((0, -.155, .275)), .028, .055, 6)
    s.gem('chest', 'm_glow', c + V((0, -.17, .08)), .072, .13, 8)
    flames(s, 'chest', 'm_glow', [c + V((0, -.17, .10))], .26, .05, 9, 5, (0, -.1, 1))
    chains(s, 'chest', 'oldgold', [c + V((-.30, -.16, .30)), c + V((0, -.32, -.16)), c + V((.30, -.16, .30))], .030, .060)
    sickle(s, 'black', 'steel', 'oldgold', 'm_bone', 'm_glow', 2.1, -1.0, 1.42)


# ---------------------------------------------------------------- 4 the huntress who wears what she killed
@titan('neria', 6.8, 'spine 12 0 0; chest 10 0 0; head -20 0 0;', stand=dict(hip=(0, 0, -.10), body='pelvis 8 0 -18; spine 9 0 -8; chest 8 0 -8; neck -8 0 14; head -10 0 26;', feet=((.30, -.26, 34), (-.30, .28, -48)), L=((.62, -.44, 1.10), (.80, -.55, -.12), 0), R=((-.46, -.18, .86), (-.2, -1, -.2), 0)), leg=1.38, torso=1.04, shoulder=1.32, arm=1.40, chest=1.10, waist=.98, limb=1.0, hand=1.45, head=1.08, foot=1.35, hunch=.16, held=1.75, cape=1.15, pad=1.1)
def neria(s):
    c, h, p = s.j('chest'), s.j('head'), s.j('pelvis')
    drop(s, 'clav.L', 'clav.R', 'held.L')
    paint('n_feather', '#05040b', '#1e1930', '#6a5a90', 'cloth', 22, .3)
    paint('n_cloth', '#06030b', '#22143a', '#5c3d8c', 'cloth', 10, .35)
    paint('bone', '#2b2218', '#93846a', '#ded3ba', 'bone', 14, .5)
    s.body.update(gaunt=.35, claws='black')
    s.capes[0].update(long=1.45, deep=.6, flare=1.2, holes=6)
    # a stag's skull for a face, the antlers grown wild
    stagskull(s, 'bone', 'n_glow', m=Matrix.Translation(h + V((0, -.05, .205))) @ Matrix.Rotation(math.radians(46), 4, 'X') @ Matrix.Scale(1.45, 4), faces=6500)
    rnd = random.Random(4)
    with both(s):
        beam = spline([h + V(q) for q in ((.05, .0, .30), (.24, .12, .46), (.56, .10, .66), (.74, .0, 1.04), (.60, -.10, 1.44))], 20)
        s.horn('head', 'bone', beam, .046, .004, 12, 34, ridges=.10)
        for i, d in ((4, (.02, -.34, .14)), (7, (.12, -.30, .24)), (10, (.34, -.10, .14)), (12, (.10, -.24, .30)), (14, (.32, -.06, .26)), (16, (-.20, -.16, .26)), (17, (.22, .06, .22))):
            q = beam[i]
            s.horn('head', 'bone', [q, q + V(d) * .5 + V((0, 0, -.03)), q + V(d)], .028, .002, 9, 12, ridges=.08)
        a = s.j('armU.L')
        plumes(s, 'clav.L', 'n_feather', a + V((.0, .02, .10)), .13, .16, 13, .72, .052, 7, 4, .9, .8)
        for k in range(4):
            q = beam[5 + 3 * k]
            l = .16 + .10 * rnd.random()
            s.tube('head', 'darkleather', [q, q + V((.01, 0, -l))], .0045, 5)
            s.gem('head', ('bone', 'n_glow', 'bone', 'silver')[k], q + V((.01, 0, -l - .05)), .018, .055, 6)
    plumes(s, 'chest', 'n_feather', c + V((0, .02, .25)), .21, .16, 24, .66, .050, 3, 4, .85, .75)
    plumes(s, 'pelvis', 'n_feather', p + V((0, .03, .05)), .18, .15, 17, .95, .058, 5, 3, 1.2, .40, arc=(-20, 200))
    skirt_(s, 'n_cloth', p.z * .95, 1.9, .19, .16, p.z + .03, 'black', seed=8, deep=.6, slits=8, arc=(-50, 230), cols=54, rows=26, steps=90, holes=4)
    b, d = s.j('armL.R'), s.j('hand.R')                    # violet rot climbs the drawing arm
    for k in range(16):
        t = k / 15
        e = k * 2.1
        spire(s, 'armL.R', 'n_glow' if k % 5 == 0 else 'n_leather', b.lerp(d, t) + V((math.cos(e) * .03, math.sin(e) * .03, 0)), (math.cos(e), math.sin(e), .6), .11 + .07 * (k % 3), .020, k, 5)
    spots = [('skirtB' if k % 2 else 'pelvis', at(p + V((-.20 + .13 * k, -.10 - .10 * math.sin(k * 1.1), -.06)), .62, (0, 0, -40 + 25 * k))) for k in range(4)]
    repeat(s, lambda t: skull(t, 'bone', None, jaw=False, faces=1300), spots)
    warbow(s, 'bone', 'silver', 'n_glow', 'n_glow', 1.02)
    with place(s, Matrix.Translation(c + V((-.10, .24, .10))) @ Euler((math.radians(-8), math.radians(-24), 0)).to_matrix().to_4x4()):   # quiver of spears
        s.sweep('chest', 'n_leather', [(0, 0, -.42), (0, 0, .30), (0, 0, .36)], [.070, .092, .098], 14, smooth='plate')
        for k in range(7):
            e = TAU * k / 7
            f = V((math.cos(e) * .05, math.sin(e) * .05, 0))
            s.tube('chest', 'wood', [f, f * 1.6 + V((0, 0, .72))], .009, 6)
            for q in range(3):
                u = TAU * q / 3 + e
                s.slab('chest', 'n_cloth', [(0, 0), (.030, .02), (.030, .12), (0, .15)], f * 1.6 + V((0, 0, .56)), (math.cos(u), math.sin(u), 0), (0, 0, 1), .003, .001, .002)


# ---------------------------------------------------------------- 5 the king who would not leave his throne
@titan('aldric', 8.6, 'spine 13 0 0; chest 12 0 0; head -20 0 0;', stand=dict(hip=(0, 0, -.05), body='pelvis 5 0 5; spine 11 0 4; chest 12 0 4; neck -13 0 0; head -25 0 -2;', feet=((.27, -.16, 14), (-.30, .16, -28)), R=((-.56, -.44, 1.24), (-.10, -.06, -1), 90), L=((.60, -.26, .72), (.2, -1, -.3), 0)), leg=1.12, torso=1.12, shoulder=1.64, arm=1.36, chest=1.42, waist=1.14, limb=1.30, fore=1.2, thigh=1.35, hand=1.75, head=1.20, foot=1.5, stance=1.42, hunch=.21, cape=1.30, pad=1.12)
def aldric(s):
    c, h, p = s.j('chest'), s.j('head'), s.j('pelvis')
    drop(s, 'held.R', 'head')
    paint('a_cloth', '#0a0204', '#3c0b17', '#8d2f3a', 'cloth', 9, .3)
    paint('a_skin', '#2c2622', '#8b7c70', '#cdbfb0', 'skin', 8, .2, ember=('#b34a08', '#ffc861'), crack=7, much=.44, vein=.018)
    paint('a_beard', '#33302e', '#8a8681', '#dbd8d0', 'fur', 34, .2)
    s.body.update(gaunt=.3)
    s.capes[0].update(long=1.62, flare=1.35, deep=.32, holes=4, wide=1.2, trim='oldgold')
    # the back of the throne grew into him: a fan of the swords of his sworn men
    for row, (n, l0, y) in enumerate(((13, 2.05, .34), (10, 1.45, .27))):
        for k in range(n):
            u = (k - (n - 1) / 2) / ((n - 1) / 2)
            a = math.radians(74 * u)
            d = V((math.sin(a), .20 + .05 * row, math.cos(a)))
            o = c + V((math.sin(a) * .14, y, .12))
            l = l0 * (1 - .30 * abs(u)) - (.24 if k % 2 else 0)
            snapped = (row * 20 + k) in (4, 9, 26)
            l *= .60 if snapped else 1
            w = V((d.z, 0, -d.x)).normalized()
            s.blade('chest', 'steel', o, o + d * l, w, [(0, .046), (.84, .040), (1, .034 if snapped else .001)], .013)
            g = o + d * (.52 - .08 * row)
            for q in (-1, 1):
                s.horn('chest', 'oldgold', [g, g + w * q * .10 + d * .01, g + w * q * .17 + d * .07], .024, .004, 8, 7)
            s.gem('chest', 'oldgold', g, .030, .05, 6, d)
    with place(s, onhead(s, 1.02)):
        face(s, 'a_skin', 'void', 'a_glow', old=1.0, stern=1.3, scar=True)
        beard(s, 'a_beard', .42, .075)
    mane(s, 'a_beard', .85, 5, 20, .13, 1.02)
    # crown sunk into the brow
    k = s.k['head']
    s.sweep('head', 'oldgold', [h + V((0, .006, z)) for z in (.176, .190, .235, .250)], [(.104 * k, .124 * k), (.110 * k, .131 * k), (.110 * k, .131 * k), (.106 * k, .126 * k)], 36, up=(1, 0, 0), cap=(False, False), smooth='plate')
    for i in range(16):
        a = TAU * (i + .5) / 16
        o = V((math.cos(a), math.sin(a) * 1.18, 0))
        l = (.56, .26, .42, .22)[i % 4] * (1 if i not in (5, 11) else .45)
        q = h + V((0, .006, .235)) + o * .110 * k
        leaf(s, 'head', 'oldgold', 'gold', [q, q + o * .035 + V((0, 0, l * .35)), q + o * .060 + V((0, 0, l * .75)), q + o * .040 + V((0, 0, l))], (-o.y, o.x, 0), o, .030, 'petal', 7, ridge=.3, thick=.010)
        if i % 4 == 0:
            s.gem('head', 'a_glow', q + o * .012 + V((0, 0, -.02)), .015, .026, 6)
    with both(s):
        a = s.j('armU.L')
        plate(s, 'clav.L', 'a_plate', 'oldgold', a + V((.01, 0, .07)), .27, 26, 4)
        hang(s, skin(s, 'armU.L', 'armL.L'), 'a_cloth', [a + V((.10, -.10, -.02)), a + V((.17, .0, -.02)), a + V((.10, .13, -.02))], 1.05, 1.5, .5, (.05, .05, 0), seed=9, deep=.6, cols=26, rows=24, solid=False, steps=80, back='black')
    skirt_(s, 'a_cloth', p.z * 1.0, 1.9, .24, .20, p.z + .04, 'black', seed=2, deep=.55, slits=8, arc=(15, 165), cols=44, rows=28, steps=90, holes=3)
    for z, w in ((.30, .30), (.36, .24)):
        chains(s, 'chest', 'oldgold', [c + V((-w, -.18, z)), c + V((0, -.36, z - .34)), c + V((w, -.18, z))], .036, .070)
    s.ring('chest', 'oldgold', c + V((0, -.36, -.08)), (0, 1, .2), .085, .016, 24, 7)
    s.gem('chest', 'a_glow', c + V((0, -.37, -.08)), .045, .07, 8)
    with hold(s) as b:                                     # the great bell of his city on a beam
        s.sweep(b, 'wood', [(0, 0, -.90), (0, 0, .1), (0, 0, 1.19)], [.036, .040, .046], 10, smooth='soft', wave=lambda e, t: .10 * math.sin(e * 2 + t * 6))
        for z in (-.80, -.45, -.10, .25, .60):
            s.ring(b, 'oldgold', (0, 0, z), (0, 0, 1), .046, .014, 16, 7)
        s.horn(b, 'oldgold', [(0, 0, -.88), (0, 0, -1.02), (0, 0, -1.18)], .042, .002, 8, 6)
        with place(s, Matrix.Translation((.05, 0, .98)) @ Matrix.Rotation(math.radians(90), 4, 'Y')):
            prof = [(-.44, .05), (-.42, .10), (-.36, .185), (-.24, .230), (-.04, .255), (.18, .290), (.32, .350), (.42, .440), (.48, .452), (.52, .435)]
            s.sweep(b, 'a_plate', [(0, 0, z) for z, _ in prof], [r for _, r in prof], 40, smooth='plate')
            s.sweep(b, 'void', [(0, 0, .525), (0, 0, .36), (0, 0, .0)], [.395, .31, .20], 28, cap=(False, True))
            for z, r in ((-.24, .238), (-.18, .243), (.14, .288), (.20, .300), (.43, .452)):
                s.ring(b, 'oldgold', (0, 0, z), (0, 0, 1), r, .016, 44, 8)
            for k in range(6):                             # the city's saints stand around it
                a = TAU * k / 6
                o = V((math.cos(a), math.sin(a), 0))
                with place(s, Matrix.Translation(o * .262 + V((0, 0, -.03))) @ Matrix((( -o.y, -o.x, 0, 0), (o.x, -o.y, 0, 0), (0, 0, 1, 0), (0, 0, 0, 1))) @ Matrix.Scale(.72, 4) @ Matrix.Translation((0, .04, -1.80))):
                    skull(s, 'oldgold', None, jaw=False, bone=b, faces=1100)
            s.ball(b, 'a_glow', (0, 0, .46), .085, 16, 10)
            s.tube(b, 'iron', [(0, 0, .0), (0, 0, .42)], .025, 8)
        for y in (-1, 1):
            s.horn(b, 'iron', [(0, y * .04, .79), (.0, y * .20, .88), (.0, y * .24, 1.04)], .034, .012, 9, 9)


# ---------------------------------------------------------------- 6 the mummy that still commands the noon
@titan('setra', 9.0, 'chest -4 0 0; head 6 0 0;', stand=dict(hip=(0, 0, .14), float=.03, body='chest -4 0 0; head 4 0 0; thigh.L 2 0 0; shin.L 16 0 0; foot.L 34 0 0; thigh.R -5 0 0; shin.R 24 0 0; foot.R 34 0 0;', R=((-.70, -.32, 1.14), (-.15, -.05, 1), 90), L=((.62, -.40, 1.22), (.7, -.5, .6), 0)), lift=.14, wings=True, leg=1.22, torso=1.08, shoulder=1.46, arm=1.38, chest=1.24, waist=1.0, limb=1.12, fore=1.02, hand=1.55, head=1.14, foot=1.2, held=1.75, halo=2.45, wing=1.0, pad=1.2)
def setra(s):
    drop(s, 'head', 'halo', 'held.R', 'clav.L', 'clav.R')
    c, h, o, p = s.j('chest'), s.j('head'), s.j('halo'), s.j('pelvis')
    paint('t_skin', '#130b07', '#3d2a1e', '#86654a', 'skin', 8, .2, ember=('#c25a08', '#ffe08a'), crack=4.2, much=.50, vein=.030)
    paint('t_mask', '#4a2406', '#c4882a', '#ffe7a0', 'metal', 11, 1, orn=0, ember=('#c25a08', '#fff0b0'), crack=6.5, much=.40, vein=.014)
    paint('t_linen', '#2b2418', '#8f8264', '#d9ccaa', 'cloth', 12, .3)
    paint('t_gold', '#3a1c05', '#a8741f', '#ffdf8a', 'metal', 11, 1)
    paint('t_blue', '#030a1c', '#0f2f6a', '#3f78bd', 'metal', 10, .6, orn=.2)
    s.body.update(gaunt=.65, claws='t_gold', bulk=1.05)
    # the mask is cracked and there is only light behind it
    with place(s, onhead(s, 1.02)):
        face(s, 't_mask', 'void', 't_glow', w=1.05, old=0, stern=-.6, nose=.9, neck=False)
        k = Clay(.0065, .02)
        k.ball((0, .025, 1.885), (.108, .118, .088)).both('cap', (.095, .01, 1.86), (.128, -.005, 1.72), .040, .052, flat=((0, 1, 0), .8))
        k.both('cap', (.118, -.01, 1.74), (.096, -.085, 1.52), .040, .034, flat=((0, 1, 0), .55))
        k.cap((0, .10, 1.88), (0, .13, 1.62), .075, .085)
        k.ball((0, -.090, 1.79), (.070, .085, .100), cut=True, k=.006)
        k.put(s, 'head', 't_gold', 5200, True)
        for i in range(13):                                # stripes of lapis
            z = 1.945 - .032 * i
            if z > 1.80:
                w = .108 * math.sqrt(max(.05, 1 - ((z - 1.885) / .092) ** 2)) + .012
                s.ring('head', 't_blue', (0, .028, z), (0, 0, 1), w, .0070, 40, 6, .8)
            with both(s):
                if z < 1.80:
                    x = lerp(.132, .098, (1.80 - z) / .27)
                    y = lerp(-.03, -.090, (1.80 - z) / .27)
                    s.tube('head', 't_blue', [(x - .050, y - .012, z), (x - .02, y - .028, z), (x + .030, y - .006, z + .004)], .0062, 6, 9)
        s.horn('head', 't_gold', [(0, -.090, 1.915), (0, -.150, 1.945), (0, -.140, 2.000), (0, -.165, 2.040)], .017, .010, 10, 14)
        s.ball('head', 't_gold', (0, -.170, 2.045), .017, 12, 8, (1.0, 1.4, .8))
        s.horn('head', 't_blue', [(0, -.092, 1.688), (0, -.100, 1.62), (0, -.120, 1.545)], .017, .012, 10, 12, ridges=.10)
    o = o + V((0, .06, .14))
    s.ring('halo', 't_gold', o, (0, 1, 0), .98, .060, 80, 10, .6, arc=(-20, 262), x=(1, 0, 0))
    s.ring('halo', 't_gold', o, (0, 1, 0), .66, .022, 64, 8, .6, x=(1, 0, 0))
    s.ring('halo', 't_glow', o + V((0, -.01, 0)), (0, 1, 0), .84, .012, 72, 6, arc=(-10, 250), x=(1, 0, 0))
    sunburst(s, 'halo', 't_gold', o, 1.03, 1.85, 30, .060, .014, None, broken=(7, 8, 9, 17))
    sunburst(s, 'halo', 't_gold', o + V((0, .03, 0)), .68, .96, 40, .022, .008)
    with both(s):                                          # grave wrappings hang loose from the limbs
        a, b, d = s.j('armU.L'), s.j('armL.L'), s.j('hand.L')
        for u, x, y, n, r0, r1 in (('armU.L', a, b, 7, .100, .070), ('armL.L', b, d, 8, .072, .048)):
            for k in range(n):
                t = .16 + .76 * k / (n - 1)
                s.ring(u, 't_linen', x.lerp(y, t), (y - x) + V((.10 * math.sin(k * 2.1), .10 * math.cos(k * 1.7), 0)), lerp(r0, r1, t), .015, 24, 6, .55)
        hang(s, 'armL.L', 't_linen', [b + V((.05, .03, -.06)), b.lerp(d, .5) + V((.04, .05, 0)), d + V((.03, .04, .06))], 1.05, 1.3, .1, (.06, .18, 0), seed=11, deep=.85, slits=8, holes=5, cols=26, rows=26, solid=False, steps=80)
        r, t = s.j('wing.L'), s.j('wing2.L')
        k = Clay(.012, .03)
        k.path([r, r.lerp(t, .5) + V((0, .05, .14)), t], [.085, .070, .060]).ball(t, .085)
        k.put(s, 'wing.L', 't_gold', 1500)
        wing(s, 'wing2.L', 't_gold', 't_blue', t + V((-.03, 0, -.03)), 1, 1.42, 9, (6, 128), tip='t_gold', wide=1.75)
        plate(s, 'clav.L', 't_gold', 't_blue', a + V((.01, 0, .05)), .23, 30, 4)
    for i, (w, z) in enumerate(((.17, .36), (.24, .31), (.31, .25))):      # broad collar
        for k in range(23):
            a = math.radians(-112 + 224 * k / 22)
            q = c + V((math.sin(a) * w, -math.cos(a) * w * .80 + .02, z))
            e = V((math.sin(a), -math.cos(a) * .8, -.55)).normalized()
            s.stamp = 'collar%d' % i
            s.horn('chest', ('t_blue', 't_gold', 't_blue')[i] if k % 2 else 't_gold', [q, q + e * .05, q + e * .11], .021, .012, 7, 4)
        s.stamp = None
    skirt_(s, 't_linen', p.z * 1.05, 2.1, .21, .17, p.z + .02, seed=4, deep=.7, slits=12, holes=6, cols=80, rows=32, steps=100)
    s.capes.append(dict(mat='t_linen', back=None, deep=.7, seed=12, long=1.45, holes=8, flare=.8))
    with hold(s) as b:                                     # a spear with the sun nailed to it
        s.sweep(b, 't_gold', [(0, 0, -1.15), (0, 0, .2), (0, 0, 1.20)], [.017, .024, .022], 12, smooth='soft')
        for k in range(14):
            s.ring(b, 't_blue', (0, 0, -1.0 + .155 * k), (0, 0, 1), .025, .008, 16, 6)
        s.ring(b, 't_gold', (0, 0, 1.44), (0, 1, 0), .22, .026, 48, 9, .7, x=(1, 0, 0))
        s.ball(b, 't_glow', (0, 0, 1.44), .125, 22, 14)
        for q in (-1, 1):
            s.horn(b, 't_gold', [(q * .05, 0, 1.18), (q * .30, 0, 1.28), (q * .36, 0, 1.56), (q * .20, 0, 1.82)], .034, .002, 10, 18)
        s.blade(b, 't_gold', (0, 0, 1.66), (0, 0, 2.30), (1, 0, 0), [(0, .030), (.2, .075), (.4, .055), (1, .001)], .018, 'steel')
        s.horn(b, 't_gold', [(0, 0, -1.12), (0, 0, -1.30), (0, 0, -1.46)], .026, .002, 8, 6)


# ---------------------------------------------------------------- 7 the queen who froze mid-prayer
@titan('iskaria', 8.6, 'spine 3 0 0; head 6 0 0;', stand=dict(hip=(0, 0, .08), float=.02, body='spine 3 0 0; chest 2 0 0; neck -2 0 0; head -4 0 6; thigh.L 4 0 0; shin.L 10 0 0; thigh.R -4 0 0; shin.R 14 0 0;', R=((-.68, -.32, 1.10), (-.17, -.05, 1), 0), L=((.60, -.40, 1.02), (.6, -.8, -.2), 0)), lift=.10, leg=1.50, torso=1.06, shoulder=1.22, arm=1.38, chest=1.04, waist=1.24, limb=.94, hand=1.5, head=1.08, held=1.70, halo=1.0, cape=1.35, pad=1.2)
def iskaria(s):
    c, h, p = s.j('chest'), s.j('head'), s.j('pelvis')
    drop(s, 'halo', 'head', 'held.R')
    paint('i_gown', '#0b1728', '#3f6386', '#b9d6ea', 'cloth', 9, .4)
    paint('i_dark', '#050c18', '#152c4a', '#4b7ba6', 'cloth', 9, .4)
    paint('i_ice', '#0c2c48', '#4f9cc4', '#e8fbff', 'stone', 4, 1, rough=.10, crack=5, ember=('#2a8fd0', '#c8f4ff'), much=.34, vein=.016)
    paint('i_skin', '#2c3648', '#8fa3ba', '#dfeaf2', 'skin', 8, .15, ember=('#2a8fd0', '#c8f4ff'), crack=8, much=.36, vein=.014)
    paint('i_hair', '#3a4a66', '#9fb4cc', '#f2f8ff', 'fur', 30, .2)
    s.body.update(gaunt=.45, claws='i_ice')
    s.capes[0].update(long=1.65, flare=1.6, deep=.35)
    with place(s, onhead(s, 1.02)):
        face(s, 'i_skin', 'void', 'i_glow', w=.95, old=.15, stern=.6, nose=.7)
    mane(s, 'i_hair', 1.25, 3, 26, .15, 1.02)
    rnd = random.Random(4)
    # she carries the ice she knelt in: a reef of spires behind her
    for k in range(31):
        u = (k - 15) / 15
        a = math.radians(98 * u)
        l = (2.25 - 1.10 * abs(u)) * (1 if k % 2 == 0 else .62) * rnd.uniform(.85, 1.1)
        d = V((math.sin(a) * 1.05, .26 + .16 * (k % 3), math.cos(a) * .95 + .12)).normalized()
        q = c + V((math.sin(a) * .20, .30 + .06 * (k % 3), -.05))
        spire(s, 'chest', 'i_ice', q, d, l, .085 + .045 * (k % 2 == 0), k)
    for r in range(3):                                     # skirts of ice
        n = (17, 22, 28)[r]
        for k in range(n):
            a = TAU * (k + r * .5) / n
            q = V((math.cos(a), math.sin(a) * .94, 0))
            z = p.z - .06 - .33 * r
            spire(s, 'skirtF' if q.y < 0 else 'skirtB', 'i_ice', q * (.205 + .105 * r) + V((0, 0, z)), (q.x * .36, q.y * .36, -1), rnd.uniform(.46, .78), .058, k + 40 * r, 5)
    for k in range(17):                                    # the crown is part of the same ice
        u = (k - 8) / 8
        a = math.radians(86 * u)
        l = (.98 - .55 * abs(u)) * (1 if k % 2 == 0 else .55)
        q = h + V((math.sin(a) * .115, .02 - math.cos(a) * .05, .20))
        spire(s, 'head', 'i_ice', q, (math.sin(a) * .62, .08, 1), l, .030, k + 200, 6)
    s.ring('head', 'silver', h + V((0, .01, .215)), (0, -.15, 1), .118, .013, 40, 8, 1.3)
    s.gem('head', 'i_glow', h + V((0, -.128, .235)), .022, .045, 6)
    with both(s):
        a, b, d = s.j('armU.L'), s.j('armL.L'), s.j('hand.L')
        for k in range(9):
            spire(s, 'clav.L', 'i_ice', a + V((-.06 + .02 * k, -.08 + .03 * k, .03)), (.35 + .22 * k, -.3 + .14 * k, 1.3 - .15 * k), .62 - .035 * k, .052 - .002 * k, k + 300)
        for k in range(9):
            spire(s, 'armL.L', 'i_ice', b.lerp(d, .06 + .11 * k) + V((.02, .02, 0)), (.8, .5 * math.cos(k), .75), .20 + .05 * (k % 2), .024, k + 330, 5)
        hang(s, skin(s, 'armU.L', 'armL.L'), 'i_dark', [a + V((.03, .04, -.02)), b + V((.02, .05, 0)), d + V((0, .03, .04))], 1.25, 1.3, .5, (.02, .22, 0), seed=7, deep=.5, back='i_gown', cols=26, rows=26, solid=False, steps=80)
    with hold(s) as b:                                     # a glaive of old ice
        s.sweep(b, 'silver', [(0, 0, -1.05), (0, 0, .1), (0, 0, 1.05)], [.014, .021, .020], 10, smooth='soft')
        for k in range(9):
            e = k * 2.4
            spire(s, b, 'i_ice', (0, 0, .70 + .05 * k), (math.cos(e), math.sin(e), 1.1), .22 + .07 * (k % 3), .028, k + 400, 5)
        for q, l, w in ((0, 1.05, .085), (-1, .62, .055), (1, .70, .055)):
            spire(s, b, 'i_ice', (q * .05, 0, 1.02), (q * .42, 0, 1), l, w, 420 + q, 6)
        s.gem(b, 'i_glow', (0, -.02, 1.06), .055, .10, 8)
        s.horn(b, 'silver', [(0, 0, -1.02), (0, 0, -1.2), (0, 0, -1.36)], .022, .001, 8, 6)


# ---------------------------------------------------------------- 8 the beast that was a priest
@titan('kaan', 7.6, 'pelvis 6 0 0; spine 14 0 0; chest 14 0 0; head -34 0 0;', stand=dict(hip=(0, 0, -.16), body='pelvis 14 0 10; spine 14 0 4; chest 16 0 4; neck -16 0 0; head -26 0 -14;', feet=((.34, -.28, 18), (-.36, .24, -36)), R=((-.72, -.44, .66), (-.55, -.75, -.18), 70), L=((.72, -.40, .62), (.62, -.70, -.12), -70)), leg=1.04, torso=1.16, shoulder=1.72, arm=1.50, chest=1.56, waist=1.12, limb=1.50, fore=1.62, thigh=1.38, hand=2.1, head=1.45, foot=1.8, stance=1.55, hunch=.32, held=1.80, pad=1.35, cape=1.0)
def kaan(s):
    c, h, p = s.j('chest'), s.j('head'), s.j('pelvis')
    drop(s, 'head')
    unlit(s, 'chest', 'spine', 'pelvis', 'clav.L', 'clav.R')
    paint('k_skin', '#080504', '#1f1511', '#543b2d', 'skin', 8, .2, ember=('#1f8a2c', '#d6ff9a'), crack=5, much=.38, vein=.024)
    paint('k_mane', '#050302', '#1f150d', '#5a4229', 'fur', 26, .2)
    paint('k_pelt', '#0b0704', '#2e2112', '#755c38', 'fur', 22, .2)
    paint('k_red', '#0c0202', '#330c08', '#6d2a18', 'cloth', 30, .3)
    paint('k_green', '#020604', '#0c2015', '#2f5a3a', 'cloth', 12, .4)
    paint('k_jade', '#04201a', '#1a6a55', '#8fd8bd', 'stone', 9, .9, rough=.3)
    paint('bone', '#2b2218', '#93846a', '#ded3ba', 'bone', 14, .5)
    s.body.update(gaunt=.1, claws='bone', veins=.004, bulk=1.08)
    s.capes[0].update(mat='k_pelt', long=1.05, deep=.6)
    with place(s, onhead(s, 1.12)):
        beast(s, 'k_skin', 'k_glow', 'bone', 'k_red', gape=32, ears=False)
    rnd = random.Random(6)
    roots = []                                             # matted ropes of hair over the shoulders and down the back
    for k in range(230):
        a = rnd.uniform(-2.5, 2.5)
        o = V((math.sin(a), math.cos(a), 0))
        t = rnd.random()
        q = (h + V((0, .06, .24))).lerp(c + V((0, .04, .20)), t) + V((o.x * lerp(.12, .34, t), o.y * lerp(.10, .22, t), 0))
        l = rnd.uniform(.30, .72)
        roots.append([q - o * .03, q + o * l * .30 + V((0, .03, .05)), q + o * l * .50 + V((rnd.uniform(-.06, .06), .05, -l * .35)), q + o * l * .48 + V((rnd.uniform(-.10, .10), .05, -l * .95))])
    strands(s, lambda v: ('head', 'chest', max(0, min(1, (h.z + .10 - v.z) / .22))), 'k_mane', roots, .036, 5, 8, 4, 10)
    for row, (n, l0) in enumerate(((17, 1.45), (13, .95))):  # what is left of the feathered crown
        for k in range(n):
            if (row, k) in ((0, 4), (0, 11), (0, 12), (1, 8)):
                continue
            u = (k - (n - 1) / 2) / ((n - 1) / 2)
            a = math.radians(92 * u)
            d = V((math.sin(a), .42 + .12 * row, math.cos(a) + .1)).normalized()
            q = h + V((math.sin(a) * .13, .12 - .03 * row, .26 + .05 * math.cos(a)))
            l = l0 * (1 - .28 * abs(u))
            s.stamp = 'crown%d_%d' % (row, k % 3)
            side = V((d.z, 0, -d.x)).normalized()
            leaf(s, 'head', ('k_green', 'k_red', 'k_pelt')[(k + row) % 3], 'oldgold', [q, q + d * l * .4 + V((0, .04, 0)), q + d * l * .75 + V((0, .12, 0)), q + d * l + V((0, .26, -.05 * l))], side, (0, -1, 0), .066, 'feather', 9, ridge=.15, thick=.006)
    s.stamp = None
    s.ring('head', 'oldgold', h + V((0, .05, .27)), (0, .3, 1), .165, .026, 34, 9, 1.4)
    with both(s):
        a, b, d, g = s.j('armU.L'), s.j('armL.L'), s.j('hand.L'), s.j('held.L')
        fur = []
        for k in range(46):
            t = rnd.random()
            e = k * 2.4
            o = V((math.cos(e), math.sin(e), 0))
            q = b.lerp(d, t) + o * lerp(.13, .085, t)
            l = rnd.uniform(.20, .36)
            fur.append([q - o * .02, q + o * l * .35 + V((0, .01, -.03)), q + o * l * .35 + V((0, .02, -l * .8))])
        strands(s, 'armL.L', 'k_mane', fur, .026, 4, 6, 5, 8)
        plate(s, 'clav.L', 'k_jade', 'oldgold', a + V((.02, 0, .10)), .24, 24, 3)
        for k in range(4):
            s.horn('clav.L', 'bone', [a + V((.02 + .03 * k, -.14 + .09 * k, .20)), a + V((.16 + .03 * k, -.18 + .12 * k, .38)), a + V((.18 + .02 * k, -.22 + .14 * k, .62))], .040, .002, 10, 12, ridges=.12)
        chains(s, 'chest', 'oldgold', [c + V((.34, -.18, .26)), c + V((.18, -.36, .0)), c + V((0, -.38, -.10))], .034, .066)
    s.ring('chest', 'oldgold', c + V((0, -.39, -.14)), (0, 1, .1), .10, .020, 26, 8)
    s.gem('chest', 'k_glow', c + V((0, -.40, -.14)), .055, .075, 8)
    skirt_(s, 'k_green', p.z * .90, 1.9, .25, .21, p.z + .03, seed=7, deep=.65, slits=11, holes=4, cols=70, rows=26, steps=90)
    spots = []
    for k in range(7):
        a = math.radians(-66 + 22 * k)
        spots.append(('pelvis', at(p + V((math.sin(a) * .27, -math.cos(a) * .24, .0)), .78, (rnd.uniform(-15, 5), 0, math.degrees(a)))))
    repeat(s, lambda t: skull(t, 'bone', None, jaw=False, faces=1300), spots)