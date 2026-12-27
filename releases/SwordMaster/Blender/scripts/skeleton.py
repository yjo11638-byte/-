"""Bone table shared by the armour weights, the rig and the exporter."""
from forge import *

def build():
    B = {}   # name: (parent, head, tail, z_axis hint)
    def b(name, parent, head, tail, z=(0, -1, 0)): B[name] = (parent, np.array(head, float), np.array(tail, float), np.array(z, float))
    b('Root', None, (0, 0, 0), (0, .25, 0), (0, 0, 1))
    b('Pelvis', 'Root', (0, 0, .98), (0, 0, 1.09)); b('Spine', 'Pelvis', (0, 0, 1.09), (0, 0, 1.23))
    b('Chest', 'Spine', (0, 0, 1.23), (0, .01, 1.50)); b('Neck', 'Chest', (0, .01, 1.50), (0, 0, 1.60)); b('Head', 'Neck', (0, 0, 1.60), (0, 0, 1.86))
    for s, x in (('.L', 1), ('.R', -1)):
        sh = np.array([.200 * x, .015, 1.462]); d = unit((.50 * x, 0, -.866))
        el = sh + d * .295 + (0, .012, 0); wr = el + d * .262 + (0, -.022, 0); kn = wr + d * .092
        b('Shoulder' + s, 'Chest', (.035 * x, .012, 1.455), sh)
        b('UpperArm' + s, 'Shoulder' + s, sh, el); b('Forearm' + s, 'UpperArm' + s, el, wr)
        n = unit(np.cross((0, 1, 0), d) * -x)      # back of the hand, pointing away from the body
        b('Hand' + s, 'Forearm' + s, wr, kn, n)
        for i, f in enumerate(('Index', 'Middle', 'Ring', 'Pinky')):
            base = kn + np.array([0, -.030 + .0200 * i, 0]) - d * (.004 * abs(i - 1)); l = (.040, .043, .040, .033)[i]
            b(f + '1' + s, 'Hand' + s, base, base + d * l, n); b(f + '2' + s, f + '1' + s, base + d * l, base + d * l * 1.95, n)
        tb = wr + d * .030 + np.array([0, -.032, 0]) - n * .008; td = unit(d * .75 + np.array([0, -.62, 0]) - n * .22)
        b('Thumb1' + s, 'Hand' + s, tb, tb + td * .040, n); b('Thumb2' + s, 'Thumb1' + s, tb + td * .040, tb + td * .073, n)
        hip = np.array([.098 * x, 0, .955]); knee = np.array([.108 * x, -.018, .520]); ank = np.array([.112 * x, .022, .098])
        b('Thigh' + s, 'Pelvis', hip, knee); b('Shin' + s, 'Thigh' + s, knee, ank); b('Foot' + s, 'Shin' + s, ank, (.118 * x, -.150, .025), (0, 0, 1))
    b('Sword', 'Root', (-.55, -.25, .95), (-.55, -.55, .95), (0, 0, 1))
    b('Scabbard', 'Pelvis', (.196, -.085, 1.015), (.262, .075, .860), (1, 0, 0))
    b('AuraController', 'Root', (0, 0, 0), (0, 0, .30))
    for c, x in (('C', 0.), ('L', .150), ('R', -.150)):
        for i in range(5):
            f = lambda k: (x * (1 + .16 * k), .160 + .027 * k, 1.455 - .232 * k)
            b('Cape%s%d' % (c, i + 1), 'Chest' if i == 0 else 'Cape%s%d' % (c, i), f(i), f(i + 1), (0, 1, 0))
    return B

BONES = build()
