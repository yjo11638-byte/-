"""Keyframed moves. One key is (tick, pose); a pose is 'bone x y z; ...' in degrees around the world axes of the rest pose,
'bone@ x y z' moves a bone, 'bone* x y z' sets both sides mirrored. Bones left out keep the stance of the set.
Facing is -Y: arms and thighs swing forward with -x, spine and shins bend forward/back with +x, +z turns to the left.
A blow lands at the tick the data pack deals its damage: marks 24, rings 36, shots leave at 10."""

READY = ('pelvis 0 0 -18; spine 4 0 4; chest 5 0 6; head -4 0 9; thigh.L -24 -7 6; shin.L 26 0 0; foot.L -2 0 8; thigh.R 10 9 -12; shin.R 18 0 0; foot.R -6 0 -10;'
         'armU.L -14 -16 0; armL.L -34 0 0; hand.L 0 0 0; armU.R 4 16 0; armL.R -34 0 0; hand.R 62 0 0;')


def walk(lean, arms_a, arms_b, n=28, stride=1.0, turn=10):
    k = stride
    a = f'pelvis 0 0 {-turn}; spine {lean} 0 {turn * .6}; chest {lean * .6} 0 {turn * 1.2}; head {-lean} 0 {-turn * .8}; '
    b = f'pelvis 0 0 {turn}; spine {lean} 0 {-turn * .6}; chest {lean * .6} 0 {-turn * 1.2}; head {-lean} 0 {turn * .8}; '
    m = f'pelvis 0 0 0; spine {lean} 0 0; chest {lean * .6} 0 0; head {-lean} 0 0; '
    return (True, 0, [
        (0, a + f'thigh.L {-30 * k} -3 4; shin.L {10 * k} 0 0; foot.L {-6 * k} 0 4; thigh.R {22 * k} 3 -4; shin.R {20 * k} 0 0; foot.R {14 * k} 0 -4;' + arms_a),
        (n // 4, m + f'thigh.L -5 -3 4; shin.L 8 0 0; foot.L -2 0 4; thigh.R {-12 * k} 3 -4; shin.R {54 * k} 0 0; foot.R {10 * k} 0 -4;'),
        (n // 2, b + f'thigh.R {-30 * k} 3 -4; shin.R {10 * k} 0 0; foot.R {-6 * k} 0 -4; thigh.L {22 * k} -3 4; shin.L {20 * k} 0 0; foot.L {14 * k} 0 4;' + arms_b),
        (3 * n // 4, m + f'thigh.R -5 3 -4; shin.R 8 0 0; foot.R -2 0 -4; thigh.L {-12 * k} -3 4; shin.L {54 * k} 0 0; foot.L {10 * k} 0 4;'),
        (n, a + f'thigh.L {-30 * k} -3 4; shin.L {10 * k} 0 0; foot.L {-6 * k} 0 4; thigh.R {22 * k} 3 -4; shin.R {20 * k} 0 0; foot.R {14 * k} 0 -4;' + arms_a)])


LUNGE = 'thigh.L -62 -6 4; shin.L 58 0 0; foot.L 2 0 4; thigh.R 26 8 -10; shin.R 26 0 0; foot.R 18 0 -10; '
KNEEL = 'thigh.L -78 -8 6; shin.L 84 0 0; foot.L -8 0 6; thigh.R 4 8 -8; shin.R 92 0 0; foot.R 30 0 -8; '
CROUCH = 'thigh.L -48 -14 8; shin.L 62 0 0; foot.L -14 0 8; thigh.R -30 14 -12; shin.R 62 0 0; foot.R -30 0 -12; '
WIDE = 'thigh.L -18 -20 14; shin.L 24 0 0; foot.L -8 8 10; thigh.R -6 20 -14; shin.R 20 0 0; foot.R -14 -8 -10; '
RISE = (False, 26, [(0, KNEEL + 'spine 26 0 0; chest 20 0 0; head 30 0 0; armU.L -6 -8 0; armL.L -50 0 0; armU.R -44 10 0; armL.R -14 0 0; hand.R 24 0 0;'),
                    (14, KNEEL + 'spine 24 0 0; chest 16 0 0; head 10 0 0; armU.L -6 -8 0; armL.L -50 0 0; armU.R -44 10 0; armL.R -14 0 0; hand.R 24 0 0;'),
                    (30, ''), (38, 'chest -6 0 6; head -10 0 9;'), (46, '')])
FALL = (False, 0, [(0, ''), (8, 'spine -14 0 6; chest -16 0 10; head -24 0 0; armU.L -30 -46 0; armU.R -10 44 0; armL.R -20 0 0; hand.R 40 0 0;'),
                   (20, KNEEL + 'thigh.R -6 8 -8; spine 10 0 0; chest 6 0 0; head 14 0 0; armU.L 8 -12 0; armL.L -10 0 0; armU.R 6 12 0; armL.R -8 0 0; hand.R 8 0 0;'),
                   (32, KNEEL + 'thigh.R -6 8 -8; spine 16 0 0; chest 14 0 0; head 34 0 0; armU.L 4 -10 0; armL.L -8 0 0; armU.R 4 10 0; armL.R -8 0 0; hand.R -4 0 0;'),
                   (46, KNEEL + 'thigh.R -6 8 -8; spine 40 0 0; chest 34 0 0; head 40 0 0; armU.L -40 -10 0; armL.L -12 0 0; armU.R -40 10 0; armL.R -12 0 0; hand.R -16 0 0;')])
ROAR = (False, 14, [(0, ''), (10, CROUCH + 'spine 24 0 0; chest 26 0 0; head 20 0 0; armU.L -46 10 0; armL.L -88 0 0; armU.R -46 -10 0; armL.R -88 0 0; hand.R 30 0 0;'),
                    (15, WIDE + 'spine -12 0 0; chest -20 0 0; head -30 0 0; armU.L 4 -74 0; armL.L -44 0 0; armU.R 4 74 0; armL.R -44 0 0; hand.R 20 0 0;'),
                    (32, WIDE + 'spine -14 0 0; chest -22 0 0; head -34 0 0; armU.L 8 -80 0; armL.L -40 0 0; armU.R 8 80 0; armL.R -40 0 0; hand.R 20 0 0;'), (42, '')])

SETS = {}


def moves(name, stance, **clips):
    SETS[name] = (stance, clips)


# ---------------------------------------------------------------- great weapon in the right hand, left hand helps on the big blows
moves('heavy', READY,
      idle=(True, 0, [(0, ''), (30, 'spine 7 0 5; chest 9 0 7; head -7 0 8; armU.L -11 -19 0; armU.R 7 19 0; hand.R 66 0 0;'), (60, '')]),
      walk=walk(8, 'armU.L 24 -12 0; armL.L -24 0 0; armU.R -18 14 0; armL.R -30 0 0; hand.R 66 0 0;', 'armU.L -24 -12 0; armL.L -34 0 0; armU.R 16 16 0; armL.R -26 0 0; hand.R 60 0 0;', 30),
      rush=walk(24, 'armU.L -40 -14 0; armL.L -80 0 0; armU.R 42 26 0; armL.R -26 0 0; hand.R 44 0 0;', 'armU.L 24 -14 0; armL.L -70 0 0; armU.R 50 26 0; armL.R -22 0 0; hand.R 40 0 0;', 12, 1.55, 16),
      slam=(False, 24, [(0, ''), (9, WIDE + 'spine -10 0 0; chest -16 0 -6; head 4 0 4; armU.L -156 -2 10; armL.L -34 0 0; armU.R -164 6 -6; armL.R -34 0 0; hand.R -8 0 0;'),
                        (18, WIDE + 'spine -16 0 0; chest -22 0 -8; head 8 0 4; armU.L -164 -2 12; armL.L -44 0 0; armU.R -172 6 -8; armL.R -46 0 0; hand.R -16 0 0;'),
                        (24, LUNGE + 'spine 28 0 0; chest 30 0 4; head -24 0 0; armU.L -70 6 14; armL.L -10 0 0; armU.R -72 -2 -8; armL.R -6 0 0; hand.R 14 0 0;'),
                        (30, LUNGE + 'spine 30 0 0; chest 32 0 4; head -20 0 0; armU.L -66 6 14; armL.L -14 0 0; armU.R -68 -2 -8; armL.R -10 0 0; hand.R 16 0 0;'), (42, '')]),
      cast=(False, 24, [(0, ''), (10, 'spine -8 0 -8; chest -12 0 -16; head -6 0 18; armU.L -152 -24 0; armL.L -24 0 0; armU.R 18 24 0;'),
                        (19, 'spine -10 0 -10; chest -14 0 -20; head -8 0 20; armU.L -166 -20 0; armL.L -14 0 0; armU.R 22 26 0;'),
                        (24, LUNGE + 'spine 14 0 8; chest 18 0 22; head -8 0 -16; armU.L -76 -4 0; armL.L -6 0 0; armU.R 26 30 0;'), (30, LUNGE + 'spine 14 0 8; chest 18 0 20; head -8 0 -16; armU.L -72 -4 0; armL.L -10 0 0; armU.R 26 30 0;'), (40, '')]),
      line=(False, 24, [(0, ''), (10, 'pelvis 0 0 -46; spine 0 0 -20; chest -4 0 -34; head 0 0 74; armU.L -70 10 40; armL.L -40 0 0; armU.R -60 78 0; armL.R -40 0 0; hand.R 10 0 -40;'),
                        (19, 'pelvis 0 0 -54; spine 0 0 -24; chest -6 0 -40; head 0 0 86; armU.L -72 10 44; armL.L -46 0 0; armU.R -58 86 0; armL.R -46 0 0; hand.R 6 0 -46;'),
                        (24, LUNGE + 'pelvis 0 0 10; spine 14 0 14; chest 14 0 26; head -14 0 -30; armU.L 30 -30 0; armL.L -40 0 0; armU.R -84 -6 -10; armL.R -4 0 0; hand.R 10 0 0;'),
                        (30, LUNGE + 'pelvis 0 0 24; spine 14 0 22; chest 14 0 36; head -14 0 -56; armU.L 34 -34 0; armL.L -40 0 0; armU.R -70 -40 -10; armL.R -20 0 0; hand.R 10 0 20;'), (42, '')]),
      nova=(False, 36, [(0, ''), (14, CROUCH + 'pelvis 0 0 -60; spine 10 0 -20; chest 10 0 -30; head 0 0 60; armU.L -60 0 30; armL.L -60 0 0; armU.R -40 80 0; armL.R -30 0 0; hand.R 20 0 -30;'),
                        (28, CROUCH + 'pelvis 0 0 -74; spine 14 0 -24; chest 14 0 -34; head 0 0 70; armU.L -60 0 34; armL.L -70 0 0; armU.R -36 86 0; armL.R -34 0 0; hand.R 20 0 -36;'),
                        (31, WIDE + 'pelvis 0 0 40; spine 6 0 10; chest 6 0 20; head 0 0 0; armU.L 0 -80 0; armL.L -10 0 0; armU.R -80 60 0; armL.R -6 0 0; hand.R 6 0 0;'),
                        (33, WIDE + 'pelvis 0 0 150; spine 6 0 10; chest 6 0 20; head 0 0 0; armU.L 0 -80 0; armL.L -10 0 0; armU.R -80 60 0; armL.R -6 0 0; hand.R 6 0 0;'),
                        (36, WIDE + 'pelvis 0 0 270; spine 8 0 14; chest 10 0 24; head 0 0 0; armU.L 0 -80 0; armL.L -10 0 0; armU.R -80 40 0; armL.R -6 0 0; hand.R 10 0 0;'),
                        (40, LUNGE + 'pelvis 0 0 342; spine 14 0 10; chest 16 0 16; head -10 0 -10; armU.L 20 -40 0; armL.L -30 0 0; armU.R -60 20 0; armL.R -10 0 0; hand.R 30 0 0;'), (50, '')]),
      shoot=(False, 10, [(0, ''), (6, 'spine -4 0 -16; chest -6 0 -34; head 0 0 44; armU.R -110 60 0; armL.R -50 0 0; hand.R -20 0 0; armU.L -70 0 10;'),
                         (10, LUNGE + 'spine 14 0 12; chest 14 0 34; head -10 0 -34; armU.R -86 -4 0; armL.R -4 0 0; hand.R 4 0 0; armU.L 24 -30 0;'), (15, LUNGE + 'spine 14 0 12; chest 14 0 32; head -10 0 -34; armU.R -80 -6 0; armL.R -8 0 0; hand.R 10 0 0; armU.L 24 -30 0;'), (24, '')]),
      blink=(False, 8, [(0, ''), (7, CROUCH + 'spine 30 0 0; chest 24 0 0; head -10 0 0; armU.L -60 20 0; armL.L -80 0 0; armU.R 40 20 0;'), (10, CROUCH + 'spine 20 0 0; chest 14 0 0; armU.L -30 -20 0; armU.R 30 30 0;'), (18, '')]),
      rise=RISE, roar=ROAR, fall=FALL)

# ---------------------------------------------------------------- brute: knuckles near the ground
BRUTE = ('pelvis 14 0 0; spine 8 0 0; chest 6 0 0; head -22 0 0; thigh.L -34 -10 8; shin.L 40 0 0; foot.L -14 0 8; thigh.R -22 10 -8; shin.R 36 0 0; foot.R -22 0 -8;'
         'armU.L -26 -12 0; armL.L -18 0 0; hand.L 0 0 0; armU.R -22 12 0; armL.R -18 0 0; hand.R 0 0 0;')
_up = WIDE + 'pelvis -4 0 0; spine -14 0 0; chest -24 0 0; head -6 0 0; '
moves('brute', BRUTE,
      idle=(True, 0, [(0, ''), (32, 'spine 11 0 0; chest 10 0 0; head -26 0 0; armU.L -30 -15 0; armU.R -26 15 0;'), (64, '')]),
      walk=(True, 0, [(0, 'pelvis 16 0 -10; chest 6 0 12; thigh.L -52 -6 4; shin.L 30 0 0; thigh.R 6 6 -4; shin.R 34 0 0; armU.L 10 -10 0; armU.R -56 10 0;'),
                      (9, 'pelvis 14 0 0; thigh.L -24 -6 4; shin.L 24 0 0; thigh.R -32 6 -4; shin.R 70 0 0;'),
                      (18, 'pelvis 16 0 10; chest 6 0 -12; thigh.R -52 6 -4; shin.R 30 0 0; thigh.L 6 -6 4; shin.L 34 0 0; armU.R 10 10 0; armU.L -56 -10 0;'),
                      (27, 'pelvis 14 0 0; thigh.R -24 6 -4; shin.R 24 0 0; thigh.L -32 -6 4; shin.L 70 0 0;'),
                      (36, 'pelvis 16 0 -10; chest 6 0 12; thigh.L -52 -6 4; shin.L 30 0 0; thigh.R 6 6 -4; shin.R 34 0 0; armU.L 10 -10 0; armU.R -56 10 0;')]),
      rush=(True, 0, [(0, 'pelvis 34 0 0; chest 8 0 0; head -44 0 0; thigh.L -80 -6 4; shin.L 60 0 0; thigh.R 10 6 -4; shin.R 60 0 0; armU.* -86 -14 0; armL.* -20 0 0;'),
                      (6, 'pelvis 26 0 0; chest 12 0 0; head -40 0 0; thigh.L 14 -6 4; shin.L 50 0 0; thigh.R -70 6 -4; shin.R 70 0 0; armU.* 10 -14 0; armL.* -14 0 0;'),
                      (12, 'pelvis 34 0 0; chest 8 0 0; head -44 0 0; thigh.L -80 -6 4; shin.L 60 0 0; thigh.R 10 6 -4; shin.R 60 0 0; armU.* -86 -14 0; armL.* -20 0 0;')]),
      slam=(False, 24, [(0, ''), (11, _up + 'armU.* -168 -6 0; armL.* -26 0 0;'), (19, _up + 'pelvis -8 0 0; armU.* -178 -4 0; armL.* -44 0 0;'),
                        (24, CROUCH + 'pelvis 36 0 0; spine 20 0 0; chest 20 0 0; head -50 0 0; armU.* -78 6 0; armL.* -6 0 0;'), (31, CROUCH + 'pelvis 36 0 0; spine 22 0 0; chest 20 0 0; head -46 0 0; armU.* -74 6 0; armL.* -10 0 0;'), (44, '')]),
      cast=(False, 24, [(0, ''), (11, _up + 'chest -16 0 -30; head 0 0 24; armU.R -150 30 0; armL.R -40 0 0; armU.L -30 -20 0;'), (19, _up + 'chest -18 0 -36; head 0 0 30; armU.R -166 34 0; armL.R -56 0 0; armU.L -30 -24 0;'),
                        (24, LUNGE + 'pelvis 24 0 0; chest 16 0 30; head -36 0 -20; armU.R -84 -4 0; armL.R -6 0 0; armU.L 10 -30 0;'), (30, LUNGE + 'pelvis 24 0 0; chest 16 0 30; head -36 0 -20; armU.R -78 -4 0; armL.R -10 0 0; armU.L 10 -30 0;'), (42, '')]),
      line=(False, 24, [(0, ''), (11, 'pelvis 4 0 -30; chest -4 0 -40; head 0 0 60; armU.R 30 70 0; armL.R -40 0 0; armU.L -70 0 20;'), (19, 'pelvis 2 0 -38; chest -6 0 -46; head 0 0 74; armU.R 36 80 0; armL.R -50 0 0; armU.L -76 0 24;'),
                        (24, LUNGE + 'pelvis 26 0 14; chest 14 0 40; head -30 0 -44; armU.R -92 -10 0; armL.R -4 0 0; armU.L 20 -40 0;'), (31, LUNGE + 'pelvis 26 0 18; chest 14 0 44; head -30 0 -50; armU.R -74 -34 0; armL.R -20 0 0; armU.L 20 -40 0;'), (44, '')]),
      nova=(False, 36, [(0, ''), (14, CROUCH + 'pelvis 26 0 0; spine 20 0 0; chest 26 0 0; head 0 0 0; armU.* -50 26 0; armL.* -80 0 0;'), (31, CROUCH + 'pelvis 30 0 0; spine 24 0 0; chest 30 0 0; head 6 0 0; armU.* -46 32 0; armL.* -90 0 0;'),
                        (36, _up + 'chest -30 0 0; head -30 0 0; armU.* -20 -92 0; armL.* -10 0 0;'), (44, _up + 'chest -28 0 0; head -30 0 0; armU.* -16 -86 0; armL.* -16 0 0;'), (56, '')]),
      shoot=(False, 10, [(0, ''), (6, 'chest -6 0 -30; armU.R -110 50 0; armL.R -70 0 0;'), (10, LUNGE + 'pelvis 24 0 0; chest 14 0 34; head -30 0 -20; armU.R -90 -4 0; armL.R -4 0 0;'), (24, '')]),
      blink=(False, 8, [(0, ''), (8, CROUCH + 'pelvis 36 0 0; armU.* 30 -20 0;'), (18, '')]),
      roar=(False, 14, [(0, ''), (10, CROUCH + 'pelvis 30 0 0; spine 20 0 0; chest 24 0 0; armU.* -50 24 0; armL.* -70 0 0;'), (15, _up + 'chest -30 0 0; head -40 0 0; armU.* -10 -80 0; armL.* -50 0 0;'),
                        (21, _up + 'head -44 0 0; armU.L -60 10 0; armL.L -90 0 0; armU.R -10 84 0; armL.R -50 0 0;'), (26, _up + 'head -44 0 0; armU.R -60 -10 0; armL.R -90 0 0; armU.L -10 -84 0; armL.L -50 0 0;'),
                        (31, _up + 'head -44 0 0; armU.L -60 10 0; armL.L -90 0 0; armU.R -10 84 0; armL.R -50 0 0;'), (44, '')]),
      rise=(False, 26, [(0, CROUCH + 'pelvis 50 0 0; spine 26 0 0; chest 26 0 0; head 30 0 0; armU.* -90 0 0; armL.* -10 0 0;'), (14, CROUCH + 'pelvis 46 0 0; spine 24 0 0; chest 22 0 0; head 0 0 0; armU.* -88 0 0; armL.* -10 0 0;'), (30, _up + 'armU.* -10 -50 0; armL.* -40 0 0; head -30 0 0;'), (46, '')]),
      fall=(False, 0, [(0, ''), (10, _up + 'chest -26 0 14; head -30 0 0; armU.L -50 -50 0; armU.R -10 60 0;'), (24, KNEEL + 'pelvis 20 0 0; chest 10 0 0; head 10 0 0; armU.* -50 -8 0;'), (46, KNEEL + 'pelvis 60 0 0; spine 24 0 0; chest 26 0 0; head 30 0 0; armU.* -96 -20 0; armL.* -10 0 0;')]))

# ---------------------------------------------------------------- staff users: the staff stands upright, the free hand weaves
CAST = ('pelvis 0 0 -8; spine 2 0 2; chest 2 0 4; head -2 0 4; thigh.L -8 -4 4; shin.L 10 0 0; foot.L -2 0 4; thigh.R 6 4 -6; shin.R 8 0 0; foot.R -4 0 -6;'
        'armU.L -28 -16 0; armL.L -62 0 0; hand.L -10 0 0; armU.R -22 16 0; armL.R -58 0 0; hand.R -10 0 0;')
moves('caster', CAST,
      idle=(True, 0, [(0, ''), (34, 'spine 0 0 4; chest 0 0 7; head -5 0 2; armU.L -34 -24 0; armL.L -72 0 0; hand.L -26 0 0; armU.R -25 18 0; pelvis@ 0 0 .035;'), (68, '')]),
      walk=walk(4, 'armU.L 0 -14 0; armL.L -50 0 0;', 'armU.L -30 -14 0; armL.L -60 0 0;', 32, .62, 6),
      rush=walk(20, 'armU.L 20 -40 0; armL.L -20 0 0; armU.R 10 30 0; armL.R -40 0 0;', 'armU.L 24 -44 0; armL.L -20 0 0; armU.R 14 30 0; armL.R -40 0 0;', 14, 1.1, 8),
      slam=(False, 24, [(0, ''), (10, 'spine -8 0 0; chest -12 0 0; head -14 0 0; armU.L -150 -26 0; armL.L -20 0 0; armU.R -138 12 0; armL.R -22 0 0; hand.R 60 0 0; pelvis@ 0 0 .10;'),
                        (19, 'spine -10 0 0; chest -14 0 0; head -18 0 0; armU.L -160 -30 0; armL.L -16 0 0; armU.R -150 12 0; armL.R -18 0 0; hand.R 62 0 0; pelvis@ 0 0 .16;'),
                        (24, KNEEL + 'spine 16 0 0; chest 16 0 0; head -10 0 0; armU.L -44 -50 0; armL.L -10 0 0; armU.R -48 6 0; armL.R -36 0 0; hand.R -34 0 0;'), (31, KNEEL + 'spine 16 0 0; chest 16 0 0; head -8 0 0; armU.L -40 -50 0; armL.L -14 0 0; armU.R -48 6 0; armL.R -36 0 0; hand.R -34 0 0;'), (44, '')]),
      cast=(False, 24, [(0, ''), (10, 'spine -6 0 -6; chest -8 0 -12; head -10 0 14; armU.R -128 16 0; armL.R -24 0 0; hand.R 52 0 0; armU.L -60 -50 0; armL.L -50 0 0;'),
                        (19, 'spine -8 0 -8; chest -10 0 -14; head -14 0 16; armU.R -142 16 0; armL.R -18 0 0; hand.R 56 0 0; armU.L -70 -60 0; armL.L -40 0 0; pelvis@ 0 0 .06;'),
                        (24, 'spine 8 0 6; chest 10 0 16; head -4 0 -12; armU.R -84 8 0; armL.R -10 0 0; hand.R 26 0 0; armU.L -96 -16 0; armL.L -8 0 0; hand.L -40 0 0;'), (31, 'spine 8 0 6; chest 10 0 16; head -4 0 -12; armU.R -80 8 0; armL.R -14 0 0; hand.R 26 0 0; armU.L -90 -16 0; armL.L -12 0 0; hand.L -40 0 0;'), (42, '')]),
      line=(False, 24, [(0, ''), (10, 'pelvis 0 0 -34; chest -4 0 -30; head 0 0 54; armU.L -30 -80 0; armL.L -40 0 0; armU.R -40 60 0; armL.R -50 0 0; hand.R 10 0 0;'), (19, 'pelvis 0 0 -40; chest -6 0 -34; head 0 0 62; armU.L -30 -88 0; armL.L -50 0 0; armU.R -36 66 0; armL.R -56 0 0; hand.R 6 0 0;'),
                        (24, LUNGE + 'spine 12 0 10; chest 12 0 24; head -10 0 -24; armU.R -90 -2 0; armL.R -2 0 0; hand.R 10 0 0; armU.L 20 -40 0; armL.L -20 0 0;'), (31, LUNGE + 'spine 12 0 10; chest 12 0 24; head -10 0 -24; armU.R -86 -2 0; armL.R -6 0 0; hand.R 10 0 0; armU.L 20 -40 0; armL.L -20 0 0;'), (42, '')]),
      nova=(False, 36, [(0, ''), (14, 'spine 12 0 0; chest 16 0 0; head 16 0 0; armU.L -56 30 0; armL.L -96 0 0; armU.R -50 -16 0; armL.R -70 0 0; hand.R 0 0 0; pelvis@ 0 0 .05;'), (31, 'spine 16 0 0; chest 20 0 0; head 22 0 0; armU.L -56 36 0; armL.L -106 0 0; armU.R -50 -20 0; armL.R -76 0 0; pelvis@ 0 0 .22;'),
                        (36, 'spine -12 0 0; chest -20 0 0; head -26 0 0; armU.L -60 -96 0; armL.L -8 0 0; armU.R -60 92 0; armL.R -8 0 0; hand.R 20 0 0; pelvis@ 0 0 .26;'), (44, 'spine -10 0 0; chest -18 0 0; head -24 0 0; armU.L -56 -90 0; armL.L -12 0 0; armU.R -56 86 0; armL.R -12 0 0; hand.R 20 0 0; pelvis@ 0 0 .14;'), (56, '')]),
      shoot=(False, 10, [(0, ''), (6, 'spine -4 0 10; chest -6 0 28; head 0 0 -34; armU.L -40 -50 0; armL.L -96 0 0; hand.L -30 0 0;'), (10, 'spine 6 0 -10; chest 8 0 -26; head -4 0 32; armU.L -94 -4 0; armL.L -4 0 0; hand.L -60 0 0;'), (16, 'spine 6 0 -10; chest 8 0 -24; head -4 0 30; armU.L -88 -4 0; armL.L -8 0 0; hand.L -60 0 0;'), (26, '')]),
      blink=(False, 8, [(0, ''), (7, 'spine 20 0 0; chest 20 0 0; head 20 0 0; armU.L -60 40 0; armL.L -90 0 0; armU.R -40 -10 0;'), (11, 'chest -10 0 0; armU.L -40 -70 0; armU.R -40 60 0;'), (20, '')]),
      roar=(False, 14, [(0, ''), (10, 'spine 16 0 0; chest 20 0 0; head 20 0 0; armU.L -50 34 0; armL.L -100 0 0; armU.R -40 -10 0;'), (15, 'spine -14 0 0; chest -20 0 0; head -30 0 0; armU.L -70 -80 0; armL.L -20 0 0; armU.R -120 40 0; armL.R -16 0 0; hand.R 40 0 0; pelvis@ 0 0 .25;'),
                        (34, 'spine -14 0 0; chest -22 0 0; head -34 0 0; armU.L -76 -88 0; armL.L -16 0 0; armU.R -126 44 0; armL.R -12 0 0; hand.R 40 0 0; pelvis@ 0 0 .32;'), (48, '')]),
      rise=(False, 26, [(0, 'spine 24 0 0; chest 26 0 0; head 34 0 0; armU.L -50 34 0; armL.L -110 0 0; armU.R -46 -14 0; armL.R -70 0 0; pelvis@ 0 0 .8;'), (20, 'spine 20 0 0; chest 22 0 0; head 30 0 0; armU.L -50 34 0; armL.L -110 0 0; armU.R -46 -14 0; armL.R -70 0 0; pelvis@ 0 0 .3;'), (28, 'spine -8 0 0; chest -12 0 0; head -16 0 0; armU.L -40 -70 0; armL.L -20 0 0; armU.R -30 40 0; pelvis@ 0 0 .12;'), (46, '')]),
      fall=FALL)

# ---------------------------------------------------------------- scythe: wide sweeps
SCY = READY + 'armU.R -30 26 0; armL.R -52 0 0; hand.R -26 0 0; armU.L -20 -14 0; armL.L -48 0 0;'
_h = SETS['heavy'][1]
moves('scythe', SCY,
      idle=(True, 0, [(0, ''), (36, 'spine 8 0 5; chest 10 0 8; head -8 0 6; armU.L -26 -24 0; armL.L -60 0 0; hand.L -20 0 0; armU.R -33 28 0;'), (72, '')]),
      walk=walk(8, 'armU.L 14 -14 0;', 'armU.L -30 -14 0;', 32, .8, 8), rush=_h['rush'], slam=_h['slam'], line=_h['line'], nova=_h['nova'], blink=_h['blink'],
      cast=(False, 24, [(0, ''), (10, 'spine -8 0 0; chest -12 0 -10; head -10 0 10; armU.L -120 -40 0; armL.L -40 0 0; hand.L -40 0 0; armU.R -20 40 0;'), (19, 'spine -10 0 0; chest -14 0 -12; head -14 0 12; armU.L -138 -44 0; armL.L -30 0 0; hand.L -50 0 0; armU.R -18 44 0; pelvis@ 0 0 .06;'),
                        (24, 'spine 14 0 6; chest 16 0 14; head 0 0 -10; armU.L -70 10 0; armL.L -60 0 0; hand.L 30 0 0;'), (31, 'spine 14 0 6; chest 16 0 14; head 0 0 -10; armU.L -66 10 0; armL.L -64 0 0; hand.L 30 0 0;'), (42, '')]),
      shoot=SETS['caster'][1]['shoot'], roar=ROAR, rise=RISE, fall=FALL)

# ---------------------------------------------------------------- bow in the left hand
BOW = 'pelvis 0 0 -34; spine 2 0 -4; chest 2 0 -6; head -2 0 40; thigh.L -18 -10 14; shin.L 18 0 0; foot.L -2 0 10; thigh.R 6 12 -10; shin.R 14 0 0; foot.R -6 0 -10; armU.L -30 -22 0; armL.L -28 0 0; hand.L 46 0 0; armU.R -6 18 0; armL.R -50 0 0; hand.R 30 0 0;'
_draw = 'pelvis 0 0 -62; spine 0 0 -10; chest 0 0 -14; head 0 0 84; '
moves('archer', BOW,
      idle=(True, 0, [(0, ''), (30, 'spine 4 0 -4; chest 5 0 -7; head -5 0 42; armU.L -34 -25 0; armU.R -9 20 0;'), (60, '')]),
      walk=walk(10, 'armU.L 6 -18 0; armL.L -30 0 0; hand.L 30 0 0; armU.R -30 14 0;', 'armU.L -30 -18 0; armL.L -30 0 0; hand.L 50 0 0; armU.R 10 14 0;', 24, .95, 10),
      rush=walk(26, 'armU.L 20 -24 0; armL.L -30 0 0; armU.R -40 14 0; armL.R -70 0 0;', 'armU.L 10 -24 0; armL.L -30 0 0; armU.R 30 14 0; armL.R -70 0 0;', 12, 1.4, 12),
      slam=(False, 24, [(0, ''), (10, _draw + 'spine -14 0 -10; head -20 0 84; armU.L -126 -40 0; armL.L -4 0 0; hand.L 90 0 0; armU.R -110 40 0; armL.R -70 0 0;'), (20, _draw + 'spine -18 0 -10; head -26 0 84; armU.L -134 -44 0; armL.L -2 0 0; hand.L 90 0 0; armU.R -110 74 0; armL.R -96 0 0;'),
                        (24, CROUCH + 'spine 12 0 0; chest 10 0 0; armU.L -60 -40 0; armL.L -10 0 0; hand.L 60 0 0; armU.R -30 60 0; armL.R -30 0 0;'), (31, CROUCH + 'spine 12 0 0; chest 10 0 0; armU.L -56 -40 0; armL.L -14 0 0; hand.L 60 0 0; armU.R -30 60 0; armL.R -30 0 0;'), (42, '')]),
      cast=(False, 24, [(0, ''), (8, _draw + 'spine -16 0 -10; head -20 0 84; armU.L -130 -44 0; armL.L -4 0 0; hand.L 90 0 0; armU.R -120 50 0; armL.R -60 0 0;'), (14, _draw + 'spine -18 0 -10; head -24 0 84; armU.L -136 -46 0; armL.L -2 0 0; hand.L 90 0 0; armU.R -116 80 0; armL.R -100 0 0;'),
                        (16, _draw + 'spine -18 0 -10; head -24 0 84; armU.L -136 -46 0; armL.L -2 0 0; hand.L 90 0 0; armU.R -100 110 0; armL.R -60 0 0;'), (26, _draw + 'head -14 0 80; armU.L -100 -40 0; armL.L -10 0 0; hand.L 80 0 0; armU.R -60 60 0; armL.R -60 0 0;'), (38, '')]),
      line=(False, 20, [(0, ''), (8, _draw + 'armU.L -86 -62 0; armL.L -4 0 0; hand.L 90 0 0; armU.R -86 -10 -40; armL.R -40 0 0;'), (18, _draw + 'spine -2 0 -14; armU.L -88 -64 0; armL.L -2 0 0; hand.L 90 0 0; armU.R -86 70 0; armL.R -100 0 0;'),
                        (20, _draw + 'spine -4 0 -14; armU.L -90 -64 0; armL.L -2 0 0; hand.L 90 0 0; armU.R -70 100 0; armL.R -50 0 0;'), (28, _draw + 'spine -4 0 -14; armU.L -86 -62 0; armL.L -4 0 0; hand.L 90 0 0; armU.R -60 96 0; armL.R -40 0 0;'), (40, '')]),
      nova=SETS['caster'][1]['nova'], shoot=(False, 10, [(0, ''), (4, _draw + 'armU.L -86 -62 0; armL.L -4 0 0; hand.L 90 0 0; armU.R -86 20 -20; armL.R -60 0 0;'), (9, _draw + 'armU.L -88 -64 0; armL.L -2 0 0; hand.L 90 0 0; armU.R -86 70 0; armL.R -100 0 0;'), (11, _draw + 'armU.L -90 -64 0; armL.L -2 0 0; hand.L 90 0 0; armU.R -70 100 0; armL.R -50 0 0;'), (24, '')]),
      blink=_h['blink'], roar=ROAR, rise=RISE, fall=FALL)

# ---------------------------------------------------------------- two axes
DUAL = READY + 'spine 10 0 4; chest 10 0 6; head -16 0 8; armU.L -30 -26 0; armL.L -62 0 0; hand.L 30 0 0; armU.R -16 26 0; armL.R -58 0 0; hand.R 30 0 0;'
moves('dual', DUAL,
      idle=(True, 0, [(0, ''), (20, 'spine 13 0 2; chest 14 0 3; head -20 0 10; armU.L -36 -32 0; armU.R -22 32 0; hand.L 20 0 0; hand.R 20 0 0;'), (40, '')]),
      walk=walk(14, 'armU.L 10 -22 0; armL.L -60 0 0; armU.R -40 22 0; armL.R -60 0 0;', 'armU.L -40 -22 0; armL.L -60 0 0; armU.R 10 22 0; armL.R -60 0 0;', 22, 1.1, 12),
      rush=walk(30, 'armU.L 50 -30 0; armL.L -20 0 0; armU.R 40 30 0; armL.R -20 0 0;', 'armU.L 40 -30 0; armL.L -20 0 0; armU.R 50 30 0; armL.R -20 0 0;', 10, 1.6, 14),
      slam=(False, 24, [(0, ''), (9, CROUCH + 'spine 20 0 0; chest 14 0 0; head -20 0 0; armU.* 40 -30 0; armL.* -30 0 0;'), (17, 'spine -16 0 0; chest -24 0 0; head -4 0 0; thigh.* -40 -10 0; shin.* 80 0 0; armU.* -168 -14 0; armL.* -40 0 0; hand.* -10 0 0; pelvis@ 0 0 .62;'),
                        (24, KNEEL + 'spine 26 0 0; chest 30 0 0; head -30 0 0; armU.* -70 -6 0; armL.* -8 0 0; hand.* 8 0 0;'), (31, KNEEL + 'spine 26 0 0; chest 30 0 0; head -26 0 0; armU.* -66 -6 0; armL.* -12 0 0; hand.* 10 0 0;'), (42, '')]),
      cast=_h['cast'], line=(False, 24, [(0, ''), (10, 'pelvis 0 0 -50; chest 0 0 -40; head 0 0 80; armU.R -50 84 0; armL.R -40 0 0; armU.L -60 30 40; armL.L -60 0 0;'), (18, 'pelvis 0 0 -54; chest 0 0 -44; head 0 0 86; armU.R -48 90 0; armL.R -46 0 0; armU.L -60 34 44; armL.L -70 0 0;'),
                                         (22, LUNGE + 'pelvis 0 0 20; chest 12 0 40; head 0 0 -50; armU.R -80 -20 0; armL.R -10 0 0; armU.L -40 -80 0; armL.L -20 0 0;'), (27, LUNGE + 'pelvis 0 0 -20; chest 14 0 -30; head 0 0 44; armU.R -40 60 0; armL.R -30 0 0; armU.L -84 14 0; armL.L -8 0 0;'), (40, '')]),
      nova=_h['nova'], shoot=_h['shoot'], blink=_h['blink'], roar=ROAR, rise=RISE, fall=FALL)

# ---------------------------------------------------------------- katana: stillness, then one cut
KAT = 'pelvis 0 0 -40; spine 6 0 -4; chest 8 0 -6; head -6 0 46; thigh.L -34 -8 16; shin.L 38 0 0; foot.L -4 0 10; thigh.R 18 12 -14; shin.R 24 0 0; foot.R 4 0 -16; armU.L -34 10 20; armL.L -64 0 0; hand.L 0 0 0; armU.R 14 22 0; armL.R -40 0 0; hand.R 96 0 0;'
_cut = LUNGE + 'pelvis 0 0 24; spine 10 0 16; chest 8 0 30; head -8 0 -54; armU.R -70 76 0; armL.R -4 0 0; hand.R 20 0 0; armU.L 10 -40 0; armL.L -50 0 0;'
moves('katana', KAT,
      idle=(True, 0, [(0, ''), (40, 'spine 8 0 -4; chest 11 0 -7; head -9 0 47; armU.R 16 24 0; hand.R 99 0 0;'), (80, '')]),
      walk=walk(12, 'armU.L -30 10 20; armL.L -60 0 0; armU.R 14 20 0; armL.R -36 0 0; hand.R 90 0 0;', 'armU.L -34 10 20; armL.L -64 0 0; armU.R 18 22 0; armL.R -36 0 0; hand.R 92 0 0;', 20, .9, 6),
      rush=walk(32, 'armU.R 50 24 0; armL.R -10 0 0; hand.R 70 0 0; armU.L 40 -20 0;', 'armU.R 54 24 0; armL.R -10 0 0; hand.R 70 0 0; armU.L 44 -20 0;', 10, 1.6, 8),
      slam=(False, 24, [(0, ''), (10, 'spine -8 0 0; chest -14 0 0; armU.R -160 10 0; armL.R -50 0 0; hand.R 0 0 0; armU.L -150 0 14; armL.L -56 0 0;'), (21, 'spine -10 0 0; chest -18 0 0; armU.R -168 10 0; armL.R -60 0 0; hand.R -6 0 0; armU.L -158 0 16; armL.L -64 0 0;'),
                        (24, KNEEL + 'spine 22 0 0; chest 24 0 0; head -20 0 0; armU.R -66 -4 0; armL.R -6 0 0; hand.R 34 0 0; armU.L -64 8 14; armL.L -10 0 0;'), (32, KNEEL + 'spine 22 0 0; chest 24 0 0; head -18 0 0; armU.R -62 -4 0; armL.R -10 0 0; hand.R 34 0 0; armU.L -60 8 14; armL.L -14 0 0;'), (44, '')]),
      cast=(False, 24, [(0, ''), (10, 'armU.R -150 16 0; armL.R -10 0 0; hand.R -70 0 0; armU.L -60 10 10; armL.L -110 0 0; head -14 0 40;'), (20, 'armU.R -160 16 0; armL.R -6 0 0; hand.R -76 0 0; armU.L -60 10 10; armL.L -116 0 0; head -18 0 40; pelvis@ 0 0 .05;'), (24, _cut), (32, _cut + 'chest 8 0 34;'), (44, '')]),
      line=(False, 24, [(0, ''), (8, CROUCH + 'pelvis 0 0 -60; spine 18 0 -10; chest 14 0 -20; head -16 0 84; armU.R -40 -30 40; armL.R -70 0 0; hand.R 60 0 60; armU.L -20 0 20; armL.L -80 0 0;'), (21, CROUCH + 'pelvis 0 0 -66; spine 20 0 -12; chest 16 0 -24; head -18 0 94; armU.R -40 -36 44; armL.R -76 0 0; hand.R 60 0 64; armU.L -20 0 20; armL.L -84 0 0;'), (24, _cut), (34, _cut + 'chest 10 0 36; armU.R -66 84 0;'), (46, '')]),
      nova=_h['nova'], shoot=(False, 10, [(0, ''), (6, CROUCH + 'pelvis 0 0 -60; chest 14 0 -20; head -10 0 78; armU.R -40 -30 40; armL.R -70 0 0; hand.R 60 0 60;'), (10, _cut), (16, _cut), (28, '')]),
      blink=(False, 8, [(0, ''), (6, CROUCH + 'spine 26 0 0; chest 20 0 0; armU.R 30 20 0; hand.R 80 0 0;'), (12, _cut), (22, '')]), roar=ROAR, rise=RISE, fall=FALL)

# ---------------------------------------------------------------- the stag
STAG = 'neck 0 0 0; head 0 0 0; tail 0 0 0;'


def trot(n, k, lean=0):
    def key(t):
        import math
        out = [f'pelvis {lean + 2 * math.sin(t * 2)} 0 0; neck {-lean * .6 + 5 * math.sin(t * 2 + 1)} 0 0; head {4 * math.sin(t * 2 + 2)} 0 0; tail {10 * math.sin(t * 2)} 0 {8 * math.sin(t)}; pelvis@ 0 0 {.03 * k * math.sin(t * 2)};']
        for f, m, h, p in (('legF.L', 'legF2.L', 'hoofF.L', 0), ('legF.R', 'legF2.R', 'hoofF.R', math.pi), ('legB.L', 'legB2.L', 'hoofB.L', math.pi * 1.1), ('legB.R', 'legB2.R', 'hoofB.R', .1)):
            a = math.sin(t + p)
            lift = max(0, math.cos(t + p))
            out.append(f'{f} {-26 * k * a} 0 0; {m} {(52 if "F" in f else -14) * k * lift} 0 0; {h} {(26 if "F" in f else 34) * k * lift} 0 0;')
        return ''.join(out)
    import math
    return True, 0, [(round(n * i / 8), key(math.tau * i / 8)) for i in range(9)]


_rear = 'pelvis -34 0 0; pelvis@ 0 .12 .16; neck -8 0 0; head 26 0 0; legB.* 30 0 0; legB2.* 12 0 0; hoofB.* -8 0 0; legF.* -56 0 0; legF2.* 96 0 0; hoofF.* 50 0 0;'
_stomp = 'pelvis 9 0 0; neck 34 0 0; head 10 0 0; legF.* -26 -6 0; legF2.* 30 0 0; legB.* -6 0 0; pelvis@ 0 -.05 -.05;'
moves('stag', STAG,
      idle=(True, 0, [(0, ''), (24, 'neck 5 0 5; head -3 0 4; tail 6 0 10; pelvis 1 0 0;'), (48, 'neck 2 0 -4; head 2 0 -6; tail 0 0 -8;'), (80, '')]),
      walk=trot(28, .75), rush=trot(12, 1.5, 6),
      slam=(False, 24, [(0, ''), (10, _rear), (19, _rear + 'pelvis -40 0 0; legF.* -66 0 0;'), (24, _stomp), (31, _stomp), (44, '')]),
      cast=(False, 24, [(0, ''), (10, 'neck -20 0 0; head -26 0 0; legF.L -24 0 0; legF2.L 40 0 0;'), (20, 'neck -26 0 0; head -32 0 0; legF.L -34 0 0; legF2.L 56 0 0;'), (24, 'neck 26 0 0; head 20 0 0; legF.L 4 0 0;'), (31, 'neck 24 0 0; head 18 0 0;'), (42, '')]),
      line=(False, 24, [(0, ''), (10, 'neck -16 0 26; head 0 0 20;'), (20, 'neck -20 0 32; head 0 0 24;'), (24, 'neck 40 0 -20; head 16 0 -16; pelvis@ 0 -.10 0;'), (32, 'neck 36 0 -28; head 14 0 -20;'), (44, '')]),
      nova=(False, 36, [(0, ''), (14, 'neck 30 0 0; head 30 0 0; legF.* 6 0 0; pelvis 5 0 0;'), (30, 'neck 36 0 0; head 36 0 0; pelvis 7 0 0;'), (36, _rear + 'neck -24 0 0; head -20 0 0;'), (44, _rear), (52, _stomp), (62, '')]),
      shoot=(False, 10, [(0, ''), (5, 'neck -22 0 0; head -16 0 0;'), (10, 'neck 24 0 0; head 12 0 0;'), (16, 'neck 20 0 0; head 10 0 0;'), (26, '')]),
      blink=(False, 8, [(0, ''), (8, 'neck 20 0 0;'), (16, '')]),
      roar=(False, 14, [(0, ''), (10, 'neck 24 0 0; head 20 0 0;'), (16, _rear + 'neck -26 0 0; head -20 0 0;'), (32, _rear + 'neck -30 0 0; head -26 0 0; legF.L -76 0 0; legF.R -40 0 0;'), (39, _stomp), (50, '')]),
      rise=(False, 26, [(0, 'neck 50 0 0; head 36 0 0;'), (16, 'neck 50 0 0; head 36 0 0;'), (28, 'neck -14 0 0; head -16 0 0;'), (46, '')]),
      fall=(False, 0, [(0, ''), (10, 'neck -30 0 20; head -20 0 0; legF.* -20 0 0;'), (24, 'pelvis 10 0 0; pelvis@ 0 0 -.55; legF.* -70 -10 0; legF2.* 130 0 0; legB.* -60 -10 0; legB2.* 100 0 0; neck 20 0 0;'), (46, 'pelvis 10 12 0; pelvis@ 0 0 -.62; legF.* -76 -14 0; legF2.* 136 0 0; legB.* -66 -14 0; legB2.* 110 0 0; neck 64 0 20; head 30 0 0;')]))

# ---------------------------------------------------------------- the crystal heart: rings turn, shards swing out
def orbit(n, t0=0, t1=360, wide=0, more='', loop=True, impact=0, steps=6):
    return loop, impact, [(round(n * i / steps), 'ringA 0 0 %g; ringB 0 0 %g; ringC %g 0 0; core@ 0 0 %g; ' % (t0 + (t1 - t0) * i / steps, -(t1 - t0) * i / steps, (t1 - t0) * i / steps, .05 * (1 if i % 2 else -1) if loop and i % steps else 0) + more) for i in range(steps + 1)]


def flung(d, z=0, tilt=0):
    import math
    return ''.join(f'shard{i}@ {math.cos(math.tau * i / 6) * d:.3f} {math.sin(math.tau * i / 6) * d:.3f} {z}; shard{i} {-math.sin(math.tau * i / 6) * tilt:.1f} {math.cos(math.tau * i / 6) * tilt:.1f} 0; ' for i in range(6))


def spin(*keys):
    out = []
    for t, a, more in keys:
        out.append((t, f'ringA 0 0 {a}; ringB 0 0 {-a}; ringC {a} 0 0; ' + more))
    return out


_turn = [(k, 60 * k) for k in range(7)]
moves('prism', '', idle=orbit(120), walk=orbit(90, more='core 10 0 0;'), rush=orbit(24, more='core 26 0 0;' + flung(-.25, 0, 0)),
      slam=(False, 24, spin((0, 0, ''), (10, 60, 'core@ 0 0 .5;' + flung(-.35, .5)), (20, 150, 'core@ 0 0 .7;' + flung(-.40, .7)), (24, 180, 'core@ 0 0 -.45;' + flung(.55, -.55, 40)), (31, 210, 'core@ 0 0 -.40;' + flung(.50, -.50, 40)), (44, 360, ''))),
      cast=(False, 24, spin((0, 0, ''), (10, 90, flung(-.1, .8)), (20, 170, flung(0, 1.05)), (24, 200, flung(.2, -.6)), (31, 250, flung(.2, -.5)), (44, 360, ''))),
      line=(False, 24, spin((0, 0, ''), (12, 60, 'core -30 0 0; core@ 0 .4 .2;'), (20, 90, 'core -36 0 0; core@ 0 .5 .2;'), (24, 120, 'core 60 0 0; core@ 0 -.7 0;'), (31, 180, 'core 54 0 0; core@ 0 -.6 0;'), (44, 360, ''))),
      nova=(False, 36, spin((0, 0, ''), (12, 120, flung(-.45)), (24, 260, flung(-.55)), (33, 420, flung(-.60)), (36, 480, flung(1.5, 0, 80)), (44, 560, flung(1.3, 0, 80)), (58, 720, ''))),
      shoot=(False, 10, spin((0, 0, ''), (6, 60, flung(-.3)), (10, 110, flung(.35)), (24, 180, ''), (30, 180, ''))),
      blink=(False, 8, spin((0, 0, ''), (8, 90, flung(-.6)), (18, 180, ''))),
      roar=(False, 14, spin((0, 0, ''), (10, 140, flung(-.55)), (15, 240, 'core@ 0 0 .5;' + flung(.9, .4, 60)), (26, 420, 'core@ 0 0 .6;' + flung(1.1, .5, 60)), (36, 560, 'core@ 0 0 .5;' + flung(.8, .3, 60)), (48, 720, ''))),
      rise=(False, 26, spin((0, 0, 'core@ 0 0 -1.6;' + flung(-.8)), (14, 120, 'core@ 0 0 -1.2;' + flung(-.8)), (28, 420, 'core@ 0 0 .3;' + flung(.6)), (46, 720, ''))),
      fall=(False, 0, spin((0, 0, ''), (8, 60, 'core 0 14 0;' + flung(.3)), (20, 140, 'core 0 -20 0; core@ 0 0 -.5;' + flung(.6, -.6, 50)), (32, 180, 'core 30 -30 0; core@ 0 0 -1.05;' + flung(.9, -1.0, 90)), (46, 190, 'core 34 -34 0; core@ 0 0 -1.15;' + flung(1.0, -1.1, 95)))))

# ---------------------------------------------------------------- the eye: lids and eight arms
def arms8(fn):
    import math
    out = ''
    for i in range(8):
        a = math.tau * (i + .5) / 8
        for k in range(4):
            bend, swirl = fn(i, k)
            # bend > 0 lifts the arm outwards
            out += f'arm{i}_{k} {math.sin(a) * bend:.1f} {-math.cos(a) * bend:.1f} {swirl:.1f}; '
    return out


def sway(t, size=1.0, base=6):
    import math
    return arms8(lambda i, k: (base + size * 9 * math.sin(t + i * 1.7 - k * .8), size * 6 * math.sin(t + i * .9)))


import math as _m
_look = 'lidU 0 0 0; lidD 0 0 0; '
_shut = 'lidU 44 0 0; lidD -30 0 0; '
_bulge = 'lidU -26 0 0; lidD 20 0 0; '
moves('eye', '',
      idle=(True, 0, [(round(80 * i / 8), sway(_m.tau * i / 8) + f'body@ 0 0 {.07 * _m.sin(_m.tau * i / 8):.3f}; iris {4 * _m.sin(_m.tau * i / 4):.1f} 0 {9 * _m.sin(_m.tau * i / 8):.1f}; ' + (_shut if i == 5 else _look)) for i in range(9)]),
      walk=(True, 0, [(round(40 * i / 8), sway(_m.tau * i / 8, 1.4, 14) + f'body 9 0 0; body@ 0 0 {.09 * _m.sin(_m.tau * i / 8):.3f}; ' + _look) for i in range(9)]),
      rush=(True, 0, [(round(16 * i / 4), sway(_m.tau * i / 4, .8, 46) + 'body 24 0 0; ' + _bulge) for i in range(5)]),
      slam=(False, 24, [(0, sway(0)), (10, arms8(lambda i, k: (34, 0)) + 'body@ 0 0 .35;' + _look), (20, arms8(lambda i, k: (44, 0)) + 'body@ 0 0 .5;' + _bulge), (24, arms8(lambda i, k: (30 if k == 0 else -16, 0)) + 'body@ 0 0 -.45;' + _shut), (31, arms8(lambda i, k: (30 if k == 0 else -14, 0)) + 'body@ 0 0 -.40;' + _shut), (44, sway(0))]),
      cast=(False, 24, [(0, sway(0)), (10, sway(1, .5, 24) + 'body -16 0 0; iris -14 0 0;' + _bulge), (20, sway(1.5, .5, 30) + 'body -20 0 0; iris -20 0 0;' + _bulge), (24, sway(2, .5, 10) + 'body 12 0 0; iris 16 0 0;' + _bulge), (31, sway(2, .5, 10) + 'body 10 0 0; iris 14 0 0;' + _look), (42, sway(0))]),
      line=(False, 24, [(0, sway(0)), (12, sway(1, .4, -8) + _shut), (20, sway(1, .4, -12) + 'body@ 0 .25 0;' + _shut), (24, sway(1, .4, 30) + 'body@ 0 -.3 0;' + _bulge), (32, sway(1, .4, 26) + 'body@ 0 -.2 0;' + _bulge), (44, sway(0))]),
      nova=(False, 36, [(0, sway(0)), (14, arms8(lambda i, k: (-14, 14)) + _shut), (31, arms8(lambda i, k: (-20, 20)) + 'body@ 0 0 .2;' + _shut), (36, arms8(lambda i, k: (62 if k == 0 else 14, -10)) + _bulge), (44, arms8(lambda i, k: (56 if k == 0 else 12, -10)) + _bulge), (58, sway(0))]),
      shoot=(False, 10, [(0, sway(0)), (6, sway(1, .5, 0) + 'body@ 0 .15 0;' + _shut), (10, sway(1, .5, 18) + 'body@ 0 -.18 0;' + _bulge), (16, sway(1, .5, 14) + _look), (24, sway(0))]),
      blink=(False, 8, [(0, sway(0)), (8, sway(1, .3, -14) + _shut), (18, sway(0))]),
      roar=(False, 14, [(0, sway(0)), (10, arms8(lambda i, k: (-16, 16)) + _shut), (15, arms8(lambda i, k: (52 if k == 0 else 16, -8)) + 'body@ 0 0 .3; body 0 0 0;' + _bulge), (22, arms8(lambda i, k: (56 if k == 0 else 20, 8)) + 'body@ 0 0 .3; body 0 7 0;' + _bulge), (30, arms8(lambda i, k: (52 if k == 0 else 16, -8)) + 'body@ 0 0 .3; body 0 -7 0;' + _bulge), (46, sway(0))]),
      rise=(False, 26, [(0, arms8(lambda i, k: (-16, 20)) + 'body@ 0 0 -1.1;' + _shut), (18, arms8(lambda i, k: (-16, 20)) + 'body@ 0 0 -.3;' + _shut), (28, arms8(lambda i, k: (40 if k == 0 else 10, 0)) + 'body@ 0 0 .25;' + _bulge), (46, sway(0))]),
      fall=(False, 0, [(0, sway(0)), (8, sway(1, 2, 30) + 'body 0 20 0;' + _bulge), (22, sway(2, 1, 30) + 'body -10 -24 0; body@ 0 0 -.5;' + _look), (34, arms8(lambda i, k: (70 if k == 0 else 6, 0)) + 'body 24 -30 0; body@ 0 0 -1.15;' + _shut), (46, arms8(lambda i, k: (78 if k == 0 else 4, 0)) + 'body 26 -32 0; body@ 0 0 -1.2;' + _shut)]))

# ---------------------------------------------------------------- more blows; every clip lands on the tick given as its impact
_air = 'thigh.L -50 -8 0; shin.L 84 0 0; thigh.R -16 8 0; shin.R 70 0 0; foot.* 30 0 0; '
HUMAN = dict(
    sweep=(False, 20, [(0, ''), (9, 'pelvis 0 0 44; spine 0 0 18; chest -4 0 34; head 0 0 -72; armU.R -78 -46 0; armL.R -46 0 0; hand.R 20 0 50; armU.L 10 -40 0; armL.L -40 0 0;'),
                       (16, 'pelvis 0 0 50; spine 0 0 22; chest -6 0 40; head 0 0 -84; armU.R -78 -54 0; armL.R -52 0 0; hand.R 20 0 60; armU.L 14 -46 0; armL.L -44 0 0;'),
                       (20, WIDE + 'pelvis 0 0 -20; spine 12 0 -10; chest 12 0 -20; head -12 0 34; armU.R -82 34 0; armL.R -6 0 0; hand.R 10 0 0; armU.L -20 -50 0; armL.L -40 0 0;'),
                       (26, WIDE + 'pelvis 0 0 -36; spine 12 0 -16; chest 12 0 -30; head -12 0 60; armU.R -66 84 0; armL.R -14 0 0; hand.R 10 0 -20; armU.L -20 -50 0; armL.L -40 0 0;'), (40, '')]),
    thrust=(False, 20, [(0, ''), (9, CROUCH + 'pelvis 0 0 -50; spine 10 0 -12; chest 8 0 -20; head -14 0 74; armU.R 34 34 0; armL.R -96 0 0; hand.R 62 0 0; armU.L -74 0 10; armL.L -12 0 0;'),
                        (16, CROUCH + 'pelvis 0 0 -58; spine 12 0 -14; chest 10 0 -26; head -16 0 88; armU.R 44 36 0; armL.R -108 0 0; hand.R 64 0 0; armU.L -78 0 14; armL.L -8 0 0;'),
                        (20, LUNGE + 'pelvis 0 0 20; spine 18 0 12; chest 12 0 24; head -26 0 -46; armU.R -96 -8 0; armL.R -2 0 0; hand.R 68 0 0; armU.L 40 -34 0; armL.L -30 0 0;'),
                        (28, LUNGE + 'pelvis 0 0 22; spine 18 0 12; chest 12 0 24; head -26 0 -48; armU.R -92 -8 0; armL.R -6 0 0; hand.R 68 0 0; armU.L 40 -34 0; armL.L -30 0 0;'), (42, '')]),
    stomp=(False, 18, [(0, ''), (8, 'pelvis 0 0 0; spine -8 0 0; chest -8 0 0; thigh.R -88 6 0; shin.R 74 0 0; foot.R 16 0 0; thigh.L 0 -6 4; shin.L 4 0 0; armU.L -20 -60 0; armU.R 0 60 0;'),
                       (14, 'pelvis 0 0 0; spine -12 0 0; chest -12 0 0; thigh.R -104 6 0; shin.R 84 0 0; foot.R 18 0 0; thigh.L 2 -6 4; shin.L 4 0 0; armU.L -24 -70 0; armU.R 0 70 0;'),
                       (18, CROUCH + 'thigh.R -46 8 0; shin.R 40 0 0; foot.R 4 0 0; spine 26 0 0; chest 18 0 0; head -26 0 0; armU.L -30 -30 0; armU.R 10 30 0;'), (26, CROUCH + 'thigh.R -46 8 0; shin.R 40 0 0; foot.R 4 0 0; spine 24 0 0; chest 16 0 0; head -24 0 0; armU.L -30 -30 0; armU.R 10 30 0;'), (38, '')]),
    leap=(False, 30, [(0, ''), (9, CROUCH + 'spine 30 0 0; chest 20 0 0; head -30 0 0; armU.L 40 -20 0; armL.L -20 0 0; armU.R 46 24 0; armL.R -16 0 0; hand.R 40 0 0;'),
                      (15, _air + 'spine -10 0 0; chest -16 0 0; head -4 0 0; armU.L -140 -10 0; armL.L -40 0 0; armU.R -150 10 0; armL.R -40 0 0; hand.R 0 0 0;'),
                      (26, _air + 'spine -18 0 0; chest -26 0 0; head 4 0 0; armU.L -164 -4 0; armL.L -44 0 0; armU.R -172 6 0; armL.R -46 0 0; hand.R -10 0 0;'),
                      (30, KNEEL + 'spine 34 0 0; chest 32 0 0; head -40 0 0; armU.L -74 6 0; armL.L -8 0 0; armU.R -76 -4 0; armL.R -6 0 0; hand.R 14 0 0;'),
                      (40, KNEEL + 'spine 34 0 0; chest 32 0 0; head -36 0 0; armU.L -70 6 0; armL.L -12 0 0; armU.R -72 -4 0; armL.R -10 0 0; hand.R 16 0 0;'), (56, '')]),
    channel=(True, 0, [(0, 'spine -8 0 0; chest -12 0 0; head -20 0 0; armU.L -138 -34 0; armL.L -24 0 0; armU.R -138 34 0; armL.R -24 0 0; hand.R 0 0 0;'), (16, 'spine -10 0 0; chest -16 0 0; head -26 0 0; armU.L -146 -40 0; armL.L -18 0 0; armU.R -146 40 0; armL.R -18 0 0; hand.R 0 0 0; pelvis@ 0 0 .03;'),
                       (32, 'spine -8 0 0; chest -12 0 0; head -20 0 0; armU.L -138 -34 0; armL.L -24 0 0; armU.R -138 34 0; armL.R -24 0 0; hand.R 0 0 0;')]),
    beam=(True, 0, [(0, LUNGE + 'spine 10 0 6; chest 10 0 14; head -14 0 -14; armU.L -88 -4 0; armL.L -4 0 0; hand.L -50 0 0; armU.R 20 34 0; armL.R -50 0 0;'), (8, LUNGE + 'spine 11 0 6; chest 11 0 15; head -15 0 -14; armU.L -90 -2 0; armL.L -3 0 0; hand.L -54 0 0; armU.R 22 36 0; armL.R -52 0 0;'),
                    (16, LUNGE + 'spine 10 0 6; chest 10 0 14; head -14 0 -14; armU.L -88 -4 0; armL.L -4 0 0; hand.L -50 0 0; armU.R 20 34 0; armL.R -50 0 0;')]),
    stun=(True, 0, [(0, KNEEL + 'spine 26 0 0; chest 24 0 0; head 34 0 0; armU.L -36 -10 0; armL.L -10 0 0; armU.R -34 10 0; armL.R -10 0 0; hand.R 0 0 0;'), (20, KNEEL + 'spine 30 0 0; chest 28 0 0; head 40 0 0; armU.L -40 -10 0; armL.L -8 0 0; armU.R -38 10 0; armL.R -8 0 0; hand.R 0 0 0;'),
                    (40, KNEEL + 'spine 26 0 0; chest 24 0 0; head 34 0 0; armU.L -36 -10 0; armL.L -10 0 0; armU.R -34 10 0; armL.R -10 0 0; hand.R 0 0 0;')]))
for _n in ('heavy', 'dual', 'scythe', 'katana', 'archer', 'caster'):
    for _c, _k in HUMAN.items():
        SETS[_n][1].setdefault(_c, _k)
SETS['dual'][1]['sweep'] = (False, 20, [(0, ''), (9, 'pelvis 0 0 0; spine -4 0 0; chest -10 0 0; armU.* -40 -96 0; armL.* -20 0 0; hand.* 20 0 0;'), (16, 'spine -6 0 0; chest -14 0 0; armU.* -30 -108 0; armL.* -26 0 0; hand.* 20 0 0;'),
                                        (20, LUNGE + 'spine 22 0 0; chest 20 0 0; head -30 0 0; armU.* -84 26 0; armL.* -10 0 0; hand.* 10 0 0;'), (27, LUNGE + 'spine 22 0 0; chest 20 0 0; head -28 0 0; armU.* -78 44 0; armL.* -20 0 0; hand.* 10 0 0;'), (40, '')])
SETS['archer'][1]['sweep'] = (False, 20, [(0, ''), (9, 'pelvis 0 0 -30; chest 0 0 -40; head 0 0 60; armU.L -60 60 0; armL.L -50 0 0; hand.L 0 0 0;'), (16, 'pelvis 0 0 -36; chest 0 0 -48; head 0 0 74; armU.L -60 68 0; armL.L -60 0 0; hand.L 0 0 0;'),
                                          (20, LUNGE + 'pelvis 0 0 10; chest 10 0 40; head -10 0 -40; armU.L -84 -50 0; armL.L -6 0 0; hand.L 0 0 0;'), (27, LUNGE + 'pelvis 0 0 14; chest 10 0 46; head -10 0 -50; armU.L -70 -90 0; armL.L -10 0 0; hand.L 0 0 0;'), (40, '')])

SETS['brute'][1].update(
    sweep=(False, 20, [(0, ''), (10, WIDE + 'pelvis 10 0 -40; chest 0 0 -36; head -20 0 60; armU.R 10 96 0; armL.R -30 0 0; armU.L -60 0 10;'), (16, WIDE + 'pelvis 10 0 -46; chest 0 0 -42; head -20 0 72; armU.R 14 104 0; armL.R -36 0 0; armU.L -64 0 14;'),
                       (20, LUNGE + 'pelvis 24 0 14; chest 12 0 34; head -34 0 -40; armU.R -90 10 0; armL.R -6 0 0; armU.L 20 -50 0;'), (28, LUNGE + 'pelvis 24 0 26; chest 12 0 50; head -34 0 -64; armU.R -70 -54 0; armL.R -20 0 0; armU.L 26 -56 0;'), (42, '')]),
    thrust=SETS['brute'][1]['cast'],
    stomp=(False, 18, [(0, ''), (8, _up + 'thigh.R -90 6 0; shin.R 70 0 0; armU.* -20 -70 0;'), (14, _up + 'thigh.R -104 6 0; shin.R 80 0 0; armU.* -20 -84 0;'), (18, CROUCH + 'pelvis 24 0 0; spine 20 0 0; head -40 0 0; armU.* -50 -20 0;'), (26, CROUCH + 'pelvis 24 0 0; spine 18 0 0; head -38 0 0; armU.* -48 -20 0;'), (38, '')]),
    leap=(False, 30, [(0, ''), (9, CROUCH + 'pelvis 40 0 0; armU.* 34 -14 0; head -40 0 0;'), (15, _air + 'pelvis -6 0 0; spine -14 0 0; armU.* -160 -14 0; armL.* -30 0 0;'), (26, _air + 'pelvis -10 0 0; spine -20 0 0; armU.* -176 -8 0; armL.* -44 0 0;'),
                      (30, CROUCH + 'pelvis 44 0 0; spine 22 0 0; chest 20 0 0; head -56 0 0; armU.* -86 4 0; armL.* -4 0 0;'), (42, CROUCH + 'pelvis 42 0 0; spine 22 0 0; chest 20 0 0; head -52 0 0; armU.* -82 4 0; armL.* -8 0 0;'), (58, '')]),
    channel=(True, 0, [(0, _up + 'head -40 0 0; armU.* -40 -70 0; armL.* -50 0 0;'), (16, _up + 'chest -28 0 0; head -46 0 0; armU.* -44 -80 0; armL.* -44 0 0;'), (32, _up + 'head -40 0 0; armU.* -40 -70 0; armL.* -50 0 0;')]),
    beam=(True, 0, [(0, WIDE + 'pelvis 24 0 0; spine 12 0 0; chest 6 0 0; head -34 0 0; armU.* -40 -30 0; armL.* -30 0 0;'), (8, WIDE + 'pelvis 25 0 0; spine 13 0 0; chest 7 0 0; head -37 0 0; armU.* -42 -32 0; armL.* -30 0 0;'), (16, WIDE + 'pelvis 24 0 0; spine 12 0 0; chest 6 0 0; head -34 0 0; armU.* -40 -30 0; armL.* -30 0 0;')]),
    stun=(True, 0, [(0, KNEEL + 'pelvis 30 0 0; spine 16 0 0; chest 16 0 0; head 20 0 0; armU.* -66 -8 0; armL.* -6 0 0;'), (20, KNEEL + 'pelvis 33 0 0; spine 18 0 0; chest 18 0 0; head 26 0 0; armU.* -70 -8 0; armL.* -6 0 0;'), (40, KNEEL + 'pelvis 30 0 0; spine 16 0 0; chest 16 0 0; head 20 0 0; armU.* -66 -8 0; armL.* -6 0 0;')]))

SETS['stag'][1].update(
    sweep=(False, 20, [(0, ''), (10, 'neck 30 0 -34; head 20 0 -30; pelvis 4 0 10;'), (16, 'neck 34 0 -42; head 24 0 -36; pelvis 4 0 12;'), (20, 'neck 30 0 30; head 10 0 24; pelvis 2 0 -14;'), (28, 'neck 10 0 46; head 0 0 34; pelvis 0 0 -18;'), (42, '')]),
    thrust=(False, 20, [(0, ''), (10, 'neck 44 0 0; head 40 0 0; pelvis@ 0 .16 -.08; legB.* 14 0 0; legF.* 10 0 0;'), (16, 'neck 50 0 0; head 46 0 0; pelvis@ 0 .20 -.10; legB.* 18 0 0; legF.* 12 0 0;'), (20, 'neck 24 0 0; head -20 0 0; pelvis@ 0 -.30 0; legB.* -20 0 0; legF.* -30 0 0;'), (28, 'neck 4 0 0; head -26 0 0;'), (42, '')]),
    stomp=(False, 18, [(0, ''), (8, _rear), (14, _rear), (18, _stomp), (26, _stomp), (38, '')]),
    leap=(False, 30, [(0, ''), (9, 'pelvis 6 0 0; pelvis@ 0 .06 -.18; legF.* 14 0 0; legF2.* 20 0 0; legB.* -20 0 0; legB2.* 34 0 0; neck 14 0 0;'), (16, 'pelvis -20 0 0; legF.* -70 0 0; legF2.* 110 0 0; hoofF.* 40 0 0; legB.* 44 0 0; legB2.* 10 0 0; neck -14 0 0;'), (26, 'pelvis 10 0 0; legF.* -50 0 0; legF2.* 40 0 0; legB.* 40 0 0; neck 10 0 0;'), (30, _stomp), (42, _stomp), (56, '')]),
    channel=(True, 0, [(0, 'neck -30 0 0; head -30 0 0;'), (20, 'neck -36 0 4; head -36 0 0; tail 10 0 0;'), (40, 'neck -30 0 0; head -30 0 0;')]),
    beam=(True, 0, [(0, 'neck 24 0 0; head 4 0 0; jaw 18 0 0; legF.* -8 -4 0;'), (10, 'neck 26 0 0; head 5 0 0; jaw 22 0 0; legF.* -8 -4 0;'), (20, 'neck 24 0 0; head 4 0 0; jaw 18 0 0; legF.* -8 -4 0;')]),
    stun=(True, 0, [(0, 'pelvis 12 0 0; pelvis@ 0 0 -.36; legF.* -60 -10 0; legF2.* 116 0 0; neck 60 0 8; head 24 0 0;'), (20, 'pelvis 13 0 0; pelvis@ 0 0 -.38; legF.* -62 -10 0; legF2.* 118 0 0; neck 66 0 8; head 28 0 0;'), (40, 'pelvis 12 0 0; pelvis@ 0 0 -.36; legF.* -60 -10 0; legF2.* 116 0 0; neck 60 0 8; head 24 0 0;')]))

SETS['prism'][1].update(
    sweep=(False, 20, spin((0, 0, ''), (10, -60, flung(-.3)), (16, -90, flung(-.35)), (20, 60, flung(.9, 0, 80)), (27, 250, flung(.8, 0, 80)), (42, 360, ''))),
    thrust=SETS['prism'][1]['line'], stomp=SETS['prism'][1]['slam'],
    leap=(False, 30, spin((0, 0, ''), (10, 40, 'core@ 0 0 -.3;' + flung(-.2)), (16, 120, 'core@ 0 0 .2;' + flung(-.4)), (26, 300, flung(-.5)), (30, 360, 'core@ 0 0 -.4;' + flung(.7, -.6, 50)), (42, 380, 'core@ 0 0 -.35;' + flung(.6, -.5, 40)), (56, 720, ''))),
    channel=orbit(24, more='core@ 0 0 .35;' + flung(.35, .35, 20)), beam=orbit(30, more='core 12 0 0; core@ 0 -.15 .1;' + flung(.2, 0, 90)),
    stun=orbit(160, more='core 26 18 0; core@ 0 0 -.62;' + flung(.35, -.75, 70)))
SETS['eye'][1].update(
    sweep=(False, 20, [(0, sway(0)), (10, arms8(lambda i, k: (30 if k == 0 else 6, -26)) + _look), (16, arms8(lambda i, k: (36 if k == 0 else 8, -32)) + _bulge), (20, arms8(lambda i, k: (58 if k == 0 else 4, 30)) + _bulge), (28, arms8(lambda i, k: (50 if k == 0 else 4, 40)) + _look), (42, sway(0))]),
    thrust=SETS['eye'][1]['line'], stomp=SETS['eye'][1]['slam'],
    leap=(False, 30, [(0, sway(0)), (10, arms8(lambda i, k: (-12, 10)) + 'body@ 0 0 -.3;' + _shut), (16, arms8(lambda i, k: (-6, 0)) + 'body@ 0 0 .2;' + _look), (26, arms8(lambda i, k: (40 if k == 0 else 12, 0)) + _bulge), (30, arms8(lambda i, k: (50 if k == 0 else -20, 0)) + 'body@ 0 0 -.5;' + _shut), (42, arms8(lambda i, k: (46 if k == 0 else -18, 0)) + 'body@ 0 0 -.45;' + _shut), (56, sway(0))]),
    channel=(True, 0, [(round(32 * i / 4), arms8(lambda i, k: (44 if k == 0 else 10, 10)) + f'body@ 0 0 {.25 + .05 * _m.sin(_m.tau * i / 4):.3f}; ' + _bulge) for i in range(5)]),
    beam=(True, 0, [(round(16 * i / 4), sway(_m.tau * i / 4, .4, 22) + f'body@ 0 0 {-.70 + .02 * _m.sin(_m.tau * i / 4):.3f}; ' + _bulge) for i in range(5)]),      # low enough for a sword
    stun=(True, 0, [(round(40 * i / 4), sway(_m.tau * i / 4, .3, 40) + f'body 20 -14 0; body@ 0 0 {-.62 + .03 * _m.sin(_m.tau * i / 4):.3f}; ' + _shut) for i in range(5)]))