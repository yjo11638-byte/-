"""Heads, hair and bodies made of clay. The pieces of wear.py that were plain tubes are replaced here:
bodies and long cloth are only noted down and made later by dress(), when the boss has its final build."""
from clay import *
from regal import *
import wear, regal


def body(s):
    if not hasattr(s, 'body'):
        s.body, s.capes, s.robes = {}, [], []
    return s.body


def _mail(mat):
    if mat in MAIL:
        paint('mail', '#08090b', '#3a3d44', '#a9afb8', 'mail', 9, .2)
        return 'mail'
    return mat


def torso(s, mat, w=1.0, d=1.0, low=.98):
    body(s)['torso'] = _mail(mat)


def arms(s, up, low, w=1.0, bare=False):
    body(s).update(arm=_mail(up), fore=_mail(low))


def legs(s, up, low, boot, w=1.0):
    body(s).update(leg=_mail(up), calf=_mail(low), foot=boot)


def hands(s, mat, w=1.0, claws=None):
    body(s).update(hand=mat, claws=claws)
    if MATS[mat]['kind'] == 'metal':
        with both(s):
            c, h = s.j('hand.L'), s.j('held.L')
            for t, r in ((0, .044), (.5, .040)):
                leaf(s, 'hand.L', mat, 'silver' if mat == 'black' else mat, [c + V((.022, -.004, .050 - .045 * t)), c + V((.040, -.008, -.005 - .045 * t)), h + V((.042, -.004, .030 - .03 * t)), h + V((.034, -.004, .000 - .02 * t))], (0, 1, 0), (1, 0, 0), r, 'tongue', 5, thick=.005)
            for i in range(4):
                y = -.036 + i * .0238
                s.stamp = 'knuckle'
                s.horn('hand.L', mat, [h + V((.022, y, .014)), h + V((.042, y, .010)), h + V((.056, y, .020))], .0125, .001, 7, 5)
            s.stamp = None


def cape(s, mat, trim=None, wide=.40, long=1.40, ragged=0.0, seed=3, folds=5, top=.23, lining=None, flare=0.0):
    body(s)
    s.capes.append(dict(mat=mat, back=lining, deep=max(.22, ragged), seed=seed, size=long / 1.40, wide=wide / .46))


def robe(s, mat, trim=None, wide=.36, deep=.32, low=.03, folds=9, open_=0.0, ragged=0.0, seed=5, inner=None):
    body(s)
    s.robes.append(dict(mat=mat, trim=trim, wide=wide / .36, size=(1.06 - low) / 1.03, deep=max(.12, ragged * .8), seed=seed + int(low * 100)))


def loincloth(s, mat, trim=None, wide=.20, long=.55, back=True, ragged=0.0, seed=1):
    """A heavy strip with real folds, a gilded border and a torn end."""
    hem = ragged_ = globals()['ragged'](seed + 3, .10 + ragged * .5, 7, 1)
    for sign, bone in ((-1, 'skirtF'), (1, 'skirtB')):
        if sign == 1 and not back:
            continue
        ph = seed * 1.7 + sign

        def q(u, v, z=sign):
            fold = math.cos(u * TAU * 2.5 + .6 * math.sin(v * 3 + ph)) * (.006 + .016 * v) + .008 * math.sin(v * 7 + u * 4 + ph) * v
            return V(((u - .5) * wide * (1 + .10 * v) + .012 * math.sin(v * 5 + ph) * v, z * (.155 + .060 * v + fold), 1.03 - long * v))
        s.sheet(bone, mat, q, 20, 14, .010, smooth='soft', fringe=lambda u: 1 - hem(u))
        if trim:
            for u in (.02, .98):
                s.tube(bone, trim, [q(u, v / 9 * hem(u) ** .5) + V((0, sign * .004, 0)) for v in range(10)], .007, 6)


# ---------------------------------------------------------------- faces
def skull(s, mat, eye, jaw=True, w=1.0, bone='head', gape=.0, fangs=False, brow=1.0, faces=6500, tooth=None, half=0):
    """A human skull: sockets, cheekbones, teeth. Centre of the head at (0, 0, 1.82)."""
    tooth = tooth or mat
    c = Clay(.0033, .014)
    c.ball((0, .020, 1.866), (.0760 * w, .0980, .0780)).ball((0, -.036, 1.862), (.0640 * w, .0590, .0560))
    c.both('path', [(.004, -.0930, 1.8310), (.030, -.0965, 1.8390 + .005 * brow), (.056, -.0740, 1.8440 + .008 * brow), (.068, -.0480, 1.8280)], [.0085, .0095 * brow, .0085 * brow, .0070], k=.014, seg=9)
    c.both('path', [(.0640, -.0560, 1.8260), (.0620, -.0640, 1.8000), (.0460, -.0840, 1.7860)], [.0070, .0080, .0110], k=.012, seg=7)        # orbit and cheekbone
    c.both('path', [(.0560, -.0740, 1.7900), (.0690, -.0400, 1.7930), (.0720, -.0020, 1.8010)], [.0090, .0062, .0060], k=.010, seg=8)
    c.ball((0, -.0640, 1.7720), (.0400 * w, .0360, .0360)).ball((0, -.0480, 1.8000), (.0420, .0380, .0300))
    c.cap((0, -.0880, 1.8310), (0, -.1000, 1.8060), .0080, .0052, k=.010)
    c.both('ball', (.0790 * w, -.0300, 1.8300), (.0150, .0400, .0320), cut=True, k=.014)
    c.both('ball', (.0315, -.0980, 1.8120), (.0205, .0340, .0180), rot=(0, 12, -8), cut=True, k=.006)
    c.both('ball', (.0068, -.1040, 1.7830), (.0068, .0220, .0140), rot=(0, -16, 0), cut=True, k=.004)
    c.both('ball', (.0480, -.0660, 1.7560), (.0150, .0300, .0220), cut=True, k=.014)
    c.both('ball', (.0310, -.1000, 1.7730), (.0070, .0100, .0140), cut=True, k=.010)
    for i in range(-4, 5):                                  # roots of the teeth
        a = i * .24
        x, y = math.sin(a) * .0350, -.0610 - math.cos(a) * .0330
        c.cap((x, y, 1.764), (x, y - .001, 1.748), .0040, .0046, k=.006)
    c.wrinkle(.0011, 38, (1, 1, .6), 4).wrinkle(.0014, 13, (1, 1, 1), 8)
    if half:
        c.box((-half * .10, 0, 1.80), (.20, .5, .5), cut=True, k=.002)
    c.put(s, bone, mat, faces, not half)

    def teeth(z, l, sign, big, seed):
        for i in range(-5, 6):
            if half and i * half < 0:
                continue
            a = i * .205
            x, y = math.sin(a) * .0365, -.0610 - math.cos(a) * .0345
            r = .0046 if abs(i) < 2 else (.0042 if abs(i) == 2 else .0052)
            q = l * (1.0 + .10 * math.sin(i * 7 + seed))
            if fangs and abs(i) in big:
                s.horn(bone, tooth, [(x, y, z), (x * 1.02, y - .005, z + sign * q * 1.1), (x, y - .001, z + sign * q * 2.4)], r * 1.35, .0006, 7, 7)
            else:
                s.sweep(bone, tooth, [(x, y, z), (x, y - .0012, z + sign * q * .7), (x, y - .0004, z + sign * q)], [(r, r * .9), (r * 1.04, r * .75), (r * .75, r * .35)], 7, up=(1, 0, 0), smooth='soft')
    teeth(1.750, .0135, -1, (2, 4), 1)
    if jaw:
        p = V((0, .0, 1.792))
        with place(s, Matrix.Translation(p) @ Matrix.Rotation(math.radians(gape), 4, 'X') @ Matrix.Translation(-p)):
            c = Clay(.0033, .012)
            c.both('path', [(.0610, .004, 1.797), (.0600, .000, 1.734), (.0430, -.046, 1.702), (.0200, -.080, 1.694), (.0, -.086, 1.692)], [.0070, .0110, .0105, .0115, .0125], seg=13)
            c.both('cap', (.0600, -.004, 1.770), (.0580, -.022, 1.745), .0085, .0085)
            c.ball((0, -.0900, 1.688), (.0190, .0120, .0130))
            for i in range(-4, 5):
                a = i * .24
                x, y = math.sin(a) * .0345, -.0590 - math.cos(a) * .0325
                c.cap((x, y, 1.704), (x, y - .001, 1.717), .0042, .0044, k=.006)
            c.wrinkle(.0011, 36, seed=5)
            if half:
                c.box((-half * .10, 0, 1.80), (.20, .5, .5), cut=True, k=.002)
            c.put(s, bone, mat, int(faces * .45), not half)
            teeth(1.716, .0125, 1, (3,), 2)
    for q in ((half,) if half else (1, -1)):
        s.ball(bone, 'void', (q * .0315, -.0640, 1.8120), .0200, 10, 6)
        if eye:
            s.ball(bone, eye, (q * .0315, -.0800, 1.8110), .0060, 10, 6)
    if not half:
        s.ball(bone, 'void', (0, -.0440, 1.738), .030, 10, 6, (1.0, .9, .9))

def _browed(c, w, stern, y=0.0):
    c.both('path', [(.004, -.0855 + y, 1.832), (.028, -.0905 + y, 1.8345 + .003 * stern), (.054, -.0700 + y, 1.842 + .005 * stern), (.068 * w, -.038 + y, 1.836)], [.0105, .0120, .0110, .009], k=.026, seg=9)
    c.both('ball', (.0600 * w, -.026, 1.812), (.0190, .0380, .0260), k=.024)


def face(s, mat, dark, eye=None, w=1.0, old=.6, bone='head', nose=1.0, stern=1.0, faces=9000, scar=False, lips=True, closed=False, neck=True, half=0):
    """A human face. old 0..1 sinks the cheeks and cuts the wrinkles deeper. closed: the lids are shut. half: +1 or -1 keeps one side only."""
    c = Clay(.0031, .024)
    c.ball((0, .022, 1.866), (.0770 * w, .0980, .0780)).ball((0, -.034, 1.862), (.0680 * w, .0640, .0580))
    c.ball((0, -.040, 1.790), (.0620 * w, .0600, .0700)).ball((0, -.050, 1.728), (.0480 * w, .0480, .0430))
    _browed(c, w, stern)
    c.both('ball', (.050 * w, -.066, 1.786), (.0225, .0230, .0150), rot=(0, 18, -30), k=.024)                                      # cheekbone
    c.both('cap', (.062 * w, -.050, 1.792), (.078 * w, .000, 1.800), .0100, .0070, k=.020)
    c.both('path', [(.0705 * w, .006, 1.792), (.0665 * w, .000, 1.734), (.0430, -.052, 1.694), (.0, -.080, 1.685)], [.0080, .0120, .0110, .0140], k=.024, seg=11)
    c.ball((0, -.0900, 1.690), (.0185, .0130, .0140), k=.014)                                                                      # chin
    c.both('ball', (.0290, -.1080, 1.8110), (.0195, .0200, .0140), rot=(0, 7, -16), cut=True, k=.014)                              # sockets
    c.path([(0, -.0960, 1.8300), (0, -.1080 - .008 * nose, 1.8020), (0, -.1190 - .011 * nose, 1.7830)], [.0070, .0072, .0090], k=.013)
    c.both('ball', (.0100, -.1100 - .006 * nose, 1.7770), (.0082, .0110, .0070), k=.007)
    c.both('ball', (.0060, -.1180 - .008 * nose, 1.7700), (.0034, .0060, .0040), cut=True, k=.003)
    c.both('ball', (.0560 * w, -.0800, 1.7480), (.0110 + .0070 * old, .0240 + .0050 * old, .0270), cut=True, k=.030)                              # hollow cheeks
    c.ball((0, -.0880, 1.7360), (.0240, .0180, .0170), k=.016)                                                                     # muzzle
    if old > .3:
        c.both('path', [(.0150, -.1130, 1.7790), (.0265, -.1040, 1.7560), (.0290, -.0930, 1.7300)], .0026, cut=True, k=.009, seg=7)
        c.both('path', [(.0170, -.1010, 1.7960), (.0330, -.0980, 1.7890), (.0470, -.0850, 1.7930)], .0022, cut=True, k=.008, seg=7)
        for i in range(3):
            z = 1.862 + .014 * i
            c.path([(-.046, -.080, z + .002), (-.018, -.1000, z + .003), (0, -.1010, z - .002), (.018, -.1000, z + .003), (.046, -.080, z + .002)], .0018, cut=True, k=.007, seg=13)
        c.both('path', [(.0055, -.1065, 1.838), (.0085, -.1035, 1.854)], .0020, cut=True, k=.006)
    if lips:
        c.path([(-.0225, -.0960, 1.7375), (-.0090, -.1050, 1.7415), (0, -.1055, 1.7400), (.0090, -.1050, 1.7415), (.0225, -.0960, 1.7375)], [.0028, .0050, .0048, .0050, .0028], k=.006, seg=11)
        c.path([(-.0200, -.0960, 1.7310), (0, -.1040, 1.7275), (.0200, -.0960, 1.7310)], [.0030, .0060, .0030], k=.006, seg=9)
        c.path([(-.0245, -.1030, 1.7345), (0, -.1115, 1.7340), (.0245, -.1030, 1.7345)], .0014, cut=True, k=.002, seg=9)
    if closed:
        c.both('ball', (.0300, -.0835, 1.8105), (.0170, .0135, .0130), k=.006)
        c.both('path', [(.0140, -.0940, 1.8065), (.0300, -.0990, 1.8030), (.0450, -.0880, 1.8070)], .0016, cut=True, k=.003, seg=8)
    else:
        c.both('path', [(.0140, -.0900, 1.8100), (.0290, -.0975, 1.8205), (.0465, -.0850, 1.8125)], [.0030, .0046, .0030], k=.006, seg=8)    # lids
        c.both('path', [(.0140, -.0900, 1.8080), (.0300, -.0945, 1.8015), (.0465, -.0850, 1.8090)], [.0030, .0042, .0030], k=.006, seg=8)
    c.both('ball', (.0820 * w, .012, 1.800), (.0070, .0180, .0260), rot=(12, 0, 14), k=.005)
    c.both('ball', (.0880 * w, .008, 1.802), (.0050, .0100, .0160), rot=(12, 0, 14), cut=True, k=.004)
    if scar:
        c.path([(.010, -.104, 1.872), (.030, -.104, 1.835), (.042, -.092, 1.790), (.038, -.088, 1.752)], .0026, cut=True, k=.006, seg=11)
    if neck:
        c.cap((0, .016, 1.60), (0, .008, 1.74), .052 * w, .050 * w)
        c.both('cap', (.016, -.040, 1.62), (.056, .010, 1.755), .010, .010, k=.016)
    if half:
        c.box((-half * .10, 0, 1.80), (.20, .5, .5), cut=True, k=.002)
    c.wrinkle(.0007 + .0011 * old, 40, (1, 1, .7), 3)
    c.put(s, lambda p: ('head', 'neck', max(0, min(1, (1.70 - p.z) / .07))) if bone == 'head' else (bone, bone, 0), mat, faces, not half and not scar)
    for q in ((half,) if half else (1, -1)):
        if closed:
            continue
        s.ball(bone, dark if eye else 'bone', (q * .0300, -.0800, 1.8110), .0142, 14, 9)
        if eye:
            s.ball(bone, eye, (q * .0300, -.0895, 1.8108), .0054, 12, 7)


def oni(s, mat, dark, eye, tooth='bone', w=1.0, bone='head', horns=None, faces=9000):
    """A demon mask: knotted brow, flared nose, a snarl full of teeth."""
    c = Clay(.0033, .020)
    c.ball((0, .018, 1.874), (.082 * w, .100, .084)).ball((0, -.040, 1.800), (.070 * w, .062, .090)).ball((0, -.050, 1.722), (.052 * w, .050, .044))
    c.both('path', [(.004, -.116, 1.826), (.026, -.118, 1.842), (.056, -.092, 1.866), (.078 * w, -.044, 1.874)], [.0135, .0160, .0140, .008], k=.014, seg=11)
    c.both('path', [(.006, -.104, 1.852), (.026, -.104, 1.876), (.050, -.082, 1.898)], [.008, .010, .005], k=.012, seg=9)
    c.both('ball', (.052 * w, -.082, 1.782), (.024, .022, .019), rot=(0, 24, -28), k=.014)
    c.both('ball', (.032, -.112, 1.811), (.0205, .020, .0130), rot=(0, 20, -14), cut=True, k=.008)
    c.path([(0, -.106, 1.826), (0, -.128, 1.800), (0, -.142, 1.782)], [.0090, .0100, .0130], k=.010)
    c.both('ball', (.0165, -.126, 1.779), (.0120, .0130, .0095), k=.007)
    c.both('ball', (.0120, -.137, 1.774), (.0048, .0070, .0042), cut=True, k=.003)
    c.both('path', [(.020, -.128, 1.790), (.044, -.106, 1.768), (.052, -.084, 1.728), (.040, -.078, 1.694)], [.0060, .0085, .0080, .0050], k=.010, seg=11)
    c.path([(-.046, -.088, 1.756), (-.024, -.112, 1.752), (0, -.118, 1.756), (.024, -.112, 1.752), (.046, -.088, 1.756)], .0075, k=.008, seg=13)       # lips
    c.path([(-.044, -.084, 1.712), (-.022, -.104, 1.706), (0, -.108, 1.704), (.022, -.104, 1.706), (.044, -.084, 1.712)], .0075, k=.008, seg=13)
    c.box((0, -.116, 1.732), (.080, .070, .026), round_=.010, cut=True, k=.006)
    c.ball((0, -.092, 1.684), (.024, .018, .016), k=.012)
    c.both('ball', (.084 * w, .006, 1.806), (.010, .024, .040), rot=(18, 0, 18), k=.008)
    c.wrinkle(.0012, 34, (1, 1, .7), 5)
    c.put(s, bone, mat, faces, True)
    s.ball(bone, 'void', (0, -.066, 1.732), .034, 10, 6, (1.2, .8, .7))
    for i in range(-4, 5):
        a = i * .24
        x, y = math.sin(a) * .046, -.064 - math.cos(a) * .040
        big = abs(i) == 2
        s.horn(bone, tooth, [(x, y, 1.750), (x * 1.02, y - .004, 1.738), (x * 1.02, y - .002, 1.712 if big else 1.730)], .0062 if big else .0052, .001, 7, 6)
        big = abs(i) == 3
        s.horn(bone, tooth, [(x, y + .004, 1.710), (x * 1.02, y - .004, 1.722), (x * 1.06, y - .006, 1.768 if big else 1.734)], .0066 if big else .0050, .001, 7, 6)
    with both(s):
        s.ball(bone, 'void', (.032, -.084, 1.811), .0170, 12, 8)
        s.ball(bone, eye, (.032, -.0965, 1.8105), .0072, 10, 7)
        if horns:
            s.horn(bone, horns, [(.040, -.060, 1.915), (.066, -.100, 1.965), (.082, -.100, 2.050), (.066, -.064, 2.140)], .020, .0015, 12, 18, ridges=.08)


def beast(s, mat, eye, tooth='bone', gum=None, w=1.0, bone='head', gape=22, faces=9000, skullish=False, ears=True):
    """A great cat or bear, snarling, nose along -Y. Skullish leaves only the bone."""
    c = Clay(.0040, .024)
    c.ball((0, .030, 1.880), (.094 * w, .108, .084)).ball((0, -.050, 1.856), (.066 * w, .066, .056))
    c.both('ball', (.058 * w, -.030, 1.822), (.040, .056, .040))
    c.path([(0, -.070, 1.840), (0, -.135, 1.822), (0, -.190, 1.800)], [.050, .042, .034], flat=((0, 0, 1), .86))
    c.both('ball', (.020, -.180, 1.790), (.024, .034, .022), k=.012)
    c.both('path', [(.008, -.106, 1.872), (.036, -.104, 1.878), (.064, -.066, 1.888)], [.010, .014, .010], k=.014, seg=8)
    c.both('ball', (.042, -.108, 1.852), (.0185, .020, .0120), rot=(0, 22, -24), cut=True, k=.008)
    if skullish:
        c.both('ball', (.012, -.216, 1.812), (.009, .026, .014), cut=True, k=.005)
        c.both('ball', (.070 * w, -.040, 1.846), (.016, .050, .026), cut=True, k=.012)
    else:
        c.ball((0, -.222, 1.810), (.022, .012, .013), k=.008)
        c.both('path', [(.012, -.170, 1.840), (.030, -.140, 1.846), (.046, -.112, 1.830)], .0022, cut=True, k=.008, seg=8)
        c.both('path', [(.030, -.186, 1.806), (.044, -.140, 1.804), (.056, -.090, 1.800)], .0022, cut=True, k=.008, seg=8)
        if ears:
            c.both('ball', (.082 * w, .040, 1.944), (.028, .013, .034), rot=(-10, 24, 20), k=.012)
            c.both('ball', (.084 * w, .026, 1.948), (.016, .010, .022), rot=(-10, 24, 20), cut=True, k=.006)
    c.wrinkle(.0022, 24, (1, .6, 1), 5).wrinkle(.0012, 60, seed=9, octaves=2)
    c.put(s, bone, mat, faces, True)
    p = (0, -.010, 1.790)
    with place(s, Matrix.Translation(p) @ Matrix.Rotation(math.radians(gape), 4, 'X') @ Matrix.Translation(-V(p))):
        c = Clay(.0040, .018)
        c.both('path', [(.062 * w, .000, 1.792), (.052, -.080, 1.768), (.026, -.160, 1.764), (.0, -.182, 1.764)], [.016, .018, .015, .016], k=.020, seg=11)
        c.ball((0, -.080, 1.758), (.040, .070, .014))
        c.wrinkle(.0020, 24, seed=6)
        c.put(s, bone, mat, int(faces * .35), True)
        with both(s):
            s.horn(bone, tooth, [(.024, -.168, 1.768), (.026, -.178, 1.800), (.024, -.172, 1.838)], .0100, .001, 9, 10)
            for i in range(4):
                s.horn(bone, tooth, [(.034 + .005 * i, -.140 + .024 * i, 1.774), (.035 + .005 * i, -.142 + .024 * i, 1.800)], .0070, .001, 7, 4)
        for i in range(-1, 2):
            s.horn(bone, tooth, [(i * .011, -.186, 1.772), (i * .011, -.190, 1.792)], .0048, .001, 6, 4)
        if gum:
            s.ball(bone, gum, (0, -.090, 1.776), .032, 10, 6, (.8, 2.1, .35))
    s.ball(bone, 'void', (0, -.060, 1.796), .040, 10, 6, (1.05, 1.7, .55))
    with both(s):
        s.horn(bone, tooth, [(.028, -.196, 1.792), (.031, -.206, 1.752), (.026, -.196, 1.704)], .0118, .001, 9, 11)
        for i in range(5):
            s.horn(bone, tooth, [(.036 + .005 * i, -.168 + .026 * i, 1.792), (.037 + .005 * i, -.170 + .026 * i, 1.764)], .0076, .001, 7, 4)
        s.ball(bone, 'void', (.040, -.086, 1.852), .0180, 10, 7)
        s.ball(bone, eye, (.042, -.1000, 1.8515), .0085, 10, 7)
    for i in range(-2, 3):
        s.horn(bone, tooth, [(i * .010, -.208 + abs(i) * .003, 1.790), (i * .010, -.212 + abs(i) * .003, 1.768)], .0052, .001, 6, 4)

def head(s, mat, w=1.0):
    body(s)


def stagskull(s, mat, eye, bone='head', m=None, faces=5200, horns=True):
    """The long skull of a deer, nose along -Y."""
    with place(s, m or Matrix()):
        c = Clay(.0045, .012)
        c.ball((0, .0, 0), (.062, .078, .058)).ball((0, -.050, .006), (.056, .050, .044))
        c.path([(0, -.070, -.004), (0, -.150, -.028), (0, -.240, -.058), (0, -.292, -.078)], [.046, .034, .024, .017], k=.02, seg=12, flat=((1, 0, 0), .88))
        c.both('ball', (.050, -.052, .004), (.026, .032, .030), k=.010)
        c.both('ball', (.062, -.058, .006), (.022, .024, .022), cut=True, k=.005)
        c.both('path', [(.052, -.020, -.020), (.056, -.080, -.030), (.040, -.130, -.040)], [.009, .010, .008], k=.010, seg=8)
        c.cap((0, -.075, .040), (0, -.225, -.030), .012, .008, k=.014)
        c.both('cap', (.010, -.225, -.044), (.007, -.292, -.066), .010, .008, cut=True, k=.006)
        c.both('ball', (.030, -.105, .012), (.011, .034, .008), cut=True, k=.008)
        for i in range(6):
            y = -.120 - .020 * i
            c.both('cap', (.030 - .0022 * i, y, -.052 - .0042 * i), (.030 - .0022 * i, y, -.070 - .0040 * i), .0062, .0052, k=.003)
        if horns:
            c.both('cap', (.030, .016, .036), (.050, .058, .058), .018, .015, k=.016)      # where the antlers grow, swept back
            c.both('cap', (.018, -.060, .046), (.058, -.046, .030), .011, .010, k=.010)      # a heavy brow over the sockets
            c.cap((0, -.030, .054), (0, .050, .050), .010, .012, k=.012)
        c.wrinkle(.0018, 30, (1, .5, 1), 4).wrinkle(.0020, 11, seed=8)
        c.put(s, bone, mat, faces, True)
        with both(s):
            s.ball(bone, 'void', (.044, -.056, .006), .020, 10, 6)
            if eye:
                s.ball(bone, eye, (.060, -.066, .006), .0072, 10, 6)


# ---------------------------------------------------------------- hair
def strands(s, bone, mat, roots, r=.012, n=4, seg=9, seed=1, kinds=6):
    """roots: list of control point rows, one tapering lock each."""
    for i, p in enumerate(roots):
        s.stamp = 'lock%d_%d' % (seed, i % kinds)
        path = spline(p, seg)
        s.sweep(bone, mat, path, [(r * (1.25 - 1.15 * (k / (seg - 1)) ** 1.6) * (.6 + .4 * min(1, k)), r * .55 * (1.25 - 1.15 * (k / (seg - 1)) ** 1.6)) for k in range(seg)], n, smooth='soft', cap=(False, False))
    s.stamp = None


def hair(s, mat, long=.55, seed=2, n=15, wide=.105, bone=None):
    rnd = random.Random(seed)
    s.sweep(bone or 'head', mat, [(0, .012, 1.963), (0, .014, 1.945), (0, .018, 1.88), (0, .032, 1.80), (0, .045, 1.75)], [(.03, .035), (.062, .076), (.090, .110), (.092, .096), (.07, .07)], 18, up=(1, 0, 0), smooth='soft')
    roots = []
    for k in range(n * 6):
        a = rnd.uniform(-1.75, 1.75)
        o = V((math.sin(a), math.cos(a), 0))
        h = rnd.uniform(1.84, 1.955)
        up = (1.965 - h) / .12
        p = V((o.x * .085 * math.sqrt(min(1, up + .15)), .016 + o.y * .100 * math.sqrt(min(1, up + .15)), h))
        l = long * rnd.uniform(.72, 1.12) * (1 - .22 * abs(a) / 1.75)
        j = V((rnd.uniform(-.03, .03), rnd.uniform(-.01, .04), 0))
        roots.append([p, V((o.x * .106, .022 + o.y * .116, 1.80)), V((o.x * (.108 + .3 * wide), .05 + o.y * .13, 1.66)) + j * .4, V((o.x * (.12 + .6 * wide), .085 + o.y * .13, 1.80 - l * .62)) + j, V((o.x * (.11 + .5 * wide), .10 + o.y * .12, 1.80 - l)) + j * 2])
    strands(s, bone or (lambda p: ('head', 'cape1', max(0, min(1, (1.66 - p.z) / .22)))), mat, roots, .0125, 4, 11, seed)


def beard(s, mat, long=.20, w=.075):
    rnd = random.Random(5)
    roots = []
    for k in range(64):
        x = rnd.uniform(-1, 1)
        t = rnd.random()
        y0 = -.078 - .034 * (1 - x * x)
        p = V((x * .066, y0 * (1 - .25 * t) - .004, 1.742 - .050 * t * (1 - .3 * x * x)))
        l = long * (1.15 - .55 * abs(x)) * rnd.uniform(.75, 1.15)
        roots.append([p, p + V((x * .010, -.026, -.022)), p + V((-x * .018 + rnd.uniform(-.01, .01), -.034, -l * .55)), p + V((-x * .042 + rnd.uniform(-.018, .018), -.020 + rnd.uniform(-.01, .02), -l))])
    for k in range(18):                                     # moustache
        x = (k / 17 - .5) * 2
        p = V((x * .012, -.121 + abs(x) * .004, 1.758))
        roots.append([p, V((x * .032, -.120, 1.748)), V((x * .046, -.112, 1.715 - .02 * rnd.random())), V((x * .050, -.112, 1.70 - long * .42))])
    strands(s, 'head', mat, roots, .0092, 4, 9, 7)


def fur_collar(s, mat, r=.215, z=1.545, seed=4, size=1.0):
    """A pelt over the shoulders: hundreds of tufts over a soft roll."""
    rnd = random.Random(seed)
    n = 26
    pts = [V((math.cos(TAU * k / n) * (r - .035), math.sin(TAU * k / n) * (r - .035) * .74, z)) for k in range(n)]
    s.sweep('chest', mat, pts + [pts[0]], [(.045 * size, .050 * size)] * (n + 1), 8, up=(0, 0, 1), cap=(False, False), smooth='soft')
    roots = []
    for k in range(230):
        a, b = rnd.uniform(0, TAU), rnd.uniform(-.6, 1.5)
        o = V((math.cos(a), math.sin(a) * .85, 0)).normalized()
        c = V((math.cos(a) * (r - .035), math.sin(a) * (r - .035) * .74, z))
        d = o * math.cos(b) + V((0, 0, math.sin(b)))
        p = c + d * .044 * size
        l = rnd.uniform(.060, .115) * size
        side = V((-o.y, o.x, 0)) * rnd.uniform(-.35, .35)
        roots.append([p - d * .012, p + (d * .55 + side * .5) * l + V((0, 0, -.01)), p + (d * .80 + side) * l + V((0, 0, -l * .50))])
    strands(s, 'chest', mat, roots, .0145 * size, 4, 6, seed, 9)


# ---------------------------------------------------------------- putting it on
def tatters(s, bone, mat, c, rx, ry, n, long, wide, seed, arc=(0, 360), lean=.16, back=None):
    """Rotten cloth. Around the hips it is one torn skirt that falls over the legs, elsewhere single strips."""
    if bone == 'pelvis' and long > .5 and hasattr(s, 'k'):
        a = None if arc[1] - arc[0] >= 360 else arc
        skirt_(s, mat, long * 1.12, 1.9, max(rx, .17), max(ry, .14), V(c).z + .02, back, seed=seed, deep=.55, arc=a, slits=9, cols=64, rows=24, steps=90, holes=4)
        return
    rnd = random.Random(seed)
    c = V(c)
    for i in range(n):
        a = math.radians(lerp(arc[0], arc[1], (i + .5) / n) + rnd.uniform(-8, 8))
        o = V((math.cos(a), math.sin(a), 0))
        p = c + V((o.x * rx, o.y * ry, rnd.uniform(-.03, .03)))
        t = V((-o.y, o.x, 0))
        l, w, q = long * rnd.uniform(.55, 1.25), wide * rnd.uniform(.6, 1.15), rnd.uniform(0, 6)
        hem = ragged(seed + i, .5, 3, 1)

        def fn(u, v, p=p, t=t, o=o, l=l, w=w, q=q):
            x = (u - .5) * w * (1 - .35 * v) + .05 * w * math.sin(v * 5 + q)
            return p + t * x + o * (lean * v * l + .040 * math.sin(v * 5.5 + q) * v + .018 * math.cos(u * 6 + q + v * 2)) + V((0, 0, -l * v))
        s.sheet(bone, mat, fn, 8, 10, .008, smooth='soft', fringe=lambda u, hem=hem: 1 - hem(u), back=back)


def dress(s):
    """Bodies and long cloth, made for the final build."""
    b = body(s)
    if b.get('torso') and 'thigh.L' in s.joints:
        parts = 'torso arms hands' + (' legs feet' if b.get('leg') else '')
        anatomy(s, b['torso'], b.get('arm'), b.get('fore'), b.get('leg'), b.get('calf'), b.get('hand'), b.get('foot'), b.get('bulk', 1), b.get('gaunt', .15), claws=b.get('claws'), veins=b.get('veins', 0), parts=b.get('parts', parts))
    z = s.j('pelvis').z
    for i, r in enumerate(s.robes):
        k = s.k.get('waist', 1)
        skirt_(s, r['mat'], z * 1.10 * r['size'], 2.3 * r['wide'], .19 * k * (1 + .06 * i), .155 * k * (1 + .06 * i), z + .05 + .015 * i, seed=r['seed'], deep=r['deep'], slits=r.get('slits', 5), cols=84, rows=34, steps=120, flare=.55 * r['wide'], wind=r.get('wind', (0, .5, 0)))
    for r in s.capes:
        cape_(s, r['mat'], s.j('neck').z * r.get('long', 1.42), r.get('gather', 1.45), r.get('top'), back=r['back'], seed=r['seed'], deep=r['deep'], flare=r.get('flare', .9), wind=r.get('wind', (0, .35, 0)), y=r.get('y'), z=r.get('z'), side=r.get('side', 0), holes=r.get('holes', 3), trim=r.get('trim'), arc=r.get('arc', 1.15))