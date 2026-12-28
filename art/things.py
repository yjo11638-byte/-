"""blender -b --factory-startup -P art/things.py -- <work folder> <name,...|all> [game=<assets>]
What stands in the fields of the giants and can be used against them (Flaws): swords, mirrors, braziers, thorns, candles, pillars,
crystals, pieces of the moon and of stars, rift arrows. One unit is one block; they stand on the ground at 0, 0, 0."""
import sys, os
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from kit import *
import view as fit
from bosses import rockpile

ART = os.path.dirname(os.path.abspath(__file__))
argv = sys.argv[sys.argv.index('--') + 1:]
OUT, WHAT = argv[0], argv[1].split(',')
OPT = dict(a.split('=') if '=' in a else (a, '1') for a in argv[2:])
GAME = OPT.get('game', os.path.join(ART, '..', 'src', 'main', 'resources', 'assets', 'aetherfall'))
JOBS = {}


def thing(size=256, joints=None):
    def wrap(fn):
        JOBS[fn.__name__] = (fn, size, joints or {'root': ((0, 0, 0), None)})
        return fn
    return wrap


paint('t_steel', '#141821', '#6d7a8c', '#eef6ff', 'metal', 9, .95)
paint('t_iron', '#08090d', '#2b303b', '#7f8a9c', 'metal', 9, .85)
paint('t_gold', '#3a1c06', '#b8801f', '#ffe9a0', 'metal', 9, .95)
paint('t_bronze', '#1d0f06', '#8a5a26', '#f0c07a', 'metal', 7, .9)
paint('t_stone', '#14161c', '#565c68', '#a9b0bd', 'stone', 6, .75)
paint('t_dark', '#0b0c14', '#2a2e42', '#6d76a0', 'stone', 8, .7)
paint('t_leather', '#120806', '#4a2417', '#8e5638', 'leather', 9, .4)
paint('t_red', '#24050a', '#8a1524', '#e8505a', 'cloth', 8, .4)
paint('t_wood', '#140b05', '#4b3018', '#8d6538', 'leather', 5, .5)
paint('t_vine', '#071004', '#25401a', '#6c8f3e', 'leather', 8, .5)
paint('t_thorn', '#3a2a14', '#a58a55', '#fff0c4', 'bone', 8, .6)
paint('t_wax', '#5a4a3a', '#d8c7a4', '#fff6dc', 'bone', 5, .35)
paint('t_wick', '#050403', '#1a1512', '#4a4038', 'cloth', 9, .2)
paint('t_bone', '#3c3020', '#b7a37e', '#f6ecd0', 'bone', 7, .6)
paint('t_moon', '#4a5a80', '#c6d4f4', '#ffffff', 'stone', 5, .5)
paint('t_silver', '#1c2230', '#9aa8c4', '#ffffff', 'metal', 8, .9)
paint('t_quartz', '#5e6880', '#aab6cc', '#ffffff', 'metal', 5, 1.0)
paint('t_polish', '#8a5f26', '#e0b468', '#fff6d8', 'metal', 3, .6)
paint('t_starstone', '#8a6a34', '#dcbc78', '#fff8dc', 'metal', 5, 1.0)
paint('t_glass', '#b9c4d8', '#e6eefc', '#ffffff', glow=True)
paint('t_shine', '#ffd98a', '#fff0c0', '#ffffff', glow=True)
paint('t_blue', '#4aa8ff', '#a8e0ff', '#ffffff', glow=True)
paint('t_violet', '#7a3cff', '#c08cff', '#f4e6ff', glow=True)
paint('t_ember', '#ff5a14', '#ffb040', '#fff0b0', glow=True)
paint('t_coal', '#0a0505', '#2a1410', '#6a3424', 'stone', 12, .6)


def rubble(s, mat, r, n, big, seed, bone='root'):
    rnd = random.Random(seed)
    for k in range(n):
        a = TAU * k / n + rnd.uniform(-.25, .25)
        rockpile(s, bone, mat, (math.cos(a) * r * rnd.uniform(.8, 1.2), math.sin(a) * r * rnd.uniform(.8, 1.2), rnd.uniform(-.02, .06)), big * rnd.uniform(.6, 1.2), seed + k)


@thing(256)
def royal(s):
    """A king's sword, driven into the ground at a slant."""
    lean = V((.16, 0, 1)).normalized()
    foot = V((-.10, 0, -.15))
    at = lambda h: foot + lean * h
    s.blade('root', 't_steel', at(2.0), at(-.02), V((0, .17, 0)), [(0, .13), (.10, .115), (.55, .105), (.86, .095), (1, .06)], .055, 't_steel')
    for y in (-1, 1):                                                                      # the fuller shines
        s.box('root', 't_shine', at(1.15) + V((y * .030, 0, 0)), (.012, .022, 1.30), (0, math.degrees(math.atan2(.16, 1)), 0), .004)
    s.horn('root', 't_gold', [at(2.03), at(2.04) + V((0, .30, .02)), at(2.12) + V((0, .56, .10))], .068, .028, 8, 10)
    s.horn('root', 't_gold', [at(2.03), at(2.04) + V((0, -.30, .02)), at(2.12) + V((0, -.56, .10))], .068, .028, 8, 10)
    s.gem('root', 't_blue', at(2.04) + V((.07, 0, 0)), .055, .09, 6, (1, 0, 0), low=.03)
    s.gem('root', 't_blue', at(2.04) - V((.07, 0, 0)), .055, .09, 6, (-1, 0, 0), low=.03)
    s.tube('root', 't_leather', [at(2.08), at(2.30), at(2.56)], .046, 10, 8)
    for h in (2.14, 2.24, 2.34, 2.44):
        s.ring('root', 't_gold', at(h), lean, .048, .009, 12, 4)
    s.ball('root', 't_gold', at(2.64), .085, 12, 8)
    s.gem('root', 't_blue', at(2.74), .040, .07, 6, lean, low=.03)
    fn = lambda u, v: at(2.06) + V((.08 + .05 * math.sin(v * 5 + u * 3), (u - .5) * .26 + .10 * v, -v * .95 + .03 * math.sin(u * 9)))
    s.sheet('root', 't_red', fn, 6, 10, .010, fringe=lambda u: .35 * abs(math.sin(u * 8)))
    rubble(s, 't_stone', .30, 8, .13, 3)


@thing(512, {'root': ((0, 0, 0), None), 'disc': ((0, 0, 1.75), 'root')})
def mirror(s):
    """A disc of bronze between two horns; its bright side looks along -Y (the front in the game)."""
    for r, z, h in ((.62, .06, .16), (.46, .20, .14), (.30, .34, .16)):
        s.sweep('root', 't_stone', [(0, 0, z - h / 2), (0, 0, z + h / 2)], [(r, r), (r * .94, r * .94)], 8, smooth=False)
    s.sweep('root', 't_bronze', [(0, 0, .40), (0, 0, .52), (0, 0, .70), (0, 0, .82)], [(.20, .20), (.10, .10), (.085, .085), (.14, .14)], 14)
    for x in (-1, 1):
        s.horn('root', 't_bronze', [(0, 0, .80), (x * .55, 0, .82), (x * .98, 0, 1.25), (x * 1.02, 0, 1.75), (x * .80, 0, 2.35), (x * .92, 0, 2.62)], .085, .02, 10, 22)
        s.ball('root', 't_gold', (x * 1.02, 0, 1.75), .10, 12, 8)
    s.sweep('disc', 't_bronze', [(0, .07, 1.75), (0, .03, 1.75), (0, -.05, 1.75), (0, -.075, 1.75)], [(.70, .70), (.82, .82), (.84, .84), (.78, .78)], 40)
    s.ring('disc', 't_gold', (0, -.07, 1.75), (0, 1, 0), .80, .052, 44, 8)
    s.sweep('disc', 't_polish', [(0, -.076, 1.75), (0, -.092, 1.75), (0, -.098, 1.75)], [(.735, .735), (.70, .70), (.30, .30)], 36)
    s.ring('disc', 't_shine', (0, -.088, 1.75), (0, 1, 0), .70, .016, 40, 5)
    for k in range(12):                                                                     # a sun cut into the metal
        a = TAU * k / 12
        d = V((math.cos(a), 0, math.sin(a)))
        s.box('disc', 't_gold', V((0, -.098, 1.75)) + d * .36, (.022, .012, .20 if k % 2 else .30), (0, 90 - math.degrees(a), 0), .004)
    s.ring('disc', 't_gold', (0, -.10, 1.75), (0, 1, 0), .16, .014, 26, 5)
    for k in range(16):
        a = TAU * k / 16
        d = V((math.cos(a), 0, math.sin(a)))
        s.gem('disc', 't_gold', V((0, -.03, 1.75)) + d * .90, .045, .13 if k % 2 else .22, 4, d, low=.05)
    s.ball('disc', 't_gold', (0, .10, 1.75), .20, 14, 8, (1, .5, 1))
    s.ring('disc', 't_gold', (0, .08, 1.75), (0, 1, 0), .46, .03, 30, 6)


@thing(512)
def brazier(s):
    """An iron basket on three clawed legs, full of coals."""
    for k in range(3):
        a = TAU * k / 3 + .5
        d = V((math.cos(a), math.sin(a), 0))
        s.horn('root', 't_iron', [d * .34 + V((0, 0, 1.02)), d * .52 + V((0, 0, .72)), d * .40 + V((0, 0, .36)), d * .62 + V((0, 0, .06)), d * .78 + V((0, 0, .04))], .060, .022, 8, 16)
        s.ball('root', 't_gold', d * .53 + V((0, 0, .72)), .075, 10, 7)
    s.ring('root', 't_iron', (0, 0, .36), (0, 0, 1), .40, .024, 30, 6)
    s.sweep('root', 't_iron', [(0, 0, .82), (0, 0, .86), (0, 0, .98), (0, 0, 1.14), (0, 0, 1.24)], [(.10, .10), (.26, .26), (.45, .45), (.55, .55), (.58, .58)], 20, cap=(True, False), thick=.03)
    s.ring('root', 't_gold', (0, 0, 1.24), (0, 0, 1), .57, .038, 34, 6)
    for k in range(10):
        a = TAU * k / 10
        d = V((math.cos(a), math.sin(a), 0))
        s.horn('root', 't_iron', [d * .56 + V((0, 0, 1.22)), d * .64 + V((0, 0, 1.36)), d * .55 + V((0, 0, 1.52))], .028, .006, 6, 8)
    rnd = random.Random(4)
    for k in range(17):
        a, r = rnd.uniform(0, TAU), .44 * math.sqrt(rnd.random())
        rockpile(s, 'root', 't_coal', (math.cos(a) * r, math.sin(a) * r, 1.15 + rnd.uniform(0, .10)), rnd.uniform(.08, .14), k + 40)


@thing(512)
def briar(s):
    """Thick vines that bite whatever comes down on them."""
    rnd = random.Random(11)
    for k in range(15):
        a = TAU * k / 15 + rnd.uniform(-.15, .15)
        r0, r1, top = rnd.uniform(.5, 1.9), rnd.uniform(.4, 1.9), rnd.uniform(.35, 1.05)
        b = a + rnd.uniform(.5, 1.5) * rnd.choice((-1, 1))
        mid = V((math.cos((a + b) / 2) * (r0 + r1) / 2, math.sin((a + b) / 2) * (r0 + r1) / 2, top))
        pts = [V((math.cos(a) * r0, math.sin(a) * r0, -.08)), V((math.cos(a) * r0 * .9, math.sin(a) * r0 * .9, top * .6)), mid, V((math.cos(b) * r1, math.sin(b) * r1, top * .45)), V((math.cos(b) * r1 * 1.05, math.sin(b) * r1 * 1.05, -.06))]
        thick = rnd.uniform(.055, .105)
        s.horn('root', 't_vine', pts, thick, thick * .55, 6, 16, .08)
        way = spline(pts, 13)
        for i in range(1, 12):
            d = V((rnd.uniform(-1, 1), rnd.uniform(-1, 1), rnd.uniform(-.1, 1.2))).normalized()
            s.gem('root', 't_thorn', way[i] + d * thick * .7, thick * .42, rnd.uniform(.13, .24), 4, d, low=.02)
    for k in range(9):
        a, r = rnd.uniform(0, TAU), rnd.uniform(.3, 1.6)
        s.horn('root', 't_thorn', [(math.cos(a) * r, math.sin(a) * r, -.05), (math.cos(a) * r * 1.08, math.sin(a) * r * 1.08, .32), (math.cos(a) * r * 1.35, math.sin(a) * r * 1.35, .72)], .075, .006, 6, 8)


@thing(256)
def candle(s):
    """A tall cursed candle in a holder of bones."""
    s.sweep('root', 't_iron', [(0, 0, 0), (0, 0, .07), (0, 0, .11)], [(.34, .34), (.31, .31), (.16, .16)], 16)
    s.sweep('root', 't_iron', [(0, 0, .10), (0, 0, .40), (0, 0, .62)], [(.055, .055), (.042, .042), (.085, .085)], 10)
    for k in range(4):
        a = TAU * k / 4 + .4
        d = V((math.cos(a), math.sin(a), 0))
        s.horn('root', 't_bone', [d * .08 + V((0, 0, .50)), d * .27 + V((0, 0, .60)), d * .29 + V((0, 0, .84)), d * .20 + V((0, 0, 1.0))], .032, .008, 6, 10)
        s.horn('root', 't_bone', [d * .30 + V((0, 0, .06)), d * .46 + V((0, 0, .02)), d * .52 + V((0, 0, .14))], .034, .008, 6, 7)
    s.sweep('root', 't_iron', [(0, 0, .60), (0, 0, .66), (0, 0, .70)], [(.12, .12), (.25, .25), (.27, .27)], 18)
    s.sweep('root', 't_wax', [(0, 0, .66), (0, 0, .90), (0, 0, 1.25), (0, 0, 1.52), (0, 0, 1.57), (0, 0, 1.54)], [(.185, .185), (.165, .165), (.155, .155), (.150, .150), (.125, .125), (.05, .05)], 16)
    rnd = random.Random(5)
    for k in range(9):
        a = TAU * k / 9 + rnd.uniform(-.2, .2)
        d, low = V((math.cos(a), math.sin(a), 0)), rnd.uniform(.72, 1.25)
        s.horn('root', 't_wax', [d * .135 + V((0, 0, 1.55)), d * .160 + V((0, 0, 1.45)), d * .172 + V((0, 0, low))], .022, .034, 6, 8)
    s.tube('root', 't_wick', [(0, 0, 1.53), (.01, 0, 1.62), (.03, 0, 1.68)], .012, 5)


@thing(512)
def pillar(s):
    """An old column with a worn head; heavy enough to stop a charge."""
    s.sweep('root', 't_stone', [(0, 0, -.1), (0, 0, .24), (0, 0, .28)], [(1.02, 1.02), (1.0, 1.0), (.92, .92)], 8, smooth=False)
    s.sweep('root', 't_stone', [(0, 0, .28), (0, 0, .46), (0, 0, .52)], [(.88, .88), (.86, .86), (.76, .76)], 8, smooth=False)
    wave = lambda a: 1 - .055 * abs(math.sin(a * 8))
    n = 48
    verts, faces = [], []
    rows = [(.50, .72), (1.2, .70), (1.24, .665), (1.30, .70), (2.1, .675), (2.14, .635), (2.2, .672), (3.0, .645), (3.35, .64)]
    for z, r in rows:
        for k in range(n):
            a = TAU * k / n
            q = r * wave(a)
            verts.append(V((math.cos(a) * q, math.sin(a) * q, z)))
    for i in range(len(rows) - 1):
        for k in range(n):
            faces.append((i * n + k, i * n + (k + 1) % n, i * n + n + (k + 1) % n, i * n + n + k))
    s.add('root', 't_stone', verts, faces)
    s.sweep('root', 't_stone', [(0, 0, 3.32), (0, 0, 3.44), (0, 0, 3.62), (0, 0, 3.70)], [(.70, .70), (.74, .74), (.90, .90), (.92, .92)], 24)
    s.box('root', 't_stone', (0, 0, 3.84), (1.92, 1.92, .30), (0, 0, 0), .05)
    s.box('root', 't_stone', (.05, -.03, 4.06), (1.60, 1.66, .18), (0, 1.5, 4), .05)
    for k in range(4):
        a = TAU * k / 4 + math.pi / 4
        d = V((math.cos(a), math.sin(a), 0))
        s.ring('root', 't_stone', d * .98 + V((0, 0, 3.60)), V((-d.y, d.x, 0)), .13, .06, 16, 6)
    s.ring('root', 't_iron', (0, 0, 1.78), (0, 0, 1), .705, .05, 40, 6)
    for k in range(8):
        a = TAU * k / 8
        s.ball('root', 't_gold', (math.cos(a) * .75, math.sin(a) * .75, 1.78), .055, 8, 6)
    rubble(s, 't_stone', 1.02, 9, .20, 21)


@thing(256)
def crystal(s):
    """Grey on purpose: the game gives every one of them its own colour."""
    rnd = random.Random(8)
    s.gem('root', 't_quartz', (0, 0, .95), .34, 1.35, 6, (.04, .02, 1), low=1.05)
    for k in range(3):                                                                      # light in the cracks
        a = TAU * k / 3 + .55
        s.gem('root', 't_glass', (.30 * math.cos(a), .30 * math.sin(a), .85 + .22 * k), .05, .34, 4, (.04, .02, 1), low=.30)
    for k in range(6):
        a = TAU * k / 6 + .3
        d = V((math.cos(a), math.sin(a), 0))
        h = rnd.uniform(.45, .95)
        s.gem('root', 't_quartz' if k % 3 else 't_glass', d * .34 + V((0, 0, h * .42)), rnd.uniform(.12, .19), h, 6, (d.x * .55, d.y * .55, 1), low=h * .55)
    rubble(s, 't_dark', .52, 9, .19, 31)


@thing(256)
def moonshard(s):
    """A piece of the moon, floating."""
    s.horn('root', 't_moon', [(-.05, 0, .55), (.27, 0, .68), (.40, 0, 1.02), (.27, 0, 1.38), (-.06, 0, 1.52)], .02, .02, 8, 4)
    path = [V((.42 * math.cos(a) - .05, 0, 1.03 + .47 * math.sin(a))) for a in [math.radians(-104 + 208 * i / 20) for i in range(21)]]
    s.sweep('root', 't_moon', path, [(.02 + .17 * math.sin(math.pi * i / 20) ** .8, .015 + .10 * math.sin(math.pi * i / 20) ** .8) for i in range(21)], 12, up=(0, 1, 0))
    for i in (5, 8, 11, 14):
        s.ball('root', 't_glass', path[i] + V((0, -.085, 0)), .030, 8, 6, (1, .5, 1))
        s.ball('root', 't_glass', path[i] + V((0, .085, 0)), .030, 8, 6, (1, .5, 1))
    s.gem('root', 't_glass', (-.06, 0, 1.03), .10, .20, 4, low=.20)
    rnd = random.Random(3)
    for k in range(5):
        a = TAU * k / 5
        s.gem('root', 't_silver', (.62 * math.cos(a), .30 * math.sin(a), 1.02 + .5 * math.sin(a * 2 + 1)), .035, .08, 4, low=.08)


@thing(256)
def starshard(s):
    """A star that was torn out of the sky, half buried."""
    c = V((0, 0, .98))
    for k in range(8):
        a = TAU * k / 8 + .2
        long = .82 if k % 2 == 0 else .46
        d = V((math.cos(a) * .92, math.sin(a) * .25, math.sin(a))).normalized()
        s.gem('root', 't_starstone', c + d * .10, .125 if k % 2 == 0 else .10, long, 4, d, low=.12)
        s.gem('root', 't_shine', c + d * (.10 + long * .30), .085 if k % 2 == 0 else .07, long * .5, 4, d, low=.10)
    for y in (-1, 1):
        s.gem('root', 't_shine', c + V((0, y * .06, 0)), .16, .34, 6, (0, y, 0), low=.05)
    s.ring('root', 't_gold', c, (.2, 1, .1), .40, .024, 30, 5)
    rubble(s, 't_dark', .62, 9, .24, 51)


@thing(256)
def riftarrow(s):
    """An arrow as long as a spear; the ground around it is torn open."""
    lean = V((-.20, .10, 1)).normalized()
    at = lambda h: V((.16, -.08, -.1)) + lean * h
    s.tube('root', 't_dark', [at(0), at(1.2), at(2.2)], .038, 8, 10)
    for h in (.45, .62, 1.62, 1.72):
        s.ring('root', 't_silver', at(h), lean, .045, .014, 14, 5)
    x = lean.cross(V((0, 1, 0))).normalized()
    y = lean.cross(x)
    for k in range(3):
        a = TAU * k / 3
        d = x * math.cos(a) + y * math.sin(a)
        s.sheet('root', 't_violet', lambda u, v, d=d: at(1.72 + v * .56) + d * (.03 + u * .20 * (1 - v * .35)) + lean * (.18 * u), 3, 6, .012)
    for k in range(7):
        a = TAU * k / 7 + .2
        d = V((math.cos(a), math.sin(a), 0))
        s.gem('root', 't_violet', d * .33 + V((0, 0, .05)), .065, .42 if k % 2 else .28, 5, (d.x * .7, d.y * .7, 1), low=.1)
    rubble(s, 't_dark', .50, 8, .17, 71)


for name in (JOBS if WHAT == ['all'] else WHAT):
    fn, size, joints = JOBS[name]
    reset()
    s = Sculpt(name, dict(joints))
    fn(s)
    ob = mesh(s, None, size)
    img = bake(ob, size, os.path.join(GAME, 'textures', 'boss', name + '.png'))
    finish(ob, img)
    print('BUILT', name, export(ob, s.joints, os.path.join(GAME, 'boss', name + '.afm')), flush=True)
    sc = bpy.context.scene
    sc.cycles.samples = 16
    sc.cycles.use_denoising = True
    tall = {'pillar': 4.6, 'mirror': 3.0, 'briar': 4.2, 'royal': 3.2}.get(name, 2.6)
    fit.light((0, 0, tall * .4), tall * .8)
    fit.camera(os.path.join(OUT, name + '_0.png'), (0, 0, tall * .40), 9, -28, 1.2, (420, 420), ortho=tall)
