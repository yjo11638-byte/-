"""The bosses of Aetherfall. Each function fills a Sculpt; the key is the boss number used by the data pack."""
from wear import *
from regal import *
from heads import *

BOSSES = {}


def boss(number, name, scale=1.0, clips='sword'):
    """scale: size in game. clips: which set of humanoid moves the boss uses."""
    def wrap(fn):
        BOSSES[name] = dict(number=number, make=fn, scale=scale, clips=clips)
        return fn
    return wrap


@boss(1, 'valgar', 1.45, 'heavy')
def valgar(s):
    paint('v_plate', '#12090a', '#4a4d58', '#c9d2de', 'metal', 13, .9)
    paint('v_red', '#1c0305', '#7d1219', '#d8473d', 'cloth', 10, .35)
    paint('v_glow', '#ff2a10', '#ff4a1c', '#ffd08a', glow=True)
    torso(s, 'black', 1.08, 1.08)
    arms(s, 'black', 'black', 1.15)
    hands(s, 'v_plate', 1.18)
    legs(s, 'black', 'black', 'v_plate', 1.12)
    cuirass(s, 'v_plate', 'bronze', 1.14, 1.14, gem='v_glow')
    gorget(s, 'v_plate', 'bronze', 1.12)
    pauldrons(s, 'v_plate', 'bronze', 1.42, 3, spikes='iron', out=.02, up=.01)
    vambraces(s, 'v_plate', 'bronze', 1.2)
    greaves(s, 'v_plate', 'bronze', 1.14)
    belt(s, 'darkleather', 'bronze', 1.12, 'v_glow')
    tassets(s, 'v_plate', 'bronze', 1.12, 1.15)
    loincloth(s, 'v_red', 'bronze', .22, .58, ragged=.0)
    cape(s, 'v_red', None, .46, 1.36, ragged=.30, lining='black')
    fur_collar(s, 'fur', .235, 1.56, size=1.05)

    def crest():
        with both(s):
            s.horn('head', 'bone', [(.085, .0, 1.88), (.17, .01, 1.91), (.235, -.03, 1.99), (.225, -.085, 2.10)], .036, .003, 9, 12, ridges=.10)
    helm(s, 'v_plate', 'bronze', glow='v_glow', crest=crest, w=1.05)
    greatsword(s, 'v_plate', 'steel', 'bronze', 'darkleather', 'v_glow', 1.32, .078, glow='v_glow')


# ---------------------------------------------------------------- extra bones
def rig_with(*extra, base=None):
    j = dict(base or JOINTS)
    for n, p, q in extra:
        j[n] = (p, q)
        if n.endswith('.L'):
            j[n[:-1] + 'R'] = ((-p[0], p[1], p[2]), q[:-1] + 'R' if q.endswith('.L') else q)
    return j


WINGS = (('wing.L', (.10, .16, 1.46), 'chest'), ('wing2.L', (.52, .24, 1.62), 'wing.L'))


def star(s, bone, mat, c, r, points=8, inner=.32, ux=(1, 0, 0), uy=(0, 0, 1), thick=.02):
    out = []
    for k in range(points * 2):
        a = math.pi * k / points
        q = r * (inner if k % 2 else (1 if k % 4 == 0 else .62))
        out.append((math.sin(a) * q, math.cos(a) * q))
    s.slab(bone, mat, out, c, ux, uy, thick, .001, r * .05)


def crescent(s, bone, mat, c, r, thick=.03, edge=None, turn=0, bite=.72, shift=.42, ux=(1, 0, 0), uy=(0, 0, 1)):
    out = []
    a0 = 2.35
    for k in range(15):
        a = lerp(-a0, a0, k / 14)
        out.append((math.sin(a) * r, -math.cos(a) * r))
    lim = math.acos(max(-1, min(1, (math.cos(a0) * -r - shift * r) / (bite * r))))
    for k in range(13):
        a = lerp(lim, -lim, (k + 1) / 14)
        out.append((math.sin(a) * bite * r * (math.sin(a0) * r / max(.01, math.sin(lim) * bite * r)), shift * r + math.cos(a) * bite * r * -1 if False else shift * r - math.cos(math.pi - a) * -bite * r))
    q = math.radians(turn)
    s.slab(bone, mat, [(x * math.cos(q) - y * math.sin(q), x * math.sin(q) + y * math.cos(q)) for x, y in out], c, ux, uy, thick, .001, r * .06, edge)


def shards(s, mat, spots, seed=1):
    """Loose crystals: (bone, centre, size)."""
    rnd = random.Random(seed)
    for bone, c, r in spots:
        s.gem(bone, mat, c, r * .42, r, 6, (rnd.uniform(-.3, .3), rnd.uniform(-.3, .3), 1), low=r * rnd.uniform(.6, 1))


def rockpile(s, bone, mat, c, size, seed, squash=(1, 1, 1), rough=.22, n=9, rows=6):
    """One boulder: a ball pushed about by noise and cut flat."""
    c = V(c)
    verts, faces = [], []
    for i in range(rows + 1):
        p = math.pi * i / rows
        for k in range(n):
            a = TAU * k / n
            d = V((math.sin(p) * math.cos(a), math.sin(p) * math.sin(a), -math.cos(p)))
            q = 1 + rough * noise.noise(d * 1.9 + V((seed * 3.7, seed * 1.3, seed)) ) * 2
            verts.append(c + V((d.x * size * squash[0] * q, d.y * size * squash[1] * q, d.z * size * squash[2] * q)))
    for i in range(rows):
        for k in range(n):
            a, b = i * n + k, i * n + (k + 1) % n
            faces.append((a, b, b + n, a + n))
    s.add(bone, mat, verts, faces, False)


# ---------------------------------------------------------------- 0 ruin sentinel
@boss(0, 'sentinel', 1.25, 'heavy')
def sentinel(s):
    paint('s_rock', '#15171a', '#565c5e', '#b9c2bd', 'stone', 9, .8, wear=.7)
    paint('s_glow', '#1ad2c0', '#35ffd9', '#d6fff4', glow=True)
    torso(s, 's_rock', 1.05, 1.1)
    rockpile(s, 'chest', 's_rock', (0, -.01, 1.42), .27, 1, (1.05, .74, .72), .10, 12, 7)
    s.box('spine', 's_rock', (0, 0, 1.19), (.30, .22, .12), bevel=.03)
    s.box('pelvis', 's_rock', (0, 0, 1.03), (.37, .27, .16), bevel=.04)
    s.gem('chest', 's_glow', (0, -.205, 1.44), .050, .085, 6)
    for q in (-1, 1):
        s.tube('chest', 's_glow', [(q * .05, -.205, 1.45), (q * .12, -.185, 1.50), (q * .19, -.14, 1.49)], .008, 5)
    s.box('head', 's_rock', (0, -.01, 1.80), (.23, .25, .27), bevel=.045, taper=(.80, .86))
    s.box('head', 'void', (0, -.132, 1.80), (.17, .03, .045), bevel=.01)
    eyes(s, 's_glow', 1.80, .042, -.146, .015, .1)
    s.box('head', 's_rock', (0, -.135, 1.85), (.22, .05, .04), bevel=.012)
    s.horn('head', 'oldgold', [(0, -.13, 1.87), (0, -.13, 1.97), (0, -.02, 2.02), (0, .09, 1.96)], .022, .008, 6, 9)
    with both(s):
        a, b, c = s.j('armU.L'), s.j('armL.L'), s.j('hand.L')
        rockpile(s, 'clav.L', 's_rock', a + V((.03, 0, .04)), .165, 2, (1, 1, .85), .14)
        s.sweep('armU.L', 's_rock', [a, a.lerp(b, .5), b + V((0, 0, .03))], [.075, .085, .066], 8, smooth=False)
        s.sweep('armL.L', 's_rock', [b, b.lerp(c, .4), c + V((0, 0, -.01))], [.066, .102, .078], 8, smooth=False)
        s.ring('armL.L', 's_glow', b.lerp(c, .62), c - b, .094, .009, 14, 5)
        a, b, c = s.j('thigh.L'), s.j('shin.L'), s.j('foot.L')
        s.sweep('thigh.L', 's_rock', [a, a.lerp(b, .5), b + V((0, 0, .04))], [.115, .112, .085], 8, smooth=False)
        s.sweep('shin.L', 's_rock', [b + V((0, 0, .02)), b.lerp(c, .5), c + V((0, 0, .02))], [.085, .108, .088], 8, smooth=False)
        rockpile(s, 'shin.L', 's_rock', b + V((0, -.05, .01)), .078, 5, (1, .8, 1), .12, 8, 5)
        s.box('foot.L', 's_rock', c + V((0, -.05, -.03)), (.17, .28, .13), bevel=.035)
    hands(s, 's_rock', 1.55)
    loincloth(s, 'oldgold', None, .17, .42, ragged=.35)
    with hold(s) as b:
        pole(s, b, 's_rock', 'oldgold', -.55, .95, .022, 5)
        s.slab(b, 's_rock', [(.02, -.10), (.16, -.20), (.30, -.18), (.34, .02), (.29, .22), (.15, .19), (.02, .10)], (0, 0, .82), (1, 0, 0), (0, 0, 1), .035, .004, .05, 'steel')
        s.box(b, 'oldgold', (0, 0, .82), (.10, .10, .26), bevel=.02)
        s.box(b, 's_rock', (-.12, 0, .82), (.18, .14, .16), bevel=.03)
        for y in (-1, 1):
            s.gem(b, 's_glow', (0, y * .054, .82), .030, .05, 6)


# ---------------------------------------------------------------- 2 the seer who lost the stars
@boss(2, 'seraphine', 1.25, 'caster')
def seraphine(s):
    paint('se_robe', '#060a20', '#25356f', '#7f9ce0', 'cloth', 9, .3)
    paint('se_white', '#3b4460', '#b9c4dc', '#ffffff', 'cloth', 9, .3)
    paint('se_glow', '#35b6ff', '#7fdcff', '#ffffff', glow=True)
    paint('se_hair', '#4a5672', '#b8c6e2', '#ffffff', 'fur', 30, .2)
    torso(s, 'se_robe', .86, .92)
    arms(s, 'se_robe', 'paleskin', .82)
    hands(s, 'paleskin', .82)
    head(s, 'paleskin', .94)
    face(s, 'paleskin', 'void', 'se_glow', .94)
    robe(s, 'se_robe', 'silver', .37, .34, .02, 9)
    robe(s, 'se_white', 'silver', .30, .25, .48, 7)
    sleeves(s, 'se_robe', 'silver', .115)
    belt(s, 'silver', 'silver', .92, 'se_glow')
    hood(s, 'se_white', 'silver', .06, w=.98, dark='paleskin')
    for q in (-1, 1):
        s.horn('head', 'se_hair', [(q * .075, -.085, 1.86), (q * .095, -.10, 1.72), (q * .085, -.135, 1.50), (q * .095, -.125, 1.25)], .030, .004, 6, 10)
    with both(s):
        s.ball('head', 'void', (.034, -.106, 1.800), .017, 8, 5, (1.3, .5, .7))
        s.ball('head', 'se_glow', (.034, -.113, 1.800), .0085, 6, 4, (1.6, .6, .7))
    s.horn('head', 'paleskin', [(0, -.112, 1.81), (0, -.132, 1.77), (0, -.112, 1.755)], .009, .010, 6, 5)
    s.gem('head', 'se_glow', (0, -.128, 1.885), .014, .028, 6)
    # broken star ring behind her
    s.ring('halo', 'silver', (0, .20, 1.86), (0, 1, 0), .37, .012, 30, 6, arc=(-62, 205), x=(1, 0, 0))
    s.ring('halo', 'se_glow', (0, .20, 1.86), (0, 1, 0), .325, .005, 30, 5, arc=(-50, 190), x=(1, 0, 0))
    for k in range(8):
        a = math.radians(-50 + 34 * k)
        c = V((math.cos(a) * .37, .20, 1.86 + math.sin(a) * -.37))
        star(s, 'halo', 'se_glow' if k % 2 else 'silver', c, .10 if k % 2 == 0 else .065, 4, .24)

    def top(b):
        s.ring(b, 'silver', (0, 0, .16), (0, 1, 0), .13, .011, 22, 6)
        star(s, b, 'se_glow', (0, 0, .16), .155, 4, .26, thick=.03)
        for q in (-1, 1):
            s.horn(b, 'silver', [(0, 0, -.02), (q * .10, 0, .0), (q * .17, 0, .10), (q * .13, 0, .21)], .014, .003, 6, 9)
    staff(s, 'silver', 'gold', top)


# ---------------------------------------------------------------- 3 lord of oblivion
@boss(3, 'morgas', 1.4, 'scythe')
def morgas(s):
    paint('m_robe', '#020708', '#10282b', '#3f7a78', 'cloth', 10, .3)
    paint('m_glow', '#00c8a8', '#3effd0', '#e6fff6', glow=True)
    paint('m_bone', '#28251c', '#9c9478', '#ece6cc', 'stone', 14, .6)
    torso(s, 'm_robe', .92, .92)
    for i in range(5):
        z = 1.50 - i * .055
        with both(s):
            s.tube('chest', 'm_bone', [(.012, -.150, z), (.09, -.150 + .006 * i, z + .012), (.155, -.085, z + .006), (.175, .02, z - .012)], .013, 6, 8)
    s.tube('chest', 'm_bone', [(0, -.152, 1.52), (0, -.158, 1.25)], .015, 6)
    arms(s, 'm_robe', 'm_bone', .72)
    hands(s, 'm_bone', .95, claws='m_bone')
    robe(s, 'm_robe', None, .38, .36, .02, 9, ragged=.42)
    robe(s, 'black', None, .30, .28, .30, 7, ragged=.5, seed=8)
    sleeves(s, 'm_robe', None, .13, .22)
    skull(s, 'm_bone', 'm_glow', w=1.05)
    s.sweep('neck', 'm_bone', [(0, .02, 1.58), (0, .01, 1.72)], [.030, .030], 8)
    crown(s, 'oldgold', 'm_glow', .108, 1.905, 9, .15, lean=.12)
    pauldrons(s, 'black', 'oldgold', 1.15, 2, spikes='m_bone')
    gorget(s, 'black', 'oldgold', 1.05)
    cape(s, 'm_robe', None, .52, 1.46, ragged=.45, folds=6, lining='black')
    belt(s, 'black', 'oldgold', .98, 'm_glow')
    s.gem('chest', 'm_glow', (0, -.172, 1.40), .026, .040, 6)
    for k in range(5):
        a = math.radians(-60 + 30 * k)
        s.horn('halo', 'black', [(math.sin(a) * .10, .20, 1.62 + math.cos(a) * .05), (math.sin(a) * .28, .25, 1.66 + math.cos(a) * .22), (math.sin(a) * .36, .19, 1.70 + math.cos(a) * .44)], .026, .002, 6, 8)
    scythe(s, 'black', 'm_glow', 'oldgold', 'wood', 'm_glow', 1.12)


# ---------------------------------------------------------------- 4 rift hunter
@boss(4, 'neria', 1.22, 'archer')
def neria(s):
    paint('n_cloth', '#0a0414', '#3a1f5c', '#9466d0', 'cloth', 10, .35)
    paint('n_leather', '#0c0810', '#2f2438', '#7a6490', 'leather', 24, .6)
    paint('n_glow', '#a02aff', '#d47bff', '#ffffff', glow=True)
    torso(s, 'n_leather', .88, .92)
    arms(s, 'n_cloth', 'n_leather', .86)
    hands(s, 'n_leather', .9)
    legs(s, 'n_leather', 'n_leather', 'black', .90)
    cuirass(s, 'n_leather', 'silver', .90, .94, gem='n_glow')
    with both(s):
        s.tube('chest', 'silver', [(.20, -.06, 1.50), (.08, -.155, 1.38), (-.04, -.165, 1.27)], .010, 5, 7)
    pauldrons(s, 'black', 'silver', .92, 3)
    vambraces(s, 'black', 'silver', .92, fin='black')
    greaves(s, 'black', 'silver', .90)
    belt(s, 'n_leather', 'silver', .93, 'n_glow')
    tassets(s, 'n_leather', 'silver', .92, 1.1)
    loincloth(s, 'n_cloth', 'silver', .17, .62)
    hood(s, 'n_cloth', 'silver', .10, w=.96)
    eyes(s, 'n_glow', 1.80, .034, -.098, .012, .32)
    s.sweep('head', 'n_cloth', [(0, -.02, 1.765), (0, -.025, 1.70), (0, -.02, 1.655)], [(.092, .100), (.084, .096), (.070, .080)], 14, up=(1, 0, 0), cap=(False, False))
    cape(s, 'n_cloth', None, .42, 1.30, ragged=.38, folds=4, lining='black')
    # quiver of rift arrows
    s.tube('chest', 'n_leather', [(-.10, .19, 1.20), (.13, .21, 1.62)], .058, 10)
    s.ring('chest', 'silver', (.13, .21, 1.62), (.48, .04, .88), .060, .009, 14, 5)
    for k in range(6):
        o = V((.13 + .03 * math.cos(k * 1.05), .21 + .03 * math.sin(k * 1.05), 1.62))
        s.tube('chest', 'silver', [o, o + V((.075, .006, .15))], .004, 4)
        s.gem('chest', 'n_glow', o + V((.082, .007, .165)), .014, .035, 4, (.45, .04, .9))
    bow(s, 'black', 'silver', 'n_glow', 'n_glow', size=1.05)
    with hold(s, 'R') as b:
        s.tube(b, 'silver', [(0, 0, -.30), (0, 0, .32)], .005, 5)
        s.gem(b, 'n_glow', (0, 0, .36), .020, .08, 4)


# ---------------------------------------------------------------- 5 king of the fallen realm
@boss(5, 'aldric', 1.45, 'heavy')
def aldric(s):
    paint('a_cloth', '#180409', '#5e1326', '#b84a55', 'cloth', 9, .3)
    paint('a_plate', '#1b130a', '#6b5b41', '#dcc894', 'metal', 13, .9, wear=.28)
    paint('a_glow', '#ff9a1c', '#ffc14a', '#fff3c4', glow=True)
    paint('a_beard', '#4a4a4c', '#a5a5a4', '#f0efe9', 'fur', 34, .2)
    torso(s, 'black', 1.10, 1.12)
    arms(s, 'black', 'black', 1.12)
    hands(s, 'a_plate', 1.15)
    legs(s, 'black', 'black', 'a_plate', 1.10)
    cuirass(s, 'a_plate', 'gold', 1.15, 1.18, gem='a_glow')
    pauldrons(s, 'a_plate', 'gold', 1.30, 3, out=.01)
    vambraces(s, 'a_plate', 'gold', 1.18)
    greaves(s, 'a_plate', 'gold', 1.12)
    belt(s, 'darkleather', 'gold', 1.13, 'a_glow')
    tassets(s, 'a_plate', 'gold', 1.12, 1.2)
    loincloth(s, 'a_cloth', 'gold', .24, .66)
    head(s, 'paleskin', 1.04)
    face(s, 'paleskin', 'void', 'a_glow', 1.04)
    hair(s, 'a_beard', .42, 5, 13)
    beard(s, 'a_beard', .26, .075)
    crown(s, 'gold', 'a_glow', .112, 1.90, 8, .125, lean=.10)
    fur_collar(s, 'whitefur', .245, 1.555, 6, 1.15)
    cape(s, 'a_cloth', 'gold', .56, 1.46, folds=6, lining='black', flare=.10)
    hammer(s, 'a_plate', 'gold', 'darkleather', 1.18, 'a_glow', 'gold')


# ---------------------------------------------------------------- 6 sun king
@boss(6, 'setra', 1.35, 'caster')
def setra(s):
    paint('t_skin', '#1d0f0a', '#5e3a26', '#a5714c', 'skin', 8, .2)
    paint('t_linen', '#4a3f2c', '#cdbd97', '#fff7dd', 'cloth', 12, .3)
    paint('t_blue', '#04122e', '#17469a', '#62a8f0', 'metal', 10, .6)
    paint('t_gold', '#4a2406', '#d29428', '#fff0a8', 'metal', 11, 1)
    paint('t_glow', '#ffb01e', '#ffd44a', '#ffffff', glow=True)
    torso(s, 't_skin', 1.02, 1.02)
    arms(s, 't_skin', 't_skin', 1.02, bare=True)
    hands(s, 't_skin', 1.0)
    legs(s, 't_skin', 't_linen', 't_gold', 1.0)
    head(s, 't_gold', 1.0)
    face(s, 't_gold', 'void', 't_glow', 1.0)
    s.horn('head', 't_blue', [(0, -.095, 1.71), (0, -.115, 1.65), (0, -.110, 1.56)], .018, .012, 8, 6)
    # striped headcloth
    for k in range(9):
        z = 1.965 - k * .040
        r = .100 + .030 * math.sin(min(1, k / 5) * math.pi / 2)
        s.sweep('head', 't_gold' if k % 2 == 0 else 't_blue', [(0, .018, z), (0, .020, z - .040)], [(r * (.55 if k == 0 else 1), r * (.6 if k == 0 else 1.05)), (r + .004, (r + .004) * 1.05)], 20, up=(1, 0, 0), arc=(130, 410), thick=.018)
    s.ball('head', 't_gold', (0, .02, 1.945), .062, 12, 6, (1, 1.1, .6))
    with both(s):
        for k in range(6):
            s.box('chest' if k > 2 else 'head', 't_gold' if k % 2 else 't_blue', (.108 - .004 * k, -.075 - .012 * k, 1.66 - .038 * k), (.060 - .004 * k, .030, .038), (12, 0, 14), .006)
    s.horn('head', 't_gold', [(0, -.105, 1.885), (0, -.150, 1.91), (0, -.155, 1.97), (0, -.125, 1.985)], .015, .010, 8, 9)
    s.gem('head', 't_glow', (0, -.150, 1.945), .010, .016, 6)
    # broad collar, belt, kilt
    for k in range(4):
        s.sweep('chest', 't_blue' if k % 2 else 't_gold', [(0, -.004, 1.600 - .022 * k), (0, -.006, 1.572 - .026 * k)], [(.105 + .038 * k, .100 + .020 * k), (.143 + .038 * k, .122 + .018 * k)], 24, up=(1, 0, 0), cap=(False, False))
    s.gem('chest', 't_glow', (0, -.172, 1.44), .034, .034, 8)
    for q in (-1, 1):
        for k in range(3):
            s.horn('chest', 't_gold', [(q * .03, -.168, 1.44 - .012 * k), (q * .12, -.160, 1.455 - .03 * k), (q * .19, -.115, 1.47 - .04 * k)], .014, .003, 6, 7, flat=.5)
    belt(s, 't_gold', 't_gold', 1.04, 't_glow')
    robe(s, 't_linen', 't_gold', .28, .24, .52, 12)
    loincloth(s, 't_blue', 't_gold', .20, .74, back=False)
    with both(s):
        a, b, c = s.j('armU.L'), s.j('armL.L'), s.j('hand.L')
        for p, d, r in ((a.lerp(b, .45), b - a, .078), (b.lerp(c, .75), c - b, .058)):
            for i in range(3):
                s.ring('armU.L' if r > .07 else 'armL.L', 't_blue' if i == 1 else 't_gold', p + d.normalized() * (.024 * i - .024), d, r, .013, 14, 6)
        s.sweep('shin.L', 't_gold', [s.j('shin.L').lerp(s.j('foot.L'), t) for t in (.1, .5, .95)], [(.070, .076), (.066, .074), (.052, .060)], 14, up=(1, 0, 0), cap=(False, False))
    # sun disc
    s.ring('halo', 't_gold', (0, .21, 1.92), (0, 1, 0), .30, .022, 32, 8, .6)
    s.ring('halo', 't_glow', (0, .21, 1.92), (0, 1, 0), .255, .008, 32, 6)
    for k in range(16):
        a = TAU * k / 16
        o = V((math.sin(a), 0, math.cos(a)))
        s.blade('halo', 't_gold' if k % 2 else 't_glow', V((0, .21, 1.92)) + o * .30, V((0, .21, 1.92)) + o * (.46 if k % 2 == 0 else .39), (o.z, 0, -o.x), [(0, .026), (.4, .020), (1, .001)], .008)

    def top(b):
        s.ring(b, 't_gold', (0, 0, .13), (0, 1, 0), .105, .016, 22, 7)
        s.ball(b, 't_glow', (0, 0, .13), .066, 12, 8)
        for q in (-1, 1):
            s.horn(b, 't_gold', [(0, 0, -.02), (q * .11, 0, .0), (q * .175, 0, .10), (q * .15, 0, .27)], .020, .003, 7, 10)
    staff(s, 't_gold', 't_blue', top)


# ---------------------------------------------------------------- 7 ice queen
@boss(7, 'iskaria', 1.28, 'caster')
def iskaria(s):
    paint('i_gown', '#16315a', '#6fa5d8', '#f0fbff', 'cloth', 9, .4)
    paint('i_dark', '#081833', '#254f8c', '#7fc0f2', 'cloth', 9, .4)
    paint('i_ice', '#2a78b8', '#9be0fa', '#ffffff', 'metal', 7, 1)
    paint('i_glow', '#5ad2ff', '#a8efff', '#ffffff', glow=True)
    paint('i_skin', '#5a6b92', '#c2d4ea', '#ffffff', 'skin', 8, .15)
    paint('i_hair', '#6d83ad', '#cfdff4', '#ffffff', 'fur', 30, .2)
    torso(s, 'i_dark', .84, .92)
    arms(s, 'i_skin', 'i_ice', .80)
    hands(s, 'i_ice', .84, claws='i_ice')
    head(s, 'i_skin', .94)
    face(s, 'i_skin', 'void', 'i_glow', .94)
    hair(s, 'i_hair', .85, 3, 17, .10)
    robe(s, 'i_gown', 'i_ice', .46, .44, .01, 11)
    robe(s, 'i_dark', None, .34, .30, .42, 8, ragged=.35)
    cuirass(s, 'i_ice', 'silver', .86, .92, gem='i_glow')
    belt(s, 'silver', 'silver', .90, 'i_glow')
    for k in range(9):
        a = math.radians(-72 + 18 * k)
        h = .24 - .10 * abs(k - 4) / 4 - (.05 if k % 2 else 0)
        o = V((math.sin(a) * .098, -math.cos(a) * .108 + .01, 1.90))
        s.gem('head', 'i_ice', o + V((math.sin(a) * .02, 0, h * .4)), .017, h * .65, 5, (math.sin(a) * .35, -math.cos(a) * .12, 1), low=h * .42)
    s.gem('head', 'i_glow', (0, -.115, 1.915), .014, .022, 6)
    with both(s):
        for k in range(5):
            s.horn('clav.L', 'i_ice', [(.17 + .03 * k, .03, 1.53), (.23 + .05 * k, .06, 1.62 - .01 * k), (.24 + .075 * k, .09, 1.80 - .055 * k)], .030 - .003 * k, .002, 5, 6)
        s.sheet(bend('armU.L', 'armL.L', 1.21, .06), 'i_gown', lambda u, v: V((.27 + .07 * v + .01 * math.sin(u * 9), .04 + .22 * u * (.4 + .6 * v), 1.47 - .52 * v - .28 * u * v)), 5, 7, .006)
    cape(s, 'i_dark', None, .56, 1.50, folds=7, flare=.38, ragged=.22, lining='i_gown')
    shards(s, 'i_ice', [('halo', (math.sin(a) * .46, .24, 1.60 + math.cos(a) * .46), .13 + .05 * (k % 2)) for k, a in enumerate([math.radians(-105 + 30 * i) for i in range(8)])], 4)

    def top(b):
        for k in range(7):
            a = TAU * k / 7
            r = 0 if k == 0 else .055
            s.gem(b, 'i_ice' if k else 'i_glow', (math.cos(a) * r, math.sin(a) * r, .11 if k else .19), .034 if k else .040, .10 if k else .20, 5, (math.cos(a) * r * 9, math.sin(a) * r * 9, 1), low=.09)
        s.ring(b, 'silver', (0, 0, .02), (0, 0, 1), .038, .012, 14, 6)
    staff(s, 'i_ice', 'silver', top)


# ---------------------------------------------------------------- 8 jungle guardian
@boss(8, 'kaan', 1.35, 'dual')
def kaan(s):
    paint('k_skin', '#1b0f0a', '#6f4530', '#b9805a', 'skin', 8, .2)
    paint('k_green', '#04160b', '#1d6b3a', '#73d07f', 'cloth', 12, .4)
    paint('k_jade', '#04241c', '#1f8f70', '#a4f5d2', 'metal', 9, .9)
    paint('k_glow', '#4cff5a', '#9dff7a', '#ffffff', glow=True)
    paint('k_red', '#2c0504', '#b8301e', '#ff8a5a', 'fur', 30, .3)
    paint('k_pelt', '#1c1004', '#b07a2c', '#f0cf86', 'fur', 22, .2)
    torso(s, 'k_skin', 1.08, 1.04)
    arms(s, 'k_skin', 'k_skin', 1.14, bare=True)
    hands(s, 'k_skin', 1.12)
    legs(s, 'k_skin', 'k_skin', 'k_pelt', 1.10)
    with both(s):
        for k in range(3):
            s.tube('chest', 'k_glow', [(.03, -.150 + .004 * k, 1.47 - .05 * k), (.10, -.146, 1.49 - .05 * k), (.17, -.105, 1.46 - .05 * k)], .006, 5, 7)
        a, b, c = s.j('armU.L'), s.j('armL.L'), s.j('hand.L')
        s.ring('armU.L', 'k_jade', a.lerp(b, .5), b - a, .084, .018, 14, 6)
        s.sweep('armL.L', 'k_pelt', [b.lerp(c, .35), b.lerp(c, .92)], [(.072, .078), (.056, .062)], 12, up=(1, 0, 0))
        for k in range(5):
            s.stamp = 'arm'
            s.blade('armU.L', 'k_green' if k % 2 else 'k_red', a.lerp(b, .5) + V((.07, -.05 + .025 * k, 0)), a.lerp(b, .5) + V((.15, -.08 + .04 * k, -.20)), (0, 1, 0), [(0, .010), (.5, .022), (1, .002)], .003)
        s.stamp = None
        d, e = s.j('shin.L'), s.j('foot.L')
        s.sweep('shin.L', 'k_jade', [d.lerp(e, t) for t in (.12, .5, .92)], [(.076, .084), (.072, .080), (.056, .064)], 14, up=(1, 0, 0), cap=(False, False), wave=ridge(.12, 90, 16))
        s.ball('shin.L', 'bone', d + V((0, -.05, .01)), .048, 10, 6, (1, .7, 1.1))
    pauldrons(s, 'k_jade', 'gold', 1.10, 2, spikes='bone')
    # jaguar helm: open jaws around the face
    head(s, 'k_skin', 1.0)
    face(s, 'k_skin', 'void', 'k_glow', 1.0)
    s.sweep('head', 'k_pelt', [(0, .02, 1.99), (0, .015, 1.96), (0, .01, 1.90), (0, .02, 1.82), (0, .035, 1.72), (0, .04, 1.62)], [(.05, .06), (.095, .115), (.112, .130), (.110, .118), (.106, .100), (.115, .095)], 18, up=(1, 0, 0))
    s.sweep('head', 'k_pelt', [(0, -.08, 1.925), (0, -.155, 1.920), (0, -.215, 1.900), (0, -.235, 1.888)], [(.094, .050), (.076, .044), (.052, .032), (.030, .018)], 12, up=(1, 0, 0), power=2.5)
    s.ball('head', 'void', (0, -.232, 1.905), .022, 8, 5, (1.2, .6, .8))
    with both(s):
        s.ball('head', 'k_glow', (.055, -.135, 1.955), .014, 8, 5, (1.1, .8, .8))
        s.horn('head', 'bone', [(.036, -.200, 1.885), (.038, -.206, 1.845), (.034, -.196, 1.805)], .013, .001, 6, 5)
        s.horn('head', 'k_pelt', [(.075, .0, 1.985), (.095, .01, 2.035), (.092, .02, 2.07)], .034, .008, 7, 5, flat=.5)
        s.horn('head', 'bone', [(.070, -.085, 1.700), (.052, -.110, 1.735), (.046, -.112, 1.770)], .012, .001, 6, 5)
    for k in range(11):
        a = math.radians(-75 + 15 * k)
        o = V((math.sin(a) * .085, .07, 1.93 + math.cos(a) * .04))
        s.stamp = 'crest%d' % (k % 3)
        s.blade('head', ('k_green', 'k_red', 'gold')[k % 3], o, o + V((math.sin(a) * .34, .14, math.cos(a) * .36 + .04)), (math.cos(a), 0, -math.sin(a)), [(0, .008), (.3, .024), (.75, .034), (1, .003)], .004)
    s.stamp = None
    for k in range(9):
        a = math.radians(-70 + 17.5 * k)
        s.gem('chest', 'bone' if k % 2 else 'k_jade', (math.sin(a) * .15, -.10 - math.cos(a) * .055, 1.56 - math.cos(a) * .065), .015, .034, 5)
    belt(s, 'k_pelt', 'gold', 1.10, 'k_glow')
    loincloth(s, 'k_green', 'gold', .22, .56)
    with both(s):
        for k in range(4):
            a = math.radians(40 - 32 * k)
            o = V((math.cos(a) * .185, -math.sin(a) * .14, 1.02))
            s.stamp = 'hip'
            s.blade('skirt.L', 'k_red' if k % 2 else 'k_green', o, o + V((math.cos(a) * .08, -math.sin(a) * .06, -.34)), (-math.sin(a), -math.cos(a), 0), [(0, .018), (.5, .034), (1, .003)], .004)
        s.stamp = None
    cape(s, 'k_pelt', None, .30, .86, ragged=.4, folds=3, top=.19)
    for side in 'RL':
        with hold(s, side) as b:
            pole(s, b, 'wood', 'gold', -.24, .52, .015, 4)
            s.slab(b, 'k_jade', [(x * .92, y * .92) for x, y in AXE], (0, 0, .46), (1, 0, 0), (0, 0, 1), .018, .0015, .034, 'steel')
            s.horn(b, 'bone', [(0, 0, .46), (-.07, 0, .47), (-.13, 0, .42)], .020, .002, 6, 6)
            s.box(b, 'gold', (0, 0, .46), (.055, .05, .14), bevel=.012)
            for y in (-1, 1):
                s.gem(b, 'k_glow', (0, y * .028, .46), .016, .028, 6)


# ---------------------------------------------------------------- 9 black bishop
@boss(9, 'malakai', 1.35, 'caster')
def malakai(s):
    paint('b_robe', '#040206', '#1d1428', '#5b4680', 'cloth', 10, .35)
    paint('b_violet', '#12031f', '#4f1c82', '#a866e0', 'cloth', 10, .35)
    paint('b_glow', '#a01eff', '#d060ff', '#ffe6ff', glow=True)
    torso(s, 'b_robe', .98, .98)
    arms(s, 'b_robe', 'black', .92)
    hands(s, 'paleskin', .95, claws='black')
    robe(s, 'b_robe', 'gold', .38, .35, .02, 9)
    robe(s, 'b_violet', 'gold', .32, .28, .40, 7)
    sleeves(s, 'b_robe', 'gold', .135, .20)
    for sign in (-1, 1):
        s.sheet('skirtF' if sign < 0 else 'skirtB', 'b_violet', lambda u, v, z=sign: V(((u - .5) * .17, z * (.150 + .20 * v ** 1.1), 1.46 - 1.22 * v)) if v > .32 else V(((u - .5) * .17, z * (.155 + .03 * v), 1.46 - 1.22 * v)), 4, 10, .010)
    # mitre and iron mask
    s.sweep('head', 'gold', [(0, .010, 1.915), (0, -.002, 1.86), (0, -.012, 1.78), (0, -.010, 1.70), (0, -.004, 1.655)], [(.094, .112), (.100, .122), (.098, .122), (.082, .106), (.060, .078)], 20, up=(1, 0, 0), wave=ridge(.12, 90, 12))
    with both(s):
        s.box('head', 'void', (.040, -.122, 1.795), (.052, .030, .022), (0, 14, 20), .005)
        s.box('head', 'b_glow', (.040, -.130, 1.795), (.034, .020, .008), (0, 14, 20), .002)
        s.tube('head', 'b_glow', [(.040, -.134, 1.780), (.046, -.126, 1.73), (.042, -.112, 1.68)], .0035, 4, 6)
    for z, m in ((-.028, 'b_violet'), (.050, 'b_robe')):
        s.slab('head', m, [(-.115, 0), (.115, 0), (.150, .15), (.085, .28), (0, .40), (-.085, .28), (-.150, .15)], (0, z, 1.885), (1, 0, 0), (0, 0, 1), .040, .010, .035, 'gold')
    s.box('head', 'gold', (0, -.074, 2.08), (.018, .016, .22), bevel=.004)
    s.box('head', 'gold', (0, -.074, 2.115), (.105, .016, .018), bevel=.004)
    s.gem('head', 'b_glow', (0, -.084, 2.115), .018, .030, 6)
    s.sweep('chest', 'b_violet', [(0, 0, 1.63), (0, 0, 1.56), (0, 0, 1.44), (0, 0, 1.36)], [(.095, .095), (.190, .135), (.300, .185), (.325, .205)], 26, up=(1, 0, 0), cap=(False, False))
    hoop(s, 'chest', 'gold', 1.36, .327, .207, .011, n=28)
    s.ring('chest', 'gold', (0, -.205, 1.46), (0, 1, 0), .052, .010, 18, 6)
    s.gem('chest', 'b_glow', (0, -.208, 1.46), .026, .038, 6)
    belt(s, 'gold', 'gold', 1.0, 'b_glow')
    # black sun with thorns
    s.ring('halo', 'black', (0, .24, 1.92), (0, 1, 0), .34, .020, 32, 7)
    s.ring('halo', 'b_glow', (0, .235, 1.92), (0, 1, 0), .30, .006, 32, 5)
    for k in range(12):
        a = TAU * k / 12
        o = V((math.sin(a), 0, math.cos(a)))
        s.blade('halo', 'black', V((0, .24, 1.92)) + o * .34, V((0, .24, 1.92)) + o * (.58 if k % 3 == 0 else .45), (o.z, 0, -o.x), [(0, .022), (.3, .028), (1, .001)], .009, 'gold')

    def top(b):
        s.box(b, 'gold', (0, 0, .14), (.030, .030, .34), bevel=.006)
        s.box(b, 'gold', (0, 0, .17), (.24, .030, .030), bevel=.006)
        s.ring(b, 'black', (0, 0, .17), (0, 1, 0), .095, .012, 20, 6)
        s.gem(b, 'b_glow', (0, 0, .17), .040, .060, 6)
        for q in (-1, 1):
            s.tube(b, 'gold', [(q * .115, 0, .16), (q * .118, 0, .06)], .004, 4)
            s.gem(b, 'b_glow', (q * .118, 0, .03), .020, .034, 6)
    staff(s, 'black', 'gold', top)


# ---------------------------------------------------------------- 10 arena titan
@boss(10, 'bron', 1.62, 'heavy')
def bron(s):
    paint('r_skin', '#2b0f0a', '#8e4a34', '#d99470', 'skin', 7, .25)
    paint('r_plate', '#160d08', '#6d4425', '#e6b070', 'metal', 13, .9, wear=.3)
    paint('r_crest', '#2b0303', '#b01414', '#ff6a4a', 'fur', 36, .3)
    paint('r_glow', '#ff3c14', '#ff7a2a', '#ffe2a8', glow=True)
    torso(s, 'r_skin', 1.32, 1.26)
    with both(s):
        s.ball('chest', 'r_skin', (.100, -.110, 1.455), .118, 14, 8, (1.05, .62, .72), rot=(8, 0, 10))
        for k in range(3):
            s.ball('spine', 'r_skin', (.048, -.142 + .006 * k, 1.300 - .070 * k), .044, 10, 6, (1.0, .45, .78))
        s.tube('chest', 'r_plate', [(.26, -.03, 1.52), (.15, -.175, 1.44), (.0, -.205, 1.36), (-.14, -.165, 1.24)], .024, 7, 9)
        a, b, c = s.j('armU.L'), s.j('armL.L'), s.j('hand.L')
        s.ball('armU.L', 'r_skin', a + V((.02, 0, 0)), .108, 14, 8, (.95, 1.05, 1.0))
        s.ball('armU.L', 'r_skin', a.lerp(b, .55) + V((0, -.02, 0)), .088, 12, 7, (.85, 1.0, 1.25))
    arms(s, 'r_skin', 'r_skin', 1.50, bare=True)
    hands(s, 'r_skin', 1.45)
    legs(s, 'darkleather', 'r_skin', 'r_plate', 1.30)
    greaves(s, 'r_plate', 'gold', 1.30)
    vambraces(s, 'r_plate', 'gold', 1.55, fin='r_plate')
    # one heavy shoulder
    with place(s, Matrix.Translation((.0, 0, 0))):
        a = s.j('armU.R')
        for i in range(4):
            r = .165 - .012 * i
            with place(s, Matrix.Translation(a + V((-.02 - .014 * i, 0, .035 - .062 * i))) @ Matrix.Rotation(math.radians(-26 - 9 * i), 4, 'Y')):
                s.sweep('clav.R' if i == 0 else 'armU.R', 'r_plate', [(0, 0, .11), (0, 0, .085), (0, 0, .035), (0, 0, -.03)], [(r * .3, r * .35), (r * .72, r * .8), (r, r * 1.1), (r * 1.08, r * 1.2)], 16, up=(1, 0, 0), cap=(True, False))
                hoop(s, 'clav.R' if i == 0 else 'armU.R', 'gold', -.03, r * 1.08, r * 1.2, .010, n=16, sect=5)
        for k in range(3):
            s.horn('clav.R', 'iron', [a + V((-.05, (k - 1) * .09, .11)), a + V((-.12, (k - 1) * .11, .18)), a + V((-.15, (k - 1) * .12, .30))], .032, .002, 7, 6)
    belt(s, 'r_plate', 'gold', 1.32, 'r_glow')
    tassets(s, 'darkleather', 'gold', 1.30, 1.25, 3)
    loincloth(s, 'r_crest', 'gold', .26, .52)
    # gladiator helm
    s.sweep('head', 'r_plate', [(0, .010, 1.985), (0, .008, 1.95), (0, .004, 1.88), (0, -.002, 1.80), (0, -.006, 1.70), (0, -.004, 1.64)], [(.03, .04), (.082, .10), (.114, .134), (.120, .140), (.112, .132), (.118, .130)], 22, up=(1, 0, 0), wave=ridge(.09, 90, 12))
    s.sweep('head', 'gold', [(0, .002, 1.875), (0, .002, 1.862)], [(.165, .190), (.172, .198)], 24, up=(1, 0, 0))
    with both(s):
        s.box('head', 'void', (.048, -.132, 1.810), (.058, .034, .030), (0, 8, 20), .006)
        s.box('head', 'r_glow', (.048, -.142, 1.810), (.034, .022, .010), (0, 12, 20), .003)
        for k in range(4):
            s.box('head', 'void', (.024 + .022 * k, -.140 + .010 * k, 1.725), (.007, .020, .070), (0, 0, 10 + 8 * k), 0)
    for k in range(12):
        a = math.radians(-58 + 17 * k)
        o = V((0, -.02 + -math.cos(a + math.pi / 2) * -.13, 1.86 + math.sin(a + math.pi / 2) * .125))
        d = V((0, math.sin(a), math.cos(a)))
        s.stamp = 'mohawk'
        s.horn('head', 'r_crest', [o, o + d * .09, o + d * .19 + V((0, .035, 0))], .040, .010, 6, 4, flat=1.0)
    s.stamp = None
    twinaxe(s, 'iron', 'steel', 'r_plate', 'darkleather', 1.45, True, glow='r_glow', high=.92, low=-.50)


# ---------------------------------------------------------------- 11 cherry-blossom sword ghost
@boss(11, 'hakuren', 1.28, 'katana')
def hakuren(s):
    paint('h_white', '#4a3c4c', '#d4c6d2', '#ffffff', 'cloth', 10, .3)
    paint('h_pink', '#3f0f26', '#c4577f', '#ffc2d8', 'cloth', 10, .35)
    paint('h_hakama', '#0a0713', '#2a2040', '#6d5a94', 'cloth', 10, .35)
    paint('h_glow', '#ff5c9c', '#ff9cc6', '#ffffff', glow=True)
    paint('h_mask', '#4c3a3c', '#e6dcd6', '#ffffff', 'skin', 6, .5)
    paint('h_hair', '#3c3346', '#c8bccd', '#ffffff', 'fur', 30, .2)
    torso(s, 'h_white', .95, .98)
    arms(s, 'h_white', 'black', .92)
    hands(s, 'paleskin', .94)
    legs(s, 'h_hakama', 'h_hakama', 'black', .95)
    # crossed kimono front
    for q, y in ((1, 0), (-1, -.008)):
        s.sheet('chest', 'h_white', lambda u, v, q=q, y=y: V((q * (.13 - .16 * v) + (u - .5) * .10, -.138 - .012 * math.sin(v * 3) + y, 1.585 - .36 * v)), 2, 6, .012)
        s.tube('chest', 'h_pink', [(q * (.085 - .16 * v), -.150 - .012 * math.sin(v * 3) + y, 1.595 - .36 * v) for v in (0, .25, .5, .75, 1)], .013, 6)
    robe(s, 'h_hakama', 'h_pink', .37, .30, .08, 12)
    robe(s, 'h_white', None, .27, .22, .62, 8, ragged=.12)
    sleeves(s, 'h_white', 'h_pink', .13, .28)
    s.sweep('pelvis', 'h_pink', [(0, 0, 1.12), (0, 0, 1.02)], [(.165, .128), (.172, .134)], 22, up=(1, 0, 0), power=2.3)
    s.tube('pelvis', 'gold', [(0, -.135, 1.07), (.17, 0, 1.07), (0, .135, 1.07), (-.17, 0, 1.07)], .009, 6, 24, closed=True)
    pauldrons(s, 'black', 'h_pink', .98, 3)
    # demon mask under a wide straw hat
    head(s, 'h_mask', 1.0)
    face(s, 'h_mask', 'void', 'h_glow', 1.02)
    with both(s):
        s.horn('head', 'h_mask', [(.048, -.095, 1.862), (.068, -.140, 1.895), (.072, -.150, 1.955)], .016, .001, 7, 8)
        s.horn('head', 'gold', [(.018, -.112, 1.722), (.020, -.122, 1.735), (.021, -.122, 1.755)], .007, .001, 5, 5)
        s.tube('head', 'h_pink', [(.052, -.098, 1.785), (.056, -.095, 1.74), (.044, -.092, 1.69)], .005, 4, 6)
    hair(s, 'h_hair', .75, 9, 13, .095)
    s.sweep('head', 'wood', [(0, .012, 2.045), (0, .012, 2.02), (0, .008, 1.955), (0, .004, 1.895)], [(.012, .012), (.070, .070), (.215, .220), (.325, .330)], 28, up=(1, 0, 0), cap=(True, False), wave=lambda a, t: .012 * math.cos(a * 14))
    s.sweep('head', 'darkleather', [(0, .004, 1.890), (0, .008, 1.945), (0, .012, 1.99)], [(.318, .323), (.205, .210), (.09, .09)], 28, up=(1, 0, 0), cap=(False, True))
    hoop(s, 'head', 'h_pink', 1.893, .326, .331, .010, y=.004, n=28)
    for k in range(5):
        a = TAU * k / 5
        s.ball('head', 'h_glow', (.235 + math.cos(a) * .030, -.115 + math.sin(a) * .020, 1.945 + math.sin(a) * .012), .024, 7, 4, (1, .9, .4))
    cape(s, 'h_pink', None, .30, .92, ragged=.35, folds=3, top=.12, lining='h_white')
    # scabbard at the hip
    s.tube('pelvis', 'black', [(.17, -.24, 1.12), (.20, .05, 1.02), (.23, .34, .90), (.25, .62, .74)], .024, 8, 12)
    s.ring('pelvis', 'h_pink', (.185, -.08, 1.065), (.1, .95, -.3), .028, .010, 12, 5)
    katana(s, 'steel', 'silver', 'gold', 'h_pink', glow='h_glow', long=1.05)


# ---------------------------------------------------------------- 12 lord of calamity
@boss(12, 'ignis', 1.75, 'heavy')
def ignis(s):
    s.joints.update(rig_with(*WINGS))
    paint('g_plate', '#080405', '#2b1c1e', '#7d5a50', 'metal', 11, .9)
    paint('g_flesh', '#0e0303', '#3f1010', '#8a3020', 'stone', 9, .5)
    paint('g_glow', '#ff3a00', '#ff7a10', '#ffe890', glow=True)
    paint('g_horn', '#050303', '#241a1a', '#7a5648', 'stone', 14, .7)
    torso(s, 'g_flesh', 1.14, 1.12)
    arms(s, 'g_flesh', 'g_flesh', 1.20)
    hands(s, 'g_plate', 1.25, claws='g_horn')
    legs(s, 'g_flesh', 'g_flesh', 'g_plate', 1.14)
    cuirass(s, 'g_plate', 'g_horn', 1.18, 1.18)
    s.gem('chest', 'g_glow', (0, -.205, 1.43), .055, .075, 8)
    with both(s):
        for k in range(4):
            s.tube('chest', 'g_glow', [(.05, -.204, 1.45 - .025 * k), (.11, -.196, 1.49 - .055 * k), (.18, -.15, 1.52 - .085 * k), (.215, -.08, 1.50 - .10 * k)], .0065, 5, 8)
        a, b, c = s.j('armU.L'), s.j('armL.L'), s.j('hand.L')
        s.tube('armL.L', 'g_glow', [b.lerp(c, t) + V((.055 - .015 * t, -.045, 0)) for t in (.1, .5, .95)], .006, 5, 6)
        d, e = s.j('shin.L'), s.j('foot.L')
        s.tube('shin.L', 'g_glow', [d.lerp(e, t) + V((.0, -.090 + .025 * t, 0)) for t in (.15, .5, .9)], .006, 5, 6)
        for k in range(3):
            s.horn('armL.L', 'g_horn', [b.lerp(c, .2 + .25 * k) + V((.03, .04, 0)), b.lerp(c, .2 + .25 * k) + V((.09, .10, .03)), b.lerp(c, .2 + .25 * k) + V((.10, .15, .10))], .022, .002, 6, 6)
        # horns
        s.horn('head', 'g_horn', [(.07, .0, 1.90), (.17, .03, 1.95), (.25, .0, 2.07), (.23, -.09, 2.20), (.17, -.16, 2.25)], .046, .003, 9, 14, ridges=.16)
        s.horn('head', 'g_horn', [(.085, .02, 1.82), (.15, .05, 1.80), (.18, .0, 1.74), (.15, -.09, 1.72)], .024, .002, 7, 9, ridges=.12)
        # wings: bone frame and torn skin
        r, t = s.j('wing.L'), s.j('wing2.L')
        s.horn('wing.L', 'g_horn', [r, r.lerp(t, .5) + V((0, .03, .10)), t], .045, .034, 8, 9)
        tips = [t + V((.40, .16, .66)), t + V((.86, .22, .22)), t + V((.88, .22, -.36)), t + V((.52, .16, -.80))]
        for p in tips:
            s.horn('wing2.L', 'g_horn', [t, t.lerp(p, .5) + V((.05, .05, .08)), p], .026, .004, 7, 9)
        s.horn('wing2.L', 'g_glow', [t + V((-.02, 0, .02)), t + V((-.04, -.03, .12)), t + V((.0, -.06, .20))], .018, .001, 6, 6)
        edges = tips + [r + V((.06, .08, -.55))]
        for i in range(4):
            p, q = edges[i], edges[i + 1]
            s.sheet('wing2.L' if i < 3 else (lambda v, t=t: ('wing.L', 'wing2.L', max(0, min(1, (v.x - .20) / .35)))), 'g_flesh',
                    lambda u, v, p=p, q=q, i=i: (t if i < 3 else t.lerp(r, u)).lerp(p.lerp(q, u), v * (1 - .26 * math.sin(math.pi * u))) + V((0, .05 * math.sin(math.pi * u) * v, 0)), 5, 5, .008)
    pauldrons(s, 'g_plate', 'g_horn', 1.45, 3, spikes='g_horn', out=.02, up=.01)
    greaves(s, 'g_plate', 'g_horn', 1.16)
    belt(s, 'g_plate', 'g_horn', 1.16, 'g_glow')
    tassets(s, 'g_plate', 'g_horn', 1.15, 1.25)
    loincloth(s, 'g_flesh', None, .22, .62, ragged=.4)
    helm(s, 'g_plate', 'g_horn', glow='g_glow', w=1.05)
    s.tube('head', 'g_glow', [(-.05, -.120, 1.700), (-.025, -.140, 1.715), (0, -.145, 1.700), (.025, -.140, 1.715), (.05, -.120, 1.700)], .006, 5)
    for k in range(7):
        a = math.radians(-60 + 20 * k)
        s.horn('head', 'g_glow', [(math.sin(a) * .06, .03, 1.95), (math.sin(a) * .09, .05, 2.03), (math.sin(a) * .08 + .02 * math.sin(k * 5), .07, 2.12 + .04 * math.sin(k * 3))], .028, .002, 6, 6)
    with hold(s) as b:
        grip(s, b, 'darkleather', 'g_horn', -.24, .12, .017)
        for q in (-1, 1):
            s.horn(b, 'g_horn', [(0, 0, .13), (q * .13, 0, .12), (q * .22, 0, .20), (q * .20, 0, .32)], .034, .003, 8, 10, ridges=.12)
        prof = [(k / 12, (.085 + .022 * math.sin(k * 2.1)) * (1 if k < 11 else .55) if k < 12 else .001) for k in range(13)]
        s.blade(b, 'g_plate', (0, 0, .13), (0, 0, 1.68), (1, 0, 0), prof, .020, 'g_glow')
        for y in (-1, 1):
            s.gem(b, 'g_glow', (0, y * .034, .14), .030, .050, 6)
            s.tube(b, 'g_glow', [(.018 * math.sin(k * 1.7), y * .0205, .22 + .11 * k) for k in range(11)], .007, 5, 22)


# ---------------------------------------------------------------- 13 star stag
STAG = {
    'root': ((0, 0, 0), None), 'pelvis': ((0, .42, 1.30), 'root'), 'chest': ((0, -.30, 1.34), 'pelvis'), 'neck': ((0, -.52, 1.52), 'chest'), 'head': ((0, -.80, 2.05), 'neck'), 'jaw': ((0, -.86, 1.98), 'head'),
    'legF.L': ((.17, -.38, 1.18), 'chest'), 'legF2.L': ((.17, -.36, .66), 'legF.L'), 'hoofF.L': ((.17, -.38, .16), 'legF2.L'),
    'legB.L': ((.18, .52, 1.22), 'pelvis'), 'legB2.L': ((.18, .66, .70), 'legB.L'), 'hoofB.L': ((.18, .58, .16), 'legB2.L'),
    'tail': ((0, .72, 1.42), 'pelvis'), 'halo': ((0, -.70, 2.55), 'head'),
}
for _k in [k for k in STAG if k.endswith('.L')]:
    _p, _q = STAG[_k]
    STAG[_k[:-1] + 'R'] = ((-_p[0], _p[1], _p[2]), _q[:-1] + 'R' if _q.endswith('.L') else _q)


@boss(13, 'stag_lord', 1.25, 'stag')
def stag_lord(s):
    s.joints = dict(STAG)
    paint('d_hide', '#0b1530', '#3a62a8', '#bfe0ff', 'fur', 15, .4)
    paint('d_mane', '#5a7ab0', '#cfe4fa', '#ffffff', 'fur', 24, .3)
    paint('d_horn', '#5a6a90', '#d8e6fa', '#ffffff', 'metal', 10, 1)
    paint('d_glow', '#38c8ff', '#8ff0ff', '#ffffff', glow=True)

    def body(p):
        t = max(0, min(1, (p.y + .10) / .45))
        return 'chest', 'pelvis', t
    s.sweep(body, 'd_hide', [(0, .76, 1.36), (0, .66, 1.36), (0, .44, 1.33), (0, .12, 1.28), (0, -.18, 1.27), (0, -.40, 1.33), (0, -.56, 1.42)], [(.07, .08), (.17, .20), (.215, .245), (.20, .235), (.225, .285), (.205, .275), (.12, .17)], 18, up=(1, 0, 0))
    s.sweep(lambda p: ('chest', 'neck', max(0, min(1, (p.z - 1.44) / .16))) if p.z < 1.85 else ('neck', 'head', max(0, min(1, (p.z - 1.90) / .12))), 'd_hide', [(0, -.42, 1.36), (0, -.54, 1.56), (0, -.66, 1.80), (0, -.77, 2.04)], [(.17, .22), (.135, .175), (.100, .125), (.082, .095)], 16, up=(1, 0, 0))
    s.sweep('head', 'd_hide', [(0, -.70, 2.10), (0, -.80, 2.115), (0, -.92, 2.075), (0, -1.06, 2.005), (0, -1.14, 1.965)], [(.060, .070), (.088, .092), (.072, .080), (.048, .052), (.036, .038)], 14, up=(1, 0, 0))
    s.sweep('jaw', 'd_hide', [(0, -.86, 2.005), (0, -1.02, 1.950), (0, -1.10, 1.925)], [(.046, .030), (.034, .022), (.022, .014)], 10, up=(1, 0, 0))
    s.ball('head', 'void', (0, -1.165, 1.975), .024, 8, 5, (1.1, .6, .8))
    s.gem('head', 'd_glow', (0, -.905, 2.165), .024, .050, 4, (0, -.4, 1))
    rnd = random.Random(5)
    with both(s):
        s.ball('head', 'd_glow', (.074, -.905, 2.095), .017, 8, 5, (.6, 1.2, .8))
        s.horn('head', 'd_hide', [(.075, -.72, 2.13), (.17, -.68, 2.17), (.25, -.66, 2.13)], .038, .004, 7, 7, flat=.5)
        # antlers like a constellation
        beam = spline([(.05, -.76, 2.18), (.15, -.66, 2.36), (.36, -.58, 2.58), (.52, -.60, 2.88), (.46, -.70, 3.18)], 14)
        s.horn('head', 'd_horn', beam, .040, .006, 8, 20, ridges=.08)
        for i, d in ((3, (.02, -.26, .10)), (5, (.10, -.26, .20)), (7, (.30, -.10, .12)), (9, (.30, -.06, .22)), (11, (-.06, -.20, .20)), (12, (.20, 0, .20))):
            p = beam[i]
            q = p + V(d)
            s.horn('head', 'd_horn', [p, p.lerp(q, .5) + V((0, 0, -.03)), q], .022, .004, 6, 7)
            star(s, 'head', 'd_glow', q, .055, 4, .28, thick=.012)
        star(s, 'head', 'd_glow', beam[-1], .085, 4, .26, thick=.016)
        for f, k, h, x in (('legF.L', 'legF2.L', 'hoofF.L', 0), ('legB.L', 'legB2.L', 'hoofB.L', 1)):
            a, b, c = s.j(f), s.j(k), s.j(h)
            s.sweep(bend(f, k, b.z, .06), 'd_hide', [a + V((-.03, 0, .16)), a, a.lerp(b, .5), b, b.lerp(c, .15)], [(.10, .16 + .05 * x), (.105, .15 + .04 * x), (.070, .09 + .03 * x), (.046, .056), (.040, .046)], 12, up=(1, 0, 0))
            s.sweep(k, 'd_hide', [b.lerp(c, .05), b.lerp(c, .5), c + V((0, 0, .03))], [(.042, .048), (.030, .034), (.034, .040)], 10, up=(1, 0, 0))
            s.sweep(h, 'd_horn', [c + V((0, 0, .02)), c + V((0, -.02, -.06)), c + V((0, -.035, -.155))], [(.036, .042), (.048, .058), (.062, .074)], 8, up=(1, 0, 0), smooth=False)
            s.ring(k, 'd_glow', c + V((0, 0, .055)), (0, 0, 1), .046, .008, 12, 5)
            for j in range(5):
                an = TAU * j / 5
                s.stamp = 'fetlock'
                s.horn(k, 'd_mane', [c + V((math.cos(an) * .02, math.sin(an) * .02, .11)), c + V((math.cos(an) * .06, math.sin(an) * .06, .04)), c + V((math.cos(an) * .075, math.sin(an) * .075 + .02, -.04))], .022, .002, 5, 5)
            s.stamp = None
        for k in range(4):
            s.tube(body, 'd_glow', [(.205 - .01 * k, -.30 + .22 * k, 1.42), (.222 - .008 * k, -.22 + .22 * k, 1.33), (.205 - .01 * k, -.30 + .22 * k, 1.23)], .007, 5, 8)
    # mane and tail
    for k in range(34):
        t = rnd.random()
        a = rnd.uniform(-1, 1)
        p = V((0, -.40, 1.44)).lerp(V((0, -.72, 1.98)), t)
        o = V((math.sin(a * 2.2), -math.cos(a * 2.2), 0)) if k % 3 else V((a * .3, 1, .2))
        r = lerp(.17, .09, t)
        s.stamp = 'mane%d' % (k % 4)
        s.horn('neck' if t > .25 else 'chest', 'd_mane', [p + o * r * .7, p + o * (r + .05) + V((0, 0, -.05)), p + o * (r + .055) + V((0, 0, -.22 + .08 * t))], .046, .003, 5, 6)
    for k in range(9):
        a = math.radians(-60 + 15 * k)
        s.stamp = 'tail%d' % (k % 2)
        s.horn('tail', 'd_mane', [(0, .70, 1.44), (math.sin(a) * .06, .86, 1.44 + math.cos(a) * .05), (math.sin(a) * .13, .98, 1.20), (math.sin(a) * .10, .96, .90 + .1 * abs(math.sin(a)))], .045, .003, 5, 8)
    s.stamp = None
    s.ring('halo', 'd_glow', (0, -.60, 2.74), (0, 1, 0), .30, .006, 32, 5)
    for k in range(6):
        a = TAU * k / 6
        star(s, 'halo', 'd_glow', (math.sin(a) * .30, -.60, 2.74 + math.cos(a) * .30), .06, 4, .28, thick=.010)


# ---------------------------------------------------------------- 14 crystal heart
PRISM = {'root': ((0, 0, 0), None), 'core': ((0, 0, 1.55), 'root')}
for _i in range(6):
    _a = TAU * _i / 6
    PRISM['shard%d' % _i] = ((math.cos(_a) * .95, math.sin(_a) * .95, 1.55), 'ringA')
PRISM['ringA'] = ((0, 0, 1.55), 'core')
PRISM['ringB'] = ((0, 0, 1.55), 'core')
PRISM['ringC'] = ((0, 0, 1.55), 'core')
PRISM = {k: PRISM[k] for k in ['root', 'core', 'ringA', 'ringB', 'ringC'] + ['shard%d' % i for i in range(6)]}


@boss(14, 'prism_lord', 1.3, 'prism')
def prism_lord(s):
    s.joints = dict(PRISM)
    paint('p_a', '#3a0c66', '#a24be0', '#f6d8ff', 'metal', 6, 1)
    paint('p_b', '#0c2c70', '#3d8cf0', '#d8f4ff', 'metal', 6, 1)
    paint('p_c', '#6a0c48', '#ea4fa4', '#ffe0f2', 'metal', 6, 1)
    paint('p_glow', '#ff6ae0', '#ffb4f4', '#ffffff', glow=True)
    c = V((0, 0, 1.55))
    s.gem('core', 'p_a', c, .40, .74, 8)
    s.gem('core', 'p_glow', c + V((0, -.30, .06)), .150, .24, 6)
    s.ball('core', 'void', c + V((0, -.435, .06)), .046, 10, 6, (.42, .5, 1.9))
    for q in (-1, 1):
        s.gem('core', 'p_glow', c + V((q * .25, -.22, .22)), .050, .09, 5, (q * .5, 0, 1))
        s.gem('core', 'p_glow', c + V((q * .20, -.24, -.18)), .036, .07, 5, (-q * .4, 0, 1))
    rnd = random.Random(8)
    for k in range(18):
        a, h = TAU * k / 18 * 2 + rnd.random(), rnd.uniform(-.42, .42)
        r = .36 * (1 - abs(h) * .9)
        d = V((math.cos(a), math.sin(a), h * 1.8)).normalized()
        if d.y < -.55 and abs(h) < .3:
            continue
        l = rnd.uniform(.20, .46)
        s.gem('core', ('p_a', 'p_b', 'p_c')[k % 3], c + V((math.cos(a) * r, math.sin(a) * r, h)) + d * l * .35, .060 + .03 * rnd.random(), l, 6, d, low=l * .6)
    for q in (1, -1):
        for k in range(5):
            a = TAU * k / 5
            s.gem('core', ('p_b', 'p_c')[k % 2], c + V((math.cos(a) * .16, math.sin(a) * .16, q * .66)), .058, .30, 5, (math.cos(a) * .4, math.sin(a) * .4, q), low=.2)
    for name, r, w, tilt in (('ringB', .80, .028, (.35, .15, 1)), ('ringC', 1.08, .020, (-.45, .2, 1))):
        s.ring(name, 'silver', c, tilt, r, w, 40, 6, .5)
        ax = V(tilt).normalized()
        x = ax.orthogonal().normalized()
        y = ax.cross(x)
        for k in range(8):
            a = TAU * k / 8
            s.gem(name, 'p_glow' if k % 2 else 'p_b', c + (x * math.cos(a) + y * math.sin(a)) * r, .040, .085, 5, x * math.cos(a) + y * math.sin(a))
    for i in range(6):
        p = s.j('shard%d' % i)
        d = V((p.x, p.y, 0)).normalized()
        m = ('p_a', 'p_b', 'p_c')[i % 3]
        s.gem('shard%d' % i, m, p, .135, .50, 6, (0, 0, 1), low=.38)
        s.gem('shard%d' % i, 'p_glow', p + d * .10, .036, .15, 4)
        s.gem('shard%d' % i, m, p + V((-d.y, d.x, 0)) * .13 + V((0, 0, -.10)), .060, .22, 5, (-d.y * .4, d.x * .4, 1))


# ---------------------------------------------------------------- 15 lava tyrant: humanoid bones, gorilla build
HULK = dict(JOINTS)
for _n, _p in {'pelvis': (0, .05, .92), 'spine': (0, .03, 1.10), 'chest': (0, -.02, 1.36), 'neck': (0, -.20, 1.66), 'head': (0, -.30, 1.70), 'clav.L': (.16, -.04, 1.66), 'armU.L': (.50, -.05, 1.62), 'armL.L': (.66, -.06, 1.08), 'hand.L': (.70, -.16, .52), 'held.L': (.70, -.20, .36),
               'thigh.L': (.20, .06, .90), 'shin.L': (.25, -.02, .50), 'foot.L': (.26, .04, .12), 'halo': (0, .30, 1.80), 'cape1': (0, .30, 1.60), 'cape2': (0, .34, 1.2), 'cape3': (0, .36, .8)}.items():
    HULK[_n] = (_p, JOINTS[_n][1])
    if _n.endswith('.L'):
        HULK[_n[:-1] + 'R'] = ((-_p[0], _p[1], _p[2]), JOINTS[_n[:-1] + 'R'][1])


@boss(15, 'tyrant_lord', 1.6, 'brute')
def tyrant_lord(s):
    s.joints = dict(HULK)
    paint('l_rock', '#060404', '#2a2021', '#6e5450', 'stone', 7, .8)
    paint('l_crust', '#0c0504', '#4a2a20', '#a8664a', 'stone', 9, .8)
    paint('l_glow', '#ff3000', '#ff8412', '#fff0a0', glow=True)
    s.ball('chest', 'l_glow', (0, -.02, 1.42), .36, 16, 10, (1.08, .74, .82))
    s.ball('spine', 'l_glow', (0, .02, 1.12), .25, 14, 8, (1.05, .84, .9))
    rnd = random.Random(12)
    for k in range(46):
        a, h = rnd.uniform(0, TAU), rnd.uniform(-1, 1)
        d = V((math.cos(a) * math.sqrt(1 - h * h), math.sin(a) * math.sqrt(1 - h * h), h))
        p = V((0, -.02, 1.42)) + V((d.x * .39, d.y * .28, d.z * .30))
        if (p - V((0, -.30, 1.40))).length < .12:
            continue
        rockpile(s, 'chest', 'l_rock' if k % 3 else 'l_crust', p, rnd.uniform(.085, .15), k, (1, .85, .9), .22, 7, 4)
    for k in range(16):
        a = TAU * k / 16
        rockpile(s, 'spine' if k % 2 else 'pelvis', 'l_rock', (math.cos(a) * .25, .03 + math.sin(a) * .20, 1.10 if k % 2 else .95), .105, 60 + k, (1, .9, .9), .2, 7, 4)
    s.gem('chest', 'l_glow', (0, -.31, 1.40), .085, .11, 8)
    # head: a horned furnace
    s.ball('head', 'l_glow', (0, -.34, 1.74), .125, 12, 8)
    rockpile(s, 'head', 'l_rock', (0, -.31, 1.82), .165, 90, (1.05, 1.1, .62), .14, 10, 6)
    rockpile(s, 'head', 'l_crust', (0, -.38, 1.63), .125, 91, (1.15, .95, .48), .14, 9, 5)
    for x in range(6):
        s.horn('head', 'l_crust', [((x - 2.5) * .038, -.475 + abs(x - 2.5) * .010, 1.675), ((x - 2.5) * .040, -.490 + abs(x - 2.5) * .010, 1.715)], .015, .002, 5, 3)
    with both(s):
        s.ball('head', 'void', (.062, -.455, 1.775), .032, 8, 5, (1.2, .5, .7))
        s.ball('head', 'l_glow', (.062, -.468, 1.775), .019, 8, 5, (1.4, .5, .6))
        s.horn('head', 'l_rock', [(.10, -.28, 1.86), (.24, -.24, 1.92), (.33, -.34, 2.03), (.30, -.50, 2.10)], .062, .004, 8, 12, ridges=.18)
        a, b, c, h = s.j('armU.L'), s.j('armL.L'), s.j('hand.L'), s.j('held.L')
        s.tube('armU.L', 'l_glow', [a, b], .115, 10)
        s.tube('armL.L', 'l_glow', [b, c], .125, 10)
        rockpile(s, 'clav.L', 'l_crust', a + V((.02, .02, .10)), .27, 20, (1, 1, .85), .20, 11, 7)
        for k in range(4):
            s.horn('clav.L', 'l_rock', [a + V((-.10 + .09 * k, .05, .24)), a + V((-.10 + .11 * k, .08, .38)), a + V((-.10 + .14 * k, .06, .52 - .05 * abs(k - 1)))], .055, .004, 6, 6, ridges=.1)
        for k in range(7):
            an = TAU * k / 3.5
            t = .25 + .11 * k
            rockpile(s, 'armU.L', 'l_rock', a.lerp(b, min(1, t)) + V((math.cos(an) * .085, math.sin(an) * .085, 0)), .115, 30 + k, rough=.2, n=7, rows=4)
        for k in range(11):
            an = TAU * k / 4.2
            t = .08 + .088 * k
            rockpile(s, 'armL.L', 'l_crust' if k % 3 == 0 else 'l_rock', b.lerp(c, t) + V((math.cos(an) * .115, math.sin(an) * .115, 0)), .110 + .055 * t, 40 + k, rough=.2, n=7, rows=4)
        s.ball('hand.L', 'l_glow', h + V((0, 0, .05)), .15, 10, 6)
        rockpile(s, 'hand.L', 'l_rock', h + V((.03, .02, .06)), .190, 55, (1, 1, .9), .16, 9, 6)
        for k in range(4):
            y = -.13 + .085 * k
            s.tube('hand.L', 'l_crust', [h + V((.09, y, .02)), h + V((.09, y - .01, -.11)), h + V((-.01, y - .01, -.16)), h + V((-.09, y, -.10))], .050, 6, 7)
        s.tube('hand.L', 'l_crust', [h + V((-.06, -.14, .10)), h + V((-.13, -.18, .0)), h + V((-.10, -.14, -.09))], .050, 6, 6)
        a, b, c = s.j('thigh.L'), s.j('shin.L'), s.j('foot.L')
        s.tube('thigh.L', 'l_glow', [a, b], .10, 9)
        s.tube('shin.L', 'l_glow', [b, c], .09, 9)
        for k in range(6):
            an = TAU * k / 3
            rockpile(s, 'thigh.L', 'l_rock', a.lerp(b, .1 + .16 * k) + V((math.cos(an) * .07, math.sin(an) * .07, 0)), .120, 70 + k, rough=.2, n=7, rows=4)
            rockpile(s, 'shin.L', 'l_crust' if k == 2 else 'l_rock', b.lerp(c, .1 + .15 * k) + V((math.cos(an) * .06, math.sin(an) * .06, 0)), .112, 80 + k, rough=.2, n=7, rows=4)
        rockpile(s, 'foot.L', 'l_rock', c + V((0, -.07, -.01)), .17, 88, (1, 1.35, .62), .12, 9, 5)
    for k in range(7):
        s.horn('chest', 'l_crust', [((k - 3) * .085, .20, 1.62 - .02 * abs(k - 3)), ((k - 3) * .11, .36, 1.74 - .03 * abs(k - 3)), ((k - 3) * .14, .44, 1.92 - .06 * abs(k - 3))], .060, .004, 6, 6, ridges=.1)
    s.tube('chest', 'l_glow', [(-.24, .10, 1.70), (0, .14, 1.76), (.24, .10, 1.70)], .035, 7, 9)


# ---------------------------------------------------------------- 16 eye of the abyss
EYE = {'root': ((0, 0, 0), None), 'body': ((0, 0, 1.75), 'root'), 'iris': ((0, 0, 1.75), 'body'), 'lidU': ((0, 0, 1.75), 'body'), 'lidD': ((0, 0, 1.75), 'body')}
for _i in range(8):
    _a = TAU * (_i + .5) / 8
    for _k in range(4):
        _r, _z = .42 + .07 * _k, 1.42 - .34 * _k
        EYE['arm%d_%d' % (_i, _k)] = ((math.cos(_a) * _r, .12 + math.sin(_a) * _r * .8, _z), 'body' if _k == 0 else 'arm%d_%d' % (_i, _k - 1))


@boss(16, 'eye_lord', 1.35, 'eye')
def eye_lord(s):
    s.joints = dict(EYE)
    paint('o_flesh', '#04060f', '#1a2c42', '#5c94a4', 'stone', 6, .5)
    paint('o_wet', '#0a0716', '#3a2452', '#9468b4', 'skin', 8, .5)
    paint('o_white', '#3a4452', '#c9d2cc', '#ffffff', 'skin', 9, .1)
    paint('o_glow', '#00d0c0', '#5affe0', '#ffffff', glow=True)
    paint('o_tooth', '#38342c', '#c4b998', '#fbf3da', 'stone', 14, .6)
    c = V((0, 0, 1.75))
    s.ball('iris', 'o_white', c, .50, 24, 14)
    # iris rings sit on the front of the ball
    for r0, r1, m, y in ((.30, .235, 'o_wet', -.415), (.235, .13, 'o_glow', -.455), (.13, .0, 'void', -.490)):
        s.sweep('iris', m, [c + V((0, y + .05, 0)), c + V((0, y, 0)), c + V((0, y - .018, 0))], [r0, r0 * .96, max(.02, r1 * .8)], 24, up=(1, 0, 0), cap=(False, True))
    s.sweep('iris', 'o_glow', [c + V((0, -.488, 0)), c + V((0, -.518, 0))], [(.022, .105), (.014, .085)], 10, up=(1, 0, 0))
    for k in range(14):
        a = TAU * k / 14 + .2
        s.tube('iris', 'o_wet', [c + V((math.cos(a) * q, -math.sqrt(max(0, .505 ** 2 - q * q)), math.sin(a) * q + .02 * math.sin(k * 3 + q * 30))) for q in (.31, .37, .43, .48)], .007, 4)

    def shell(p0, p1, r, low, high):
        return lambda u, v: c + V((-math.cos(math.radians(lerp(low, high, u))) * r * math.sin(math.radians(lerp(p0, p1, v))), -math.sin(math.radians(lerp(low, high, u))) * r * math.sin(math.radians(lerp(p0, p1, v))), math.cos(math.radians(lerp(p0, p1, v))) * r))
    s.sheet('lidU', 'o_flesh', shell(2, 58, .56, -20, 200), 22, 8, .07)
    s.sheet('lidD', 'o_flesh', shell(128, 178, .56, -20, 200), 22, 8, .07)
    s.sheet('body', 'o_flesh', shell(2, 178, .60, 175, 365), 20, 16, .09)
    with both(s):
        for k in range(8):
            a = math.radians(8 + 12 * k)
            for bone, p, q in (('lidU', 58, -1), ('lidD', 128, 1)):
                o = shell(p, p, .60, 0, 180)(a / math.pi, 0)
                s.stamp = 'lash'
                s.horn(bone, 'o_tooth', [o, o + V((o.x * .08, -.08, q * .03)), o + V((o.x * .10, -.13, q * (.10 + .02 * (k % 2))))], .030, .002, 6, 6)
        s.stamp = None
        for k in range(4):
            a = math.radians(18 + 24 * k)
            o = c + V((math.sin(a) * .58, .10, math.cos(a) * .58))
            s.horn('body', 'o_tooth', [o, o + V((math.sin(a) * .16, .08, math.cos(a) * .16)), o + V((math.sin(a) * .24, .02, math.cos(a) * .36))], .060, .004, 7, 8, ridges=.12)
        for k in range(3):
            a = math.radians(30 + 40 * k)
            p = c + V((math.sin(a) * .60, .16, math.cos(a) * .55))
            q = p + V((math.sin(a) * .34, -.12, math.cos(a) * .30 + .10))
            s.horn('body', 'o_flesh', [p, p.lerp(q, .5) + V((0, .08, .05)), q], .036, .026, 7, 8)
            s.ball('body', 'o_white', q, .062, 10, 7)
            s.ball('body', 'o_glow', q + V((0, -.046, 0)), .030, 8, 5, (1, .6, 1))
            s.ball('body', 'void', q + V((0, -.064, 0)), .013, 6, 4, (.7, .5, 1.6))
    for i in range(8):
        names = ['arm%d_%d' % (i, k) for k in range(4)]
        pts = [s.j(n) for n in names]
        d = V((pts[1].x - pts[0].x, pts[1].y - pts[0].y, 0)).normalized()
        path = [pts[0] + V((-d.x * .12, -d.y * .12, .16))] + pts + [pts[3] + d * .10 + V((0, 0, -.30))]
        w = chain(names, s.joints)
        s.horn(w, 'o_flesh', path, .105, .010, 9, 18, ridges=.05)
        for k in range(8):
            p = spline(path, 9)[k + 1]
            s.stamp = 'sucker'
            s.ball(w, 'o_glow' if k % 3 == 0 else 'o_wet', p - d * (.085 - .009 * k), .024 - .0018 * k, 6, 4)
        s.stamp = None


# ---------------------------------------------------------------- 17 moon-frost empress
@boss(17, 'empress_lord', 1.55, 'caster')
def empress_lord(s):
    s.joints.update(rig_with(*WINGS))
    paint('e_gown', '#1c2248', '#8f9fd6', '#ffffff', 'cloth', 9, .4)
    paint('e_night', '#04061a', '#1c2560', '#6f86e0', 'cloth', 9, .4)
    paint('e_moon', '#7a86a8', '#e6ecfa', '#ffffff', 'metal', 7, 1)
    paint('e_glow', '#a8c8ff', '#dceaff', '#ffffff', glow=True)
    paint('e_hair', '#2a3370', '#8ea2ea', '#f2f6ff', 'fur', 28, .2)
    torso(s, 'e_night', .86, .92)
    arms(s, 'paleskin', 'e_night', .82)
    hands(s, 'paleskin', .84)
    head(s, 'paleskin', .94)
    face(s, 'paleskin', 'void', 'e_glow', .94)
    hair(s, 'e_hair', 1.05, 4, 19, .10)
    robe(s, 'e_night', 'e_moon', .50, .48, .01, 11)
    robe(s, 'e_gown', 'e_moon', .38, .36, .26, 9)
    cuirass(s, 'e_moon', 'gold', .87, .92, gem='e_glow')
    belt(s, 'gold', 'gold', .91, 'e_glow')
    sleeves(s, 'e_gown', 'e_moon', .125, .34)
    pauldrons(s, 'e_moon', 'gold', .92, 2)
    crown(s, 'e_moon', 'e_glow', .098, 1.905, 7, .11, lean=.10)
    crescent(s, 'head', 'e_moon', (0, -.075, 2.10), .085, .016, 'e_glow', 180)
    # full moon ring and crescent behind her
    crescent(s, 'halo', 'e_moon', (0, .30, 1.78), .56, .040, 'e_glow', 180)
    s.ring('halo', 'e_glow', (0, .30, 1.78), (0, 1, 0), .66, .006, 40, 5)
    for k in range(9):
        a = math.radians(-120 + 30 * k)
        star(s, 'halo', 'e_glow', (math.sin(a) * .66, .30, 1.78 + math.cos(a) * .66), .07 if k % 2 else .045, 4, .26, thick=.010)
    with both(s):
        r, t = s.j('wing.L'), s.j('wing2.L')
        s.horn('wing.L', 'e_moon', [r, r.lerp(t, .5) + V((0, .04, .06)), t], .034, .024, 7, 8)
        for k in range(8):
            a = math.radians(18 + 17 * k)
            d = V((math.sin(a), .12, math.cos(a)))
            l = .95 * (.72 + .42 * math.sin(math.pi * (.2 + .6 * k / 7)))
            o = t if k < 5 else t.lerp(r, (k - 4) * .25)
            s.stamp = 'icewing%d' % (k % 4)
            s.blade('wing2.L' if k < 5 else 'wing.L', 'e_moon', o, o + d * l, (d.z, 0, -d.x), [(0, .014), (.25, .046), (.7, .060), (1, .001)], .008, 'e_glow')
        s.stamp = None
    cape(s, 'e_night', None, .58, 1.52, folds=7, flare=.45, ragged=.18, lining='e_gown')

    def top(b):
        crescent(s, b, 'e_moon', (0, 0, .18), .17, .020, 'e_glow', 180)
        s.ball(b, 'e_glow', (0, 0, .20), .052, 12, 8)
        s.ring(b, 'gold', (0, 0, .0), (0, 0, 1), .030, .010, 14, 6)
    staff(s, 'e_moon', 'gold', top)


# ---------------------------------------------------------------- 18 the fallen sky
@boss(18, 'fallen_lord', 2.0, 'heavy')
def fallen_lord(s):
    s.joints.update(rig_with(*WINGS, ('wingD.L', (.09, .16, 1.34), 'chest')))
    paint('f_night', '#02030c', '#101b4a', '#5a74d8', 'metal', 5, .8)
    paint('f_plate', '#2c1e08', '#c79a45', '#fff5c8', 'metal', 11, 1)
    paint('f_ivory', '#4a4a5c', '#d6d4da', '#ffffff', 'metal', 11, 1)
    paint('f_glow', '#ffb030', '#ffe08a', '#ffffff', glow=True)
    paint('f_star', '#4aa8ff', '#a8e0ff', '#ffffff', glow=True)
    torso(s, 'f_night', 1.08, 1.08)
    arms(s, 'f_night', 'f_night', 1.10)
    hands(s, 'f_plate', 1.16)
    legs(s, 'f_night', 'f_night', 'f_plate', 1.10)
    cuirass(s, 'f_ivory', 'f_plate', 1.15, 1.16)
    star(s, 'chest', 'f_glow', (0, -.212, 1.44), .110, 8, .34, thick=.030)
    gorget(s, 'f_plate', 'f_ivory', 1.12)
    pauldrons(s, 'f_ivory', 'f_plate', 1.42, 4, spikes='f_plate', out=.02, up=.01)
    vambraces(s, 'f_ivory', 'f_plate', 1.20, fin='f_plate')
    greaves(s, 'f_ivory', 'f_plate', 1.14)
    belt(s, 'f_plate', 'f_plate', 1.14, 'f_star')
    tassets(s, 'f_ivory', 'f_plate', 1.13, 1.35)
    loincloth(s, 'f_night', 'f_plate', .24, .74)
    cape(s, 'f_night', 'f_plate', .54, 1.44, folds=6, lining='f_night', flare=.12)

    def crest():
        with both(s):
            for k in range(3):
                s.blade('head', 'f_plate', (.095, .01 + .02 * k, 1.87 - .03 * k), (.23 + .05 * k, .13 + .03 * k, 2.15 - .11 * k), (.6, 0, -.5), [(0, .016), (.3, .030), (1, .001)], .006, 'f_ivory')
    helm(s, 'f_ivory', 'f_plate', glow='f_star', crest=crest, w=1.05)
    # broken halo
    s.ring('halo', 'f_plate', (0, .20, 1.98), (0, 1, 0), .40, .020, 36, 7, .7, arc=(-70, 215), x=(1, 0, 0))
    s.ring('halo', 'f_glow', (0, .195, 1.98), (0, 1, 0), .355, .007, 36, 5, arc=(-60, 200), x=(1, 0, 0))
    for k in range(9):
        a = math.radians(-66 + 34 * k)
        o = V((math.cos(a), 0, -math.sin(a)))
        s.blade('halo', 'f_plate', V((0, .20, 1.98)) + o * .40, V((0, .20, 1.98)) + o * (.66 if k % 2 == 0 else .52), (o.z, 0, -o.x), [(0, .020), (.3, .030), (1, .001)], .008, 'f_glow')
    with both(s):
        wing(s, 'wing2.L', 'f_ivory', 'f_plate', s.j('wing2.L') + V((-.05, 0, -.04)), 1, 1.18, 9, (8, 104), tip='f_night')
        s.horn('wing.L', 'f_plate', [s.j('wing.L'), s.j('wing.L').lerp(s.j('wing2.L'), .5) + V((0, .04, .04)), s.j('wing2.L')], .042, .034, 8, 8)
        wing(s, 'wingD.L', 'f_ivory', 'f_plate', s.j('wingD.L') + V((.10, .05, -.02)), 1, .80, 6, (100, 160), tip='f_night')
    greatsword(s, 'f_ivory', 'f_glow', 'f_plate', 'darkleather', 'f_star', 1.62, .082, glow='f_star')
