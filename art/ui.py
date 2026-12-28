"""blender -b --factory-startup -P art/ui.py -- <work folder> <job,...|all> [game=<assets>] [blend=<folder>]
Pictures for the screens, all shaped in Blender: journal, bars, buttons, tab icons, boss portraits, and the spirit Lumi.
One unit is 100 screen pixels; pictures are drawn at twice their size on screen."""
import sys, os, time
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from kit import *
import numpy as np
from gear import star4, band, plume
import view as fit

ART = os.path.dirname(os.path.abspath(__file__))
argv = sys.argv[sys.argv.index('--') + 1:]
OUT, WHAT = argv[0], argv[1].split(',')
OPT = dict(a.split('=') if '=' in a else (a, '1') for a in argv[2:])
GAME = OPT.get('game', os.path.join(ART, '..', 'src', 'main', 'resources', 'assets', 'aetherfall'))
GUI = os.path.join(GAME, 'textures', 'gui')
FLAT = {'root': ((0, 0, 0), None)}

paint('u_gold', '#2a1404', '#a8712a', '#ffe3a0', 'metal', 5, .95)
paint('u_dim', '#140b05', '#5d4120', '#b98b4c', 'metal', 5, .8)
paint('u_iron', '#07080e', '#23283a', '#5d6a8c', 'metal', 5, .8)
paint('u_navy', '#050816', '#101a3c', '#24356c', 'leather', 5, .25)
paint('u_page', '#080c1f', '#152147', '#2a3d78', 'leather', 3.2, .2)
paint('u_well', '#03040b', '#090e22', '#141d3f', 'leather', 5, .15)
paint('u_paper', '#5a4327', '#c9ab77', '#f4e4bd', 'cloth', 9, .4)
paint('u_red', '#26060a', '#93202c', '#ee6a5a', 'cloth', 9, .4)
paint('u_green', '#06200f', '#238048', '#8ff0a4', 'cloth', 9, .4)
paint('u_star', '#7fd4ff', '#c9f1ff', '#ffffff', glow=True)
paint('u_warm', '#ffb640', '#ffe08a', '#fffbe6', glow=True)
paint('u_line', '#2c4a8c', '#36589f', '#4a72c4', glow=True)
paint('u_dust', '#33508f', '#4464a8', '#6f92da', glow=True)


def shot(s, name, w, h, px, sub='gui', samples=24):
    """Renders the shapes seen from the front, w x h units large, px pixels per unit."""
    ob = mesh(s, None, 2048)
    sc = bpy.context.scene
    sc.cycles.samples = samples
    sc.cycles.use_denoising = False
    folder = os.path.join(GAME, 'textures', sub)
    os.makedirs(folder, exist_ok=True)
    path = os.path.join(folder, name + '.png')
    fit.camera(path, (0, 0, 0), 6, 0, 0, (round(w * px), round(h * px)), ortho=max(w, h))
    if 'blend' in OPT:
        bpy.ops.wm.save_as_mainfile(filepath=os.path.join(OPT['blend'], 'ui_' + name + '.blend'), compress=True)
    print(f'PICTURE {name} {round(w * px)}x{round(h * px)}', flush=True)


def fresh(name='ui'):
    reset()
    return Sculpt(name, FLAT)


def bar(s, mat, a, b, r=.020, flat=.7):
    a, b = V(a), V(b)
    s.sweep('root', mat, [a, b], [(r, r * flat)] * 2, 8, up=(0, 0, 1) if abs((b - a).normalized().z) < .8 else (1, 0, 0))


def frame(s, w, h, r=.030, mat='u_gold', y=0, cut=.10):
    """Bevelled border with cut corners."""
    x, z = w / 2, h / 2
    pts = [(-x + cut, z), (x - cut, z), (x, z - cut), (x, -z + cut), (x - cut, -z), (-x + cut, -z), (-x, -z + cut), (-x, z - cut)]
    s.tube('root', mat, [V((p[0], y, p[1])) for p in pts], r, 8, closed=True)


def board(s, w, h, mat, y=.10, cut=.10, thick=.02):
    x, z = w / 2, h / 2
    s.slab('root', mat, [(-x + cut, z), (x - cut, z), (x, z - cut), (x, -z + cut), (x - cut, -z), (-x + cut, -z), (-x, -z + cut), (-x, z - cut)], (0, y, 0), (1, 0, 0), (0, 0, 1), thick, .004, .02)


def swirl(s, mat, c, r, turn, side=1, high=1, n=20, w=.012):
    """Small scroll for the corners."""
    pts = []
    for k in range(n):
        t = k / (n - 1)
        a = turn * t * TAU
        q = r * (1 - .82 * t)
        pts.append(V((c[0] + side * (r - math.cos(a) * q), c[1], c[2] + high * math.sin(a) * q)))
    s.sweep('root', mat, pts, [w * (1 - .45 * k / (n - 1)) for k in range(n)], 6)


JOBS = {}


def job(fn):
    JOBS[fn.__name__] = fn
    return fn


W, H = 4.32, 2.56                                      # the journal, 432 x 256 on screen


@job
def journal():
    s = fresh()
    board(s, W - .06, H - .06, 'u_iron', .16, .16)
    board(s, W - .16, H - .16, 'u_navy', .13, .14)
    frame(s, W - .08, H - .08, .032, 'u_gold', .06, .17)
    frame(s, W - .19, H - .19, .010, 'u_dim', .08, .14)
    # page and the column for the tabs
    px, pw, ph = .235, W - .78, H - .50
    s.box('root', 'u_page', (px, .10, -.095), (pw, .02, ph), bevel=.006)
    x0, x1, z0, z1 = px - pw / 2, px + pw / 2, -.095 - ph / 2, -.095 + ph / 2
    s.tube('root', 'u_gold', [(x0, .07, z0), (x1, .07, z0), (x1, .07, z1), (x0, .07, z1)], .011, 6, closed=True)
    for sx, x in ((1, x0), (-1, x1)):
        for sz, z in ((1, z0), (-1, z1)):
            swirl(s, 'u_dim', (x + sx * .03, .075, z + sz * .10), .055, 1.15, sx, sz, w=.007)
            star4(s, 'root', 'u_gold', (x, .055, z), .045, .012)
    # night sky on the page: dust and faint constellations
    rnd = random.Random(12)
    for _ in range(170):
        r = rnd.random() ** 4 * .014 + .0028
        star4(s, 'root', 'u_dust', (rnd.uniform(x0 + .05, x1 - .05), .085, rnd.uniform(z0 + .05, z1 - .05)), r, .001)
    for seed, cx, cz in ((3, -1.0, .50), (5, .9, -.55), (8, 1.45, .55), (11, -.35, -.75)):
        q = random.Random(seed)
        pts = [V((cx + math.cos(k * 1.1 + seed) * q.uniform(.15, .36), .086, cz + math.sin(k * 1.3 + seed) * q.uniform(.10, .28))) for k in range(6)]
        for a, b in zip(pts, pts[1:]):
            s.tube('root', 'u_line', [a, b], .0016, 3)
        for p in pts:
            star4(s, 'root', 'u_dust', p, .020, .001)
    # corners, crown and side ornaments
    for sx in (-1, 1):
        for sz in (-1, 1):
            c = (sx * (W / 2 - .115), .02, sz * (H / 2 - .115))
            s.ball('root', 'u_iron', c, .085, 14, 8, (1, .5, 1))
            s.ring('root', 'u_gold', (c[0], c[1] - .02, c[2]), (0, 1, 0), .078, .016, 20, 6)
            star4(s, 'root', 'u_star', (c[0], c[1] - .055, c[2]), .062, .012)
            swirl(s, 'u_gold', (c[0] - sx * .07, .03, c[2] + sz * .015), .085, 1.2, -sx, -sz, w=.013)
            swirl(s, 'u_gold', (c[0] - sx * .005, .03, c[2] - sz * .13), .055, 1.1, -sx, -sz, w=.011)
    z = H / 2 - .085
    s.ring('root', 'u_gold', (0, .0, z - .015), (0, 1, 0), .090, .017, 24, 6)
    s.ball('root', 'u_iron', (0, .02, z - .015), .080, 14, 8, (1, .4, 1))
    star4(s, 'root', 'u_warm', (0, -.03, z - .015), .072, .014, 8, .42)
    for sx in (-1, 1):
        s.horn('root', 'u_gold', [(sx * .10, .0, z), (sx * .22, .0, z + .028), (sx * .38, .0, z - .002), (sx * .52, .02, z + .010)], .026, .004, 8, 12)
        s.horn('root', 'u_gold', [(sx * .10, .0, z - .03), (sx * .19, .0, z - .062), (sx * .30, .0, z - .050)], .018, .003, 7, 9)
        s.gem('root', 'u_star', (sx * .58, .0, z + .005), .020, .036, 6)
    shot(s, 'journal', W, H, 200)


@job
def bossbar():
    """Bar window: 250 x 7, its corner at 23, 13 of a 296 x 34 picture."""
    w, h = 2.96, .34
    s = fresh()
    zc = h / 2 - .165
    top, low, half = zc + .035, zc - .035, 1.25
    for z in (top + .014, low - .014):
        bar(s, 'u_gold', (-half - .02, .0, z), (half + .02, .0, z), .016)
        bar(s, 'u_dim', (-half - .02, .03, z), (half + .02, .03, z), .026, .5)
    for sx in (-1, 1):
        x = sx * (half + .045)
        s.box('root', 'u_iron', (x, .02, zc), (.075, .05, .13), (0, 45, 0), .010)
        s.box('root', 'u_gold', (x, .04, zc), (.105, .04, .105), (0, 45, 0), .012)
        s.gem('root', 'u_red', (x, -.03, zc), .028, .046, 6)
        s.horn('root', 'u_gold', [(x + sx * .03, .0, zc + .02), (x + sx * .085, .0, zc + .055), (x + sx * .165, .0, zc + .025)], .020, .002, 7, 9)
        s.horn('root', 'u_gold', [(x + sx * .03, .0, zc - .02), (x + sx * .085, .0, zc - .055), (x + sx * .165, .0, zc - .025)], .020, .002, 7, 9)
        s.horn('root', 'u_gold', [(x - sx * .02, -.01, low - .02), (x - sx * .16, -.01, low - .058), (x - sx * .34, .0, low - .026)], .017, .002, 7, 10)
    s.horn('root', 'u_gold', [(-.02, -.02, low - .020), (-.13, -.02, low - .062), (-.30, .0, low - .024)], .018, .002, 7, 10)
    s.horn('root', 'u_gold', [(.02, -.02, low - .020), (.13, -.02, low - .062), (.30, .0, low - .024)], .018, .002, 7, 10)
    s.gem('root', 'u_warm', (0, -.04, low - .040), .024, .036, 6)
    shot(s, 'bossbar', w, h, 200)


@job
def dialog():
    """Speech box 300 x 66 with a round window for the speaker at the left."""
    w, h = 3.0, .66
    s = fresh()
    s.box('root', 'u_iron', (.16, .14, -.02), (w - .40, .02, h - .14), bevel=.008)
    s.box('root', 'u_page', (.16, .12, -.02), (w - .44, .02, h - .18), bevel=.006)
    x0, x1, z0, z1 = .16 - (w - .42) / 2, .16 + (w - .42) / 2, -.02 - (h - .16) / 2, -.02 + (h - .16) / 2
    s.tube('root', 'u_gold', [(x0, .08, z0), (x1, .08, z0), (x1, .08, z1), (x0, .08, z1)], .014, 6, closed=True)
    for z, sz in ((z0, 1), (z1, -1)):
        star4(s, 'root', 'u_gold', (x1, .05, z), .046, .012)
        swirl(s, 'u_dim', (x1 - .04, .07, z + sz * .08), .045, 1.1, -1, sz, w=.007)
    c = (-w / 2 + .33, .05, 0)
    s.ball('root', 'u_well', (c[0], .10, 0), .290, 28, 10, (1, .25, 1))
    s.ring('root', 'u_gold', c, (0, 1, 0), .292, .024, 40, 8)
    s.ring('root', 'u_dim', (c[0], .03, 0), (0, 1, 0), .262, .008, 40, 6)
    for k in range(8):
        a = TAU * k / 8
        star4(s, 'root', 'u_gold', (c[0] + math.sin(a) * .296, .01, math.cos(a) * .296), .034 if k % 2 == 0 else .020, .010)
    rnd = random.Random(4)
    for _ in range(26):
        a, r = rnd.uniform(0, TAU), rnd.random() ** .5 * .23
        star4(s, 'root', 'u_dust', (c[0] + math.sin(a) * r, .015, math.cos(a) * r), rnd.uniform(.006, .016), .001)
    shot(s, 'dialog', w, h, 200)


@job
def buttons():
    """Three states above each other, 96 x 18 each: rest, pointed at, off."""
    s = fresh()
    w, h = .96, .54
    for i, (face, edge, y) in enumerate((('u_navy', 'u_dim', 0), ('u_page', 'u_gold', 0), ('u_well', 'u_iron', 0))):
        z = h / 2 - .09 - i * .18
        s.box('root', edge, (0, .10, z), (w - .01, .04, .170), bevel=.018)
        s.box('root', face, (0, .07, z), (w - .05, .04, .130), bevel=.012)
        for sx in (-1, 1):
            s.gem('root', 'u_star' if i == 1 else edge, (sx * (w / 2 - .030), .03, z), .014, .026, 4)
    shot(s, 'button', w, h, 200)
    s = fresh()
    for i, (face, edge) in enumerate((('u_navy', 'u_dim'), ('u_page', 'u_gold'))):
        x = (i - .5) * .30
        s.box('root', edge, (x, .10, 0), (.285, .04, .285), bevel=.030)
        s.box('root', face, (x, .07, 0), (.245, .04, .245), bevel=.020)
        for sx in (-1, 1):
            for sz in (-1, 1):
                s.gem('root', 'u_warm' if i else 'u_dim', (x + sx * .118, .03, sz * .118), .012, .020, 4)
    shot(s, 'tab', .60, .30, 200)


@job
def nodes():
    """Stars of the constellations: dark, open, lit; small and great. 24 x 24 each."""
    s = fresh()
    for i in range(3):
        for j in range(2):
            x, z = (i - 1) * .24, (.5 - j) * .24
            r = .085 if j else .068
            m = ('u_iron', 'u_dim', 'u_gold')[i]
            s.ball('root', 'u_well', (x, .06, z), r * .95, 16, 8, (1, .4, 1))
            s.ring('root', m, (x, .0, z), (0, 1, 0), r, .011 if j else .009, 24, 6)
            if j:
                for k in range(4):
                    a = TAU * (k + .5) / 4
                    s.gem('root', m, (x + math.sin(a) * r * 1.16, -.01, z + math.cos(a) * r * 1.16), .012, .018, 4)
            star4(s, 'root', ('u_iron', 'u_line', 'u_warm')[i], (x, -.03, z), r * .86, .010, 8 if j else 4, .40)
    shot(s, 'node', .72, .48, 200)


def icon(name, build, size=.32, sub='gui', px=32):
    s = fresh(name)
    build(s)
    ob = mesh(s, None, 1024)
    raw = os.path.join(OUT, name + '_raw.png')
    sc = bpy.context.scene
    sc.cycles.samples = 16
    fit.camera(raw, (0, 0, 0), 6, -18, 1.6, (px - 2) * 8 and ((px - 2) * 8, (px - 2) * 8), ortho=size)
    folder = os.path.join(GAME, 'textures', sub)
    os.makedirs(folder, exist_ok=True)
    fit.icon(raw, os.path.join(folder, name + '.png'), px)
    print('ICON', name, flush=True)


@job
def icons():
    r = 'root'

    def compass(s):
        s.ball(r, 'u_iron', (0, .03, 0), .125, 24, 8, (1, .35, 1))
        s.ring(r, 'u_gold', (0, 0, 0), (0, 1, 0), .125, .018, 28, 6)
        s.blade(r, 'u_red', (0, -.03, 0), (.06, -.03, .10), (1, 0, 0), [(0, .024), (1, .001)], .010)
        s.blade(r, 'u_paper', (0, -.03, 0), (-.06, -.03, -.10), (1, 0, 0), [(0, .024), (1, .001)], .010)
        s.ball(r, 'u_gold', (0, -.045, 0), .014, 8, 5)
        s.ring(r, 'u_gold', (0, 0, .150), (0, 1, 0), .020, .008, 12, 5)

    def scroll(s):
        s.sheet(r, 'u_paper', lambda u, v: ((u - .5) * .19, .02 * math.sin(v * 5), .11 - .22 * v), 4, 8, .012)
        for z in (.115, -.115):
            s.sweep(r, 'u_paper', [(-.115, 0, z), (.115, 0, z)], [.026] * 2, 12)
            for x in (-.13, .13):
                s.ball(r, 'u_gold', (x, 0, z), .024, 10, 6)
        for k in range(3):
            s.box(r, 'u_dim', (-.01 + .01 * k, -.035, .055 - .038 * k), (.12 - .02 * k, .01, .012), bevel=.002)
        s.ball(r, 'u_red', (.055, -.035, -.065), .030, 12, 6, (1, .4, 1))

    def skull(s):
        s.ball(r, 'bone', (0, 0, .025), .100, 16, 10, (1, .95, .92))
        s.box(r, 'bone', (0, -.035, -.075), (.105, .09, .075), bevel=.018)
        for x in (-.040, .040):
            s.ball(r, 'void', (x, -.082, .012), .030, 10, 6, (1, .5, 1.05))
            s.ball(r, 'u_warm', (x, -.100, .010), .009, 6, 4)
            s.horn(r, 'u_dim', [(x * 2.1, 0, .07), (x * 3.3, 0, .10), (x * 3.4, -.02, .165)], .028, .003, 8, 8)
        s.gem(r, 'void', (0, -.095, -.030), .012, .020, 3)
        for k in range(4):
            s.box(r, 'void', (-.036 + .024 * k, -.082, -.082), (.006, .012, .045), bevel=.001)

    def heart(s):
        for k, (h, m) in enumerate(((.075, 'u_red'), (.125, 'u_green'), (.175, 'u_star'))):
            x = -.085 + k * .085
            s.box(r, 'u_iron', (x, .02, -.115), (.074, .08, .025), bevel=.006)
            s.gem(r, m, (x, 0, -.105 + h * .5), .034, h * .62, 6)
        s.tube(r, 'u_gold', [(-.13, -.02, -.02), (-.03, -.03, .05), (.02, -.03, .035), (.12, -.03, .135)], .010, 5, 10)
        s.blade(r, 'u_gold', (.10, -.03, .115), (.145, -.03, .160), (1, 0, -1), [(0, .034), (1, .001)], .010)

    def stars(s):
        pts = [(-.12, .02), (-.05, .10), (.02, .03), (.10, .09), (.085, -.05), (-.02, -.10)]
        for a, b in zip(pts, pts[1:]):
            s.tube(r, 'u_line', [(a[0], 0, a[1]), (b[0], 0, b[1])], .007, 5)
        for k, (x, z) in enumerate(pts):
            star4(s, r, 'u_warm' if k == 2 else 'u_star', (x, -.02, z), .058 if k == 2 else .036, .010)

    def anvil(s):
        s.box(r, 'u_iron', (0, 0, -.105), (.20, .11, .045), bevel=.010)
        s.box(r, 'u_iron', (0, 0, -.055), (.10, .08, .07), bevel=.010)
        s.box(r, 'iron', (.01, 0, .010), (.21, .10, .065), bevel=.012)
        s.horn(r, 'iron', [(-.09, 0, .014), (-.14, 0, .018), (-.175, 0, .030)], .036, .004, 8, 8)
        s.sweep(r, 'wood', [(.02, -.02, .07), (.12, -.04, .145)], [.012] * 2, 7)
        s.box(r, 'u_gold', (.012, -.018, .072), (.060, .055, .10), (0, 55, 0), .010)
        star4(s, r, 'u_warm', (-.05, -.06, .075), .045, .008)

    def book(s):
        s.box(r, 'u_red', (0, .02, 0), (.20, .07, .25), bevel=.010)
        s.box(r, 'u_paper', (.012, -.005, 0), (.185, .045, .225), bevel=.004)
        s.box(r, 'u_red', (0, -.035, 0), (.20, .016, .25), bevel=.006)
        s.box(r, 'u_gold', (-.088, -.040, 0), (.018, .020, .25), bevel=.004)
        star4(s, r, 'u_gold', (.010, -.050, .02), .060, .008)
        for z in (.105, -.105):
            s.box(r, 'u_gold', (.080, -.040, z), (.036, .020, .036), bevel=.006)

    def essence(s):
        star4(s, r, 'u_star', (0, -.02, 0), .150, .030, 4, .34)
        star4(s, r, 'u_warm', (0, -.05, 0), .075, .026, 4, .36, ux=(1, 0, 1), uy=(-1, 0, 1))
        s.ring(r, 'u_gold', (0, 0, 0), (.25, 1, .3), .100, .010, 24, 5)

    def meteor(s):
        rnd = random.Random(2)
        s.gem(r, 'u_iron', (0, .02, -.03), .085, .10, 7, low=.09)
        for k in range(7):
            a = TAU * k / 7
            s.gem(r, 'u_star', (math.cos(a) * .07, -.01 - .05 * math.sin(a), rnd.uniform(-.05, .05)), .022, rnd.uniform(.05, .09), 5, (math.cos(a), -math.sin(a), .9))
        star4(s, r, 'u_warm', (0, -.09, .00), .06, .01)

    for name, fn in (('tab_story', compass), ('tab_bounty', scroll), ('tab_dungeon', skull), ('tab_growth', heart), ('tab_star', stars), ('tab_forge', anvil), ('tab_codex', book), ('meteor', meteor)):
        icon(name, fn)
    icon('essence', essence, .34, 'item')


@job
def lumi():
    """The guide: a small star spirit in a night-blue hood."""
    reset()
    joints = {'root': ((0, 0, 0), None), 'body': ((0, 0, .20), 'root'), 'head': ((0, 0, .27), 'body'), 'star': ((0, .02, .50), 'head'),
              'wing.L': ((.035, .06, .24), 'body'), 'wing2.L': ((.030, .06, .19), 'body'), 'tail': ((0, .02, .13), 'body'), 'arm.L': ((.055, -.01, .225), 'body')}
    for k in [k for k in joints if k.endswith('.L')]:
        (x, y, z), q = joints[k]
        joints[k[:-1] + 'R'] = ((-x, y, z), q)
    paint('l_skin', '#8fa4c8', '#dfeaff', '#ffffff', 'skin', 6, .1)
    paint('l_hood', '#0a1236', '#2a46a0', '#86aaf4', 'cloth', 16, .4)
    paint('l_wing', '#58c8ff', '#a9e8ff', '#ffffff', glow=True)
    paint('l_star', '#ffc040', '#ffe690', '#ffffff', glow=True)
    paint('l_eye', '#0a1030', '#101a48', '#22357c', 'skin', 6, 0)
    paint('l_blush', '#e08a9a', '#ffb0b8', '#ffd0d0', 'skin', 6, 0)
    s = Sculpt('lumi', joints)
    s.ball('head', 'l_skin', (0, -.012, .345), .092, 18, 12, (1, .92, .95))
    s.sweep('head', 'l_hood', [(0, .012, .262), (0, .014, .30), (0, .014, .36), (0, .018, .42), (0, .030, .462), (0, .050, .485)], [(.092, .080), (.112, .100), (.116, .106), (.092, .088), (.050, .055), (.012, .016)], 22, arc=(-48, 228), thick=.012)
    s.horn('head', 'l_hood', [(0, .02, .455), (0, .07, .52), (0, .13, .53), (0, .175, .48)], .045, .006, 9, 10)
    s.tube('head', 'gold', [(.075, -.064, .268), (.092, -.060, .33), (.080, -.062, .40), (.035, -.062, .446), (0, -.060, .456), (-.035, -.062, .446), (-.080, -.062, .40), (-.092, -.060, .33), (-.075, -.064, .268)], .008, 6, 28)
    star4(s, 'star', 'l_star', (0, .182, .455), .042, .012, ux=(1, 0, 0))
    star4(s, 'head', 'l_star', (0, -.076, .462), .030, .010)
    s.mirror = True
    s.ball('head', 'l_eye', (.034, -.086, .345), .020, 12, 8, (.82, .5, 1.3), rot=(0, 0, 14))
    s.ball('head', 'l_star', (.038, -.0975, .354), .0065, 6, 4)
    s.ball('head', 'l_blush', (.058, -.078, .318), .013, 8, 5, (1, .35, .6), rot=(0, 0, 32))
    s.mirror = False
    s.tube('head', 'l_eye', [(-.010, -.0985, .315), (0, -.1005, .310), (.010, -.0985, .315)], .0028, 4, 5)
    s.sweep('body', 'l_hood', [(0, 0, .275), (0, 0, .24), (0, .004, .19), (0, .010, .135)], [(.040, .034), (.058, .050), (.072, .062), (.082, .072)], 16, wave=lambda a, t: .10 * t * math.sin(a * 6))
    s.tube('body', 'gold', [(math.cos(TAU * k / 16) * .046, math.sin(TAU * k / 16) * .040, .262) for k in range(16)], .008, 5, closed=True)
    star4(s, 'body', 'l_star', (0, -.062, .225), .022, .008)
    s.horn('tail', 'l_skin', [(0, .012, .150), (0, .02, .09), (.01, .05, .045), (-.005, .09, .03)], .046, .004, 10, 10)
    s.mirror = True
    s.horn('arm.L', 'l_hood', [(.045, -.005, .245), (.085, -.02, .215), (.105, -.045, .185)], .022, .020, 8, 6)
    s.ball('arm.L', 'l_skin', (.108, -.050, .180), .017, 8, 6)
    for bone, root, tip, w in (('wing.L', (.035, .062, .245), (.235, .13, .40), .050), ('wing2.L', (.030, .062, .200), (.180, .12, .135), .036)):
        a, b = V(root), V(tip)
        s.blade(bone, 'l_wing', a, b, (b - a).cross(V((0, 1, 0))), [(0, .006), (.25, w * .75), (.6, w), (.88, w * .55), (1, .003)], .004)
        s.tube(bone, 'gold', [a, a.lerp(b, .5) + V((0, -.004, .012)), a.lerp(b, .95)], .004, 4, 7)
    s.mirror = False
    ob = mesh(s, None, 256)
    for d in ('boss', 'textures/boss', 'textures/gui'):
        os.makedirs(os.path.join(GAME, d), exist_ok=True)
    img = bake(ob, 256, os.path.join(GAME, 'textures', 'boss', 'lumi.png'))
    finish(ob, img)
    print('BUILT lumi', export(ob, s.joints, os.path.join(GAME, 'boss', 'lumi.afm')), flush=True)
    sc = bpy.context.scene
    sc.cycles.samples = 32
    sc.cycles.use_denoising = True
    fit.light((0, 0, .3), .55)
    fit.camera(os.path.join(GUI, 'lumi.png'), (0, 0, .36), 2, -16, .15, (112, 112), ortho=.40)
    fit.camera(os.path.join(OUT, 'lumi_0.png'), (0, .02, .29), 2, -28, .25, (420, 540), ortho=.62)
    fit.camera(os.path.join(OUT, 'lumi_1.png'), (0, .02, .29), 2, 150, .25, (420, 540), ortho=.62)
    if 'blend' in OPT:
        img.pack()
        bpy.ops.wm.save_as_mainfile(filepath=os.path.join(OPT['blend'], 'lumi.blend'), compress=True)


@job
def meteor():
    """The fallen star of the night event: a cracked rock full of light."""
    reset()
    from bosses import rockpile
    paint('m_rock', '#0a0c18', '#2b3354', '#7d8cc4', 'stone', 9, .7)
    paint('m_glow', '#56d0ff', '#a6ecff', '#ffffff', glow=True)
    s = Sculpt('meteor', {'root': ((0, 0, 0), None), 'core': ((0, 0, 1.1), 'root'), 'ring': ((0, 0, 1.1), 'root')})
    rnd = random.Random(7)
    for k in range(9):
        a = TAU * k / 9 + rnd.uniform(-.2, .2)
        rockpile(s, 'root', 'm_rock', (math.cos(a) * rnd.uniform(.55, .8), math.sin(a) * rnd.uniform(.55, .8), rnd.uniform(.0, .16)), rnd.uniform(.20, .38), k + 2)
    for k in range(7):
        a = TAU * k / 7 + .3
        d = V((math.cos(a), math.sin(a), 0))
        s.gem('root', 'm_glow', d * rnd.uniform(.35, .7) + V((0, 0, .25)), rnd.uniform(.05, .09), rnd.uniform(.25, .5), 6, (d.x * .5, d.y * .5, 1), low=.2)
    s.gem('core', 'm_glow', (0, 0, 1.1), .24, .46, 6, low=.40)
    for k in range(6):
        a = TAU * k / 6
        d = V((math.cos(a), math.sin(a), rnd.uniform(-.3, .5))).normalized()
        s.gem('core', 'm_rock', V((0, 0, 1.08)) + d * .22, .085, .22, 5, d, low=.08)
    for k in range(5):
        a = TAU * k / 5
        rockpile(s, 'ring', 'm_rock', (math.cos(a) * .75, math.sin(a) * .75, 1.1 + .1 * math.sin(k * 2)), rnd.uniform(.06, .11), k + 20)
    ob = mesh(s, None, 256)
    img = bake(ob, 256, os.path.join(GAME, 'textures', 'boss', 'meteor.png'))
    finish(ob, img)
    print('BUILT meteor', export(ob, s.joints, os.path.join(GAME, 'boss', 'meteor.afm')), flush=True)
    sc = bpy.context.scene
    sc.cycles.samples = 24
    sc.cycles.use_denoising = True
    fit.light((0, 0, .8), 1.8)
    fit.camera(os.path.join(OUT, 'meteor_0.png'), (0, 0, .75), 5, -28, 1.2, (420, 540), ortho=2.2)
    if 'blend' in OPT:
        img.pack()
        bpy.ops.wm.save_as_mainfile(filepath=os.path.join(OPT['blend'], 'meteor.blend'), compress=True)


@job
def travel():
    """The page of the summoning stones: a list on the left, a picture of the town on the right."""
    s = fresh()
    board(s, W - .06, H - .06, 'u_iron', .16, .16)
    board(s, W - .16, H - .16, 'u_navy', .13, .14)
    frame(s, W - .08, H - .08, .032, 'u_gold', .06, .17)
    frame(s, W - .19, H - .19, .010, 'u_dim', .08, .14)
    s.box('root', 'u_page', (0, .10, -.08), (W - .32, .02, H - .52), bevel=.006)
    for x in (-W / 2 + 1.43,): s.tube('root', 'u_dim', [(x, .075, -H / 2 + .24), (x, .075, H / 2 - .38)], .008, 6)
    rnd = random.Random(5)
    for _ in range(150): star4(s, 'root', 'u_dust', (rnd.uniform(-1.95, 1.95), .085, rnd.uniform(-1.0, .85)), rnd.random() ** 4 * .014 + .0028, .001)
    # a crown with the stone between two scrolls
    z = H / 2 - .20
    for sx in (-1, 1):
        s.horn('root', 'u_gold', [(sx * .56, .04, z - .02), (sx * .95, .04, z + .03), (sx * 1.5, .04, z - .01)], .016, .004, 6, 14)
        swirl(s, 'u_gold', (sx * 1.5, .03, z - .01), .06, 1.2, sx, 1, w=.012); star4(s, 'root', 'u_star', (sx * .60, .0, z - .02), .045, .010)
        for sz in (-1, 1):
            c = (sx * (W / 2 - .115), .02, sz * (H / 2 - .115)); s.ball('root', 'u_iron', c, .085, 14, 8, (1, .5, 1)); s.ring('root', 'u_gold', (c[0], c[1] - .02, c[2]), (0, 1, 0), .078, .016, 20, 6); star4(s, 'root', 'u_star', (c[0], c[1] - .055, c[2]), .062, .012)
            swirl(s, 'u_gold', (c[0] - sx * .07, .03, c[2] + sz * .015), .085, 1.2, -sx, -sz, w=.013); swirl(s, 'u_gold', (c[0] - sx * .005, .03, c[2] - sz * .13), .055, 1.1, -sx, -sz, w=.011)
    shot(s, 'travel', W, H, 200)


@job
def homestone():
    """The pocket piece of a summoning stone."""
    s = fresh('homestone')
    paint('h_heart', '#3f9be0', '#9fdcff', '#ffffff', glow=True)
    s.gem('root', 'h_heart', (0, 0, -.005), .062, .125, 6, low=.105)
    for sx in (-1, 1):
        s.horn('root', 'u_iron', [(sx * .03, -.02, -.135), (sx * .115, -.03, -.06), (sx * .115, -.03, .05), (sx * .035, -.02, .145)], .024, .004, 6, 12, 0, 2.6, .8)
        s.gem('root', 'u_warm', (sx * .118, -.05, -.005), .016, .030, 5)
    s.ring('root', 'u_gold', (0, 0, .0), (.2, .55, .9), .098, .011, 26, 6)
    s.ring('root', 'u_gold', (0, 0, .152), (0, 1, 0), .018, .006, 14, 6)
    s.box('root', 'u_gold', (0, -.01, -.14), (.09, .05, .022), bevel=.006)
    shot(s, 'homestone', .34, .34, 32 / .34, 'item')


@job
def waystone():
    """The summoning stone of the towns: four horns of dark steel around a crystal, rings of runes turning about it. One unit is one block."""
    reset()
    paint('w_stone', '#06080f', '#1c2438', '#56678f', 'stone', 4, .8)
    paint('w_slab', '#0a0d16', '#2a3450', '#7f92bd', 'stone', 3, .9)
    paint('w_steel', '#05060b', '#1d2433', '#7787a8', 'metal', 5, .9)
    paint('w_gold', '#2a1404', '#a8712a', '#ffe3a0', 'metal', 5, .95)
    paint('w_rune', '#b8d4ea', '#e2f2ff', '#ffffff', glow=True)
    paint('w_heart', '#7d9cc0', '#cfe6fb', '#ffffff', glow=True)
    s = Sculpt('waystone', {'root': ((0, 0, 0), None), 'core': ((0, 0, 4.1), 'root'), 'ring1': ((0, 0, 4.1), 'root'), 'ring2': ((0, 0, 4.1), 'root'), 'shard': ((0, 0, 4.1), 'root')})
    rnd = random.Random(4)
    for z0, z1, r0, r1, m in ((-.4, .32, 3.0, 2.9, 'w_stone'), (.32, .40, 2.75, 2.75, 'w_gold'), (.40, .78, 2.55, 2.4, 'w_slab'), (.78, 1.12, 1.95, 1.75, 'w_stone'), (1.12, 1.2, 1.6, 1.55, 'w_gold')):
        s.limb('root', m, (0, 0, z0), (0, 0, z1), [(0, r0, r0), (1, r1, r1)], 8, smooth=False)
    s.ring('root', 'w_rune', (0, 0, 1.21), (0, 0, 1), 1.28, .05, 40, 4)
    s.ring('root', 'w_rune', (0, 0, .79), (0, 0, 1), 2.18, .035, 40, 4)
    for k in range(24):
        a = TAU * k / 24; d = V((math.cos(a), math.sin(a), 0)); s.box('root', 'w_rune', d * 2.18 + V((0, 0, .79)), (.10 if k % 3 else .22, .04, .03), (0, 0, math.degrees(a)), .004)
    for k in range(8):
        a = TAU * (k + .5) / 8; d = V((math.cos(a), math.sin(a), 0)); c = d * 2.68 + V((0, 0, .0))
        for i in range(3): s.box('root', 'w_rune', c + V((-d.y, d.x, 0)) * (i - 1) * .22 + V((0, 0, .02 + .05 * (i % 2))), (.05, .05, .18 + .10 * ((k + i) % 3)), (0, 0, math.degrees(a)), .004)
    for k in range(4):
        a = TAU * (k + .5) / 4; d = V((math.cos(a), math.sin(a), 0)); side = V((-d.y, d.x, 0))
        def at(r, z, w=0): return d * r + V((0, 0, z)) + side * w
        path = [at(2.25, .2), at(2.55, 1.6), at(2.75, 3.2), at(2.45, 4.9), at(1.75, 6.2), at(1.05, 6.9)]
        s.horn('root', 'w_steel', path, .40, .04, 6, 22, 0, 2.6, .8)
        s.horn('root', 'w_steel', [at(2.6, 1.5), at(3.15, 2.4), at(3.3, 3.5)], .20, .01, 5, 10)
        s.horn('root', 'w_steel', [at(2.72, 3.4), at(3.2, 4.4), at(3.15, 5.4)], .16, .01, 5, 10)
        s.tube('root', 'w_rune', [at(1.93, .9), at(2.19, 1.7), at(2.42, 3.2), at(2.16, 4.75), at(1.56, 5.95), at(1.0, 6.62)], .035, 5, 26)
        for q, (r, z, w) in enumerate(((2.42, 1.0, .50), (2.72, 2.5, .44), (2.66, 4.1, .38))):
            s.ring('root', 'w_gold', at(r, z), (d.x * (.12 - q * .1), d.y * (.12 - q * .1), 1), w, .07, 16, 6)
        s.gem('root', 'w_heart', at(1.0, 7.05), .11, .34, 6)
        s.gem('root', 'w_heart', at(2.2, 1.55), .13, .30, 5, (-d.x * .4, -d.y * .4, 1))
    s.gem('core', 'w_heart', (0, 0, 4.1), .62, 1.55, 6, low=1.35)
    for k in range(6):
        a = TAU * k / 6 + .3; d = V((math.cos(a), math.sin(a), 0)); s.gem('core', 'w_heart', d * .62 + V((0, 0, 3.7 + .5 * (k % 2))), .15, .62, 5, (d.x * .35, d.y * .35, 1), low=.45)
    for name, r, n, w in (('ring1', 1.45, 12, .085), ('ring2', 1.95, 16, .07)):
        s.ring(name, 'w_gold', (0, 0, 4.1), (0, 0, 1), r, w, 56, 6, 1.8)
        for k in range(n):
            a = TAU * k / n; d = V((math.cos(a), math.sin(a), 0)); c = d * (r + .09) + V((0, 0, 4.1))
            s.box(name, 'w_rune', c, (.03, .10 if k % 2 else .17, .10), (0, 0, math.degrees(a)), .004)
            if k % 4 == 0: s.gem(name, 'w_heart', d * (r + .02) + V((0, 0, 4.1)), .09, .26, 5)
    for k in range(9):
        a = TAU * k / 9; d = V((math.cos(a), math.sin(a), 0)); s.gem('shard', 'w_heart' if k % 3 == 0 else 'w_slab', d * rnd.uniform(1.0, 2.3) + V((0, 0, 4.1 + rnd.uniform(-1.5, 2.3))), rnd.uniform(.05, .10), rnd.uniform(.14, .30), 5, (rnd.uniform(-.5, .5), rnd.uniform(-.5, .5), 1), low=.12)
    ob = mesh(s, None, 1024)
    img = bake(ob, 1024, os.path.join(GAME, 'textures', 'boss', 'waystone.png'))
    finish(ob, img)
    print('BUILT waystone', export(ob, s.joints, os.path.join(GAME, 'boss', 'waystone.afm')), flush=True)
    sc = bpy.context.scene
    sc.cycles.samples = 24
    sc.cycles.use_denoising = True
    fit.light((0, 0, 3), 7)
    fit.camera(os.path.join(OUT, 'waystone_0.png'), (0, 0, 3.4), 18, -28, 1.2, (540, 640), ortho=8.6)


# where the face is: height, how much to show, view angle
FACES = {'sentinel': (1.80, .62, -24), 'valgar': (1.86, .80, -26), 'seraphine': (1.82, .62, -24), 'morgas': (1.86, .78, -26), 'neria': (1.80, .60, -26), 'aldric': (1.84, .70, -26),
         'setra': (1.84, .76, -22), 'iskaria': (1.86, .72, -24), 'kaan': (1.88, .90, -26), 'malakai': (1.90, .86, -20), 'bron': (1.86, .76, -30), 'hakuren': (1.80, .66, -26),
         'ignis': (1.90, .92, -24), 'stag_lord': (None, .95, -38), 'prism_lord': (None, 1.5, -18), 'tyrant_lord': (None, 1.35, -22), 'eye_lord': (None, 1.35, -16), 'empress_lord': (1.86, .82, -20), 'fallen_lord': (1.92, .95, -24)}


@job
def portraits():
    """Faces of all bosses in one picture, 5 x 4, 96 pixels each, in the order of the boss numbers."""
    order = list(FACES)
    px = 96
    sheet = np.zeros((px * 4, px * 5, 4), np.float32)
    for i, name in enumerate(order):
        bpy.ops.wm.open_mainfile(filepath=os.path.join(ART, 'blend', name + '.blend'))
        z, size, angle = FACES[name]
        sc = bpy.context.scene
        rig = next(o for o in sc.objects if o.type == 'ARMATURE')
        sc.frame_set(0)
        bones = rig.pose.bones
        if z is None:
            b = bones.get('head') or bones.get('core') or bones.get('body')
            c = rig.matrix_world @ b.head
            c = V((0, c.y, c.z + (.05 if name == 'tyrant_lord' else .12 if name == 'stag_lord' else 0)))
        else:
            h = rig.matrix_world @ bones['head'].head
            c = V((h.x, h.y - .02, h.z + (z - 1.68)))
        prefs = bpy.context.preferences.addons['cycles'].preferences
        sc.render.engine = 'CYCLES'
        sc.cycles.samples = 24
        sc.cycles.use_denoising = True
        path = os.path.join(OUT, f'face_{name}.png')
        fit.camera(path, c, 8, angle, .5, (px, px), ortho=size)
        im = bpy.data.images.load(path)
        a = np.array(im.pixels[:], np.float32).reshape(px, px, 4)
        g = a[..., :3].mean(-1, keepdims=True)
        a[..., :3] = np.clip((g + (a[..., :3] - g) * 1.12) * 1.18, 0, 1)
        r, k = i // 5, i % 5
        sheet[(3 - r) * px:(4 - r) * px, k * px:(k + 1) * px] = a
        print('FACE', name, flush=True)
    o = bpy.data.images.new('faces', px * 5, px * 4, alpha=True)
    o.pixels = sheet.ravel()
    os.makedirs(GUI, exist_ok=True)
    o.filepath_raw = os.path.join(GUI, 'faces.png')
    o.file_format = 'PNG'
    o.save()


for name, fn in JOBS.items():
    if WHAT == ['all'] or name in WHAT:
        t = time.time()
        os.makedirs(OUT, exist_ok=True)
        fn()
        print(f'DONE {name} {time.time() - t:.1f}s', flush=True)
