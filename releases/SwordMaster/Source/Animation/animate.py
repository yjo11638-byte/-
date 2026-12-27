"""Sword Master animation, 60 fps.

The sword is authored first. Hands reach it through IK, feet are pinned by IK, and the blade is locked to the
scabbard axis whenever 'sh' is 1, so grip, planting and sheathing cannot drift apart.
Space: Blender (Z up, facing -Y, left = +X). Angles in degrees as (yaw, pitch forward, roll to the left).
"""
import sys, os, math
HERE = os.path.dirname(os.path.abspath(__file__)); ROOT = os.path.dirname(os.path.dirname(HERE))
sys.path.insert(0, os.path.join(ROOT, 'Blender', 'scripts'))
import bpy, numpy as np
from mathutils import Matrix, Vector, Quaternion, Euler
from forge import *
from skeleton import BONES
import rig, sword as swordlib
FPS = 60; SEAT = swordlib.SEAT; BLADE = swordlib.BLADE1 - .012
Z = (0, 0, 1)

def turn(axis, B): B = unit(B); return tuple(np.cross(axis, B))
def L(B): return turn((0, 0, 1), B)         # edge leads right-to-left
def R(B): return turn((0, 0, -1), B)        # edge leads left-to-right
def D(B): return turn((1, 0, 0), B)         # edge leads downward
def S(pos, B, E): return tuple(pos) + tuple(unit(B)) + tuple(unit(E))

GUARD = dict(
    rt=(0,), pel=(-.01, -.02, -.055), pr=(24, 3, 0), sp=(-3, 2, 0), ch=(-7, 4, 0), nk=(-5, 0, 0), hd=(-7, 1, 0),
    fr=(-.125, -.235, .013, -6, 0), fl=(.165, .160, .013, 48, 0),
    sw=S((-.235, -.395, 1.030), (.16, -.80, .56), D((.16, -.80, .56))),
    sh=(0,), sl=(0,), sc=(0, 0, 0, 0, 0, 0), lg=(0,), ls=(1,), rh=(1,),
    lp=(.40, -.06, .90), ld=(.12, -.25, -.95), ln=(.95, .1, .05), rp=(-.40, -.04, .88), rd=(-.12, -.25, -.95), rn=(-.95, .1, .05),
    gr=(1,), gl=(.85,), er=(-.55, .45, -.65), el=(.70, .55, -.35), au=(0, 0, 0))

def ease(a, b, t): return smooth(a, b, t)

def lock_pose(g):
    """Sword pose sitting on the scabbard axis for a pose dict, as an 'sw' key."""
    A_ = Matrix.Translation(g['pel']) @ about(Vector(BONES['Pelvis'][1]), rot(g['pr'])); c = g['sc']
    M = A_ @ Matrix.Translation(c[:3]) @ about(Vector(BONES['Scabbard'][1]), rot(c[3:])) @ REST['Scabbard'] @ Matrix.Translation((0, -SEAT - g['sl'][0], 0))
    return np.array(list(M.translation) + list(M.col[1][:3]) + list(M.col[0][:3]))

class Clip:
    def __init__(self, name, dur, keys=(), loop=False, post=None, base=None):
        self.name, self.dur, self.loop, self.post = name, dur, loop, post; self.ch = {k: [(0., np.array(v, float))] for k, v in (base or GUARD).items()}
        for t, d in keys:
            for k, v in d.items():
                lst = self.ch[k]; v = np.array(v, float)
                if t == 0: lst[0] = (0., v)
                else: lst.append((t, v))
        self.pack()
    def pack(self):
        self.prep = {}
        for k, lst in self.ch.items():
            lst.sort(key=lambda q: q[0]); T = np.array([q[0] for q in lst]); V = np.array([q[1] for q in lst])
            m = np.zeros_like(V)
            if len(T) > 2:     # monotone cubic: eases into holds and never overshoots a pose
                h = np.diff(T)[:, None]; d = np.diff(V, axis=0) / h
                w1, w2 = 2 * h[1:] + h[:-1], h[1:] + 2 * h[:-1]; same = d[1:] * d[:-1] > 0
                with np.errstate(divide='ignore', invalid='ignore'): m[1:-1] = np.where(same, (w1 + w2) / (w1 / d[:-1] + w2 / d[1:]), 0)
                m = np.nan_to_num(m)
            self.prep[k] = (T, V, m)
    def at(self, k, t):
        T, V, m = self.prep[k]
        if t <= T[0] or len(T) == 1: return V[0]
        if t >= T[-1]: return V[-1]
        i = int(np.searchsorted(T, t, 'right')) - 1; h = T[i + 1] - T[i]; s = (t - T[i]) / h
        return (2*s**3-3*s*s+1)*V[i] + (s**3-2*s*s+s)*h*m[i] + (-2*s**3+3*s*s)*V[i+1] + (s**3-s*s)*h*m[i+1]

    def seat(self):
        """Where the blade enters or leaves the scabbard, the free path starts exactly on the scabbard axis."""
        K = sorted(self.ch['sh'], key=lambda q: q[0]); n = len(K)
        for i, (t, v) in enumerate(K):
            if v[0] > .5 and ((i and K[i - 1][1][0] < .5) or (i + 1 < n and K[i + 1][1][0] < .5)):
                self.ch['sw'] = [q for q in self.ch['sw'] if abs(q[0] - t) > 1e-6] + [(t, lock_pose({k: self.at(k, t) for k in self.ch}))]
        self.pack(); return self

# --- pose solver ------------------------------------------------------------------------------------
def rot(v): return (Matrix.Rotation(math.radians(v[0]), 4, 'Z') @ Matrix.Rotation(math.radians(v[2]), 4, 'Y') @ Matrix.Rotation(math.radians(v[1]), 4, 'X'))
def about(p, M): return Matrix.Translation(p) @ M @ Matrix.Translation(-Vector(p))
def basis(x, y, z, p):
    M = Matrix.Identity(4)
    for i in range(3): M[i][0], M[i][1], M[i][2], M[i][3] = x[i], y[i], z[i], p[i]
    return M
REST = {}
def rest(name): return REST[name]

def hand_target(G, B, E, side, elbow, relax=.5, slide=0.):
    """Hand frame around a grip: B runs out of the thumb side, E is where the knuckles point."""
    B = unit(B); E = unit(np.asarray(E) - B * (np.asarray(E) @ B)); f = np.asarray(G) - elbow; f = f / max(1e-6, np.linalg.norm(f)); q = f - B * (f @ B); a = np.linalg.norm(q)
    if a > .15:
        q /= a; c = max(-1, min(1, E @ q)); ang = math.acos(c) * relax * min(1, a * 1.4) * (1 if np.cross(E, q) @ B > 0 else -1)
        E = E * math.cos(ang) + np.cross(B, E) * math.sin(ang)
    n = -np.cross(B, E) if side == 'R' else np.cross(B, E); wrist = np.asarray(G) + B * slide + n * .036 - E * .076
    return basis(np.cross(E, n), E, n, wrist)

def mix(A, B, w):
    if w <= 0: return A
    if w >= 1: return B
    return Matrix.Translation(A.translation.lerp(B.translation, w)) @ A.to_quaternion().slerp(B.to_quaternion(), w).to_matrix().to_4x4()

def solve(ob, clip, t):
    g = {k: clip.at(k, t) for k in clip.ch}
    if clip.post: clip.post(g, t)
    P = ob.pose.bones; W = Matrix.Rotation(math.radians(g['rt'][0]), 4, 'Z')
    def put(name, local):      # local: armature-space delta in the parent's frame
        P[name].matrix_basis = rest(name).inverted() @ local @ rest(name)
    h = lambda n: Vector(BONES[n][1])
    A = W @ Matrix.Translation(g['pel']) @ about(h('Pelvis'), rot(g['pr'])); put('Pelvis', A); acc = A
    for n, k in (('Spine', 'sp'), ('Chest', 'ch'), ('Neck', 'nk'), ('Head', 'hd')):
        D_ = about(h(n), rot(g[k])); put(n, D_)
        if n in ('Spine', 'Chest'): acc = acc @ D_
    chest = acc
    # scabbard rides on the belt
    c = g['sc']; sd = Matrix.Translation(c[:3]) @ about(h('Scabbard'), rot(c[3:])); put('Scabbard', sd); SC = A @ sd @ rest('Scabbard')
    # sword: free path, or locked to the scabbard axis
    q = g['sw']; B = unit(q[3:6]); E = unit(q[6:9] - B * (q[6:9] @ B)); free = W @ basis(E, B, np.cross(E, B), q[:3])
    lock = SC @ Matrix.Translation((0, -SEAT - g['sl'][0], 0)); lock = lock @ Matrix.Rotation(math.radians(0), 4, 'Y')
    if (free.to_quaternion().dot(lock.to_quaternion())) < 0: pass
    SW = mix(free, lock, float(g['sh'][0])); P['Sword'].matrix_basis = rest('Sword').inverted() @ SW
    B = np.array(SW.col[1][:3]); E = np.array(SW.col[0][:3]); G = np.array(SW.translation)
    if g['sh'][0] > .5: E = np.array(W.to_3x3() @ Vector((-.15, -.35, -.9))) * 1.0
    # clavicles follow the hands a little, then the arms are IK
    for s, x in (('.R', -1), ('.L', 1)):
        sh = chest @ h('UpperArm' + s); hint = np.array((chest.to_3x3() @ Vector(g['er' if x < 0 else 'el']))); hint = unit(hint)
        rp, rd, rn = (g['rp'], g['rd'], g['rn']) if x < 0 else (g['lp'], g['ld'], g['ln']); d = unit(rd); n = unit(rn - d * (rn @ d)); T = W @ basis(np.cross(d, n), d, n, rp)
        elbow = np.array(sh) + hint * .24
        if x < 0: T = mix(T, hand_target(G, B, E, 'R', elbow), float(g['rh'][0]))
        else:
            y = np.array(SC.col[1][:3]); out = np.array(A.to_3x3() @ Vector((.86, -.30, .42))); Bl = -y; El = np.cross(out, Bl)
            T = mix(T, hand_target(np.array(SC.translation) + y * .075, Bl, El, 'L', elbow, .35), float(g['ls'][0]))
            T = mix(T, hand_target(G, B, E, 'L', elbow, .5, -.098), float(g['lg'][0]))
        wrist = T.translation; v = wrist - sh; reach = v.length
        lift = max(0., min(1., (v.z + .15) / .6)); fwd = max(0., min(1., (reach - .42) / .2)); loc = chest.inverted().to_3x3() @ v
        put('Shoulder' + s, about(h('Shoulder' + s), rot((x * -14 * fwd * (1 if loc.y < 0 else -.5), 0, -x * 20 * lift))))
        P['ctrl.hand' + s].matrix_basis = rest('ctrl.hand' + s).inverted() @ T
        mid = (np.array(sh) + np.array(wrist)) / 2; axis = unit(np.array(v)); side = hint - axis * (hint @ axis); side = unit(side) if np.linalg.norm(side) > .05 else hint
        pp = Vector(mid + side * .6); P['pole.elbow' + s].matrix_basis = rest('pole.elbow' + s).inverted() @ Matrix.Translation(pp)
        cu = float(g['gr' if x < 0 else 'gl'][0])
        for i, f in enumerate(('Index', 'Middle', 'Ring', 'Pinky')):
            for k_, a in (('1', 66 + 4 * i), ('2', 92)):
                P[f + k_ + s].matrix_basis = Matrix.Rotation(math.radians(-(a * cu + (10 + 4 * i) * (1 - cu))), 4, 'X')
        P['Thumb1' + s].matrix_basis = Matrix.Rotation(math.radians(-42 * cu), 4, 'X') @ Matrix.Rotation(math.radians(-x * 26 * cu), 4, 'Z')
        P['Thumb2' + s].matrix_basis = Matrix.Rotation(math.radians(-48 * cu), 4, 'X')
    for s, k in (('.R', 'fr'), ('.L', 'fl')):
        f = g[k]; M = W @ Matrix.Translation(f[:3]) @ Matrix.Rotation(math.radians(f[3]), 4, 'Z') @ Matrix.Rotation(math.radians(f[4]), 4, 'X')
        ank = M @ Vector((0, .108, .085)); T = Matrix.Translation(ank) @ M.to_quaternion().to_matrix().to_4x4() @ rest('ctrl.foot' + s).to_quaternion().to_matrix().to_4x4()
        P['ctrl.foot' + s].matrix_basis = rest('ctrl.foot' + s).inverted() @ T
        hip = A @ h('Thigh' + s); fw = M.to_3x3() @ Vector((0, -1, 0)); pf = A.to_3x3() @ Vector((0, -1, 0)); dirn = (fw * .6 + pf * .4 + Vector((0, 0, .12))).normalized()
        P['pole.knee' + s].matrix_basis = rest('pole.knee' + s).inverted() @ Matrix.Translation((hip + ank) / 2 + dirn * .8)
    P['AuraController'].location = Vector(g['au']); P['AuraController']['seated'] = float(g['sh'][0]); P['AuraController']['slide'] = float(g['sl'][0])
    return g

# --- clips ------------------------------------------------------------------------------------------
def breathe(amp=1., rate=.42):
    def f(g, t):
        s = math.sin(t * 2 * math.pi * rate); g['pel'] = g['pel'] + (0, 0, .0045 * amp * s); g['ch'] = g['ch'] + (0, -1.1 * amp * s, 0)
        g['sw'] = g['sw'] + np.array([0, 0, .006 * amp * math.sin(t * 2 * math.pi * rate - .6)] + [0] * 6)
    return f

def cycle(dur, stride, lift, width, bob, duty, lean, arm):
    """In-place gait. Feet are planted for 'duty' of the cycle and travel backwards at constant speed."""
    def f(g, t):
        ph = t / dur
        for k, x, o in (('fr', -1, 0.), ('fl', 1, .5)):
            p = (ph + o) % 1
            if p < duty: u = p / duty; y = lerp(-stride / 2, stride / 2, u); z = .013; pitch = 34 * smooth(.62, 1, u) - 12 * (1 - smooth(0, .18, u))
            else:
                u = (p - duty) / (1 - duty); y = lerp(stride / 2, -stride / 2, u * u * (3 - 2 * u)); z = .013 + lift * math.sin(math.pi * u) ** .9; pitch = lerp(34, -12, smooth(.05, .9, u)) + 26 * math.sin(math.pi * u)
            g[k] = np.array([x * width, y, z + .05 * smooth(20, 60, pitch), -x * 5, pitch])
        w = 2 * math.pi * ph; g['pel'] = np.array([.012 * math.cos(w), -.02, -.05 + bob * math.cos(2 * w + .5)]); tw = math.cos(w)
        g['pr'] = np.array([8 * tw, lean * .45, 0]); g['sp'] = np.array([-5 * tw, lean * .3, 0]); g['ch'] = np.array([-9 * tw - 4, lean * .35, 0]); g['nk'] = np.array([3 * tw, -lean * .3, 0]); g['hd'] = np.array([4 * tw + 2, -lean * .45, 0])
        g['sw'] = g['sw'] + np.array([.012 * tw, arm * tw, .014 * math.cos(2 * w)] + [0] * 6)
    return f
def lerp(a, b, t): return a + (b - a) * t

RUN = dict(GUARD, sw=S((-.400, .020, .905), (-.22, .74, -.36), (.1, -.35, -.9)), er=(-.5, .8, -.2), ls=(1,))
WALK = dict(GUARD, sw=S((-.335, -.215, .960), (.05, -.86, .20), D((.05, -.86, .20))))
AIR = dict(GUARD, pel=(0, -.02, .02), pr=(10, 8, 0), fr=(-.11, -.16, .20, 0, 22), fl=(.12, .15, .12, 10, 48), sw=S((-.42, -.16, 1.04), (-.25, -.62, .38), D((-.25, -.62, .38))), hd=(-4, -2, 0))

def A(**k): return k
back = S((-.470, .015, 1.290), (-.46, .74, .42), L((-.46, .74, .42)))
atk1 = Clip('atk1', .56, [
    (.12, A(sw=back, pel=(-.02, .02, -.075), pr=(-6, 2, 0), sp=(-8, 0, 0), ch=(-20, -2, 0), hd=(26, 2, 0), er=(-.8, .55, -.2))),
    (.165, A(sw=S((-.52, -.24, 1.27), (-.90, -.30, .10), L((-.90, -.30, .10))))),
    (.200, A(sw=S((-.24, -.62, 1.23), (-.30, -.95, .02), L((-.30, -.95, .02))), pel=(0, -.09, -.095), pr=(14, 5, 0), ch=(6, 5, 0), fr=(-.12, -.40, .013, 0, 0))),
    (.235, A(sw=S((.10, -.62, 1.19), (.72, -.69, 0), L((.72, -.69, 0))), er=(-.6, .2, -.7))),
    (.300, A(sw=S((.27, -.42, 1.16), (.93, .36, -.04), L((.93, .36, -.04))), pel=(.02, -.11, -.10), pr=(36, 5, 0), sp=(9, 2, 0), ch=(22, 5, 0), hd=(-34, 0, 0), fl=(.165, .12, .02, 30, 30))),
    (.360, A(sw=S((.26, -.38, 1.13), (.86, .50, -.10), L((.86, .50, -.10))), pr=(38, 5, 0), ch=(24, 5, 0), hd=(-36, 0, 0), fr=(-.12, -.40, .013, 0, 0), pel=(.02, -.11, -.10))),
    (.56, A(sw=GUARD['sw'], pel=GUARD['pel'], pr=GUARD['pr'], sp=GUARD['sp'], ch=GUARD['ch'], hd=GUARD['hd'], fr=GUARD['fr'], fl=GUARD['fl'], er=GUARD['er']))])
UPA = (-.70, 0, -.70)
def U(B): return turn(UPA, B)
atk2 = Clip('atk2', .56, [
    (0, A(sw=S((.24, -.40, 1.08), (.86, .46, -.18), R((.86, .46, -.18))), pr=(36, 5, 0), sp=(8, 2, 0), ch=(20, 6, 0), hd=(-34, 0, 0))),
    (.11, A(sw=S((.23, -.34, .94), (.74, .42, -.42), U((.74, .42, -.42))), pel=(.02, -.06, -.14), pr=(42, 9, 0), sp=(9, 4, 0), ch=(24, 9, 0), hd=(-42, -8, 0))),
    (.150, A(sw=S((.16, -.56, 1.00), (.60, -.70, -.38), U((.60, -.70, -.38))))),
    (.185, A(sw=S((-.12, -.66, 1.18), (-.10, -.98, .10), U((-.10, -.98, .10))), pel=(-.01, -.13, -.09), pr=(16, 3, 0), ch=(-2, 0, 0), fl=(.13, -.16, .013, 10, 0))),
    (.225, A(sw=S((-.40, -.46, 1.44), (-.62, -.55, .56), U((-.62, -.55, .56))), er=(-.9, .2, -.3))),
    (.290, A(sw=S((-.50, -.16, 1.60), (-.52, .22, .82), U((-.52, .22, .82))), pel=(-.03, -.13, -.05), pr=(-14, -2, 0), sp=(-8, -3, 0), ch=(-18, -5, 0), hd=(30, 2, 0))),
    (.350, A(sw=S((-.50, -.10, 1.61), (-.44, .34, .83), U((-.44, .34, .83))), pr=(-16, -2, 0), ch=(-19, -5, 0), hd=(32, 2, 0), fl=(.13, -.16, .013, 10, 0), pel=(-.03, -.13, -.05))),
    (.56, A(sw=GUARD['sw'], pel=GUARD['pel'], pr=GUARD['pr'], sp=GUARD['sp'], ch=GUARD['ch'], hd=GUARD['hd'], fl=GUARD['fl'], er=GUARD['er']))])
TE = (.35, 0, -.93)
atk3 = Clip('atk3', .62, [
    (.15, A(sw=S((-.345, .13, 1.17), (.10, -.99, .06), TE), pel=(-.03, .10, -.10), pr=(-22, 4, 0), sp=(-8, 1, 0), ch=(-22, 1, 0), hd=(44, 2, 0), er=(-.4, .9, -.1), fr=(-.12, -.22, .03, 0, 0))),
    (.195, A(sw=S((-.235, -.42, 1.255), (.03, -1, .015), TE), fr=(-.11, -.52, .06, 0, -14))),
    (.235, A(sw=S((-.080, -.965, 1.300), (0, -1, 0), TE), pel=(.0, -.34, -.18), pr=(38, 13, 0), sp=(10, 4, 0), ch=(22, 5, 0), hd=(-52, -14, 0), fr=(-.10, -.66, .013, 0, 0), fl=(.17, .24, .02, 40, 34), ls=(.0,), lp=(.42, .24, 1.13), ld=(.5, .8, -.2), ln=(.6, -.3, .75), gl=(.2,))),
    (.330, A(sw=S((-.075, -.985, 1.300), (0, -1, .01), TE), pel=(0, -.35, -.18), pr=(39, 13, 0), ch=(23, 5, 0), hd=(-53, -14, 0), fr=(-.10, -.66, .013, 0, 0), fl=(.17, .24, .02, 40, 34), ls=(0,), lp=(.42, .24, 1.13), ld=(.5, .8, -.2), ln=(.6, -.3, .75), gl=(.2,), sp=(10, 4, 0))),
    (.62, A(sw=GUARD['sw'], pel=GUARD['pel'], pr=GUARD['pr'], sp=GUARD['sp'], ch=GUARD['ch'], hd=GUARD['hd'], fr=GUARD['fr'], fl=GUARD['fl'], er=GUARD['er'], ls=(1,), lp=GUARD['lp'], ld=GUARD['ld'], ln=GUARD['ln'], gl=GUARD['gl']))])
sp4 = lambda p, B: S(p, B, L(B))
atk4 = Clip('atk4', .78, [
    (.15, A(rt=(-26,), sw=sp4((-.47, .00, 1.22), (-.50, .82, .16)), pel=(-.02, 0, -.12), pr=(-10, 5, 0), sp=(-9, 1, 0), ch=(-22, 1, 0), hd=(30, 2, 0), er=(-.8, .55, -.2))),
    (.22, A(rt=(40,), sw=sp4((-.55, -.28, 1.20), (-.93, -.30, .04)), pr=(4, 6, 0), ch=(-10, 4, 0), hd=(24, 0, 0), fl=(.18, .10, .05, 30, 30))),
    (.30, A(rt=(178,), sw=sp4((-.50, -.42, 1.18), (-.80, -.60, 0)), fr=(-.10, -.10, .013, 0, 26), fl=(.17, .14, .09, 10, 20), pel=(0, -.03, -.10))),
    (.38, A(rt=(312,), sw=sp4((-.36, -.58, 1.18), (-.48, -.88, 0)), fl=(.16, .18, .02, 30, 16))),
    (.45, A(rt=(360,), sw=sp4((.08, -.62, 1.17), (.66, -.75, 0)), pel=(.01, -.10, -.15), pr=(30, 7, 0), sp=(6, 2, 0), ch=(14, 5, 0), hd=(-28, -2, 0), fr=(-.13, -.38, .013, 0, 0), er=(-.6, .2, -.7))),
    (.52, A(rt=(360,), sw=sp4((.27, -.40, 1.12), (.92, .38, -.06)), pr=(38, 7, 0), ch=(24, 6, 0), hd=(-38, -3, 0), pel=(.02, -.11, -.15), fr=(-.13, -.38, .013, 0, 0))),
    (.78, A(rt=(360,), sw=GUARD['sw'], pel=GUARD['pel'], pr=GUARD['pr'], sp=GUARD['sp'], ch=GUARD['ch'], hd=GUARD['hd'], fr=GUARD['fr'], fl=GUARD['fl'], er=GUARD['er']))])
atk5 = Clip('atk5', 1.05, [
    (.20, A(lg=(1,), ls=(0,), gl=(1,), sw=S((-.05, -.34, 1.62), (0, -.10, 1), D((0, -.10, 1))), pel=(0, .02, -.02), pr=(4, -3, 0), el=(.75, .1, -.5), er=(-.75, .1, -.5))),
    (.34, A(sw=S((-.02, -.10, 1.86), (0, .72, .62), D((0, .72, .62))), lg=(1,), ls=(0,), gl=(1,), pel=(0, .05, .015), pr=(0, -7, 0), sp=(0, -5, 0), ch=(0, -9, 0), hd=(0, 12, 0), nk=(0, 3, 0), fr=(-.10, -.20, .10, 0, 12), fl=(.13, .17, .013, 24, 16))),
    (.385, A(sw=S((-.02, -.36, 1.78), (0, -.22, .97), D((0, -.22, .97))))),
    (.425, A(sw=S((-.02, -.60, 1.38), (0, -.97, .20), D((0, -.97, .20))), pel=(0, -.16, -.13), ch=(0, 10, 0), fr=(-.11, -.50, .013, 0, 0))),
    (.460, A(sw=S((-.01, -.54, .97), (0, -.88, -.46), D((0, -.88, -.46))), lg=(1,), ls=(0,), gl=(1,), pel=(0, -.22, -.25), pr=(2, 17, 0), sp=(0, 9, 0), ch=(0, 14, 0), hd=(0, -20, 0), nk=(0, -8, 0), fr=(-.12, -.52, .013, 0, 0), fl=(.15, .20, .02, 24, 38), el=(.8, .3, -.3), er=(-.8, .3, -.3))),
    (.70, A(sw=S((-.01, -.53, .95), (0, -.87, -.48), D((0, -.87, -.48))), lg=(1,), ls=(0,), gl=(1,), pel=(0, -.22, -.255), pr=(2, 17, 0), sp=(0, 9, 0), ch=(0, 14, 0), hd=(0, -20, 0), nk=(0, -8, 0), fr=(-.12, -.52, .013, 0, 0), fl=(.15, .20, .02, 24, 38), el=(.8, .3, -.3), er=(-.8, .3, -.3))),
    (.86, A(lg=(0,), ls=(1,))),
    (1.05, A(sw=GUARD['sw'], pel=GUARD['pel'], pr=GUARD['pr'], sp=GUARD['sp'], ch=GUARD['ch'], nk=GUARD['nk'], hd=GUARD['hd'], fr=GUARD['fr'], fl=GUARD['fl'], er=GUARD['er'], el=GUARD['el'], gl=GUARD['gl'], lg=(0,), ls=(1,)))])
dash = Clip('dash', .74, [
    (.045, A(sw=S((.20, -.36, 1.02), (.70, .66, -.22), R((.70, .66, -.22))), pel=(0, -.10, -.26), pr=(30, 26, 0), sp=(6, 8, 0), ch=(14, 8, 0), nk=(-10, -14, 0), hd=(-22, -20, 0), fr=(-.12, -.42, .013, 0, 0), fl=(.14, .44, .03, 14, 52))),
    (.17, A(sw=S((.19, -.38, 1.03), (.66, .70, -.20), R((.66, .70, -.20))), pel=(0, -.12, -.27), pr=(32, 28, 0), fr=(-.12, -.46, .05, 0, 10), fl=(.13, .52, .07, 10, 62))),
    (.205, A(sw=S((.05, -.66, 1.10), (.55, -.82, -.02), R((.55, -.82, -.02))))),
    (.240, A(sw=S((-.40, -.56, 1.16), (-.70, -.70, .04), R((-.70, -.70, .04))), pr=(4, 20, 0), ch=(-10, 6, 0))),
    (.285, A(sw=S((-.62, -.10, 1.16), (-.78, .60, .06), R((-.78, .60, .06))), pel=(-.02, -.12, -.24), pr=(-20, 14, 0), sp=(-8, 4, 0), ch=(-20, 4, 0), nk=(8, -6, 0), hd=(30, -10, 0), fr=(-.13, -.44, .013, 0, 0), fl=(.15, .30, .02, 20, 40), er=(-.8, .4, -.3))),
    (.46, A(sw=S((-.60, -.02, 1.12), (-.68, .72, .00), R((-.68, .72, .00))), pel=(-.02, -.10, -.22), pr=(-20, 12, 0), sp=(-8, 4, 0), ch=(-20, 3, 0), nk=(8, -6, 0), hd=(30, -8, 0), fr=(-.13, -.44, .013, 0, 0), fl=(.15, .28, .02, 20, 38), er=(-.8, .4, -.3))),
    (.74, A(sw=GUARD['sw'], pel=GUARD['pel'], pr=GUARD['pr'], sp=GUARD['sp'], ch=GUARD['ch'], nk=GUARD['nk'], hd=GUARD['hd'], fr=GUARD['fr'], fl=GUARD['fl'], er=GUARD['er']))])
SAL = S((-.045, -.385, 1.275), (.02, -.04, 1), D((.02, -.04, 1)))
aura = Clip('aura', .85, [
    (.24, A(sw=SAL, pr=(6, 0, 0), ch=(-2, -2, 0), hd=(-2, 5, 0), er=(-.7, .1, -.7))), (.52, A(sw=SAL, pr=(6, 0, 0), ch=(-2, -4, 0), hd=(-2, 2, 0), er=(-.7, .1, -.7))),
    (.85, A(sw=GUARD['sw'], pr=GUARD['pr'], ch=GUARD['ch'], hd=GUARD['hd'], er=GUARD['er']))])

# scabbard drawn back along the hip: this is what lets a 1.17 m blade clear the mouth
SAYA = (.270, .313, .046, -9, 0, -17); WIND = dict(pr=(28, 0, 0), sp=(10, -2, 0), ch=(24, -2, 0), nk=(-14, 2, 0), hd=(-44, 6, 0))   # body wound open so the long blade passes outside the ribs
STAND = dict(GUARD, pel=(0, 0, -.012), pr=(4, 0, 0), sp=(0, 0, 0), ch=(0, 1, 0), nk=(0, 0, 0), hd=(-2, 2, 0), fr=(-.115, -.05, .013, -8, 0), fl=(.120, .06, .013, 14, 0), sh=(1,), sl=(0,))
draw = Clip('draw', .80, [
    (.14, A(rh=(1,), sl=(.02,), pel=(0, -.02, -.07), pr=(20, 6, 0), ch=(12, 4, 0), sc=(.01, .05, 0, 0, 0, 0))),
    (.30, dict(WIND, sl=(1.17,), sh=(1,), sc=SAYA, pel=(0, -.14, -.07), fr=(-.125, -.235, .013, -6, 0), fl=(.165, .16, .013, 48, 0), er=(-.7, .1, -.6))),
    (.35, A(sh=(0,), sw=S((-.05, -.80, 1.52), (.86, .40, -.10), R((.86, .40, -.10))))),
    (.42, A(sw=S((-.24, -.66, 1.40), (.66, -.40, .62), R((.66, -.40, .62))), sc=SAYA, pr=(18, 1, 0), ch=(4, 0, 0), hd=(-18, 2, 0))),
    (.52, A(sw=S((-.30, -.50, 1.20), (.16, -.70, .72), D((.16, -.70, .72))), pel=(0, -.08, -.06))),
    (.80, dict(GUARD))], base=dict(STAND, rh=(1,)))

LOW = S((-.375, -.180, .965), (-.12, -.71, -.65), D((-.12, -.71, -.65)))
OPEN = S((-.530, -.140, 1.020), (-.42, -.50, -.60), D((-.42, -.50, -.60)))
HIGH = S((-.045, -.185, 1.900), (0, -.075, 1), D((0, -.075, 1)))
IAI = dict(pel=(.02, -.03, -.235), pr=(26, 17, 0), sp=(6, 7, 0), ch=(14, 8, 0), nk=(-16, -8, 0), hd=(-26, -10, 0), fl=(.150, -.330, .013, 6, 0), fr=(-.200, .400, .016, -34, 30), sc=(-.015, -.045, .035, 6, -14, 0))
OUTB = (-.80, .55, .08)
ult = Clip('ult', 15., [
    # I. stillness
    (.95, A(sw=LOW, pel=(0, 0, -.045), pr=(6, 2, 0), sp=(0, 2, 0), ch=(0, 5, 0), nk=(0, 8, 0), hd=(0, 15, 0), fr=(-.125, -.09, .013, -10, 0), fl=(.135, .07, .013, 18, 0), au=(.04, .06, 0), gr=(.9,))),
    (1.42, A(sw=LOW, pel=(0, 0, -.060), pr=(6, 3, 0), ch=(0, 7, 0), hd=(0, 17, 0), au=(.10, .12, 0), gr=(1,), ls=(1,), lp=GUARD['lp'], gl=(.85,), el=GUARD['el'], er=GUARD['er'])),
    # II. release
    (1.62, A(sw=OPEN, pel=(0, .02, -.095), pr=(0, -4, 0), sp=(0, -4, 0), ch=(0, -7, 0), nk=(0, -4, 0), hd=(0, -4, 0), ls=(0,), lp=(.505, -.12, .985), ld=(.42, -.38, -.82), ln=(.80, .1, .55), gl=(.35,), au=(.7, 1, .5), er=(-.8, .5, -.2), el=(.8, .5, -.2))),
    (2.20, A(sw=OPEN, pel=(0, .01, -.050), pr=(0, -1, 0), sp=(0, -2, 0), ch=(0, -3, 0), hd=(0, 2, 0), nk=(0, 0, 0), au=(.8, 1, .3))),
    (3.95, A(sw=OPEN, pel=(0, .01, -.045), pr=(0, -1, 0), sp=(0, -2, 0), ch=(0, -3, 0), hd=(0, 1, 0), nk=(0, 0, 0), au=(.8, 1, .3), ls=(0,), lp=(.500, -.12, .990), ld=(.42, -.38, -.82), ln=(.80, .1, .55), gl=(.35,), er=(-.8, .5, -.2), el=(.8, .5, -.2))),
    # III. the blade of aura
    (4.65, A(sw=S((-.40, -.50, 1.42), (-.18, -.62, .75), D((-.18, -.62, .75))), er=(-.8, .1, -.5), lp=(.28, -.34, 1.22), ld=(-.1, -.5, .7), ln=(.6, -.6, .2))),
    (5.25, A(sw=HIGH, lg=(1,), ls=(0,), gl=(1,), pel=(0, .02, -.010), pr=(0, -3, 0), sp=(0, -4, 0), ch=(0, -6, 0), nk=(0, -4, 0), hd=(0, -10, 0), au=(1, .8, .4), er=(-.8, .0, -.5), el=(.8, .0, -.5), lp=(.10, -.30, 1.70))),
    (6.50, A(sw=HIGH, lg=(1,), pel=(0, .02, -.010), pr=(0, -3, 0), sp=(0, -4, 0), ch=(0, -6, 0), nk=(0, -4, 0), hd=(0, -10, 0), au=(1, .8, .4), fr=(-.125, -.09, .013, -10, 0), fl=(.135, .07, .013, 18, 0))),
    # IV. compression
    (7.25, A(sw=SAL, lg=(1,), gl=(1,), pel=(0, 0, -.050), pr=(0, 1, 0), sp=(0, 1, 0), ch=(0, 3, 0), nk=(0, 2, 0), hd=(0, 7, 0), er=(-.75, .1, -.6), el=(.75, .1, -.6), au=(1, .6, .3))),
    (7.42, A(sw=SAL, lg=(1,), ls=(0,), au=(1, .5, .3))),
    (7.60, A(lg=(0,), ls=(1,), gl=(.9,), sw=S((-.12, -.66, 1.50), (.62, -.10, .78), R((.62, -.10, .78))), pr=(14, 0, 0), ch=(12, 0, 0), hd=(-20, 6, 0), er=(-.7, .1, -.6), el=GUARD['el'], sl=(1.165,), sh=(0,))),
    (7.70, A(sw=S((-.02, -.78, 1.56), (.88, .46, .02), R((.88, .46, .02))), sh=(0,), sc=SAYA)),
    (7.80, dict(WIND, sh=(1,), sl=(1.165,), sc=SAYA, ls=(1,), pel=(0, -.13, -.09))),
    (7.94, A(sl=(.86,), sc=(.20, .24, .04, -5, -2, -12))),
    (8.08, dict(WIND, sl=(.40,), sc=(.09, .08, .035, 0, -8, -5), pel=(.01, -.09, -.13))),
    (8.24, A(sl=(.030,), sh=(1,), sc=IAI['sc'], fl=IAI['fl'], fr=(-.200, .30, .030, -30, 30), pel=(.02, -.03, -.20), pr=IAI['pr'], sp=IAI['sp'], ch=IAI['ch'], nk=IAI['nk'], hd=IAI['hd'], er=(-.6, .1, -.8))),
    (8.42, dict(IAI, sl=(0,), sh=(1,), ls=(1,), lg=(0,), gl=(.9,), au=(1, .12, .1), er=(-.55, .2, -.8))),
    # V. no mind
    (9.08, dict(IAI, sl=(0,), au=(1, .06, .1))),
    (9.20, A(sl=(.022,), au=(1, .08, 1))),
    (9.36, A(sl=(.022,), au=(1, .06, .35))),
    (9.50, dict(IAI, sl=(.026,), sh=(1,), ls=(1,), gr=(1,), er=(-.55, .2, -.8), au=(1, .05, .3), sw=S((-.12, -.80, 1.26), (.36, .90, -.12), R((.36, .90, -.12))))),
    # VI. Heaven's Divide: hip, waist, shoulder, elbow, wrist, point
    (9.533, A(pr=(30, 10, 0), sp=(9, 3, 0), ch=(22, 3, 0), hd=(-42, -4, 0), fr=(-.17, .10, .09, -14, 34), sc=(.13, .14, .04, -3, -4, -8), sl=(.50,))),
    (9.567, dict(WIND, sl=(1.17,), sh=(1,), sc=SAYA, pel=(.01, -.25, -.195), ls=(1,), er=(-.7, .1, -.6))),
    (9.583, A(sh=(0,), sw=S((.04, -1.00, 1.36), (.95, .24, -.10), R((.95, .24, -.10))), fr=(-.150, -.46, .013, -4, 0), pr=(16, 4, 0))),
    (9.600, A(sw=S((-.16, -1.02, 1.22), (.52, -.85, 0), R((.52, -.85, 0))), ch=(4, 3, 0), sp=(4, 1, 0), er=(-.7, .1, -.5), pr=(2, 7, 0))),
    (9.617, A(sw=S((-.48, -.84, 1.16), (-.56, -.83, 0), R((-.56, -.83, 0))), sc=(.12, .16, .02, -2, 0, -6))),
    (9.650, A(sw=S((-.70, -.40, 1.16), (-.985, .17, .02), R((-.985, .17, .02))), pel=(-.01, -.24, -.215), pr=(-30, 9, 0), sp=(-9, 4, 0), ch=(-20, 4, 0), nk=(10, -4, 0), hd=(32, -9, 0), er=(-.9, .3, -.2), au=(1, .3, .6))),
    (9.86, A(sw=S((-.67, -.22, 1.15), OUTB, R(OUTB)), pr=(-34, 8, 0), sp=(-10, 4, 0), ch=(-23, 3, 0), hd=(38, -8, 0), sc=(.03, .20, -.01, 6, 0, 0), au=(.4, .1, .3), fl=(.155, -.10, .02, 24, 30))),
    (10.24, A(sw=S((-.665, -.20, 1.145), OUTB, R(OUTB)), pel=(-.01, -.24, -.212), pr=(-34, 8, 0), sp=(-10, 4, 0), ch=(-23, 3, 0), nk=(10, -4, 0), hd=(38, -8, 0), er=(-.9, .3, -.2), au=(.25, .05, .1), fr=(-.150, -.46, .013, -4, 0), fl=(.155, -.10, .02, 24, 30), sc=(.03, .20, -.01, 6, 0, 0), sh=(0,), sl=(1.165,))),
    (10.34, A(sw=S((-.42, -.66, 1.42), (-.36, -.10, .93), R((-.36, -.10, .93))), pr=(-12, 5, 0), ch=(-8, 2, 0))),
    (10.43, A(sw=S((-.13, -.88, 1.52), (.66, -.02, .74), R((.66, -.02, .74))), pr=(10, 2, 0), ch=(8, 0, 0))),
    (10.50, A(sh=(0,), sw=S((-.02, -.94, 1.58), (.90, .44, .0), R((.90, .44, .0))), sc=SAYA)),
    (10.57, dict(WIND, sh=(1,), sl=(1.165,), sc=SAYA, pel=(0, -.24, -.16), er=(-.7, .1, -.6))),
    (10.67, A(sl=(.86,), sc=(.20, .24, .04, -5, -2, -12))),
    (10.77, dict(WIND, sl=(.42,), sc=(.09, .09, .03, 0, -5, -6), pel=(0, -.22, -.155))),
    (10.88, A(sp=(5, 2, 0), ch=(14, 5, 0), nk=(-8, 0, 0), hd=(-18, 7, 0), sl=(.048,), sc=(.0, .03, .01, 2, -4, 0), pr=(16, 7, 0), pel=(0, -.20, -.15))),
    (10.955, A(sl=(.036,), sc=(.0, .02, .01, 2, -4, 0), pel=(0, -.20, -.148), hd=(-14, 8, 0))),
    (11.0, A(sl=(0,), sc=(.0, .01, .01, 2, -4, 0), pr=(16, 7, 0), sp=(4, 3, 0), ch=(12, 6, 0), pel=(0, -.20, -.152), hd=(-14, 9, 0), au=(1, .6, .2))),
    (11.10, A(au=(.5, .3, .1))),
    # VII. remaining mind
    (12.1, A(pel=(0, -.20, -.150), pr=(16, 7, 0), sp=(4, 3, 0), ch=(12, 6, 0), nk=(-6, 0, 0), hd=(-14, 7, 0), fr=(-.150, -.46, .013, -4, 0), fl=(.155, -.10, .02, 24, 30), sc=(0, .01, .01, 2, -4, 0), rh=(1,), gr=(1,), ls=(1,), au=(.3, .15, 0), er=(-.7, .1, -.6))),
    (13.3, A(pel=(0, -.27, -.020), pr=(6, 1, 0), sp=(0, 0, 0), ch=(2, 1, 0), nk=(0, 0, 0), hd=(-4, 2, 0), fr=(-.120, -.42, .013, -8, 0), fl=(.120, -.22, .013, 12, 0), sc=(0, 0, 0, 0, 0, 0), rh=(1,), gr=(1,), rp=(-.10, -.46, 1.02))),
    (13.75, A(gr=(.25,), rh=(.6,), ls=(1,), gl=(.85,))),
    (14.35, A(rh=(0,), gr=(.35,), rp=(-.37, -.30, .925), rd=(-.10, -.20, -.97), rn=(-.95, -.1, .05), ls=(1,), er=(-.5, .5, -.7))),
    (14.95, A(pel=(0, -.27, -.012), hd=(-2, 0, 0), ch=(0, 0, 0), ls=(0,), gl=(.35,), lp=(.37, -.30, .925), ld=(.10, -.20, -.97), ln=(.95, -.1, .05), au=(0, 0, 0)))],
    post=breathe(.7, .30))

def clips():
    for c in (draw, ult): c.seat()
    return [Clip('idle', 1 / .42, loop=True, post=breathe()), Clip('walk', .92, loop=True, base=WALK, post=cycle(.92, .60, .075, .105, .012, .60, 5, .018)),
            Clip('run', .60, loop=True, base=RUN, post=cycle(.60, .80, .17, .085, .022, .42, 24, .03)), Clip('air', .5, loop=True, base=AIR),
            atk1, atk2, atk3, atk4, atk5, dash, aura, draw, ult]

# --- driver -----------------------------------------------------------------------------------------
def setup():
    fresh(); c = collection('Rig'); ob = rig.armature(c, True)
    for b in ob.data.bones: REST[b.name] = b.matrix_local.copy()
    src = os.path.join(ROOT, 'Blender', 'SwordMaster.blend')
    with bpy.data.libraries.load(src, link=False) as (a, b): b.objects = ['knight_3', 'rig_sword_3', 'rig_scabbard_3']
    for o in b.objects:
        c.objects.link(o); o.parent = ob; o.matrix_parent_inverse = Matrix.Identity(4); o.hide_render = False; o.hide_set(False)
        for m in o.modifiers:
            if m.type == 'ARMATURE': m.object = ob
    for a_ in list(bpy.data.objects):
        if a_.type == 'ARMATURE' and a_ is not ob: bpy.data.objects.remove(a_)
    return ob

def key_all(ob, f):
    names = ['Pelvis', 'Spine', 'Chest', 'Neck', 'Head', 'Sword', 'Scabbard', 'AuraController', 'Shoulder.L', 'Shoulder.R'] + rig.CONTROLS + [f_ + k + s for f_ in ('Index', 'Middle', 'Ring', 'Pinky', 'Thumb') for k in '12' for s in ('.L', '.R')]
    for n in names:
        b = ob.pose.bones[n]
        if n in ('Pelvis', 'Sword', 'Scabbard', 'AuraController') or n in rig.CONTROLS: b.keyframe_insert('location', frame=f)
        if n != 'AuraController' and not n.startswith('pole'): b.keyframe_insert('rotation_quaternion', frame=f)
        if n == 'AuraController': b.keyframe_insert('["seated"]', frame=f); b.keyframe_insert('["slide"]', frame=f)

def bake(ob, clip):
    act = bpy.data.actions.new(clip.name); act.use_fake_user = True; act['sm_clip'] = clip.name; act['sm_loop'] = int(clip.loop); act['sm_frames'] = int(round(clip.dur * FPS))
    ob.animation_data_create(); ob.animation_data.action = act; prev = {}
    for f in range(act['sm_frames'] + 1):
        solve(ob, clip, f / FPS)
        for b in ob.pose.bones:       # keep quaternion signs continuous
            q = b.rotation_quaternion
            if b.name in prev and prev[b.name].dot(q) < 0: b.rotation_quaternion = -q
            prev[b.name] = b.rotation_quaternion.copy()
        key_all(ob, f)
    return act

def sheet(ob, clip, times, yaw, path, cell=(300, 340), dist=4.2, target=(0, -.1, 1.0)):
    s = bpy.context.scene; tiles = []; tmp = os.path.join(bpy.app.tempdir, 'cell.png')
    if ob.animation_data: ob.animation_data.action = None
    for t in times:
        solve(ob, clip, t); bpy.context.view_layer.update(); studio(target, dist, yaw, 8, 55, cell, tmp, bg=.10); im = bpy.data.images.load(tmp, check_existing=False)
        px = np.empty(cell[0] * cell[1] * 4, np.float32); im.pixels.foreach_get(px); tiles.append(px.reshape(cell[1], cell[0], 4)); bpy.data.images.remove(im)
    cols = min(6, len(tiles)); rows = -(-len(tiles) // cols); W = np.zeros((rows * cell[1], cols * cell[0], 4), np.float32); W[..., 3] = 1
    for i, q in enumerate(tiles): r, c = divmod(i, cols); W[(rows - 1 - r) * cell[1]:(rows - r) * cell[1], c * cell[0]:(c + 1) * cell[0]] = q
    im = bpy.data.images.new('sheet', W.shape[1], W.shape[0]); im.pixels.foreach_set(W.ravel()); im.filepath_raw = path; im.file_format = 'PNG'; im.save(); print('SHEET', path)

if __name__ == '__main__':
    args = sys.argv[sys.argv.index('--') + 1:] if '--' in sys.argv else []; ob = setup(); C = {c.name: c for c in clips()}
    shots = os.path.join(ROOT, 'Preview', 'Blender'); os.makedirs(shots, exist_ok=True)
    if 'sheet' in args:
        bpy.context.scene.eevee.taa_render_samples = 8
        what = args[args.index('sheet') + 1:]
        for w in what:
            q_ = w.split(':'); n, tm, yaw = (q_ + ['30'])[:3]; times = [float(q) for q in tm.split(',')]; big = float(q_[3]) if len(q_) > 3 else 0
            sheet(ob, C[n], times, float(yaw), os.path.join(shots, 'anim_%s_%s%s.png' % (n, yaw, 'c' if big else '')), *(((560, 560), big, (0, -.12, .95)) if big else ()))
    if 'bake' in args:
        for c in C.values(): bake(ob, c); print('CLIP', c.name, c.dur)
        ob.animation_data.action = bpy.data.actions['ult']; s = bpy.context.scene; s.frame_start = 0; s.frame_end = 900; s.frame_set(0)
        bpy.ops.wm.save_as_mainfile(filepath=os.path.join(ROOT, 'Blender', 'AnimationRig.blend'), compress=True); print('BAKED')
