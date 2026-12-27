"""What makes each boss a giant: its build, its bearing and the pieces that draw its outline.
The mood is withered grandeur: noble things gone to rust, rot and ash, and light only where something still burns."""
from titan import *
from bosses import rockpile, star, crescent, shards, HULK


# ---------------------------------------------------------------- 0 a temple that stood up to guard its own grave
@titan('sentinel', 5.2, 'spine 6 0 0; chest 8 0 0; head -16 0 0;', fresh=True, leg=.82, torso=1.12, shoulder=2.05, arm=1.30, chest=1.7, waist=1.4, limb=1.8, hand=1.9, head=1.25, foot=1.8, stance=1.8, hunch=.20, right=1.18)
def sentinel(s):
    paint('s_rock', '#1b1b19', '#77766a', '#cfcbb8', 'stone', 6, .8, wear=.6)
    paint('s_bronze', '#16241f', '#5f8a74', '#d9b978', 'metal', 9, .8, wear=.7)
    paint('s_moss', '#0a0f06', '#2f3d1c', '#6a7a3c', 'fur', 24, .2)
    paint('s_glow', '#1a9a84', '#6fe6c8', '#eafff4', glow=True)
    c, h, p = s.j('chest'), s.j('head'), s.j('pelvis')
    s.box('pelvis', 's_rock', p + V((0, 0, .02)), (.62, .46, .30), bevel=.06)
    s.box('spine', 's_rock', s.j('spine') + V((0, 0, .06)), (.52, .40, .24), (0, 0, 4), bevel=.05)
    # the chest is a shrine: masonry around an alcove where an oil light still burns
    for x in (-1, 1):
        s.box('chest', 's_rock', c + V((x * .30, .02, .16)), (.34, .56, .58), (0, x * -4, 0), bevel=.05, taper=(1.12, 1.05))
        s.sweep('chest', 's_rock', [c + V((x * .155, -.27, z)) for z in (-.14, -.10, .28, .32)], [.055, .040, .040, .060], 9, smooth=False)
    s.box('chest', 's_rock', c + V((0, .10, .16)), (.34, .36, .58), bevel=.03)
    s.box('chest', 's_rock', c + V((0, -.02, .43)), (.98, .60, .16), (3, 0, 1), bevel=.05)
    s.box('chest', 's_bronze', c + V((0, -.31, .37)), (.44, .05, .055), bevel=.012)
    s.box('chest', 's_bronze', c + V((0, -.27, -.15)), (.40, .10, .06), bevel=.012)
    s.box('chest', 'void', c + V((0, -.09, .10)), (.22, .06, .38), bevel=0)
    s.gem('chest', 's_glow', c + V((0, -.17, .08)), .050, .13, 6, low=.06)
    s.sweep('chest', 's_bronze', [c + V((0, -.17, -.02)), c + V((0, -.17, -.09))], [.075, .045], 9)
    for k in range(3):
        s.tube('chest', 's_bronze', [c + V(((k - 1) * .075, -.255, -.13)), c + V(((k - 1) * .075, -.255, .34))], .010, 5)
    # half a serene face of bronze, the other half is gone
    s.sweep('neck', 's_rock', [s.j('neck') + V((0, 0, -.10)), h + V((0, 0, .06))], [.17, .13], 8, smooth=False)
    s.ball('head', 's_rock', h + V((0, .02, .17)), .155, 9, 7, (.92, 1.05, 1.15), smooth=False)
    s.sheet('head', 's_bronze', lambda u, v: h + V((math.sin(lerp(-1.35, .30, u)) * .165, -math.cos(lerp(-1.35, .30, u)) * (.170 + .018 * math.exp(-((u - .80) / .12) ** 2) * (.4 < v < .75)), .34 - .36 * v)), 9, 9, .022, fringe=lambda u: .10 * abs(math.sin(u * 11)))
    s.box('head', 'void', h + V((.065, -.140, .20)), (.075, .05, .05), (0, 0, 24), bevel=.01)
    s.ball('head', 's_glow', h + V((.062, -.158, .20)), .016, 8, 5)
    s.box('head', 'void', h + V((-.066, -.165, .20)), (.060, .03, .012), (0, 0, -22), bevel=.003)
    s.box('head', 's_rock', h + V((0, .03, .37)), (.40, .40, .07), (0, 3, 0), bevel=.02)
    s.box('head', 's_rock', h + V((0, .03, .43)), (.30, .32, .07), (0, 5, 4), bevel=.02)
    for side, r in (('.L', 1), ('.R', 1.18)):
        q = 1 if side == '.L' else -1
        a, b, d, g = s.j('armU' + side), s.j('armL' + side), s.j('hand' + side), s.j('held' + side)
        # shoulders are the drums of fallen columns
        with place(s, Matrix.Translation(a + V((q * .03, 0, .05))) @ Matrix.Rotation(math.radians(q * 62), 4, 'Y')):
            s.sweep('clav' + side, 's_rock', [(0, 0, z * r) for z in (-.22, -.17, .15, .20, .26)], [.20 * r, .235 * r, .235 * r, .30 * r, .29 * r], 20, smooth=False, wave=lambda e, t: .05 * (math.cos(e * 10) > 0) * (t < .7))
            s.ring('clav' + side, 's_bronze', (0, 0, .15 * r), (0, 0, 1), .245 * r, .022, 20, 6)
        crag(s, 'armU' + side, 's_rock', [a, a.lerp(b, .5), b], [.13 * r, .15 * r, .11 * r], 3)
        crag(s, 'armL' + side, 's_rock', [b + V((0, 0, .04)), b.lerp(d, .35), b.lerp(d, .8), d], [.11 * r, .175 * r, .165 * r, .12 * r], 5)
        for t in (.22, .82):
            s.ring('armL' + side, 's_bronze', b.lerp(d, t), d - b, .160 * r, .024, 16, 6)
        s.box('hand' + side, 's_rock', g + V((q * .02, 0, .08)), (.22 * r, .26 * r, .20 * r), bevel=.05)
        for k in range(4):
            y = (-.095 + .062 * k) * r
            s.tube('hand' + side, 's_rock', [g + V((q * .10, y, .04)), g + V((q * .11, y, -.09)), g + V((0, y, -.13)), g + V((-q * .08, y, -.05))], .036 * r, 6, 7)
        a, b, d = s.j('thigh' + side), s.j('shin' + side), s.j('foot' + side)
        crag(s, 'thigh' + side, 's_rock', [a + V((0, 0, .06)), a.lerp(b, .5), b], [.17, .175, .13], 7)
        crag(s, 'shin' + side, 's_rock', [b + V((0, 0, .05)), b.lerp(d, .45), d], [.13, .18, .16], 9)
        s.ring('shin' + side, 's_bronze', b.lerp(d, .88), d - b, .172, .022, 16, 6)
        s.box('foot' + side, 's_rock', d + V((0, -.08, -.08)), (.32, .50, .19), bevel=.05)
        s.box('shin' + side, 's_bronze', b + V((0, -.15, .02)), (.17, .06, .20), (8, 0, 0), bevel=.03)
        for k in range(3):
            s.box('skirt.L' if side == '.L' else 'skirt.R', 's_rock', p + V((q * (.20 + .10 * k), -.22 + .20 * k, -.18)), (.17, .07, .30), (0, 0, q * (18 + 34 * k)), bevel=.02)
    # broken archway carried on the back, chains and roots hanging from it
    for k in range(11):
        t = math.radians(-96 + 17 * k)
        if k in (7, 8):
            continue
        s.box('chest', 's_rock', c + V((math.sin(t) * .84, .34, .20 + math.cos(t) * .84)), (.27, .22, .21), (0, math.degrees(t), 0), bevel=.03)
    for x, l in ((-.55, .62), (-.30, .40), (.70, .55)):
        chains(s, 'chest', 'iron', [c + V((x, .27, .86 - abs(x) * .5)), c + V((x, .24, .86 - abs(x) * .5 - l))], .030, .062)
    tatters(s, 'chest', 's_moss', c + V((0, .16, .50)), .50, .30, 14, .46, .13, 3, (10, 350), .22)
    tatters(s, 'pelvis', 's_moss', p + V((0, 0, .10)), .33, .25, 9, .40, .12, 5, (0, 360), .10)
    with hold(s) as b:                                     # a column torn out of the floor
        s.sweep(b, 's_rock', [(0, 0, z) for z in (-.55, -.50, .15)], [.052, .062, .060], 9, smooth=False)
        s.sweep(b, 's_rock', [(0, 0, z) for z in (.15, .22, .28, 1.30, 1.36, 1.44, 1.52)], [.08, .15, .125, .150, .20, .235, .215], 20, smooth=False, wave=lambda e, t: .07 * (math.cos(e * 10) > 0) * (.2 < t < .7))
        for z in (.34, 1.24):
            s.ring(b, 's_bronze', (0, 0, z), (0, 0, 1), .152, .022, 18, 6)
        for k in range(5):
            e = TAU * k / 5
            s.horn(b, 's_bronze', [(math.cos(e) * .19, math.sin(e) * .19, 1.42), (math.cos(e) * .28, math.sin(e) * .28, 1.46), (math.cos(e) * .33, math.sin(e) * .33, 1.56)], .040, .003, 6, 6)


# ---------------------------------------------------------------- 1 a warlord welded into his own plate
@titan('valgar', 5.6, 'spine 9 0 0; chest 9 0 0; head -20 0 0;', leg=.92, torso=1.06, shoulder=1.72, arm=1.12, chest=1.52, waist=1.22, limb=1.55, thigh=1.36, hand=1.55, head=1.02, foot=1.45, stance=1.55, hunch=.13, cape=1.12, pad=1.0)
def valgar(s):
    drop(s, 'held.R', 'clav.L', 'clav.R')
    c = s.j('chest')
    with both(s):
        a = s.j('armU.L')
        plate(s, 'clav.L', 'v_plate', 'bronze', a + V((.03, 0, .07)), .27, 22, 4)
        s.horn('clav.L', 'bone', [a + V((.16, -.10, .20)), a + V((.42, -.20, .32)), a + V((.50, -.40, .56)), a + V((.40, -.50, .74))], .085, .005, 10, 16, ridges=.12)
        b = s.j('shin.L')
        s.ball('shin.L', 'bone', b + V((0, -.13, .02)), .085, 12, 8, (.9, .8, 1.05))
        for q in (-1, 1):
            s.ball('shin.L', 'void', b + V((q * .035, -.195, .035)), .022, 8, 5)
        s.horn('head', 'bone', [s.j('head') + V(p) for p in ((.09, .0, .22), (.26, .02, .28), (.40, -.06, .46), (.36, -.20, .66), (.28, -.27, .76))], .068, .004, 10, 18, ridges=.12)
    # one flag still stands, the other pole is snapped
    banner(s, 'chest', 'iron', 'v_red', 'bronze', V((.16, .26, 1.30)), V((.62, .42, 3.05)), 1.30, .56, 3)
    s.tube('chest', 'iron', [(-.16, .26, 1.30), (-.40, .36, 2.30)], .024, 7)
    s.horn('chest', 'iron', [(-.40, .36, 2.28), (-.42, .36, 2.36), (-.47, .35, 2.44)], .024, .002, 5, 4)
    for p, d, l, r in (((.10, .22, .20), (.35, .9, .45), .55, 20), ((-.30, .16, .28), (-.55, .75, .60), .46, 70), ((-.05, .24, .02), (-.1, 1, .12), .50, 110)):
        impale(s, 'chest', 'steel', 'bronze', 'darkleather', c + V(p), d, l, .040, r)
    chains(s, 'chest', 'iron', [c + V((-.34, -.22, .22)), c + V((-.05, -.36, .02)), c + V((.34, -.20, .18))], .026, .055)
    tatters(s, 'pelvis', 'v_red', s.j('pelvis') + V((0, 0, .04)), .25, .19, 10, .62, .14, 4, (0, 360), .10)
    cleaver(s, 'v_plate', 'steel', 'bronze', 'darkleather', 'v_glow', 2.05, .20)


# ---------------------------------------------------------------- 2 the seer who looked too long at the sky
@titan('seraphine', 5.4, 'spine 6 0 0; chest 6 0 0; head 8 0 0;', lift=.16, leg=1.36, torso=1.02, shoulder=1.12, arm=1.42, chest=1.02, waist=1.05, limb=.88, hand=1.45, head=1.02, hunch=.08, held=1.55, halo=2.35, cape=1.2, pad=1.0)
def seraphine(s):
    c, h, o = s.j('chest'), s.j('head'), s.j('halo')
    # her eyes are bound; gold tears run out from under the cloth
    s.sweep('head', 'se_white', [h + V((0, -.012, .150)), h + V((0, -.012, .098))], [(.100, .124), (.098, .122)], 20, up=(1, 0, 0))
    with both(s):
        for x in (.022, .040):
            s.tube('head', 'gold', [h + V((x, -.128, .100)), h + V((x * 1.1, -.122, .055)), h + V((x, -.112, .02))], .0045, 4, 6)
        # long veils drag behind the arms
        a, b = s.j('armU.L'), s.j('armL.L')
        s.sheet(bend('armU.L', 'armL.L', b.z, .08), 'se_white', lambda u, v: a.lerp(b, min(1, u * 1.2)) + V((.02 + .10 * u * v, .05 + .30 * v * (.5 + u * .5) + .03 * math.sin(u * 9 + v * 4), -.95 * v * (.55 + .45 * u))), 7, 10, .008, fringe=lambda u: .12 + .35 * abs(math.sin(u * 17)), back='se_robe')
    tatters(s, 'pelvis', 'se_white', s.j('pelvis') + V((0, 0, .02)), .20, .17, 13, 1.05, .15, 6, (0, 360), .20, 'se_robe')
    # the astrolabe broke and still turns
    for r, w, t, arc in ((.98, .024, (.12, 1, .20), (-40, 230)), (.80, .016, (-.35, 1, .1), (10, 300)), (1.16, .014, (.30, 1, -.25), (60, 250))):
        s.ring('halo', 'oldgold', o + V((0, .10, .02)), t, r, w, 44, 6, .7, arc=arc, x=(1, 0, 0))
    for k in range(18):
        a = math.radians(-36 + 15 * k)
        p = o + V((math.cos(a) * .98, .10, math.sin(a) * .98 * 1))
        s.box('halo', 'oldgold', p, (.012, .014, .09 if k % 3 == 0 else .05), (0, 90 - math.degrees(a), 0), bevel=0)
    for k, (a, r) in enumerate(((20, .80), (115, .98), (170, 1.16), (225, .80), (75, 1.16))):
        q = o + V((math.cos(math.radians(a)) * r, .10, math.sin(math.radians(a)) * r))
        s.ball('halo', ('silver', 'oldgold', 'se_glow')[k % 3], q, .050 + .014 * (k % 3), 10, 7)
    for k in range(7):                                     # star shards that never finished falling
        a = math.radians(-105 + 35 * k)
        d = V((math.sin(a), .10, math.cos(a)))
        s.blade('halo', 'silver', o + d * .46, o + d * (1.42 if k % 2 == 0 else 1.18), (d.z, 0, -d.x), [(0, .003), (.72, .040), (.80, .016), (1, .001)], .010, 'se_glow')


# ---------------------------------------------------------------- 3 lord of oblivion
@titan('morgas', 6.4, 'spine 12 0 0; chest 14 0 0; head -26 0 0;', leg=1.10, torso=1.10, shoulder=1.55, arm=1.36, chest=1.34, waist=1.05, limb=1.25, hand=1.6, head=1.20, foot=1.2, stance=1.2, hunch=.20, held=1.72, cape=1.30, halo=1.7, pad=1.25)
def morgas(s):
    c = s.j('chest')
    with both(s):
        p = [c + V(q) for q in ((.14, .20, .22), (.55, .42, .62), (1.02, .22, .58), (1.12, -.22, .30))]
        s.horn('chest', 'm_bone', p[:2] + [p[1] + V((.02, 0, .01))], .070, .055, 9, 9, ridges=.10)
        s.horn('chest', 'm_bone', [p[1], p[1].lerp(p[2], .5) + V((0, .02, .05)), p[2]], .058, .044, 9, 9, ridges=.10)
        s.horn('chest', 'm_bone', [p[2], p[2].lerp(p[3], .5) + V((.05, 0, .03)), p[3]], .046, .034, 8, 9, ridges=.10)
        for q in p[1:3]:
            s.ball('chest', 'm_bone', q, .085, 12, 7)
        for k in range(4):
            a = math.radians(-50 + 34 * k)
            f = V((math.sin(a) * .10, -.10, -.05 - math.cos(a) * .05))
            s.horn('chest', 'm_bone', [p[3], p[3] + f * 1.1, p[3] + f * 1.6 + V((0, .04, -.10))], .022, .003, 6, 7)
        l = p[3] + V((0, -.14, -.42))
        s.tube('chest', 'oldgold', [p[3] + V((0, -.13, -.13)), l + V((0, 0, .17))], .010, 5)
        for z in (.15, -.15):
            s.sweep('chest', 'oldgold', [l + V((0, 0, z + .03)), l + V((0, 0, z - .03))], [.085, .105] if z > 0 else [.105, .085], 8, smooth=False)
        for k in range(6):
            a = TAU * k / 6
            s.tube('chest', 'oldgold', [l + V((math.cos(a) * .090, math.sin(a) * .090, -.13)), l + V((math.cos(a) * .090, math.sin(a) * .090, .13))], .009, 5)
        s.gem('chest', 'm_glow', l, .050, .105, 6)
        s.sheet('chest', 'm_robe', lambda u, v, p=p: p[0].lerp(p[1], min(1, u * 2)).lerp(p[2], max(0, u * 2 - 1)) + V((.10 * u * v, .10 + .10 * math.sin(u * 7) * v, -(1.35 - .45 * u) * v)), 10, 8, .010, fringe=lambda u: .15 + .38 * abs(math.sin(u * 23)))
        spikes(s, 'clav.L', 'm_bone', s.j('armU.L') + V((.02, 0, .15)), (.5, 0, 1), 3, .14, .46, .050, curl=(.12, 0, .2))
    h = s.j('head')
    for k in range(9):
        a = math.radians(-76 + 19 * k)
        l = .74 - .30 * abs(k - 4) / 4 - (.16 if k % 2 else 0)
        o = h + V((math.sin(a) * .12, .03, .29 + .03 * math.cos(a)))
        s.horn('head', 'oldgold', [o, o + V((math.sin(a) * l * .55, .05, math.cos(a) * l * .45)), o + V((math.sin(a) * l * .72, -.02, math.cos(a) * l * .7 + l * .30))], .040, .003, 8, 12, ridges=.08)
    tatters(s, 'pelvis', 'm_robe', s.j('pelvis') + V((0, 0, .05)), .24, .20, 12, .95, .15, 8, (0, 360), .16)
    s.gem('chest', 'm_glow', c + V((0, -.16, .10)), .080, .16, 8)


# ---------------------------------------------------------------- 4 the huntress who wears what she killed
@titan('neria', 5.0, 'spine 12 0 0; chest 10 0 0; head -20 0 0;', leg=1.34, torso=1.02, shoulder=1.28, arm=1.38, chest=1.08, waist=.96, limb=.92, hand=1.45, head=1.02, foot=1.25, hunch=.15, held=1.75, cape=1.15, pad=1.1)
def neria(s):
    c, h = s.j('chest'), s.j('head')
    drop(s, 'clav.L', 'clav.R')
    paint('n_feather', '#050407', '#1c1724', '#5a4d70', 'cloth', 22, .3)
    # a stag's skull for a mask, the antlers grown wild
    s.sweep('head', 'bone', [h + V(p) for p in ((0, .02, .27), (0, -.07, .24), (0, -.16, .15), (0, -.24, .03), (0, -.28, -.05))], [(.060, .055), (.092, .070), (.074, .055), (.046, .036), (.030, .022)], 12, up=(1, 0, 0), power=2.4)
    with both(s):
        s.ball('head', 'void', h + V((.052, -.128, .175)), .030, 9, 6, (.9, .8, 1.1), rot=(0, 20, 0))
        s.ball('head', 'n_glow', h + V((.054, -.140, .172)), .012, 7, 5)
        beam = spline([h + V(p) for p in ((.05, .02, .27), (.20, .10, .45), (.44, .08, .62), (.52, .0, .92), (.40, -.08, 1.16))], 12)
        s.horn('head', 'bone', beam, .040, .005, 8, 18, ridges=.10)
        for i, d in ((3, (.03, -.24, .10)), (5, (.14, -.20, .14)), (7, (.24, -.06, .12)), (9, (.18, -.10, .20)), (10, (-.12, -.12, .16))):
            s.horn('head', 'bone', [beam[i], beam[i] + V(d) * .55 + V((0, 0, -.02)), beam[i] + V(d)], .024, .003, 6, 7)
        a = s.j('armU.L')
        plumes(s, 'clav.L', 'n_feather', a + V((.0, .02, .10)), .13, .15, 10, .56, .050, 7, 3, 1.0, .75)
        for k in range(3):
            s.tube('head', 'darkleather', [beam[4 + 2 * k], beam[4 + 2 * k] + V((.01, 0, -.14 - .04 * k))], .004, 4)
            s.gem('head', ('bone', 'n_glow', 'bone')[k], beam[4 + 2 * k] + V((.01, 0, -.19 - .04 * k)), .016, .045, 5)
    plumes(s, 'chest', 'n_feather', c + V((0, .02, .23)), .20, .15, 18, .50, .048, 3, 3, .9, .7)
    plumes(s, 'pelvis', 'n_feather', s.j('pelvis') + V((0, .03, .05)), .17, .14, 13, .80, .055, 5, 2, 1.2, .35, arc=(-10, 190))
    # violet rot climbs the drawing arm
    b, d = s.j('armL.R'), s.j('hand.R')
    for k in range(9):
        t = k / 8
        a = k * 2.1
        s.gem('armL.R', 'n_glow' if k % 4 == 0 else 'n_cloth', b.lerp(d, t) + V((math.cos(a) * .05, math.sin(a) * .05, 0)), .024, .10 + .05 * (k % 3), 5, (math.cos(a), math.sin(a), .5), low=.04)


# ---------------------------------------------------------------- 5 the king who would not leave his throne
@titan('aldric', 6.3, 'spine 13 0 0; chest 12 0 0; head -20 0 0;', leg=1.06, torso=1.10, shoulder=1.62, arm=1.34, chest=1.38, waist=1.10, limb=1.22, fore=1.12, hand=1.75, head=1.14, foot=1.3, stance=1.35, hunch=.20, cape=1.30, pad=1.12)
def aldric(s):
    c, h = s.j('chest'), s.j('head')
    drop(s, 'held.R')
    # the back of the throne grew into him: a fan of the swords of his sworn men
    for k in range(9):
        a = math.radians(-64 + 16 * k)
        d = V((math.sin(a), .16, math.cos(a)))
        o = c + V((math.sin(a) * .12, .30, .10))
        l = 1.55 - .45 * abs(k - 4) / 4 - (.18 if k % 2 else 0)
        if k == 6:
            l *= .55
        w = (d.z, 0, -d.x)
        s.blade('chest', 'steel', o, o + d * l, w, [(0, .050), (.86, .044), (1, .002 if k != 6 else .036)], .012)
        g = o + d * .34
        s.tube('chest', 'oldgold', [g - V(w).normalized() * .13, g, g + V(w).normalized() * .13], .020, 6)
    s.box('chest', 'wood', c + V((0, .26, .06)), (.62, .12, .54), bevel=.03)
    s.box('chest', 'oldgold', c + V((0, .26, .34)), (.70, .14, .06), bevel=.02)
    # crown sunk into the brow, spikes long and uneven
    for k in range(10):
        a = TAU * (k + .5) / 10
        o = V((math.cos(a), math.sin(a) * 1.12, 0))
        l = (.40, .24, .33, .18, .28)[k % 5]
        p = h + V((0, .004, .26)) + o * .118
        s.horn('head', 'oldgold', [p, p + o * .03 + V((0, 0, l * .55)), p + o * .02 + V((0, 0, l))], .026, .002, 6, 7, flat=.6)
    with both(s):
        a = s.j('armU.L')
        plate(s, 'clav.L', 'a_plate', 'oldgold', a + V((.01, 0, .07)), .24, 26, 3)
        s.horn('head', 'a_beard', [h + V((.05, -.09, .03)), h + V((.07, -.17, -.14)), h + V((.03, -.15, -.40))], .050, .004, 7, 9)
        tatters(s, 'armL.L', 'a_cloth', s.j('armL.L').lerp(s.j('hand.L'), .15), .085, .09, 6, .62, .12, 9, (0, 360), .10)
    s.horn('head', 'a_beard', [h + V((0, -.11, .02)), h + V((0, -.21, -.18)), h + V((0, -.17, -.58))], .070, .004, 8, 10)
    tatters(s, 'pelvis', 'a_cloth', s.j('pelvis') + V((0, 0, .05)), .24, .19, 12, .90, .17, 2, (0, 360), .14)
    chains(s, 'chest', 'oldgold', [c + V((-.28, -.18, .30)), c + V((0, -.30, .04)), c + V((.28, -.18, .30))], .030, .062)
    with hold(s) as b:                                     # the great bell of his city on a beam
        s.sweep(b, 'wood', [(0, 0, -.62), (0, 0, 1.30)], [.036, .042], 8, smooth=False)
        for z in (-.55, -.2, .15, .5, .85):
            s.ring(b, 'oldgold', (0, 0, z), (0, 0, 1), .042, .012, 12, 5)
        with place(s, Matrix.Translation((.05, 0, 1.12)) @ Matrix.Rotation(math.radians(90), 4, 'Y')):
            s.sweep(b, 'a_plate', [(0, 0, z) for z in (-.34, -.30, -.18, .06, .26, .36, .40)], [.05, .15, .20, .225, .275, .345, .335], 24)
            s.sweep(b, 'void', [(0, 0, .405), (0, 0, .10)], [.300, .16], 20, cap=(False, True))
            for z, r in ((-.16, .208), (.10, .240), (.33, .328)):
                s.ring(b, 'oldgold', (0, 0, z), (0, 0, 1), r, .016, 26, 6)
            s.ball(b, 'a_glow', (0, 0, .30), .075, 10, 7)
            for k in range(8):
                a = TAU * k / 8
                s.box(b, 'oldgold', (math.cos(a) * .250, math.sin(a) * .250, .20), (.05, .05, .09), (0, 0, math.degrees(a)), bevel=.012)


# ---------------------------------------------------------------- 6 the mummy that still commands the noon
@titan('setra', 6.8, 'chest -4 0 0; head 6 0 0;', lift=.14, wings=True, leg=1.16, torso=1.06, shoulder=1.42, arm=1.36, chest=1.20, waist=.98, limb=1.06, fore=.96, hand=1.55, head=1.10, foot=1.1, held=1.75, halo=2.45, wing=1.0, pad=1.2)
def setra(s):
    c, h, o = s.j('chest'), s.j('head'), s.j('halo')
    s.ring('halo', 't_gold', o + V((0, .06, .10)), (0, 1, 0), .92, .040, 48, 8, .6, arc=(-20, 262), x=(1, 0, 0))
    sunburst(s, 'halo', 't_gold', o + V((0, .06, .10)), .95, 1.50, 22, .052, .012, 't_glow', broken=(5, 6, 7, 13))
    s.ring('halo', 't_glow', o + V((0, .05, .10)), (0, 1, 0), .84, .010, 48, 5, arc=(-10, 250), x=(1, 0, 0))
    # grave wrappings hang loose from the limbs
    with both(s):
        for u, v, t0 in (('armU.L', 'armL.L', .35), ('armL.L', 'hand.L', .30)):
            a, b = s.j(u), s.j(v)
            for k in range(5):
                s.ring(u, 't_linen', a.lerp(b, .12 + .19 * k), (b - a) + V((.12 * (-1) ** k, .06, 0)), .072 if u[3] == 'U' else .058, .017, 14, 5, .8)
            tatters(s, u, 't_linen', a.lerp(b, t0), .06, .06, 4, .60, .075, 11, (20, 340), .06)
        r, t = s.j('wing.L'), s.j('wing2.L')
        s.horn('wing.L', 't_gold', [r, r.lerp(t, .5) + V((0, .05, .12)), t], .060, .042, 8, 9)
        wing(s, 'wing2.L', 't_gold', 't_blue', t + V((-.03, 0, -.03)), 1, 1.18, 10, (18, 128), tip='t_gold')
        a = s.j('armU.L')
        plate(s, 'clav.L', 't_gold', 't_blue', a + V((.01, 0, .05)), .19, 30, 3)
    tatters(s, 'pelvis', 't_linen', s.j('pelvis') + V((0, 0, .02)), .20, .16, 14, 1.10, .13, 4, (0, 360), .12)
    # the mask is cracked and there is only light behind it
    s.tube('head', 't_glow', [h + V(p) for p in ((.012, -.112, .20), (.030, -.120, .155), (.018, -.128, .11), (.040, -.112, .06), (.030, -.102, .02))], .006, 5)
    s.tube('head', 't_glow', [h + V(p) for p in ((.030, -.120, .155), (.062, -.100, .165), (.085, -.070, .150))], .005, 5)
    s.tube('chest', 't_glow', [c + V(p) for p in ((.02, -.19, .20), (-.05, -.195, .10), (.02, -.185, .02), (-.03, -.175, -.06))], .008, 5)


# ---------------------------------------------------------------- 7 the queen who froze mid-prayer
@titan('iskaria', 6.6, 'spine 3 0 0; head 10 0 0;', lift=.10, leg=1.42, torso=1.04, shoulder=1.18, arm=1.36, chest=1.02, waist=1.22, limb=.90, hand=1.5, head=1.04, held=1.70, halo=1.0, cape=1.35, pad=1.2)
def iskaria(s):
    c, h, p = s.j('chest'), s.j('head'), s.j('pelvis')
    drop(s, 'halo')
    rnd = random.Random(4)
    # she carries the ice she knelt in: a reef of spires behind her
    for k in range(17):
        a = math.radians(-88 + 11 * k)
        l = (1.62 - .75 * abs(k - 8) / 8) * (1 if k % 2 == 0 else .68)
        d = V((math.sin(a), .22 + .10 * (k % 3), math.cos(a) * .95 + .12)).normalized()
        o = c + V((math.sin(a) * .16, .30 + .04 * (k % 3), .02))
        s.gem('chest', 'i_ice' if k % 3 else 'i_gown', o + d * l * .45, .070 + .022 * (k % 2), l * .62, 6, d, low=l * .45)
    # skirts of ice
    for r in range(3):
        n = (13, 16, 18)[r]
        for k in range(n):
            a = TAU * (k + r * .5) / n
            q = V((math.cos(a), math.sin(a) * .92, 0))
            z = p.z - .16 - .32 * r
            l = rnd.uniform(.34, .56)
            s.gem('skirtF' if q.y < 0 else 'skirtB', ('i_ice', 'i_gown', 'i_dark')[(k + r) % 3], q * (.24 + .13 * r) * 1.2 + V((0, 0, z)), .062, l, 5, (q.x * .55, q.y * .55, -1), low=.10)
    # a veil of frost over the face, one eye shows
    s.sheet('head', 'i_gown', lambda u, v: h + V((math.sin(lerp(-1.3, 1.3, u)) * (.135 + .05 * v), -math.cos(lerp(-1.3, 1.3, u)) * (.150 + .05 * v), .235 - .42 * v)), 10, 8, .008, fringe=lambda u: .10 + .55 * abs(math.sin(u * 8.3 + .6)))
    for k in range(11):
        a = math.radians(-80 + 16 * k)
        l = .62 - .34 * abs(k - 5) / 5 - (.14 if k % 2 else 0)
        o = h + V((math.sin(a) * .115, -math.cos(a) * .06, .24))
        s.gem('head', 'i_ice', o + V((math.sin(a) * l * .22, .02, l * .42)), .026, l * .62, 5, (math.sin(a) * .5, .05, 1), low=l * .42)
    with both(s):
        a, b, d = s.j('armU.L'), s.j('armL.L'), s.j('hand.L')
        for k in range(6):
            e = (.5 + .25 * k, -.3 + .2 * k, 1.2 - .14 * k)
            s.gem('clav.L', 'i_ice', a + V((.02 + .02 * k, -.06 + .03 * k, .08)), .050 - .003 * k, .42 - .03 * k, 5, e, low=.10)
        for k in range(5):
            s.gem('armL.L', 'i_ice', b.lerp(d, .15 + .18 * k) + V((.05, .03, 0)), .026, .17, 5, (.8, .5, .7), low=.05)
        s.sheet(bend('armU.L', 'armL.L', b.z, .08), 'i_dark', lambda u, v: a.lerp(b, min(1, u * 1.3)) + V((.02 + .08 * u * v, .06 + .24 * v, -.85 * v * (.6 + .4 * u))), 6, 9, .008, fringe=lambda u: .1 + .3 * abs(math.sin(u * 15)), back='i_gown')


# ---------------------------------------------------------------- 8 the beast that was a priest
@titan('kaan', 5.6, 'pelvis 6 0 0; spine 14 0 0; chest 14 0 0; head -34 0 0;', leg=1.0, torso=1.14, shoulder=1.72, arm=1.46, chest=1.52, waist=1.08, limb=1.42, fore=1.50, thigh=1.25, hand=2.0, head=1.42, foot=1.6, stance=1.5, hunch=.30, held=1.80, pad=1.35, cape=1.0)
def kaan(s):
    c, h = s.j('chest'), s.j('head')
    paint('k_mane', '#060403', '#2a1c12', '#6e5236', 'fur', 26, .2)
    rnd = random.Random(6)
    # mane: matted ropes of hair over the shoulders and down the back
    for k in range(58):
        a = rnd.uniform(-2.6, 2.6)
        o = V((math.sin(a), math.cos(a), 0))
        p = h.lerp(c + V((0, .05, .25)), rnd.random()) + V((o.x * .15, o.y * .12 + .04, .06))
        l = rnd.uniform(.32, .66)
        s.stamp = 'mane%d' % (k % 5)
        s.horn('chest' if k % 3 else 'head', 'k_mane', [p, p + o * l * .45 + V((0, .03, .03)), p + o * l * .62 + V((0, .05, -l * .75))], .070, .004, 5, 7)
    s.stamp = None
    # what is left of the feathered crown
    for k in range(13):
        a = math.radians(-78 + 13 * k)
        if k in (3, 9, 10):
            continue
        d = V((math.sin(a), .30, math.cos(a) + .1)).normalized()
        o = h + V((math.sin(a) * .13, .10, .28 + .04 * math.cos(a)))
        l = 1.05 - .35 * abs(k - 6) / 6
        s.stamp = 'crown%d' % (k % 3)
        s.blade('head', ('k_green', 'k_red', 'k_pelt')[k % 3], o, o + d * l, (d.z, 0, -d.x), [(0, .012), (.3, .050), (.8, .064, .02), (1, .003, .05)], .007)
    s.stamp = None
    with both(s):
        a, b, d, g = s.j('armU.L'), s.j('armL.L'), s.j('hand.L'), s.j('held.L')
        for k in range(16):
            t = k / 15
            e = V((.6 * math.cos(k * 2.4), .6 * math.sin(k * 2.4), 0))
            q = b.lerp(d, t) + e * .13
            s.stamp = 'fore%d' % (k % 3)
            s.horn('armL.L', 'k_mane', [q, q + e * .10 + V((0, .02, -.10)), q + e * .12 + V((0, .03, -.27))], .050, .003, 5, 6)
        s.stamp = None
        for k in range(4):
            y = -.10 + .066 * k
            s.horn('hand.L', 'bone', [g + V((.02, y, -.07)), g + V((-.02, y - .03, -.17)), g + V((-.10, y - .06, -.22))], .024, .002, 6, 7)
        plate(s, 'clav.L', 'k_jade', 'oldgold', a + V((.02, 0, .10)), .20, 24, 2)
        s.horn('head', 'bone', [h + V((.05, -.30, .16)), h + V((.06, -.33, .04)), h + V((.05, -.31, -.05))], .024, .002, 7, 7)
        chains(s, 'chest', 'oldgold', [c + V((.30, -.16, .24)), c + V((.16, -.30, .02)), c + V((0, -.32, -.06))], .030, .060)
    s.gem('chest', 'k_glow', c + V((0, -.34, -.08)), .034, .060, 6)
    tatters(s, 'pelvis', 'k_green', s.j('pelvis') + V((0, 0, .03)), .23, .19, 10, .66, .14, 7, (0, 360), .10)


# ---------------------------------------------------------------- 9 the bishop who ate the choir
@titan('malakai', 6.6, 'spine 8 0 0; chest 8 0 0; head -10 0 0;', lift=.10, leg=1.30, torso=1.16, shoulder=1.30, arm=1.32, chest=1.42, waist=1.55, limb=1.05, hand=1.55, head=1.16, hunch=.14, held=1.75, halo=1.95, pad=1.3)
def malakai(s):
    c, h, p = s.j('chest'), s.j('head'), s.j('pelvis')
    # two more arms, thin and white, folded in prayer over the belly; two hold censers out
    for q in (-1, 1):
        a = c + V((q * .20, -.16, .04))
        b = a + V((q * .20, -.18, -.30))
        d = c + V((q * .03, -.46, -.16))
        s.sweep('chest', 'paleskin', [a, a.lerp(b, .5), b], [.050, .052, .040], 9)
        s.sweep('chest', 'paleskin', [b, b.lerp(d, .5), d], [.040, .038, .026], 9)
        for k in range(4):
            s.tube('chest', 'paleskin', [d + V((q * .006, -.01, .01 * k)), d + V((-q * .004, -.05, .08 + .012 * k)), d + V((-q * .010, -.05, .17 + .012 * k))], .012, 6, 6)
        a = c + V((q * .26, .18, .26))
        b = a + V((q * .52, .10, .20))
        d = b + V((q * .26, -.50, .14))
        s.sweep('chest', 'b_robe', [a, a.lerp(b, .5) + V((0, 0, .04)), b, b.lerp(d, .3)], [.075, .10, .115, .15], 12)
        s.sweep('chest', 'paleskin', [b, d], [.044, .030], 9)
        for k in range(4):
            s.tube('chest', 'paleskin', [d, d + V((q * .02 * (k - 1.5), -.06, -.02)), d + V((q * .02 * (k - 1.5), -.07, -.10))], .013, 6, 6)
        chains(s, 'chest', 'oldgold', [d + V((0, -.06, -.06)), d + V((0, -.06, -.62))], .022, .046)
        e = d + V((0, -.06, -.76))
        s.sweep('chest', 'oldgold', [e + V((0, 0, z)) for z in (.15, .08, .0, -.08, -.13)], [.02, .085, .115, .085, .03], 12)
        s.ring('chest', 'b_glow', e, (0, 0, 1), .112, .012, 16, 5)
        tatters(s, 'chest', 'b_violet', b.lerp(d, .15), .11, .11, 6, .62, .13, 12, (0, 360), .06)
    # mouths of the choir in the robe
    for x, z, r in ((-.13, -.36, .055), (.11, -.42, .050), (.0, -.62, .060), (-.20, -.66, .046), (.22, -.74, .052)):
        o = p + V((x, -.27 - .10 * (-z), z))
        s.ball('skirtF', 'paleskin', o, r * 1.7, 11, 7, (.85, .45, 1.15))
        s.ball('skirtF', 'void', o + V((0, -r * .62, -r * .4)), r * .60, 9, 6, (.75, .6, 1.25))
        for q in (-1, 1):
            s.ball('skirtF', 'void', o + V((q * r * .62, -r * .64, r * .62)), r * .26, 7, 5, (1.2, .6, .5))
    # candles burn on the shoulders and drip
    with both(s):
        a = s.j('armU.L')
        for k in range(6):
            q = a + V((-.10 + .055 * k, .04 * math.sin(k * 2), .115 - .010 * k))
            l = (.20, .12, .26, .15, .09, .18)[k]
            s.sweep('clav.L', 'bone', [q + V((0, 0, -.04)), q + V((0, 0, l))], [.032, .022], 8)
            s.gem('clav.L', 'b_glow', q + V((0, 0, l + .035)), .012, .035, 5, low=.015)
    sunburst(s, 'halo', 'black', s.j('halo') + V((0, .06, .12)), .66, 1.15, 16, .036, .010, 'oldgold', broken=(3, 9, 10))
    tatters(s, 'pelvis', 'b_robe', p + V((0, 0, .02)), .34, .28, 14, 1.05, .17, 5, (25, 155), .18)


# ---------------------------------------------------------------- 10 the champion nobody came to free
@titan('bron', 7.2, 'spine 6 0 0; chest 6 0 0; head -14 0 0;', leg=.98, torso=1.10, shoulder=1.78, arm=1.24, chest=1.48, waist=1.18, limb=1.12, fore=1.05, thigh=1.12, hand=1.30, head=1.02, foot=1.5, stance=1.6, hunch=.14, held=1.55, pad=1.15)
def bron(s):
    c, h = s.j('chest'), s.j('head')
    # spears of the last hundred challengers
    rnd = random.Random(10)
    for k in range(9):
        p = c + V((rnd.uniform(-.36, .36), .24, rnd.uniform(-.10, .36)))
        d = V((rnd.uniform(-.5, .5), 1, rnd.uniform(.1, .9))).normalized()
        l = rnd.uniform(.6, 1.25)
        s.tube('chest', 'wood', [p - d * .08, p + d * l], .020, 6)
        if k % 2:
            s.horn('chest', 'wood', [p + d * l, p + d * (l + .06), p + d * (l + .10) + V((.03, 0, .02))], .020, .002, 5, 4)
        else:
            s.ring('chest', 'iron', p + d * l * .97, d, .022, .008, 8, 5)
    for q in (-1, 1):                                       # broken shackles
        a, b = s.j('armL.R' if q < 0 else 'armL.L'), s.j('hand.R' if q < 0 else 'hand.L')
        n = 'armL.R' if q < 0 else 'armL.L'
        s.sweep(n, 'iron', [a.lerp(b, .72), a.lerp(b, .96)], [.150, .135], 12, smooth=False)
        chains(s, n, 'iron', [a.lerp(b, .84) + V((q * .14, .0, 0)), a.lerp(b, .9) + V((q * .18, .03, -.30)), a.lerp(b, .9) + V((q * .15, .05, -.72 if q > 0 else -.42))], .044, .086)
    chains(s, 'chest', 'iron', [c + V((-.46, -.10, .30)), c + V((-.10, -.36, .10)), c + V((.36, -.24, -.10)), c + V((.40, .06, -.16))], .046, .090)
    # iron collar and a cage bolted over the helm
    s.sweep('chest', 'iron', [s.j('neck') + V((0, 0, .06)), s.j('neck') + V((0, 0, -.06))], [.185, .205], 14, smooth=False)
    for k in range(9):
        a = TAU * k / 9
        o = V((math.cos(a), math.sin(a), 0))
        s.tube('head', 'iron', [h + o * .175 + V((0, 0, -.05)), h + o * .205 + V((0, 0, .16)), h + o * .15 + V((0, 0, .32)), h + V((0, 0, .40))], .013, 5, 9)
        if k % 2:
            s.horn('head', 'iron', [h + o * .20 + V((0, 0, .18)), h + o * .30 + V((0, 0, .21)), h + o * .36 + V((0, 0, .27))], .024, .002, 5, 5)
    tatters(s, 'pelvis', 'r_crest', s.j('pelvis') + V((0, 0, .03)), .31, .24, 11, .72, .17, 3, (0, 360), .10)
    with both(s):
        s.horn('clav.L', 'iron', [s.j('armU.L') + V(p) for p in ((.02, .0, .14), (.12, .0, .30), (.15, -.04, .52))], .050, .003, 7, 8)


# ---------------------------------------------------------------- 11 the sword that kept its ghost
@titan('hakuren', 5.6, 'spine 8 0 0; chest 8 0 0; head -12 0 0;', leg=1.24, torso=1.06, shoulder=1.50, arm=1.36, chest=1.16, waist=1.02, limb=1.05, hand=1.45, head=1.12, foot=1.2, stance=1.2, hunch=.12, held=1.95, cape=1.1, pad=1.05)
def hakuren(s):
    c, h = s.j('chest'), s.j('head')
    rnd = random.Random(12)
    # white hair to the waist
    for k in range(34):
        a = rnd.uniform(-1.9, 1.9)
        o = V((math.sin(a), math.cos(a) * .9, 0))
        l = rnd.uniform(.75, 1.25)
        p = h + V((o.x * .10, .02 + o.y * .08, .20))
        s.stamp = 'lock%d' % (k % 4)
        s.horn(lambda v: ('head', 'chest', max(0, min(1, (h.z + .02 - v.z) / .25))), 'h_hair', [p, p + o * .12 + V((0, .03, -.05)), p + o * .22 + V((rnd.uniform(-.05, .05), .08, -l * .55)), p + o * .26 + V((rnd.uniform(-.08, .08), .12, -l))], .040, .003, 5, 10)
    s.stamp = None
    with both(s):
        s.horn('head', 'h_mask', [h + V(p) for p in ((.06, -.11, .22), (.13, -.20, .32), (.18, -.20, .52), (.13, -.12, .74))], .034, .002, 8, 14, ridges=.10)
        # laced shoulder boards, one row torn away
        a = s.j('armU.L')
        for r in range(5):
            for k in range(6):
                if r == 4 and k in (1, 4):
                    continue
                s.stamp = 'lame'
                s.box('clav.L' if r < 1 else 'armU.L', 'black', a + V((.10 + .030 * r, -.20 + .080 * k, .10 - .105 * r)), (.028, .076, .120), (0, 12 + 3 * r, 0), bevel=.010)
            s.stamp = None
            s.tube('armU.L' if r else 'clav.L', 'h_pink', [a + V((.118 + .030 * r, -.24, .055 - .105 * r)), a + V((.118 + .030 * r, .24, .055 - .105 * r))], .012, 5)
        tatters(s, 'armL.L', 'h_white', s.j('armL.L'), .09, .10, 6, .70, .14, 14, (0, 360), .08, 'h_pink')
    # the swords of those who came before stand in the back like a fan
    for k in range(5):
        a = math.radians(-52 + 26 * k)
        d = V((math.sin(a), .42, math.cos(a))).normalized()
        impale(s, 'chest', 'steel', 'oldgold', 'h_pink', c + V((math.sin(a) * .14, .20, .14)), d, .95 - .12 * abs(k - 2), .026, 90 - 26 * (k - 2))
    tatters(s, 'pelvis', 'h_hakama', s.j('pelvis') + V((0, 0, .02)), .22, .17, 12, .95, .15, 9, (0, 360), .14, 'h_pink')


# ---------------------------------------------------------------- 12 the lord whose fire went inward
@titan('ignis', 7.6, 'spine 8 0 0; chest 9 0 0; head -20 0 0;', leg=1.08, torso=1.08, shoulder=1.60, arm=1.26, chest=1.42, waist=1.12, limb=1.30, hand=1.55, head=1.08, foot=1.4, stance=1.45, hunch=.16, held=1.42, wing=1.55, pad=1.08)
def ignis(s):
    c, h = s.j('chest'), s.j('head')
    with both(s):
        a = s.j('armU.L')
        s.horn('head', 'g_horn', [h + V(p) for p in ((.08, .02, .24), (.26, .08, .34), (.42, .02, .56), (.40, -.14, .80), (.30, -.26, .90))], .085, .004, 10, 20, ridges=.16)
        s.horn('head', 'g_horn', [h + V(p) for p in ((.10, .0, .10), (.22, .03, .08), (.28, -.08, -.04), (.23, -.22, -.08))], .042, .003, 8, 11, ridges=.12)
        spikes(s, 'clav.L', 'g_horn', a + V((.04, .02, .20)), (.6, .1, 1), 4, .20, .44, .055, curl=(.10, .05, .18))
        for k in range(4):                                  # cracks breathe under the plate
            s.tube('chest', 'g_glow', [c + V((.03 + .06 * k, -.235 + .014 * k, .24 - .02 * k)), c + V((.05 + .07 * k, -.240 + .02 * k, .12)), c + V((.02 + .06 * k, -.225 + .016 * k, .0)), c + V((.05 + .05 * k, -.205 + .015 * k, -.10))], .0075, 5)
    # burnt cloak
    paint('g_ash', '#040303', '#191416', '#54474a', 'cloth', 11, .3)
    cape_ = lambda u, v: V(((u - .5) * (.56 + .50 * v), .27 + .20 * v + .03 * math.cos((u - .5) * 16) * v, s.j('neck').z - .02 - 1.75 * v))
    s.sheet(chain(['cape1', 'cape2', 'cape3'], s.joints), 'g_ash', cape_, 16, 12, .012, fringe=lambda u: .06 + .42 * abs(math.sin(u * 27) * math.sin(u * 11 + 1)))
    s.tube('head', 'g_glow', [h + V((x, -.150 + abs(x) * .5, .03 + .012 * (k % 2))) for k, x in enumerate((-.06, -.036, -.012, .012, .036, .06))], .008, 5)
    # a tail of black vertebrae
    q = spline([s.j('pelvis') + V(p) for p in ((0, .16, .02), (0, .50, -.30), (.16, .92, -.62), (.42, 1.16, -.72), (.66, 1.10, -.60))], 15)
    for k, p in enumerate(q):
        s.ball('pelvis', 'g_horn', p, .105 - .0058 * k, 8, 5, smooth=False)
        if k % 2 == 0 and k < 14:
            s.horn('pelvis', 'g_horn', [p, p + V((0, .04, .13)), p + V((0, .10, .22 - .008 * k))], .036, .002, 5, 5)
    s.blade('pelvis', 'g_horn', q[-1], q[-1] + V((.30, -.16, .14)), (0, 0, 1), [(0, .03), (.35, .075), (1, .002)], .016, 'g_glow')


# ---------------------------------------------------------------- 13 the forest that died standing
@titan('stag_lord', 6.4, 'neck 4 0 0;', top=2.42)
def stag_lord(s):
    h = s.j('head')
    rnd = random.Random(13)
    s.k = dict(head=1)
    with both(s):
        # antlers become dead branches with small lights still hanging
        beam = spline([(.06, -.76, 2.20), (.26, -.52, 2.52), (.66, -.40, 2.80), (.96, -.52, 3.22), (.92, -.74, 3.66)], 16)
        s.horn('head', 'd_horn', beam, .062, .006, 8, 24, ridges=.10)
        for i, d in ((4, (.04, -.40, .22)), (5, (.05, .30, .34)), (7, (.44, -.14, .16)), (8, (.02, -.40, .34)), (10, (.44, .10, .26)), (11, (-.22, -.24, .44)), (13, (.30, -.16, .30)), (14, (-.26, .10, .32))):
            p = beam[i]
            q = p + V(d)
            s.horn('head', 'd_horn', [p, p.lerp(q, .5) + V((0, .03, -.05)), q], .034, .003, 6, 8, ridges=.08)
            m = p.lerp(q, .6)
            s.horn('head', 'd_horn', [m, m + V((d[1] * .30, d[0] * .3, .12)), m + V((d[1] * .42, d[0] * .4, .26))], .016, .002, 5, 6)
            if i % 2:
                l = rnd.uniform(.16, .40)
                s.tube('head', 'darkleather', [m, m + V((0, 0, -l))], .004, 4)
                star(s, 'head', 'd_glow', m + V((0, 0, -l - .05)), .055, 4, .28, thick=.012)
        # ribs stand open, a small light inside
        for k in range(5):
            y = -.22 + .13 * k
            s.horn('chest' if k < 3 else 'pelvis', 'bone', [(.05, y, 1.58), (.25, y - .01, 1.50), (.27, y - .03, 1.28), (.14, y - .06, 1.06)], .026, .010, 7, 10)
        for k in range(3):
            s.horn('chest', 'd_horn', [(.16, -.24 + .10 * k, 1.56), (.26, -.18 + .12 * k, 1.74), (.24, -.10 + .14 * k, 1.98 - .06 * k)], .040, .003, 6, 8, ridges=.1)
    paint('d_moss', '#060a0c', '#26343c', '#6d8a8a', 'fur', 22, .2)
    tatters(s, 'chest', 'd_moss', (0, -.12, 1.42), .24, .30, 14, .66, .12, 4, (0, 360), .06)
    tatters(s, 'pelvis', 'd_moss', (0, .42, 1.46), .24, .26, 11, .56, .12, 6, (0, 360), .06)
    tatters(s, 'neck', 'd_moss', (0, -.62, 1.86), .13, .13, 9, .50, .10, 8, (0, 360), .10)


# ---------------------------------------------------------------- 14 the saint the crystal grew around
@titan('prism_lord', 6.6, top=2.35)
def prism_lord(s):
    s.k = dict(head=1)
    c = V((0, 0, 1.55))
    rnd = random.Random(14)
    # someone is still inside: ribs, a bowed skull, two arms reaching out
    paint('p_a', '#0f0a18', '#43345c', '#a48fc4', 'stone', 5, 1)
    paint('p_b', '#0a0f1a', '#33465f', '#8fb0c9', 'stone', 5, 1)
    paint('p_c', '#160b14', '#54384e', '#c79db4', 'stone', 5, 1)
    paint('p_glow', '#6a3f9c', '#b58be0', '#f3e2ff', glow=True)
    paint('p_bone', '#1d1712', '#8c7f68', '#e2d6ba', 'stone', 14, .5)
    with place(s, Matrix.Translation(c + V((0, -.40, .52))) @ Matrix.Rotation(math.radians(26), 4, 'X') @ Matrix.Scale(1.55, 4) @ Matrix.Translation((0, 0, -1.80))):
        s.ball('core', 'p_bone', (0, .010, 1.835), .108, 14, 9, (.86, 1.06, .98))
        s.sweep('core', 'p_bone', [(0, -.055, 1.80), (0, -.065, 1.755), (0, -.068, 1.715)], [(.062, .048), (.050, .045), (.038, .034)], 12, up=(1, 0, 0), power=2.6)
        for q in (-1, 1):
            s.ball('core', 'void', (q * .036, -.088, 1.812), .026, 8, 6, (1.05, .7, .95))
            s.ball('core', 'p_glow', (q * .036, -.097, 1.808), .010, 7, 5)
    with both(s):
        a, b, d = c + V((.26, -.30, .26)), c + V((.62, -.62, .04)), c + V((.40, -1.02, .24))
        s.sweep('core', 'p_bone', [a, a.lerp(b, .5), b], [.044, .034, .042], 8)
        s.sweep('core', 'p_bone', [b, b.lerp(d, .5), d], [.036, .028, .030], 8)
        for k in range(4):
            f = V((-.05 + .035 * k, -.10, .02))
            s.horn('core', 'p_bone', [d, d + f, d + f * 1.7 + V((0, -.02, -.06))], .016, .003, 6, 7)
        for k in range(3):
            s.horn('core', 'p_bone', [c + V((.02, -.46, .20 - .10 * k)), c + V((.20, -.44, .18 - .10 * k)), c + V((.28, -.28, .12 - .10 * k))], .022, .008, 6, 8)
    # reef of crystals, much larger on top
    for k in range(26):
        a = k * 2.39996
        t = k / 25
        d = V((math.cos(a) * (1 - .55 * t), math.sin(a) * (1 - .55 * t) + .15, .35 + 1.2 * t)).normalized()
        l = rnd.uniform(.55, .95) * (.8 + .6 * t)
        if d.y < -.5:
            continue
        s.gem('core', ('p_a', 'p_b', 'p_c')[k % 3], c + d * (.28 + l * .30), .085 + .03 * rnd.random(), l * .75, 6, d, low=l * .6)
    for k in range(12):
        a = k * 2.39996
        d = V((math.cos(a) * .6, math.sin(a) * .6, -1)).normalized()
        s.gem('core', ('p_b', 'p_a')[k % 2], c + d * .48, .065, rnd.uniform(.35, .75), 6, d, low=.3)
    # the shards are blades now
    for i in range(6):
        p = s.j('shard%d' % i)
        d = V((p.x, p.y, 0)).normalized()
        m = ('p_a', 'p_b', 'p_c')[i % 3]
        s.blade('shard%d' % i, m, p + d * .25 + V((0, 0, .85)), p + d * .25 + V((0, 0, -1.05)), (-d.y, d.x, 0), [(0, .002), (.25, .10), (.5, .13), (1, .002)], .060, 'p_glow')
    ax = V((-.45, .2, 1)).normalized()
    x = ax.orthogonal().normalized()
    y = ax.cross(x)
    for k in range(16):
        a = TAU * k / 16
        o = x * math.cos(a) + y * math.sin(a)
        if k in (4, 5, 11):
            continue
        s.gem('ringC', 'p_b' if k % 2 else 'p_c', c + o * 1.42, .050, .24, 5, o, low=.12)


# ---------------------------------------------------------------- 15 the mountain that would not cool
@titan('tyrant_lord', 7.4, '', clips='brute', fresh=True)
def tyrant_lord(s):
    s.joints = dict(HULK)
    s.k = dict(head=1.0)
    paint('l_rock', '#050404', '#211c1c', '#5c5250', 'stone', 6, .7)
    paint('l_crust', '#080505', '#33241f', '#7a5a4c', 'stone', 8, .7)
    paint('l_glow', '#7a0d00', '#e8400a', '#ffb347', glow=True)
    m = ('l_rock', 'l_rock', 'l_crust')
    c = V((0, .02, 1.44))
    s.ball('chest', 'l_glow', c, .40, 18, 12, (1.10, .80, .86))
    s.ball('spine', 'l_glow', (0, .03, 1.10), .27, 14, 9, (1.08, .92, .9))
    hole = lambda p: (p - V((0, -.36, 1.40))).length < .13
    crust(s, 'chest', m, c, (.47, .35, .37), 30, 1, 1.02, .075, hole)
    crust(s, 'spine', m, (0, .03, 1.10), (.32, .28, .25), 17, 2, 1.0, .060)
    crust(s, 'pelvis', m, (0, .05, .92), (.30, .25, .17), 14, 3, 1.02, .060)
    # a furnace mouth where the heart was
    s.ring('chest', 'l_crust', (0, -.335, 1.40), (0, 1, 0), .145, .034, 12, 5)
    s.gem('chest', 'l_glow', (0, -.33, 1.40), .10, .11, 8)
    rnd = random.Random(15)
    # head sunk between the shoulders, crowned with basalt
    s.ball('head', 'l_glow', (0, -.36, 1.76), .135, 12, 8)
    crag(s, 'head', 'l_rock', [(0, -.20, 1.80), (0, -.32, 1.90), (0, -.46, 1.885), (0, -.55, 1.835)], [(.15, .10), (.185, .11), (.165, .085), (.11, .05)], 4, 9, .10)
    crag(s, 'head', 'l_crust', [(0, -.22, 1.66), (0, -.40, 1.635), (0, -.56, 1.655)], [(.14, .06), (.165, .070), (.12, .045)], 6, 9, .10)
    for x in range(7):
        s.horn('head', 'l_rock', [((x - 3) * .042, -.555 + abs(x - 3) * .016, 1.665), ((x - 3) * .044, -.575 + abs(x - 3) * .016, 1.735 + .02 * (x % 2))], .020, .002, 5, 3)
    for k in range(9):
        a = math.radians(-72 + 18 * k)
        l = .46 - .18 * abs(k - 4) / 4 - (.10 if k % 2 else 0)
        o = V((math.sin(a) * .15, -.30, 1.93 + .02 * math.cos(a)))
        s.gem('head', 'l_rock', o + V((math.sin(a) * l * .3, .05, l * .35)), .046, l * .7, 5, (math.sin(a) * .7, .16, 1), low=l * .4)
    with both(s):
        s.ball('head', 'void', (.070, -.512, 1.79), .034, 8, 5, (1.25, .5, .7))
        s.ball('head', 'l_glow', (.070, -.526, 1.79), .019, 8, 5, (1.5, .5, .5))
        a, b, d, h = s.j('armU.L'), s.j('armL.L'), s.j('hand.L'), s.j('held.L')
        s.tube('armU.L', 'l_glow', [a, b], .135, 10)
        s.tube('armL.L', 'l_glow', [b, d], .165, 10)
        s.ball('armU.L', 'l_glow', a, .20, 12, 8)
        s.ball('armL.L', 'l_glow', b, .15, 12, 8)
        crust(s, 'clav.L', m, a + V((.02, .01, .07)), (.31, .30, .27), 13, 5, 1.04, .085)
        crust_limb(s, 'armU.L', m, a.lerp(b, .25), a.lerp(b, .95), .165, .150, 2, 5, 6, .060, long=1.15)
        crust_limb(s, 'armL.L', m, b.lerp(d, .06), b.lerp(d, 1.0), .185, .230, 3, 5, 7, .075, long=1.2)
        for k in range(4):                                  # basalt columns out of the shoulder
            q = a + V((-.06 + .09 * k, .05 - .03 * k, .26))
            s.gem('clav.L', 'l_rock', q, .070, .38 - .05 * k, 6, (.25 + .22 * k, .10, 1), low=.14)
        s.ball('hand.L', 'l_glow', h + V((0, 0, .05)), .19, 10, 7)
        crust(s, 'hand.L', m, h + V((.02, .01, .07)), (.23, .25, .21), 11, 8, 1.0, .070)
        for k in range(4):
            y = -.17 + .112 * k
            crag(s, 'hand.L', 'l_rock', [h + V((.13, y, .02)), h + V((.12, y - .01, -.14)), h + V((.0, y - .01, -.21)), h + V((-.11, y, -.15))], [.066, .064, .056, .040], k, 6, .10)
        crag(s, 'hand.L', 'l_rock', [h + V((-.06, -.18, .12)), h + V((-.16, -.23, .0)), h + V((-.13, -.18, -.12))], [.066, .058, .040], 9, 6, .10)
        a, b, d = s.j('thigh.L'), s.j('shin.L'), s.j('foot.L')
        s.tube('thigh.L', 'l_glow', [a, b], .135, 9)
        s.tube('shin.L', 'l_glow', [b, d], .125, 9)
        crust_limb(s, 'thigh.L', m, a.lerp(b, .0), a.lerp(b, 1), .165, .150, 2, 5, 11, .060)
        crust_limb(s, 'shin.L', m, b.lerp(d, .0), b.lerp(d, 1), .150, .175, 2, 5, 12, .065)
        crag(s, 'foot.L', 'l_rock', [d + V((0, .12, -.03)), d + V((0, -.04, -.01)), d + V((0, -.24, -.045)), d + V((0, -.31, -.07))], [(.11, .09), (.17, .11), (.17, .075), (.09, .045)], 3, 8, .08)
        # vents on the back
        for k, (x, y, z, r, l) in enumerate(((.17, .28, 1.70, .15, .52), (.40, .22, 1.70, .10, .34), (.12, .36, 1.42, .12, .36))):
            o, e = V((x, y, z)), V((x * .9, .62, 1)).normalized()
            crag(s, 'chest', 'l_rock', [o - e * .12, o + e * l * .5, o + e * l], [r * 1.35, r * .95, r * .62], k + 2, 8, .16)
            s.ball('chest', 'l_glow', o + e * (l - .04), r * .56, 9, 6)


# ---------------------------------------------------------------- 16 the thing the marsh prays to
@titan('eye_lord', 6.6, top=2.40)
def eye_lord(s):
    s.k = dict(head=1)
    c = V((0, 0, 1.75))
    rnd = random.Random(16)
    paint('o_pale', '#1a1718', '#8f7f7c', '#dccdc4', 'skin', 9, .15)
    # hands grew where lashes should be, and a crown of drowned antlers
    for k in range(11):
        a = math.radians(-100 + 20 * k)
        o = c + V((math.sin(a) * .56, .12, math.cos(a) * .56))
        l = .78 - .22 * abs(k - 5) / 5
        e = o + V((math.sin(a) * l * .8, .10, math.cos(a) * l * .8 + .18))
        s.horn('body', 'o_tooth', [o, o.lerp(e, .5) + V((math.sin(a) * .10, .08, -.04)), e], .062, .004, 7, 12, ridges=.12)
        m = o.lerp(e, .55)
        s.horn('body', 'o_tooth', [m, m + V((math.cos(a) * .12, -.04, .10)), m + V((math.cos(a) * .16, -.05, .26))], .024, .002, 5, 6)
    with both(s):
        for k in range(4):
            a = math.radians(38 + 34 * k)
            o = c + V((math.sin(a) * .62, -.02, math.cos(a) * .60))
            b = o + V((math.sin(a) * .34, -.26, math.cos(a) * .26 + .06))
            d = b + V((-.10, -.34, -.05 - .06 * k))
            s.sweep('body', 'o_pale', [o, o.lerp(b, .5) + V((0, .03, .03)), b], [.060, .050, .042], 9)
            s.sweep('body', 'o_pale', [b, b.lerp(d, .5), d], [.042, .038, .028], 9)
            for j in range(5):
                f = V((-.055 + .028 * j, -.09 + .012 * abs(j - 2), .012))
                s.horn('body', 'o_pale', [d, d + f, d + f * 1.6 + V((0, -.02, -.055))], .015, .004, 6, 7)
    for k in range(15):
        a = k * 2.39996
        d = V((math.cos(a), abs(math.sin(a)) * .9 + .25, rnd.uniform(-.7, .9))).normalized()
        p = c + d * .62
        r = rnd.uniform(.045, .095)
        s.ball('body', 'o_white', p, r, 10, 7)
        s.ball('body', 'o_glow' if k % 3 == 0 else 'void', p + d * r * .72, r * .46, 8, 5)
        s.ring('body', 'o_flesh', p + d * r * .2, d, r * 1.02, r * .34, 11, 5)
    paint('o_weed', '#030605', '#16241f', '#4c6a58', 'cloth', 14, .3)
    tatters(s, 'body', 'o_weed', c + V((0, .10, -.26)), .50, .46, 16, 1.10, .13, 7, (0, 360), .05)


# ---------------------------------------------------------------- 17 the bride of a dead moon
@titan('empress_lord', 7.2, 'spine 3 0 0; chest 2 0 0; head 12 0 0;', lift=.18, leg=1.50, torso=1.04, shoulder=1.16, arm=1.46, chest=1.02, waist=1.10, limb=.86, hand=1.5, head=1.02, held=1.95, halo=1.75, wing=1.55, cape=1.35, pad=1.1)
def empress_lord(s):
    c, h, p, o = s.j('chest'), s.j('head'), s.j('pelvis'), s.j('halo')
    drop(s, 'halo')
    paint('e_moon', '#1d2030', '#7d8499', '#e2e6f0', 'stone', 5, .9)
    paint('e_disc', '#23222b', '#8f8d94', '#d9d5cf', 'stone', 3.2, .6)
    crescent(s, 'halo', 'e_disc', o + V((0, .10, .02)), 1.34, .040, 'e_glow', 205, bite=.90, shift=.24)
    s.ring('halo', 'e_glow', o + V((0, .10, .02)), (0, 1, 0), 1.20, .009, 56, 5, arc=(30, 330), x=(1, 0, 0))
    for k, (q, r) in enumerate(((-128, 1.52), (-96, 1.46), (-62, 1.54), (58, 1.50), (92, 1.45), (124, 1.55))):
        q = math.radians(q)
        s.ball('halo', ('e_moon', 'e_glow')[k % 2], o + V((math.sin(q) * r, .10, math.cos(q) * r)), .062 - .010 * (k % 3), 12, 8)
    # a wedding veil gone to threads
    s.sheet(lambda v: ('head', 'cape1', max(0, min(1, (h.z - .02 - v.z) / .30))), 'e_gown', lambda u, v: h + V((math.sin(lerp(-2.0, 2.0, u)) * (.13 + .34 * v), math.cos(lerp(-2.0, 2.0, u)) * (.14 + .22 * v) + .05 * v, .28 - 1.55 * v)), 16, 12, .007, fringe=lambda u: .10 + .45 * abs(math.sin(u * 21) * math.sin(u * 8 + 1)))
    s.sheet('head', 'e_night', lambda u, v: h + V((math.sin(lerp(-1.2, 1.2, u)) * .125, -math.cos(lerp(-1.2, 1.2, u)) * .142, .225 - .20 * v)), 9, 5, .007, fringe=lambda u: .05 + .3 * abs(math.sin(u * 14)))
    for k in range(9):
        a = math.radians(-64 + 16 * k)
        l = .66 - .34 * abs(k - 4) / 4 - (.12 if k % 2 else 0)
        q = h + V((math.sin(a) * .105, -.03, .255))
        s.blade('head', 'e_moon', q, q + V((math.sin(a) * l * .5, .03, l)), (1, 0, 0), [(0, .010), (.3, .018), (1, .001)], .006, 'e_glow' if k == 4 else None)
    with both(s):
        a, b = s.j('armU.L'), s.j('armL.L')
        s.sheet(bend('armU.L', 'armL.L', b.z, .08), 'e_night', lambda u, v: a.lerp(b, min(1, u * 1.25)) + V((.02 + .10 * u * v, .06 + .30 * v, -1.05 * v * (.6 + .4 * u))), 7, 10, .008, fringe=lambda u: .1 + .35 * abs(math.sin(u * 19)), back='e_gown')
        # moth wings below the ice ones
        r = s.j('wing.L')
        for k, (x, z, l, w) in enumerate(((.80, -.10, 1.25, .30), (.62, -.70, 1.15, .24))):
            d = V((x, .22, z)).normalized()
            s.sheet('wing.L', 'e_gown', lambda u, v, d=d, l=l, w=w: r + d * l * u + V((0, .03 * math.sin(v * 9 + u * 5), (v - .5) * 2 * w * math.sin(min(1, u * 1.15) * math.pi) ** .7)), 10, 7, .008, back='e_night')
            s.horn('wing.L', 'e_moon', [r, r + d * l * .5 + V((0, 0, .05)), r + d * l], .022, .003, 6, 8)
            s.ball('wing.L', 'e_glow', r + d * l * .62 + V((0, -.02, 0)), .060, 10, 5, (1, .2, 1))
    tatters(s, 'pelvis', 'e_gown', p + V((0, 0, .0)), .24, .20, 15, 1.45, .17, 17, (0, 360), .16, 'e_night')


# ---------------------------------------------------------------- 18 the star that chose to be a knight
@titan('fallen_lord', 9.6, 'spine 5 0 0; chest 5 0 0; head -8 0 0;', leg=1.22, torso=1.08, shoulder=1.52, arm=1.26, chest=1.32, waist=1.06, limb=1.20, hand=1.45, head=1.02, foot=1.25, stance=1.3, hunch=.08, held=1.42, halo=1.95, wing=1.75, pad=1.05, cape=1.15)
def fallen_lord(s):
    c, h, o = s.j('chest'), s.j('head'), s.j('halo')
    # the right wing burnt down to its bones
    keep = []
    for part in s.parts:
        if part[0] == 'wing2.R' or part[0] == 'wingD.R':
            continue
        keep.append(part)
    s.parts = keep
    r, t = s.j('wing.R'), s.j('wing2.R')
    for k in range(7):
        a = math.radians(14 + 17 * k)
        d = V((-math.sin(a), .10, math.cos(a)))
        l = 1.75 * (.62 + .38 * math.sin(math.pi * (.25 + k / 10))) * (1 if k % 3 else .7)
        q = t + d * l
        s.horn('wing2.R', 'f_plate', [t, t + d * l * .5 + V((-.03, .04, .05)), q], .040, .004, 6, 10, ridges=.10)
        if k % 2:
            s.gem('wing2.R', 'f_glow', q, .020, .05, 5)
    # cracks full of night sky, a wound that shines
    s.tube('chest', 'f_star', [c + V(p) for p in ((.05, -.255, .28), (.13, -.250, .17), (.08, -.262, .08), (.19, -.225, -.02), (.14, -.205, -.13))], .013, 6)
    s.tube('chest', 'f_star', [c + V(p) for p in ((.13, -.250, .17), (.24, -.205, .19), (.30, -.140, .13))], .010, 5)
    s.tube('head', 'f_star', [h + V(p) for p in ((.05, -.140, .22), (.02, -.150, .14), (.055, -.140, .07))], .007, 5)
    with both(s):
        a = s.j('armU.L')
        plate(s, 'clav.L', 'f_ivory', 'f_plate', a + V((.02, 0, .10)), .225, 20, 3)
        for k in range(4):
            s.blade('clav.L', 'f_plate', a + V((.05, -.10 + .07 * k, .20)), a + V((.34 + .03 * k, -.10 + .12 * k, .66 - .06 * k)), (0, 1, 0), [(0, .024), (.3, .040), (1, .001)], .010, 'f_ivory')
    for k in range(7):                                      # crown of the fallen: long uneven rays
        a = math.radians(-57 + 19 * k)
        l = .78 - .36 * abs(k - 3) / 3 - (.14 if k % 2 else 0)
        if k == 4:
            l *= .5
        q = h + V((math.sin(a) * .105, .02, .27))
        s.blade('head', 'f_plate', q, q + V((math.sin(a) * l * .55, .05, math.cos(a) * l)), (math.cos(a), 0, -math.sin(a)), [(0, .014), (.25, .030), (1, .001)], .008, 'f_ivory')
    tatters(s, 'pelvis', 'f_night', s.j('pelvis') + V((0, 0, .03)), .23, .18, 12, 1.05, .16, 18, (0, 360), .14)
    sunburst(s, 'halo', 'f_plate', o + V((0, .06, .05)), .82, 1.32, 14, .034, .010, 'f_glow', arc=(-150, 95), broken=(2, 9))