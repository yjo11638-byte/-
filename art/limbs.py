"""Hugs the body of every boss with boxes, one set per bone, for everything that is swung or shot at it (Body.java).

    python limbs.py <src/main/resources> <Foes.java>      (after exporting the bodies; safe to run again)

Writes assets/aetherfall/boss/limbs.txt: name, girth in blocks, number of boxes; then bone and box, in the units of the model.
Weapons, halos and rings are never part of the body, cloth and feathers only close to it. The plain blow of a boss
(attack_range in its spawn function) reaches as far beyond the girth as fit.py lets it reach beyond the feet.
"""
import numpy as np, re, sys, os, struct
root, foes = sys.argv[1:3]
A = os.path.join(root, 'assets', 'aetherfall', 'boss'); SPAWN = os.path.join(root, 'data', 'aetherfall', 'function', 'boss')
KIND = re.findall(r'new Kind\("(\w+)", "(\w+)", "([^"]+)", "[^"]+", (\d+), 0x\w+, ([\d.]+)F\)', open(foes, encoding='utf-8').read())
WIDE = {'wither_skeleton': .7}
NEVER = re.compile(r'^held|^halo|^ring|^root$')
CLOTH = re.compile(r'^cape|^wing|^tail|^ribbon|^hair|^sash')
SKIN = .10          # blocks added all round
PRICE = .9          # blocks of air worth one more box


def load(name):
    b = open(os.path.join(A, name + '.afm'), 'rb').read(); p = 0
    def rd(f):
        nonlocal p; r = struct.unpack_from('>' + f, b, p); p += struct.calcsize('>' + f); return r
    rd('i'); n, = rd('H'); bones, par, rest = [], [], []
    for _ in range(n):
        l, = rd('B'); bones.append(b[p:p + l].decode()); p += l; par.append(rd('h')[0]); rest.append(rd('3f'))
    rd('h'); rd('9f'); m, faces, solid = rd('3i')
    def wide(sign):
        nonlocal p
        lo = np.frombuffer(b, np.uint8, m, p).astype(np.int64); hi = np.frombuffer(b, np.uint8, m, p + m).astype(np.int64); p += 2 * m
        z = lo | hi << 8; v = np.cumsum(np.where(z & 1, -((z + 1) >> 1), z >> 1))
        return ((v + 32768) % 65536) - 32768 if sign else v % 65536
    def small():
        nonlocal p
        v = np.cumsum(np.frombuffer(b, np.uint8, m, p).astype(np.int64)) % 256; p += m; return v
    x, y, z = wide(1), wide(1), wide(1); [small() for _ in range(3)]; wide(0); wide(0); r = [small() for _ in range(7)]
    n, = rd('i'); q = np.frombuffer(b, np.uint8, n, p).astype(np.int64); end = q < 128; word = np.cumsum(end) - end; first = np.r_[0, np.nonzero(end)[0][:-1] + 1]
    back = np.bincount(word, ((q & 127) << 7 * (np.arange(n) - first[word])).astype(float)).astype(np.int64); new = back == 0
    return dict(bones=bones, par=par, rest=np.array(rest), xyz=np.stack([x, y, z], 1) / 2048., r=r, quad=(np.cumsum(new) - new - back).reshape(-1, 4))


def dominant(M):
    r = M['r']; w1, w2 = r[3] / 255., r[4] / 255.; w = np.stack([1 - w1 - w2, w1, w2]); k = np.stack([r[0], r[1], r[2]]); return k[w.argmax(0), np.arange(len(r[0]))]


def spread(P, quad, gap):
    """Points all over the surface, no two further apart than gap; and the corner each one is closest to."""
    out, own = [P], [np.arange(len(P))]; c = P[quad]; edge = np.maximum(np.linalg.norm(c - np.roll(c, 1, 1), axis=2).max(1), 1e-6); need = np.ceil(edge / gap).astype(int)
    for n in range(2, min(need.max(), 60) + 1):
        q = quad[need == n] if n < 60 else quad[need >= n]
        if len(q) == 0: continue
        g = np.linspace(0, 1, n + 1); u, v = [k.ravel() for k in np.meshgrid(g, g)]; w = np.stack([(1 - u) * (1 - v), u * (1 - v), u * v, (1 - u) * v])
        out.append(np.einsum('kp,nkj->npj', w, P[q]).reshape(-1, 3)); own.append(q[:, w.argmax(0)].ravel())
    return np.concatenate(out), np.concatenate(own)


def room(lo, hi): return np.prod(np.maximum(hi - lo, .16) + 2 * SKIN, axis=-1)


def split(p, depth):
    """Cuts a cloud where the two halves leave the least air, and takes a cut back when it was not worth another box."""
    lo, hi = p.min(0), p.max(0); own = float(room(lo, hi))
    if depth == 0 or len(p) < 16 or own < 1.3 * PRICE: return own + PRICE, [(lo, hi)]
    best = None
    for ax in range(3):
        o = p[np.argsort(p[:, ax], kind='stable')]; f0, f1 = np.minimum.accumulate(o), np.maximum.accumulate(o); b0, b1 = np.minimum.accumulate(o[::-1])[::-1], np.maximum.accumulate(o[::-1])[::-1]
        t = room(f0[:-1], f1[:-1]) + room(b0[1:], b1[1:]); t[:3] = t[-3:] = np.inf; i = int(t.argmin())
        if best is None or t[i] < best[0]: best = (t[i], o[:i + 1], o[i + 1:])
    a, b = split(best[1], depth - 1), split(best[2], depth - 1)
    return (a[0] + b[0], a[1] + b[1]) if a[0] + b[0] < own + PRICE else (own + PRICE, [(lo, hi)])


def limbs(M, size):
    P, own = spread(M['xyz'] * size, M['quad'], .22); k = dominant(M)[own]; names = M['bones']; out = []; dice = np.random.default_rng(1)
    C = P[np.array([not NEVER.match(q) and not CLOTH.match(q) for q in names])[k]]; clo, chi = np.percentile(C, 2, 0), np.percentile(C, 98, 0)
    for b in sorted(set(k)):
        if NEVER.match(names[b]): continue
        p = P[k == b]
        if CLOTH.match(names[b]): p = p[np.linalg.norm(np.maximum(np.maximum(clo - p, p - chi), 0), axis=1) < 1.6]
        if len(p) < 40: continue
        if len(p) > 24000: p = p[dice.choice(len(p), 24000, False)]
        for lo, hi in split(p, 8)[1]:
            m = np.maximum((.16 - (hi - lo)) / 2, 0) + SKIN; out.append((int(b), lo - m, hi + m))
    return out


def one(job):
    i, (name, moves, ko, lv, size) = job; size = float(size); M = load(name); L = limbs(M, size); k = dominant(M); names = M['bones']; P = M['xyz'] * size
    core = np.array([not NEVER.match(names[b]) and not CLOTH.match(names[b]) and not re.match('arm|hand|shard', names[b]) for b in k]) & (P[:, 1] < 4.5)
    girth = float(np.percentile(np.hypot(P[core][:, 0], P[core][:, 2]), 80))
    f = os.path.join(SPAWN, f'spawn{i}.mcfunction'); t = open(f, encoding='utf-8').read()
    mob = re.search(r'summon minecraft:(\w+)', t).group(1); feet = WIDE.get(mob, .6) * float(re.search(r'"minecraft:scale",base:([\d.]+)', t).group(1)) / 2
    girth = min(max(girth, feet), feet + 1.9); reach = .42 * size + girth - feet + (.9 if 'held.R' in names else 0)
    n = re.sub(r'"minecraft:attack_range":\{max_reach:[\d.]+f\}', '"minecraft:attack_range":{max_reach:%.2ff}' % reach, t)
    if n != t: open(f, 'w', encoding='utf-8', newline='\n').write(n)
    lines = [f'{name} {girth:.2f} {len(L)}'] + [f'{b} ' + ' '.join('%.3f' % (v / size) for v in (*lo, *hi)) for b, lo, hi in L]
    return lines, f'{i:2} {name:12} feet {feet:.2f} girth {girth:.2f} reach {reach:.2f} boxes {len(L):3} air and all {sum(np.prod(hi - lo) for b, lo, hi in L):.0f}'


if __name__ == '__main__':
    from concurrent.futures import ProcessPoolExecutor
    with ProcessPoolExecutor(6) as pool: done = list(pool.map(one, enumerate(KIND)))
    open(os.path.join(A, 'limbs.txt'), 'w', newline='\n').write('\n'.join(q for d in done for q in d[0]) + '\n')
    print('\n'.join(d[1] for d in done))
