"""blender -b --factory-startup -P art/folk_moves.py -- <game assets folder>
How the little people of the towns move: round, bouncy and a bit clumsy. One set serves everybody."""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from folk import *
import moves, pose

DIP = 'thigh.* {0} 0 0; shin.* {1} 0 0; foot.* {0} 0 0; '
dip = lambda a: DIP.format(-a, a * 2)
REST = 'thigh.* 0 0 0; shin.* 0 0 0; foot.* 0 0 0; armU.* 3 8 0; armL.* -16 0 0; '


def step(lean, tilt, swing, n):
    """A waddle: the whole body rolls from foot to foot and the arms swing along."""
    arms = lambda a, b: f'armU.L {a} 2 0; armL.L -26 0 0; armU.R {b} -2 0; armL.R -26 0 0; '
    a = f'pelvis 0 {tilt} -8; spine {lean} {-tilt * .4} 5; chest {lean * .5} 0 8; head {-lean} {-tilt * .9} -5; thigh.L -34 0 0; shin.L 12 0 0; foot.L -10 0 0; thigh.R 28 0 0; shin.R 16 0 0; foot.R 18 0 0; ' + arms(swing, -swing)
    b = f'pelvis 0 {-tilt} 8; spine {lean} {tilt * .4} -5; chest {lean * .5} 0 -8; head {-lean} {tilt * .9} 5; thigh.R -34 0 0; shin.R 12 0 0; foot.R -10 0 0; thigh.L 28 0 0; shin.L 16 0 0; foot.L 18 0 0; ' + arms(-swing, swing)
    m = lambda up, d: f'pelvis 0 {d} 0; spine {lean} {-d * .4} 0; chest {lean * .5} 0 0; head {-lean} {-d * .9} 0; thigh.{up} -22 0 0; shin.{up} 62 0 0; foot.{up} 6 0 0; pelvis@ 0 0 .018; ' + arms(0, 0)
    return (True, 0, [(0, a), (n // 4, m('R', -tilt)), (n // 2, b), (3 * n // 4, m('L', tilt)), (n, a)])


moves.SETS['folk'] = (REST, {
    'idle': (True, 0, [(0, ''), (20, dip(7) + 'spine 2 0 0; chest 1 0 0; head 2 0 5; armU.* 3 3 0;'), (40, 'head -3 0 0; armU.* 3 9 0;'), (60, dip(7) + 'spine 2 0 0; chest 1 0 0; head 2 0 -5; armU.* 3 3 0;'), (80, '')]),
    'sway': (True, 0, [(0, 'pelvis 0 0 0; head 0 0 0;'), (14, dip(5) + 'pelvis 0 7 0; spine 0 -4 0; head 0 -13 0; armU.L 3 -6 0; armU.R 3 -14 0;'), (28, 'pelvis 0 0 0; head 0 0 0;'), (42, dip(5) + 'pelvis 0 -7 0; spine 0 4 0; head 0 13 0; armU.L 3 14 0; armU.R 3 6 0;'), (56, 'pelvis 0 0 0; head 0 0 0;')]),
    'look': (True, 0, [(0, ''), (16, 'spine 0 0 6; chest 0 0 8; head -4 6 32; armU.L -50 4 0; armL.L -110 0 0;'), (38, 'spine 0 0 7; chest 0 0 8; head -2 8 36; armU.L -52 4 0; armL.L -112 0 0;'), (58, 'spine 2 0 -6; chest 0 0 -8; head 2 -6 -30; armU.L -10 6 0; armL.L -40 0 0;'), (80, 'spine 2 0 -6; chest 0 0 -8; head 0 -6 -34;'), (100, '')]),
    'walk': step(5, 7, 36, 16),
    'talk': (True, 0, [(0, ''), (8, dip(6) + 'head 7 0 5; armU.L -34 0 0; armL.L -72 0 0;'), (16, 'head -4 5 0; armU.L -30 -26 0; armL.L -86 0 0; spine -2 0 3;'), (26, dip(6) + 'head 6 0 -4; armU.L -40 -6 0; armL.L -60 0 0;'), (36, 'head -4 -5 0; armU.L -16 -20 0; armL.L -92 0 0; spine -2 0 -3;'), (46, dip(4) + 'head 5 0 0; armU.L -10 0 0; armL.L -40 0 0;'), (56, '')]),
    'wave': (False, 0, [(0, ''), (5, dip(12) + 'head 6 0 0; armU.L -20 -20 0; armL.L -60 0 0;'), (10, 'head -6 9 0; spine 0 4 0; armU.L -12 -118 0; armL.L -8 -22 0; pelvis@ 0 0 .02;'), (15, 'head -4 5 0; armU.L -12 -102 0; armL.L -8 28 0;'), (20, 'head -6 9 0; spine 0 4 0; armU.L -12 -118 0; armL.L -8 -22 0;'), (25, 'head -4 5 0; armU.L -12 -102 0; armL.L -8 28 0;'), (30, 'head -6 9 0; spine 0 4 0; armU.L -12 -118 0; armL.L -8 -22 0;'), (40, '')]),
    'hop': (False, 0, [(0, ''), (4, dip(26) + 'spine 8 0 0; armU.* 24 0 0;'), (8, 'pelvis@ 0 0 .17; thigh.* -30 0 0; shin.* 50 0 0; head -10 0 0; armU.L -10 -110 0; armL.L -14 0 0;'), (12, 'pelvis@ 0 0 .03; armU.L -10 -98 0; armL.L -14 0 0;'), (15, dip(24) + 'spine 6 0 0; head 6 0 0; armU.* 6 -20 0;'), (19, 'pelvis@ 0 0 .10; thigh.* -24 0 0; shin.* 40 0 0; head -8 0 0; armU.L -10 -106 0; armL.L -14 0 0;'), (23, dip(20) + 'spine 5 0 0; armU.* 4 -16 0;'), (30, '')]),
    'sleep': (True, 0, [(0, 'armU.* -14 26 0; armL.* -96 0 26; head 6 8 0;'), (30, 'spine -3 0 0; chest -2 0 0; armU.* -17 24 0; armL.* -94 0 26; head 4 8 0;'), (60, 'armU.* -14 26 0; armL.* -96 0 26; head 6 8 0;')]),
    'carry': (True, 0, [(0, 'armU.R -14 -12 0; armL.R -82 0 30; hand.R 0 0 0;'), (2, 'armU.R -14 -12 0; armL.R -82 0 30; hand.R 0 0 0;')]),
    'staff': (True, 0, [(0, 'armU.R -20 0 0; armL.R -70 0 0; hand.R 0 0 0;'), (2, 'armU.R -20 0 0; armL.R -70 0 0; hand.R 0 0 0;')]),
    'hang': (True, 0, [(0, 'armU.R 0 -14 0; armL.R -8 0 0; hand.R 8 14 0;'), (2, 'armU.R 0 -14 0; armL.R -8 0 0; hand.R 8 14 0;')]),
})

if __name__ == '__main__':
    OUT = sys.argv[sys.argv.index('--') + 1]
    reset()
    d = Doll('folk')
    d.joints = {n: (tuple(V(q) * 1.16), up) for n, (q, up) in d.joints.items()}
    rig = armature(d.joints)
    clips = pose.make(rig, d.joints, 'folk')
    print('MOVES', pose.write(clips, os.path.join(OUT, 'folk', 'folk.afa')), 'bytes', ' '.join(f'{k}:{v[2]}' for k, v in clips.items()))
