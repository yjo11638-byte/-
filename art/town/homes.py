"""Houses with depth: wings, jetties, bays, balconies, shop fronts, dormers, corner towers, chimneys, ivy and furnished rooms.
The front looks north before turning; u runs along the front, w away from the street."""
from parts import *

OPP = {'north': 'south', 'south': 'north', 'east': 'west', 'west': 'east'}
LINE = {'north': (1, 0), 'south': (1, 0), 'east': (0, 1), 'west': (0, 1)}
AXIS = {'north': 'x', 'south': 'x', 'east': 'z', 'west': 'z'}
LEAF = '[persistent=true,distance=1]'
SHOPS = ('shop', 'smith', 'inn', 'bakery', 'books')
# half blocks climbed by each step from the eaves to the ridge
SLOPE = {'plain': [2], 'bell': [1, 1, 2, 2, 4], 'steep': [2, 4], 'soft': [1, 1, 2], 'barn': [2, 4, 4, 1, 1, 1, 1], 'low': [1]}


def look(**k):
    s = dict(base=['mossy_cobblestone', 'cobblestone', 'stone_bricks', 'stone_bricks', 'andesite'], plaster=[['calcite']], frame='dark_oak_log', beam='stripped_dark_oak_log', trim='dark_oak', roof=[['brick', 'brick', 'cinnabar_brick']], wood='spruce', door='dark_oak', floor='spruce_planks', glass='glass_pane',
             chimney=['bricks', 'bricks', 'granite'], light='lantern', quoin='polished_andesite', stone=.25, upper='timber', slopes=['plain', 'bell', 'bell'], jetty=.75, ivy=.35, awn=['red', 'blue', 'green', 'orange', 'cyan', 'yellow'], ivyleaf=['azalea_leaves', 'azalea_leaves', 'flowering_azalea_leaves'], kinds=None, bed=['blue', 'white', 'cyan', 'red', 'yellow'], over=1, smoke=.6, pots=POTS, fancy=1.0, bush=['flowering_azalea_leaves', 'azalea_leaves', 'cherry_leaves'])
    s.update(k); return s


class Home:
    def __init__(s, T, x, z, y, r, W, D, floors, st, rng, what=None, sign=None, kind=None, yard=True):
        if st.get('timber'): st = dict(st); st['frame'], st['beam'], st['trim'], st['wood'] = rng.choice(st['timber'])
        s.T, s.W, s.D, s.st, s.rng, s.n = T, W, D, st, rng, floors; f = s.f = Frame(T, x, y, z, r, W, D); s.what = what or rng.choice(['home', 'home', 'home', 'home', 'study', 'store']); s.sign = sign
        s.pl = rng.choice(st['plaster']); s.rf = rng.choice(st['roof']); s.stone = rng.random() < st['stone']; s.glass = st['glass']; s.trim, s.wood = st['trim'], st['wood']; s.slope = rng.choice(st['slopes']); s.gable = rng.choice(['plaster', 'plaster', 'board']); s.shut = rng.choice([s.wood, s.wood, s.trim])
        s.hs = [5] + [4] * (floors - 1); s.B = sum(s.hs); s.masses = []; s.door = None; s.keep = set()
        opts = kind or st['kinds']
        if not opts:
            opts = ['gable', 'gable', 'eaves'] if W <= D + 2 else ['eaves', 'eaves', 'gable'] if W <= 11 else ['eaves']
            if W >= 11 and D >= 9: opts = opts + ['wing', 'wing', 'wing']
            if W >= 11 and D >= 11 and floors > 1: opts = opts + ['turret', 'turret']
        s.kind = opts if isinstance(opts, str) else rng.choice(opts); s.side = rng.choice((0, 1))
        s.jet = 1 if floors > 1 and not s.stone and st['upper'] != 'log' and rng.random() < st['jetty'] and s.kind != 'turret' else 0
        s.rects = []
        if s.kind == 'wing':
            rc = 2 if D < 13 else 3; ww = 5 if W < 13 else 7; a = 0 if s.side == 0 else W - ww; s.rc = rc; s.wing = (a, a + ww - 1)
            s.rects = [(0, W - 1, rc, D - 1), (a, a + ww - 1, 0, rc + 2)]
        else: s.rects = [(0, W - 1, 0, D - 1)]
        s.body(); s.roof(); s.kind == 'turret' and s.turret(); s.smoke(); s.ways(); s.porch(); s.furnish()
        if rng.random() < st['ivy']: s.climb()
        if yard: s.yard()

    # ---- small helpers
    def pick(s, mats, u, y, w, rough=.25):
        if isinstance(mats, str): return mats
        x, z = s.f.at(u, w); return weather(mats, x, s.f.y + y, z, rough)
    def plan(s, i):
        P = set()
        for k, (u0, u1, w0, w1) in enumerate(s.rects):
            j = s.jet if i and (len(s.rects) == 1 or k == 1) else 0; P |= {(u, w) for u in range(u0, u1 + 1) for w in range(w0 - j, w1 + 1)}
        return P
    def runs(s, P):
        """Every straight stretch of wall with the way it faces."""
        out = []
        for d, (a, b) in STEP.items():
            c = {q for q in P if (q[0] + a, q[1] + b) not in P}; au, aw = LINE[d]
            for q in sorted(c):
                if (q[0] - au, q[1] - aw) in c: continue
                run = [q]
                while (run[-1][0] + au, run[-1][1] + aw) in c: run.append((run[-1][0] + au, run[-1][1] + aw))
                out.append((d, run))
        return out

    # ---- storeys
    def body(s):
        f, st, rng = s.f, s.st, s.rng; b = 0; s.P = []
        for u in range(s.W):
            for w in range(s.D): f.set(u, -1, w, 'cobblestone'); f.set(u, -2, w, 'cobblestone')
        for i, h in enumerate(s.hs):
            P = s.plan(i); s.P.append(P); stone = i == 0 and st['upper'] != 'log' or s.stone
            for u, w in P:
                edge = any((u + a, w + c) not in P for a in (-1, 0, 1) for c in (-1, 0, 1)); f.set(u, b, w, st['floor'])
                for q in range(1, h): f.set(u, b + q, w, (s.pick(st['base'], u, b + q, w) if stone else s.pick(s.pl, u, b + q, w)) if edge else AIR)
                if edge and i: f.set(u, b, w, st['beam'] + '[axis=x]' if not stone else s.pick(st['base'], u, b, w))
            for d, run in s.runs(P): s.wall(i, b, h, d, run, stone)
            b += h
        for u, w in s.P[-1]: f.set(u, b, w, st['floor'])
        for d, run in s.runs(s.P[-1]):
            for u, w in run: f.set(u, b, w, f"{st['beam']}[axis={AXIS[d]}]" if not s.stone else st['quoin'])

    def wall(s, i, b, h, d, run, stone):
        f, st, rng = s.f, s.st, s.rng; n = len(run); (du, dw), (au, aw) = STEP[d], LINE[d]; opp = OPP[d]; log = st['upper'] == 'log' and not s.stone
        bays = max(1, round((n - 1) / 4)); idx = sorted({round(k * (n - 1) / bays) for k in range(bays + 1)}); front = d == 'north'; first = front and run[0][1] == min(q[1] for q in s.P[i])
        if log:
            for k, (u, w) in enumerate(run):
                for q in range(1, h): f.set(u, b + q, w, ('stripped_' if (q + (b // 4)) % 4 == 0 else '') + st['frame'] + f'[axis={AXIS[d]}]') if 0 < k < n - 1 else f.set(u, b + q, w, st['frame'] + '[axis=y]')
            for k, e in ((0, -1), (n - 1, 1)):
                for q in range(1, h, 2): u, w = run[k]; f.put(u + au * e, b + q, w + aw * e, st['frame'] + f'[axis={AXIS[d]}]')
        elif stone:
            for k in (0, n - 1):
                for q in range(1, h): u, w = run[k]; f.set(u, b + q, w, st['quoin'] if (q + b) % 2 else s.pick(st['base'], u, b + q, w))
            if i:
                for u, w in run: f.put(u + du, b, w + dw, f"{slab(st.get('course', 'stone_brick'))}[type=top]")
        else:
            for k in idx:
                for q in range(1, h): u, w = run[k]; f.set(u, b + q, w, st['frame'] + '[axis=y]')
        if i and not stone and not log:
            for k, (u, w) in enumerate(run): f.set(u, b, w, f"{st['beam']}[axis={AXIS[d]}]")
        if i == 1 and s.jet and first:
            for k in idx: u, w = run[k]; f.put(u, b - 1, w, f'{stairs(s.trim)}[facing=south,half=top]')
        inner = [[run[q] for q in range(idx[k] + 1, idx[k + 1])] for k in range(len(idx) - 1)]; inner = [q for q in inner if q]
        if not inner: return
        shop = s.what in SHOPS; special = -1
        if i == 0 and front and s.door is None and (s.kind != 'wing' or not first):
            k = len(inner) // 2 if rng.random() < .6 or len(inner) < 3 else rng.randrange(len(inner)); c = inner[k][len(inner[k]) // 2]; s.door = (c[0], c[1]); s.doorbay = inner[k]
        if i and front: special = rng.randrange(len(inner)) if rng.random() < .75 * st['fancy'] else -1
        kind = rng.choice(['pair', 'pair', 'wide']) if not (stone or log) else rng.choice(['arch', 'arch', 'wide', 'pair']) if not log else 'pair'
        for k, bay in enumerate(inner):
            if i == 0 and s.door in bay: continue
            w_ = kind
            if i == 0: w_ = ('shop' if shop else rng.choice(['pair', 'arch', 'wide'])) if front else rng.choice(['arch', 'slit', 'slit', 'none'])
            elif d == 'south' or d in ('east', 'west'): w_ = rng.choice([kind, kind, 'slit', 'none'])
            if k == special and len(bay) >= 2: w_ = rng.choice(['oriel', 'oriel', 'balcony'])
            s.window(w_, bay, b, h, d, i, stone)

    def window(s, kind, bay, b, h, d, i, stone):
        f, st, rng = s.f, s.st, s.rng; (du, dw), (au, aw) = STEP[d], LINE[d]; opp = OPP[d]; m = len(bay); g = s.glass; q0 = 2
        mid = bay[m // 2:m // 2 + 1] if m % 2 else bay[m // 2 - 1:m // 2 + 1]
        def clear(cells, y): return all(f.free(u + du, b + y, w + dw) for u, w in cells)
        if kind == 'pair':
            for u, w in mid: [f.set(u, b + q, w, g) for q in (q0, q0 + 1)]
            for e in ((mid[0][0] - au, mid[0][1] - aw), (mid[-1][0] + au, mid[-1][1] + aw)):
                for q in (q0, q0 + 1): f.put(e[0] + du, b + q, e[1] + dw, f'{s.shut}_trapdoor[facing={d},half=bottom,open=true]')
            if d == 'north' and rng.random() < .6 and clear(mid, 1): s.box(mid, b, d)
        elif kind == 'wide':
            for u, w in bay: [f.set(u, b + q, w, g) for q in (q0, q0 + 1)]
            if m == 4: [f.set(bay[k][0], b + q, bay[k][1], st['frame'] + '[axis=y]' if not stone else st['quoin']) for k in () for q in (2, 3)]
            if d == 'north':
                for u, w in bay: f.put(u + du, b + 1, w + dw, f'{slab(s.trim)}[type=top]')
                for u, w in bay: rng.random() < .55 and f.put(u + du, b + 2, w + dw, rng.choice(st['pots']))
        elif kind == 'arch':
            top = q0 + 2 if h > 4 else q0 + 1
            for u, w in mid: [f.set(u, b + q, w, g) for q in range(q0, top)]; f.put(u + du, b + 1, w + dw, f"{slab(st.get('course', 'stone_brick'))}[type=top]") if d == 'north' else None
            if len(mid) == 2 and top - q0 > 1:
                way = {(1, 0): ('west', 'east'), (0, 1): ('north', 'south')}[(au, aw)]
                for (u, w), y in zip(mid, way): f.set(u, b + top, w, f"{stairs(st.get('course', 'stone_brick'))}[facing={y},half=top]")
            elif h > 4: f.set(*((mid[0][0], b + top, mid[0][1])), st['quoin'])
            for e in ((mid[0][0] - au, mid[0][1] - aw), (mid[-1][0] + au, mid[-1][1] + aw)):
                if e in bay: [f.set(e[0], b + q, e[1], st['quoin']) for q in range(q0, top)]
        elif kind == 'slit': u, w = mid[0]; f.set(u, b + 2, w, g); f.set(u, b + 3, w, g) if h == 4 or rng.random() < .5 else None
        elif kind == 'shop':
            c = rng.choice(st['awn'])
            for k, (u, w) in enumerate(bay):
                f.set(u, b + 1, w, whole(s.wood)); [f.set(u, b + q, w, g if m > 1 else g) for q in (2, 3)]
                f.put(u + du, b + 4, w + dw, (c if k % 2 else 'white') + '_wool'); f.put(u + 2 * du, b + 3, w + 2 * dw, (c if k % 2 else 'white') + '_wool') if not s.jet else None
                rng.random() < .8 and f.put(u + du, b + 1, w + dw, rng.choice(['barrel[facing=up]', 'barrel[facing=up]', 'composter', 'hay_block', 'pumpkin', 'melon', 'decorated_pot[facing=north]', f'{s.wood}_shelf[facing=north]']))
        elif kind == 'oriel' and clear(bay, 2) and clear(bay, 0):
            for k, (u, w) in enumerate(bay):
                a, c = u + du, w + dw; f.put(a, b, c, f'{stairs(s.trim)}[facing={opp},half=top]'); f.set(a, b + 1, c, s.pick(s.pl, a, b + 1, c) if s.gable == 'plaster' else whole(s.wood)); end = k in (0, m - 1) and m > 2; f.put(a + du, b + 1, c + dw, f'{slab(s.trim)}[type=top]')
                for q in (2, 3): f.set(a, b + q, c, g if not end or q == 2 else g); f.set(u, b + q, w, AIR)
                f.set(u, b + 1, w, slab(s.trim) + '[type=top]'); rng.random() < .5 and f.put(u, b + 2, w, rng.choice(st['pots']))
                r = s.pick(s.rf, u, b + 4, w); f.put(a, b + 4, c, f'{stairs(r)}[facing={opp},half=bottom]')
        elif kind == 'balcony' and clear(bay, 1):
            u, w = mid[0]; f.set(u, b + 1, w, f"{st['door']}_door[facing={opp},half=lower,hinge=left,open=false]"); f.set(u, b + 2, w, f"{st['door']}_door[facing={opp},half=upper,hinge=left,open=false]")
            for q in bay:
                if q != (u, w): f.set(q[0], b + 2, q[1], g); f.set(q[0], b + 3, q[1], g)
            for k in range(-1, m + 1):
                a, c = bay[0][0] + au * k + du, bay[0][1] + aw * k + dw; f.put(a, b, c, whole(s.trim) if 0 <= k < m else f'{slab(s.trim)}[type=top]'); f.put(a, b - 1, c, f'{stairs(s.trim)}[facing={opp},half=top]') if k in (0, m - 1) else None
                f.put(a + du, b, c + dw, f'{slab(s.trim)}[type=top]'); f.put(a + du, b + 1, c + dw, f'{s.trim}_fence'); rng.random() < .3 and f.put(a + du, b + 2, c + dw, rng.choice(st['pots']) if rng.random() < .7 else st['light'])
                if k in (-1, m): f.put(a, b + 1, c, f'{s.trim}_fence')
        elif kind in ('oriel', 'balcony'): s.window('pair' if m > 1 else 'slit', bay, b, h, d, i, stone)

    def box(s, cells, b, d):
        """A box of flowers under a window."""
        (du, dw) = STEP[d]
        if s.rng.random() < .5:
            for u, w in cells: s.f.put(u + du, b + 1, w + dw, f'{s.wood}_trapdoor[facing={d},half=top,open=false]'); s.f.put(u + du, b + 2, w + dw, s.rng.choice(s.st['pots']))
        else:
            for u, w in cells: s.f.put(u + du, b + 1, w + dw, s.rng.choice(s.st['bush']) + LEAF)

    # ---- roofs: every body has its own; where they meet the higher one shows
    def steps(s, name, n):
        inc = list(SLOPE[name]); inc += [inc[-1]] * n
        if name in ('steep', 'bell') and n > 5: inc = [q if k < 4 or (k % 2 == 0) else 2 for k, q in enumerate(inc)]
        return inc[:n + 1]
    def mass(s, rect, along, y0, name, ov=1, front=1, back=1, mat=None, trim=None):
        u0, u1, w0, w1 = rect; lo, hi = (u0 - ov, u1 + ov) if along == 'w' else (w0 - ov, w1 + ov); n = (hi - lo) // 2; inc = s.steps(name, n); base = -2 * ov if name not in ('low',) else -ov; hh = [base]
        for q in inc: hh.append(hh[-1] + q)
        if ov > 1 and name in ('bell', 'soft'): hh = [q + 2 * (ov - 1) for q in hh]
        m = dict(rect=rect, along=along, y0=y0, lo=lo, hi=hi, inc=inc, hh=hh, ov=ov, n=n, front=front, back=back, mat=mat or s.rf, trim=trim or s.trim); s.masses.append(m); return m
    def surf(s, m, u, w):
        u0, u1, w0, w1 = m['rect']; p, t = (u, w) if m['along'] == 'w' else (w, u); a, b = (w0, w1) if m['along'] == 'w' else (u0, u1)
        if not (m['lo'] <= p <= m['hi'] and a - m['front'] <= t <= b + m['back']): return None
        k = min(p - m['lo'], m['hi'] - p); odd = (m['hi'] - m['lo']) % 2 == 0; ridge = odd and k == m['n']; inc = 1 if ridge else m['inc'][k]; hh = 2 * m['y0'] + m['hh'][k]
        low = p - m['lo'] <= m['hi'] - p; way = ('east' if low else 'west') if m['along'] == 'w' else ('south' if low else 'north')
        return hh + inc, hh, inc, way, ridge, not a <= t <= b, a <= t <= b and m['lo'] + m['ov'] <= p <= m['hi'] - m['ov']
    def roof(s):
        st, rng, B = s.st, s.rng, s.B; j = s.jet; ov = st['over']
        if s.kind == 'wing':
            u0, u1, w0, w1 = s.rects[0]; s.mass((u0, u1, w0, w1), 'u', B + 1, s.slope if w1 - w0 < 12 else 'plain', ov); a, b = s.wing; s.mass((a, b, -j, (w0 + w1) // 2), 'w', B + 1, s.slope, ov, back=0); s.main = 0
        else:
            along = 'w' if s.kind == 'gable' or s.kind == 'turret' and s.W <= s.D else 'u'; span = s.W if along == 'w' else s.D + j; s.mass((0, s.W - 1, -j, s.D - 1), along, B + 1, s.slope if span < 13 else 'plain' if s.slope != 'barn' else 'barn', ov)
        big = s.masses[0]
        if big['along'] == 'u' and big['n'] >= 4 and 'low' not in (s.slope,):
            w0 = big['rect'][2]; free = [c for c in range(2, s.W - 2)] if s.kind != 'wing' else [c for c in range(2, s.W - 2) if c + 3 < s.wing[0] or c - 3 > s.wing[1]]; n = len(free) // 4 if len(free) >= 3 else 0
            for k in range(n): c = free[0] + round((k + .5) * len(free) / n); s.dormer(min(c, s.W - 3), w0, B + 3)
        s.cover()
    def dormer(s, c, w0, y0): m = s.mass((c - 1, c + 1, w0, w0 + 4), 'w', y0, 'plain', 1, back=0); m['dormer'] = c
    def cover(s):
        f, st, rng, B = s.f, s.st, s.rng, s.B; s.top = {}; cells = set()
        for m in s.masses:
            u0, u1, w0, w1 = m['rect']; e = m['ov'] + 1; cells |= {(u, w) for u in range(u0 - e, u1 + e + 1) for w in range(w0 - e, w1 + e + 1)}
        P = s.P[-1]
        for u, w in cells:
            q = [(s.surf(m, u, w), -i, m) for i, m in enumerate(s.masses)]; q = [a for a in q if a[0]]
            if not q: continue
            (t, hh, inc, way, ridge, over, inside), _, m = max(q, key=lambda a: (a[0][0], a[1])); s.top[u, w] = t; y = hh // 2; own = (u, w) in P; mat = m['trim'] if over else s.pick(m['mat'], u, y, w, .55); put = f.set if own else f.put
            main = s.surf(s.masses[0], u, w); lowest = main[0] // 2 if main and m is not s.masses[0] else B + 1
            # gables, dormer cheeks and what lies behind them
            u0, u1, w0, w1 = m['rect']; a0, a1, tt = (w0, w1, w) if m['along'] == 'w' else (u0, u1, u); end = tt in (a0 if m['front'] else -99, a1 if m['back'] else -99) and inside; cheek = 'dormer' in m and inside and abs(u - m['dormer']) == 1
            if inside and own:
                for e in range(B + 1, y): f.set(u, e, w, AIR)
                if end or cheek:
                    for e in range(lowest if 'dormer' in m else B + 1, y): f.set(u, e, w, s.gablewall(m, u, e, w, y))
            if ridge: put(u, y, w, f"{slab(m['trim'])}[type={'bottom' if hh % 2 == 0 else 'top'}]"); hh % 2 == 0 and put(u, y - 1, w, whole(mat))
            elif inc == 1: (own and f.set if False else put)(u, y, w, f"{slab(mat)}[type={'bottom' if hh % 2 == 0 else 'top'}]") if not (own and y <= B) else None
            elif inc == 2: put(u, y, w, f'{stairs(mat)}[facing={way},half=bottom]')
            else: put(u, y, w, whole(mat)); put(u, y + 1, w, f'{stairs(mat)}[facing={way},half=bottom]')
            if over and inc > 1: f.put(u, y - 1, w, f"{stairs(m['trim'])}[facing={OPP[way]},half=top]")
            if ridge and over: put(u, y, w, whole(m['trim'])) if own else (f.free(u, y, w) or 'slab' in f.get(u, y, w)) and f.set(u, y, w, whole(m['trim'])); f.put(u, y - 1, w, f"{m['trim']}_fence"); f.put(u, y + 1, w, f"{m['trim']}_fence")
        for m in s.masses:
            if 'dormer' in m: c, w0 = m['dormer'], m['rect'][2]; [f.set(c, e, w0, s.glass) for e in (m['y0'] - 1, m['y0'])]; f.put(c, m['y0'] - 2, w0 - 1, f'{slab(s.trim)}[type=top]')
        # brackets under the eaves
        for d, run in s.runs(P):
            (du, dw) = STEP[d]
            for k, (u, w) in enumerate(run):
                if k % 4 == 0 or k == len(run) - 1: (u + du, w + dw) in s.top and s.top[u + du, w + dw] // 2 >= B and f.put(u + du, B - 1, w + dw, f'{stairs(s.trim)}[facing={OPP[d]},half=top]')
    def gablewall(s, m, u, y, w, top):
        st = s.st; u0, u1, w0, w1 = m['rect']; p, c0, c1 = (u, u0, u1) if m['along'] == 'w' else (w, w0, w1); mid = (c0 + c1) / 2; e = abs(p - mid); half = (c1 - c0) / 2; h = y - s.B
        if 'dormer' in m: return st['frame'] + '[axis=y]' if e >= 1 else s.pick(s.pl, u, y, w)
        if half >= 3 and e <= (.5 if half != int(half) else 0) and h in (2, 3): return s.glass
        if s.stone: return st['quoin'] if e <= 1 and h in (1, 4) and half >= 3 else s.pick(st['base'], u, y, w)
        ax = 'x' if m['along'] == 'w' else 'z'
        if h == 5 and top - y >= 1: return f"{st['beam']}[axis={ax}]"
        if half >= 3 and int(round(e * 2)) in ((4, 4) if half == int(half) else (3, 3)) and h < 5 or h > 5 and e < .6: return st['frame'] + '[axis=y]'
        return s.pick(s.pl, u, y, w) if s.gable == 'plaster' else whole(s.wood)

    # ---- a round tower at the corner
    def turret(s):
        f, st, rng, B = s.f, s.st, s.rng, s.B; cu = 2 if s.side == 0 else s.W - 3; cw = 2; r = 2.55; hi = B + 5; g = s.glass; wall = st['base']; mat = rng.choice(st['roof'])
        for u in range(cu - 4, cu + 5):
            for w in range(cw - 4, cw + 5):
                d = math.hypot(u - cu, w - cw); corner = (u < cu - 0 if s.side == 0 else u > cu) and w < cw
                if d > r and corner and 0 <= u < s.W and w >= 0: [f.set(u, y, w, AIR) for y in range(1, hi + 9)]; f.set(u, 0, w, 'polished_andesite')
                if d > r: continue
                for y in range(B + 1, hi + 9): f.set(u, y, w, AIR)
                ring = d > 1.6; inside = 0 < u < s.W - 1 and w > 0 and not corner
                for y in range(1, hi):
                    if ring and (y > B or (u, w) not in s.P[0] or u in (0, s.W - 1) or w == 0 or corner): f.set(u, y, w, s.pick(wall, u, y, w) if s.stone or y < 5 or y > B else s.pick(s.pl, u, y, w))
                    elif not ring and y % 1 == 0 and y > B: f.set(u, y, w, AIR)
                f.set(u, B, w, st['floor'])
        out = -1 if s.side == 0 else 1; b = 0
        for h in s.hs + [5]:
            for u, w in ((cu, 0 - 0), (cu + out * 2, cw), (cu + out * 2, cw - 1), (cu + out, 0)):
                if h == 5 and b == 0 and w == 0 and u != cu: continue
                for q in (2, 3): 'air' not in f.get(u, b + q, w) and f.set(u, b + q, w, g)
            for u in range(cu - 4, cu + 5):
                for w in range(cw - 4, cw + 5):
                    d = math.hypot(u - cu, w - cw)
                    if r < d <= 3.6 and b: f.put(u, b, w, f"{slab(st.get('course', 'stone_brick'))}[type=top]")
            b += h
        X, Z = f.at(cu, cw); cone(s.T, X, Z, 3.7, f.y + hi, 9 + rng.randint(0, 3), rng.choice(mat), bend=1.05)

    def smoke(s):
        """The chimney stands in the wall and a hearth burns at its foot."""
        f, st, rng = s.f, s.st, s.rng; s.hearth = None
        if s.D < 7: return
        u0, u1, w0, w1 = s.rects[0]; left = rng.random() < .5 if s.kind not in ('turret', 'wing') else s.side == 1; u, e = (u0, 1) if left else (u1, -1); w = (w0 + w1) // 2 + rng.choice((-1, 0)); mats = st['chimney']
        top = max([s.top.get((u + a, w + c), 0) for a in range(-1, 3) for c in (-1, 0, 1)] + [0]) // 2 + 3; top = max(top, max(s.top.values()) // 2 + 1)
        for y in range(0, top): f.set(u, y, w, s.pick(mats, u, y, w)); y < s.B - 1 and f.put(u - e, y, w, s.pick(mats, u, y, w)) if y else None
        f.put(u - e, s.B - 1, w, f"{stairs(st.get('course', 'stone_brick'))}[facing={'east' if e > 0 else 'west'},half=bottom]")
        for a, c, d in ((1, 0, 'east'), (-1, 0, 'west'), (0, 1, 'south'), (0, -1, 'north')): f.put(u + a, top - 1, w + c, f'{s.trim}_trapdoor[facing={d},half=bottom,open=true]'); f.put(u + a, top - 2, w + c, f"{slab(st.get('course', 'stone_brick'))}[type=top]")
        f.set(u, top - 1, w, 'campfire[lit=true,signal_fire=false,facing=north]' if rng.random() < st['smoke'] else 'flower_pot')
        a = u + e; ok = all((a, w + c) in s.P[0] and f.free(a, 1, w + c) for c in (-1, 0, 1))
        if ok:
            f.set(a, 1, w, 'campfire[lit=true,signal_fire=false,facing=%s]' % ('east' if e > 0 else 'west')); f.set(a, 0, w, 'bricks'); f.set(u, 1, w, 'bricks')
            for c in (-1, 1): f.set(a, 1, w + c, whole('brick')); f.set(a, 2, w + c, 'brick_wall')
            for c in (-1, 0, 1): f.set(a, 3, w + c, f'{slab(s.wood)}[type=bottom]')
            f.set(a, 4, w, 'bricks'); f.put(a, 4, w - 1, rng.choice(st['pots'])); f.put(a, 4, w + 1, 'candle[candles=2,lit=true]'); s.keep |= {(a + e, w + c) for c in (-1, 0, 1)}

    def ways(s):
        """Stairs along the back wall, cut through every floor."""
        f, wood = s.f, s.wood; W, D = s.W, s.D; b = 0; ww = D - 2; s.climbs = W >= 9 and D >= 7
        for i, h in enumerate(s.hs[:-1]):
            if s.climbs:
                for q in range(h):
                    f.set(2 + q, b + 1 + q, ww, f'{stairs(wood)}[facing=east,half=bottom]'); q and f.set(2 + q, b + q, ww, f'{stairs(wood)}[facing=west,half=top]'); s.keep |= {(2 + q, ww), (2 + q, ww - 1) if q in (0,) else (2 + q, ww)}
                    for e in range(2, 5): b + 1 + q + e <= b + h + 3 and (b + 1 + q + e) != b + h + 9 and 'stairs' not in f.get(2 + q, b + 1 + q + e - 1, ww) and f.set(2 + q, b + q + e, ww, AIR)
                f.set(1 + h, b + h, ww, f'{stairs(wood)}[facing=east,half=bottom]')
                for q in range(max(0, h - 4), h - 1): f.put(2 + q, b + h + 1, ww - 1, f'{wood}_fence')
                s.keep |= {(2 + h, ww), (3 + h, ww), (2 + h, ww - 1), (1, ww)}
            else:
                for q in range(1, h + 1): f.set(W - 2, b + q, D - 2, 'ladder[facing=north]')
                s.keep |= {(W - 2, D - 2), (W - 2, D - 3)}
            b += h

    def porch(s):
        f, st, rng = s.f, s.st, s.rng; u, w = s.door; j = s.jet if s.kind != 'wing' else 0; wide = [q for q in s.doorbay if q != s.door]
        f.set(u, 1, w, f"{st['door']}_door[facing=south,half=lower,hinge=left,open=false]"); f.set(u, 2, w, f"{st['door']}_door[facing=south,half=upper,hinge=left,open=false]"); s.keep |= {(u, w + 1), (u, w + 2), (u, w + 3)}
        for q in wide: near_ = abs(q[0] - u) == 1; [f.set(q[0], e, q[1], (st['frame'] + '[axis=y]' if st['upper'] != 'stone' and not s.stone else st['quoin']) if near_ else s.glass if e in (2, 3) else f.get(q[0], e, q[1])) for e in (1, 2, 3)]
        f.set(u, 3, w, s.glass)
        if s.kind == 'wing':
            # a lean-to over the door in the corner of the two wings
            a, b = s.wing; rng_ = range(b + 1, s.W) if a == 0 else range(0, a); far = s.W - 1 if a == 0 else 0
            for c in rng_:
                for k in range(1, s.rc + 1): f.set(c, 0, w - k, 'polished_andesite' if st['upper'] != 'log' else whole(s.wood)); f.put(c, 4, w - k, f"{slab(s.pick(s.rf, c, 4, w))}[type={'top' if k == 1 else 'bottom'}]")
                f.put(c, 3, w - s.rc, f'{slab(s.trim)}[type=top]')
            for y in (1, 2, 3): f.set(far, y, w - s.rc, s.trim + '_fence' if y < 3 else st['frame'] + '[axis=y]')
            f.put(u + (1 if u + 1 != far else -1), 3, w - 1, st['light'] + '[hanging=true]')
            for c in rng_: c not in (u, u - 1, u + 1, far) and rng.random() < .6 and f.put(c, 1, w - 1, rng.choice(['barrel[facing=up]', f'{stairs(s.wood)}[facing=south,half=bottom]', 'decorated_pot[facing=north]'] + st['pots']))
        elif j: f.put(u + 1, 4, w - 1, st['light'] + '[hanging=true]')
        else:
            for c in (-1, 0, 1): r = s.pick(s.rf, u + c, 4, w); f.put(u + c, 4, w - 1, f'{stairs(r)}[facing=south,half=bottom]')
            for c in (-1, 1): f.put(u + c, 3, w - 1, f'{s.trim}_fence' if c < 0 else st['light'] + '[hanging=true]')
        if s.sign:
            a = u - 1 if u > 1 else u + 1; x, z = f.at(a, w - 1)
            if j or s.T.free(x, f.y + 3, z) or 'fence' in s.T.get(x, f.y + 3, z): f.set(a, 3, w - 1, AIR); f.thing(a, 3, w - 1, f'{s.wood}_wall_hanging_sign[facing=east]', sign_text('', s.sign))

    # ---- rooms
    def furnish(s):
        b = 0
        for i, h in enumerate(s.hs):
            P = s.P[i]; inner = {(u, w) for u, w in P if all((u + a, w + c) in P for a in (-1, 0, 1) for c in (-1, 0, 1))}; what = s.what if i == 0 else s.rng.choice(['bed', 'bed', 'bed', 'study', 'store' if i == s.n - 1 else 'bed']) if s.what != 'inn' else 'bed'
            s.room(inner, b + 1, h - 1, what, i); b += h
    def room(s, inner, y, h, what, i):
        f, rng, st = s.f, s.rng, s.st; wood = s.wood; free = lambda u, w, e=0: (u, w) in inner and (u, w) not in s.keep and f.free(u, y + e, w) and not f.free(u, y - 1, w)
        spots = []
        for u, w in inner:
            for d, (a, c) in STEP.items():
                if (u - a, w - c) not in inner and solid(f.get(u - a, y, w - c)): spots.append((u, w, d))
        rng.shuffle(spots); LISTS = {'home': ['kitchen', 'table', 'shelf', 'chest', 'plant', 'crates', 'bench'], 'bed': ['bed', 'bed', 'chest', 'books', 'plant', 'desk', 'shelf'], 'study': ['books', 'books', 'desk', 'books', 'globe', 'plant', 'table'], 'store': ['crates', 'crates', 'crates', 'hay', 'chest', 'crates'], 'shop': ['counter', 'crates', 'shelf', 'shelf', 'chest', 'plant'],
            'smith': ['forge', 'anvil', 'crates', 'shelf', 'grind', 'chest'], 'inn': ['bar', 'table', 'table', 'table', 'crates', 'plant', 'bench'], 'bakery': ['kitchen', 'counter', 'crates', 'shelf', 'table'], 'books': ['books', 'books', 'books', 'desk', 'books', 'globe'], 'chapel': ['books', 'candles', 'candles']}
        todo = list(LISTS.get(what, LISTS['home'])); area = len(inner); todo = todo[:max(2, area // 6)]
        def along(d): return LINE[d]
        def wallrow(n):
            for u, w, d in spots:
                a, c = along(d); cells = [(u + a * k, w + c * k) for k in range(n)]
                if all(free(*q) and any(p[:2] == q and p[2] == d for p in spots) for q in cells): return cells, d
            return None, None
        # a rug in the middle, a lamp over it
        cu = sorted(q[0] for q in inner)[area // 2] if area else 0; cw = sorted(q[1] for q in inner)[area // 2] if area else 0
        if area:
            hang_ = f.free(cu, y + h - 1, cw); hang_ and h >= 4 and f.put(cu, y + h - 1, cw, 'iron_chain[axis=y]'); f.put(cu, y + h - (2 if h >= 4 else 1), cw, st['light'] + '[hanging=true]')
            if area > 60: [f.put(cu + a, y + h - 1, cw, st['light'] + '[hanging=true]') for a in (-4, 4) if (cu + a, cw) in inner]
        for piece in todo:
            if piece == 'bed':
                for u, w, d in spots:
                    a, c = STEP[d]; back = OPP[d]; col = rng.choice(st['bed'])
                    if free(u, w) and free(u + a, w + c): f.set(u, y, w, f'{col}_bed[facing={back},part=head,occupied=false]'); f.set(u + a, y, w + c, f'{col}_bed[facing={back},part=foot,occupied=false]'); q = along(d); free(u + q[0], w + q[1]) and (f.set(u + q[0], y, w + q[1], 'barrel[facing=up]'), f.put(u + q[0], y + 1, w + q[1], rng.choice(['candle[candles=2,lit=true]', 'lantern'] + st['pots']))); free(u + 2 * a, w + 2 * c) and f.set(u + 2 * a, y, w + 2 * c, f'{col}_carpet'); break
            elif piece == 'kitchen':
                cells, d = wallrow(4); cells, d = (cells, d) if cells else wallrow(3)
                if cells:
                    for q, m in zip(cells, [f'smoker[facing={d},lit=true]', f'{slab(wood)}[type=top]', 'water_cauldron[level=3]', 'crafting_table']): f.set(q[0], y, q[1], m); f.put(q[0], y + 2, q[1], f'{wood}_shelf[facing={d}]' if rng.random() < .6 else AIR)
                    f.put(cells[1][0], y + 1, cells[1][1], rng.choice(['cake', 'candle[candles=3,lit=true]'] + st['pots']))
            elif piece in ('table', 'counter', 'bar'):
                if piece == 'table':
                    q = [(u, w) for u, w in inner if all(free(u + a, w + c) for a in (-1, 0, 1) for c in (0, 1))]
                    if q:
                        u, w = rng.choice(sorted(q));
                        for c in (0, 1): f.set(u, y, w + c, f'{slab(wood)}[type=top]'); f.set(u - 1, y, w + c, f'{stairs(s.trim)}[facing=west,half=bottom]'); f.set(u + 1, y, w + c, f'{stairs(s.trim)}[facing=east,half=bottom]')
                        f.put(u, y + 1, w, rng.choice(['candle[candles=3,lit=true]', 'cake', 'lantern'])); f.put(u, y + 1, w + 1, rng.choice(st['pots']))
                else:
                    cells, d = wallrow(4)
                    if cells:
                        a, c = STEP[d]
                        for k, q in enumerate(cells):
                            f.set(q[0], y, q[1], 'barrel[facing=%s]' % d if k % 2 else 'barrel[facing=up]'); f.put(q[0], y + 1, q[1], f'barrel[facing={d}]' if rng.random() < .5 else rng.choice(st['pots'])); f.put(q[0], y + 2, q[1], f'{wood}_shelf[facing={d}]')
                            if free(q[0] + 2 * a, q[1] + 2 * c) and k < 3: f.set(q[0] + 2 * a, y, q[1] + 2 * c, f'{stairs(s.trim)}[facing={d},half=top]'); rng.random() < .4 and f.put(q[0] + 2 * a, y + 1, q[1] + 2 * c, rng.choice(['candle[candles=2,lit=true]', 'cake'] + st['pots']))
            elif piece == 'books':
                cells, d = wallrow(3); cells, d = (cells, d) if cells else wallrow(2)
                if cells: [f.set(q[0], y + e, q[1], 'bookshelf' if rng.random() < .75 else f'chiseled_bookshelf[facing={d},slot_0_occupied=true,slot_1_occupied=true,slot_4_occupied=true]') for q in cells for e in range(min(3, h - 1))]
            elif piece == 'desk':
                cells, d = wallrow(2)
                if cells: a, c = STEP[d]; [f.set(q[0], y, q[1], f'{slab(s.trim)}[type=top]') for q in cells]; f.put(cells[0][0], y + 1, cells[0][1], 'candle[candles=3,lit=true]'); f.put(cells[1][0], y + 1, cells[1][1], rng.choice(st['pots'])); free(cells[0][0] + a, cells[0][1] + c) and f.set(cells[0][0] + a, y, cells[0][1] + c, f'{stairs(wood)}[facing={d},half=bottom]'); f.put(cells[1][0], y + 2, cells[1][1], f'{wood}_shelf[facing={d}]')
            elif piece == 'crates':
                cells, d = wallrow(2)
                if cells: [f.set(q[0], y, q[1], 'barrel[facing=%s]' % rng.choice(['up', d])) for q in cells]; f.put(cells[0][0], y + 1, cells[0][1], 'barrel[facing=%s]' % d); rng.random() < .4 and f.put(cells[1][0], y + 1, cells[1][1], rng.choice(st['pots']))
            else:
                cells, d = wallrow(1)
                if cells:
                    (u, w), = cells; m = {'chest': f'chest[facing={d}]', 'plant': rng.choice(['flowering_azalea', 'azalea', 'decorated_pot[facing=north]']), 'bench': f'{stairs(wood)}[facing={OPP[d]},half=bottom]', 'globe': 'cartography_table', 'hay': 'hay_block', 'forge': f'blast_furnace[facing={d},lit=true]', 'anvil': 'smithing_table', 'grind': f'grindstone[face=floor,facing={d}]', 'candles': 'candle[candles=4,lit=true]'}.get(piece)
                    if piece == 'shelf': f.put(u, y + 1, w, f'{wood}_shelf[facing={d}]')
                    elif m: f.set(u, y, w, m)
        if area and what in ('home', 'bed', 'study', 'inn') and rng.random() < .8:
            col = rng.choice(['red', 'blue', 'cyan', 'brown', 'green', 'white', 'gray'])
            for a in (-1, 0, 1):
                for c in (-1, 0, 1): free(cu + a, cw + c) and (a, c) != (9, 9) and f.put(cu + a, y, cw + c, (col if abs(a) + abs(c) != 1 else 'white' if col != 'white' else 'gray') + '_carpet')

    # ---- outside
    def climb(s):
        """Ivy from the ground up one side of the house."""
        f, st, rng = s.f, s.st, s.rng; d, run = rng.choice([q for q in s.runs(s.P[0]) if len(q[1]) > 3]); (du, dw), leaf = STEP[d], rng.choice(st['ivyleaf']); c = rng.choice([0, len(run) - 1]); tall = rng.randint(3, s.B)
        for k, (u, w) in enumerate(run):
            q = abs(k - c); top = tall - q * rng.uniform(1.4, 2.6)
            for y in range(1, int(top) + 1):
                if rng.random() < .86 and 'glass' not in f.get(u, y, w) and 'door' not in f.get(u, y, w) and (u, w) != s.door and solid(f.get(u, y, w)) and abs(u - s.door[0]) + (0 if d == 'north' else 9) > 1: f.put(u + du, y, w + dw, leaf + LEAF)
    def yard(s):
        f, st, rng = s.f, s.st, s.rng
        for d, run in s.runs(s.P[0]):
            if d != 'north' or run[0][1] != 0: continue
            k = 0
            while k < len(run):
                u, w = run[k]
                if abs(u - s.door[0]) < 2 or not f.free(u, 1, w - 1) or f.free(u, 0, w - 1): k += 1; continue
                q = rng.random(); two = k + 1 < len(run) and abs(run[k + 1][0] - s.door[0]) > 1 and f.free(u + 1, 1, w - 1) and not f.free(u + 1, 0, w - 1)
                if q < .12 and two: f.set(u, 1, w - 1, f'{stairs(s.wood)}[facing=south,half=bottom]'); f.set(u + 1, 1, w - 1, f'{stairs(s.wood)}[facing=south,half=bottom]'); k += 1
                elif q < .22 and two: [f.put(u + a, 1 + b, w - 1, f"{s.wood}_log[axis=z]") for a in (0, 1) for b in (0, 1) if b == 0 or rng.random() < .7]; k += 1
                elif q < .34: f.set(u, 1, w - 1, 'barrel[facing=up]'); rng.random() < .5 and f.put(u, 2, w - 1, rng.choice(st['pots'] + [st['light']]))
                elif q < .50: f.set(u, 1, w - 1, rng.choice(st['bush']) + LEAF)
                elif q < .56: f.set(u, 1, w - 1, 'decorated_pot[facing=north]')
                elif q < .60: f.set(u, 1, w - 1, 'water_cauldron[level=3]')
                k += 1


def home(T, x, z, y, r, W, D, floors, st, rng, what=None, sign=None, **k): return Home(T, x, z, y, r, W, D, floors, st, rng, what, sign, **k)


# ---- the looks of the towns ------------------------------------------------------------------------------------------
PLASTER = {'white': ['calcite', 'calcite', 'calcite', 'smooth_quartz', 'polished_diorite'], 'cream': ['smooth_sandstone', 'smooth_sandstone', 'smooth_sandstone', 'birch_planks'], 'pale': ['stripped_pale_oak_wood', 'stripped_pale_oak_wood', 'pale_oak_planks', 'calcite'], 'rose': ['white_terracotta', 'white_terracotta', 'white_terracotta', 'pink_terracotta'], 'ochre': ['polished_sulfur', 'sulfur', 'polished_sulfur', 'sulfur_bricks'],
           'mud': ['packed_mud', 'packed_mud', 'mud_bricks', 'packed_mud'], 'brick': ['bricks', 'bricks', 'cinnabar_bricks', 'granite'], 'sea': ['light_blue_terracotta', 'light_blue_terracotta', 'cyan_terracotta', 'light_blue_terracotta'], 'grey': ['stone_bricks', 'andesite', 'stone_bricks', 'polished_andesite'], 'blush': ['cherry_planks', 'cherry_planks', 'stripped_cherry_wood', 'cherry_planks'], 'bone': ['mushroom_stem', 'bone_block[axis=y]', 'mushroom_stem', 'calcite']}
ROOF = {'red': ['brick', 'brick', 'cinnabar_brick', 'brick', 'granite'], 'ruby': ['cinnabar_brick', 'cinnabar_brick', 'brick', 'polished_cinnabar'], 'slate': ['deepslate_tile', 'deepslate_tile', 'deepslate_brick', 'cobbled_deepslate'], 'wood': ['dark_oak', 'dark_oak', 'spruce', 'dark_oak'], 'shingle': ['spruce', 'spruce', 'dark_oak', 'spruce'], 'teal': ['dark_prismarine', 'dark_prismarine', 'warped', 'dark_prismarine'], 'verdigris': ['waxed_oxidized_cut_copper', 'waxed_oxidized_cut_copper', 'waxed_weathered_cut_copper', 'dark_prismarine'], 'sea': ['prismarine_brick', 'dark_prismarine', 'prismarine_brick', 'waxed_oxidized_cut_copper'],
        'copper': ['waxed_cut_copper', 'waxed_exposed_cut_copper', 'waxed_cut_copper'], 'moss': ['mossy_cobblestone', 'warped', 'mossy_stone_brick', 'waxed_weathered_cut_copper'], 'plum': ['purpur', 'purpur', 'purpur', 'polished_granite'], 'pale': ['quartz', 'smooth_quartz', 'diorite']}
P_, R_ = PLASTER, ROOF
TIMBER = [('dark_oak_log', 'stripped_dark_oak_log', 'dark_oak', 'spruce'), ('dark_oak_log', 'stripped_dark_oak_log', 'dark_oak', 'spruce'), ('spruce_log', 'stripped_spruce_log', 'spruce', 'dark_oak'), ('stripped_spruce_log', 'stripped_spruce_log', 'spruce', 'oak'), ('stripped_dark_oak_log', 'dark_oak_log', 'spruce', 'dark_oak')]
LOOKS = {
    'old': look(timber=TIMBER, plaster=[P_['white'], P_['cream'], P_['ochre'], P_['rose'], P_['bone'], P_['brick'], P_['mud']], roof=[R_['red'], R_['red'], R_['ruby'], R_['shingle'], R_['wood'], R_['slate']]),
    'middle': look(plaster=[P_['white'], P_['pale'], P_['bone'], P_['sea'], P_['cream']], frame='spruce_log', beam='stripped_spruce_log', trim='spruce', roof=[R_['teal'], R_['teal'], R_['slate'], R_['red'], R_['verdigris']], base=['stone_bricks', 'stone_bricks', 'andesite', 'polished_andesite', 'stone_bricks'], stone=.35, wood='dark_oak', slopes=['bell', 'steep', 'plain'], chimney=['stone_bricks', 'andesite', 'bricks']),
    'high': look(plaster=[P_['white'], P_['pale'], P_['white']], frame='stripped_dark_oak_log', beam='stripped_dark_oak_log', trim='dark_oak', roof=[R_['verdigris'], R_['teal'], R_['sea']], base=['diorite', 'calcite', 'polished_diorite', 'calcite', 'polished_diorite'], quoin='polished_andesite', course='polished_diorite', stone=.6, wood='dark_oak', slopes=['bell', 'steep'], chimney=['polished_andesite', 'polished_diorite'], ivyleaf=['flowering_azalea_leaves', 'cherry_leaves'], fancy=1.3),
    'quay': look(plaster=[P_['sea'], P_['white'], ['spruce_planks', 'spruce_planks', 'stripped_spruce_wood'], P_['bone'], P_['rose']], frame='spruce_log', beam='stripped_dark_oak_log', trim='dark_oak', roof=[R_['shingle'], R_['slate'], R_['red'], R_['sea']], slopes=['plain', 'barn', 'bell'], stone=.15, ivy=.1),
    'frost': look(bush=['spruce_leaves'], upper='log', frame='spruce_log', beam='stripped_spruce_log', trim='dark_oak', plaster=[['spruce_planks']], roof=[R_['shingle'], R_['wood']], base=['cobbled_deepslate', 'cobblestone', 'cobblestone', 'stone', 'andesite'], slopes=['steep', 'steep', 'bell'], stone=.12, chimney=['cobblestone', 'cobbled_deepslate', 'stone'], glass='yellow_stained_glass_pane', ivy=0, awn=['brown', 'red', 'white'], pots=['potted_fern', 'potted_red_mushroom', 'potted_spruce_sapling', 'potted_blue_orchid'], bed=['white', 'brown', 'light_blue'], smoke=.95, quoin='polished_deepslate'),
    'sylva': look(plaster=[P_['pale'], ['stripped_birch_wood', 'stripped_birch_wood', 'birch_planks'], P_['bone']], frame='oak_log', beam='stripped_oak_log', trim='oak', wood='oak', door='oak', floor='oak_planks', roof=[R_['moss'], R_['verdigris'], R_['teal']], base=['mossy_cobblestone', 'mossy_stone_bricks', 'mossy_cobblestone', 'tuff_bricks', 'cobblestone'], slopes=['bell', 'steep', 'bell'], stone=.1, chimney=['mossy_cobblestone', 'cobblestone'], ivy=.85, ivyleaf=['oak_leaves', 'flowering_azalea_leaves', 'azalea_leaves'], quoin='mossy_stone_bricks', course='mossy_stone_brick'),
    'aeria': look(plaster=[P_['white'], P_['blush'], P_['pale'], P_['white']], frame='stripped_birch_log', beam='stripped_birch_log', trim='birch', wood='birch', door='birch', floor='birch_planks', roof=[R_['plum'], R_['plum'], R_['verdigris'], R_['sea']], base=['polished_diorite', 'calcite', 'calcite', 'smooth_quartz'], quoin='purpur_pillar[axis=y]', course='smooth_quartz', slopes=['steep', 'bell'], stone=.35, chimney=['quartz_bricks', 'polished_diorite'], ivy=.5, ivyleaf=['cherry_leaves', 'flowering_azalea_leaves'], glass='light_blue_stained_glass_pane', fancy=1.3, awn=['magenta', 'light_blue', 'pink', 'purple'], bed=['magenta', 'light_blue', 'white']),
    'karak': look(bush=['spruce_leaves', 'azalea_leaves'], plaster=[P_['grey']], frame='polished_basalt', beam='stripped_dark_oak_log', trim='dark_oak', wood='dark_oak', door='spruce', floor='polished_andesite', roof=[R_['copper'], R_['slate'], R_['copper']], base=['cobbled_deepslate', 'deepslate_bricks', 'tuff_bricks', 'polished_tuff', 'stone_bricks'], quoin='waxed_chiseled_copper', course='deepslate_brick', slopes=['soft', 'plain'], stone=1, chimney=['deepslate_bricks', 'polished_blackstone_bricks'], glass='orange_stained_glass_pane', ivy=0, awn=['orange', 'brown', 'gray'], pots=['potted_brown_mushroom', 'potted_fern', 'lantern'], light='lantern', smoke=1, bed=['orange', 'gray', 'brown']),
    'hanabi': look(plaster=[P_['white'], P_['bone'], P_['white'], P_['blush']], frame='dark_oak_log', beam='stripped_dark_oak_log', trim='dark_oak', wood='spruce', door='spruce', floor='spruce_planks', timber=[('dark_oak_log', 'stripped_dark_oak_log', 'dark_oak', 'spruce'), ('spruce_log', 'stripped_spruce_log', 'spruce', 'dark_oak'), ('mangrove_log', 'stripped_mangrove_log', 'mangrove', 'dark_oak')], roof=[R_['slate'], R_['slate'], ['deepslate_tile', 'deepslate_tile', 'polished_blackstone_brick'], R_['teal']], base=['stone_bricks', 'polished_andesite', 'stone_bricks', 'andesite'], stone=0, jetty=0, ivy=.12, ivyleaf=['cherry_leaves'], slopes=['soft', 'soft', 'plain'], kinds=['eaves', 'eaves', 'gable'], over=2, glass='white_stained_glass_pane', chimney=['stone_bricks', 'andesite'], smoke=.3, fancy=0, awn=['red', 'pink', 'white'], bed=['white', 'pink', 'red'], pots=['potted_bamboo', 'potted_cherry_sapling', 'potted_pink_tulip', 'potted_fern', 'potted_azalea_bush']),
    'zahra': look(plaster=[P_['cream']], frame='stripped_acacia_log', beam='stripped_acacia_log', trim='acacia', wood='acacia', door='acacia', floor='acacia_planks', glass='cyan_stained_glass_pane', bed=['orange', 'red', 'cyan', 'yellow'], pots=['potted_cactus', 'potted_dead_bush', 'potted_orange_tulip', 'potted_allium', 'potted_cactus'], light='lantern', awn=['orange', 'red', 'cyan', 'yellow', 'purple', 'magenta']),
}


if __name__ == '__main__':
    # a street of samples: python homes.py <out folder> <look>[,look...]
    looks = sys.argv[2].split(','); T = Town('sample', 'x', 176, 48 * len(looks), 50, 120, None); T.v[:, :, :12] = T.id('stone'); T.box(0, 62, 0, 175, 62, 48 * len(looks), 'stone_bricks'); T.meta['stone'] = [1, 63, 1]
    for k, l in enumerate(looks):
        rng = random.Random(3 + k); x = 4
        for i, (W, D, n, kind, what) in enumerate(((9, 11, 2, 'gable', None), (13, 11, 2, 'wing', None), (11, 9, 2, 'eaves', 'shop'), (9, 9, 3, 'gable', None), (13, 13, 3, 'turret', None), (15, 13, 3, 'wing', 'inn'), (7, 9, 2, None, None), (11, 11, 3, 'eaves', None), (13, 11, 2, None, 'smith'), (9, 7, 1, None, None), (7, 7, 2, None, None))):
            (exec('from afar import *') if i == 0 else None, (globals()['adobe'] if l == 'zahra' else globals()['machiya'] if l == 'hanabi' else home)(T, x, 48 * k + 18, 62, 0, W, D, n, LOOKS[l], rng, what, '여관' if what == 'inn' else None, kind=kind)); x += W + 3
    T.join(); T.save(sys.argv[1] + '/sample.town')
