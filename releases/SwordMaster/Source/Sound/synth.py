"""blender -b --python synth.py -- [ult] [shots]     Every sound in the mod, synthesised from nothing at 48 kHz / 16 bit.

ult_low / ult_main are mono and positional, ult_air is stereo and listener-relative. Times follow the 300 tick cast.
"""
import sys, os, wave, math, time
import numpy as np
HERE = os.path.dirname(os.path.abspath(__file__)); OUT = os.path.join(os.path.dirname(os.path.dirname(HERE)), 'Assets', 'Sounds'); os.makedirs(OUT, exist_ok=True)
SR = 48000; rng = np.random.default_rng(26); N = lambda s: int(round(s * SR)); T = lambda s: np.arange(N(s)) / SR

def band(x, lo=0, hi=1e9, soft=.25):
    """Zero-phase band-pass with raised-cosine skirts (soft = octaves)."""
    m = len(x); X = np.fft.rfft(x, 2 * m); f = np.fft.rfftfreq(2 * m, 1 / SR); l = np.log2(np.maximum(f, 1e-3)); g = np.ones_like(f)
    if lo > 0: g *= np.clip((l - math.log2(lo)) / soft + .5, 0, 1)
    if hi < SR / 2: g *= np.clip((math.log2(hi) - l) / soft + .5, 0, 1)
    return np.fft.irfft(X * g * g * (3 - 2 * g))[:m]
def nz(s): return rng.normal(size=N(s))
def env(s, *pts):
    t = T(s); x, y = zip(*pts); return np.interp(t, x, y)
def smooth(a, b, x): u = np.clip((x - a) / (b - a), 0, 1); return u * u * (3 - 2 * u)
def osc(freq, phase=0.): return np.sin(2 * np.pi * np.cumsum(freq) / SR + phase)
def hit(s, partials, seed=0, jitter=.0):
    """Struck metal/glass: (frequency, gain, decay seconds)."""
    t = T(s); r = np.random.default_rng(seed); y = np.zeros(len(t))
    for f, g, d in partials: y += g * np.sin(2 * np.pi * f * (1 + r.normal(0, jitter)) * t + r.random() * 6.28) * np.exp(-t / d)
    return y * np.minimum(1, t / .0004)
def sweepband(x, f0, f1, width=.6, blocks=64):
    """Noise whose centre frequency moves: overlapped windows, each with its own band."""
    m = len(x); h = m // blocks + 1; w = 2 * h; out = np.zeros(m + 2 * w); win = np.hanning(w + 1)[:w]
    for i in range(blocks + 1):
        a = i * h; seg = np.zeros(w); q = x[max(0, a - h):a + h]; seg[(w - len(q)) if a < h else 0:][:len(q)] = q; u = i / blocks; c = f0 * (f1 / f0) ** u; X = np.fft.rfft(seg * win); f = np.fft.rfftfreq(w, 1 / SR)
        X *= np.exp(-.5 * ((np.log2(np.maximum(f, 1)) - math.log2(c)) / width) ** 2); y = np.fft.irfft(X, w); out[a:a + w] += y
    return out[h:h + m]
def verb(x, secs, lo=90, hi=7000, pre=.012, seed=5, stereo=False):
    r = np.random.default_rng(seed); outs = []
    for c in range(2 if stereo else 1):
        t = T(secs); ir = r.normal(size=len(t)) * np.exp(-6.9 * t / secs) * np.minimum(1, t / .01); ir = band(ir, lo, hi, 1.); ir /= np.sqrt((ir ** 2).sum()); ir = np.concatenate([np.zeros(N(pre)), ir]); m = len(x) + len(ir); outs.append(np.fft.irfft(np.fft.rfft(x, m) * np.fft.rfft(ir, m), m)[:len(x)])
    return np.stack(outs, 1) if stereo else outs[0]
def put(track, t, x, g=1.):
    a = N(t); b = min(len(track), a + len(x))
    if b > a: track[a:b] += x[:b - a] * g
def sat(x, k=1.): return np.tanh(x * k) / math.tanh(k)
def write(name, x, peak=.92, norm=True):
    x = np.asarray(x); k = np.abs(x).max()
    if norm and k > 0: x = x * peak / k
    f = 48; r = np.linspace(1, 0, f); x = x.copy(); x[-f:] *= r[:, None] if x.ndim == 2 else r
    with wave.open(os.path.join(OUT, name + '.wav'), 'wb') as w: w.setnchannels(x.ndim); w.setsampwidth(2); w.setframerate(SR); w.writeframes((np.clip(x, -1, 1) * 32767).astype('<i2').tobytes())
    print('WAV %-10s %.2fs ch%d rms %.3f' % (name, len(x) / SR, x.ndim, np.sqrt((x ** 2).mean())))
def crackle(s, rate, lo=1800, hi=9000, seed=1):
    r = np.random.default_rng(seed); y = np.zeros(N(s)); t = 0
    while True:
        t += r.exponential(1 / rate)
        if t >= s - .03: break
        l = r.uniform(.002, .02); q = r.normal(size=N(l)) * np.exp(-T(l) / (l * .3)); put(y, t, q, r.uniform(.2, 1) ** 2)
    return band(y, lo, hi, .6)
def tinkle(f, s=.7, seed=0): return hit(s, [(f, 1, .22), (f * 2.76, .5, .12), (f * 5.4, .28, .06), (f * 1.003, .6, .3)], seed)

def ult():
    L = 15.; low, main = np.zeros(N(L)), np.zeros(N(L)); air = np.zeros((N(L), 2)); tt = T(L)
    # I  breath and leather
    for a, d, g, f in ((.10, .62, .055, (900, 1500)), (.82, .62, .040, (1100, 600))):
        put(main, a, sweepband(nz(d), *f, .55) * np.sin(np.pi * np.clip(T(d) / d, 0, 1)) ** 1.6, g * 2.2)
    for a in (.22, .30, .345, .41, .95, 1.04, 1.10, 1.17): l = .05; put(main, a, band(nz(l), 250, 1500) * np.exp(-T(l) / .012), .10)
    put(main, .8, crackle(.72, 26, 1500, 5000, 3) * smooth(0, .7, T(.72)), .10)
    # II  release
    s = 2.6; t = T(s); f = 30 + 74 * np.exp(-t / .16); boom = sat(osc(f) * np.exp(-t / .62), 2.2); put(low, 1.5, boom, .95)
    put(main, 1.5, band(nz(1.4), 70, 900) * np.exp(-T(1.4) / .22), 1.25); put(main, 1.5, band(nz(.25), 900, 9000) * np.exp(-T(.25) / .028), .85)
    q = nz(3.2); w = sweepband(q, 260, 1500, .8) * env(3.2, (0, 0), (.5, .5), (1.6, 1), (2.5, .9), (3.2, 0)) * (1 + .5 * np.sin(2 * np.pi * 1.7 * T(3.2) + 2 * np.sin(2 * np.pi * .6 * T(3.2)))); put(main, 1.65, w, .55)
    s = 3.3; t = T(s); y = 0
    for i, (m, g) in enumerate(((1, 1), (1.4983, .7), (2.003, .5), (3.01, .28), (4.02, .16))):
        for d in (-.004, .0035): y = y + g * osc(55 * 2 ** (t / s) * m * (1 + d) * (1 + .003 * np.sin(2 * np.pi * (4.1 + i) * t)), i)
    y = sat(y * .4, 1.6) * env(s, (0, 0), (.6, .5), (2.2, 1), (s, 0)); put(main, 1.7, y, .40); put(low, 1.7, band(y, 0, 170), .5)
    put(main, 1.9, crackle(2.6, 34, 1600, 9500, 8), .55)
    for a in (2.02, 2.31, 2.77, 3.02, 3.35, 3.71): put(main, a, band(nz(.16), 700, 9000) * np.exp(-T(.16) / .03) * (1 + np.sign(osc(np.full(N(.16), 120.)))), .30)
    put(low, 3.0, osc(38 + 20 * np.exp(-T(1.2) / .1)) * np.exp(-T(1.2) / .35), .6)
    # III  the blade grows: six reversed swells, each a step brighter
    for i, a in enumerate((4., 4.5, 5., 5.5, 6., 6.5)):
        d = .62; t = T(d); e = smooth(0, d, t) ** 3 * np.where(t > d - .02, (d - t) / .02, 1); put(main, a - d + .06, sweepband(nz(d), 300 + 90 * i, 1500 + 700 * i, .5) * e, .8 + .05 * i)
        f0 = 98 * 2 ** ([0, 3, 5, 7, 10, 12][i] / 12); put(main, a, hit(1.6, [(f0 * k, g, dd) for k, g, dd in ((1, .8, .7), (2.01, .6, .6), (3.02, .35, .4), (5.43, .22, .3), (8.93, .12, .2))], i), .22)
        put(low, a, osc(44 + 30 * np.exp(-T(.6) / .06)) * np.exp(-T(.6) / .16), .40 + .06 * i)
    s = 3.1; t = T(s); y = sum(g * osc((220 * m) * (1 + .002 * np.sin(2 * np.pi * r * t))) for m, g, r in ((1, 1, 5.2), (1.5, .6, 4.7), (2.756, .4, 6.1), (5.404, .22, 7.3))) * env(s, (0, 0), (1.6, .5), (2.4, 1), (s, .5)); put(main, 4.1, y * (.75 + .25 * np.sin(2 * np.pi * 9 * t) * smooth(1.5, 2.6, t)), .13)
    # IV  compression: everything climbs and narrows
    s = 2.0; t = T(s); u = t / s; f = 230 * 2 ** (4.2 * u ** 1.25); y = (osc(f) + .6 * osc(f * 1.007) + .35 * osc(f * 2.003) + .25 * osc(f * .5)) * env(s, (0, .5), (1.2, .9), (1.72, 1), (1.98, 0), (2, 0)); put(main, 6.5, y * (1 - .55 * u), .24)
    put(main, 6.5, sweepband(nz(s), 700, 7500, .32) * env(s, (0, .3), (1.5, 1), (1.95, 0), (2, 0)), .75); put(low, 6.5, osc(62 * 2 ** (-1.0 * u)) * (1 - u) ** 1.4, .55)
    put(main, 6.6, crackle(1.8, 60, 3000, 12000, 21) * env(1.8, (0, .3), (1.4, 1), (1.8, 0)), .45)
    put(main, 7.80, sweepband(nz(.46), 2400, 5200, .5) * env(.46, (0, 0), (.06, 1), (.36, .6), (.46, 0)), .16); put(main, 8.26, hit(.2, [(900, 1, .02), (2100, .5, .015)], 4), .05)
    # V  no mind: a thread of sound, one crystal
    put(main, 8.5, osc(np.full(N(1.), 5870.)) * env(1., (0, 0), (.2, 1), (.9, .7), (1, 0)), .006); put(main, 9.20, tinkle(3950, .35, 2), .030); put(main, 9.50, tinkle(4700, .5, 3), .10)
    # VI  draw
    put(main, 9.525, sweepband(nz(.075), 2600, 9500, .5) * env(.075, (0, .2), (.06, 1), (.075, 0)), 1.0)
    put(main, 9.565, hit(1.1, [(2870, .9, .16), (4310, .8, .13), (6120, .6, .10), (8350, .45, .07), (10900, .25, .05), (2893, .5, .25)], 6), .26)
    d = .20; put(main, 9.555, sweepband(nz(d), 5200, 420, .7) * env(d, (0, 0), (.035, 1), (.07, .55), (d, 0)), 1.9); put(main, 9.592, band(nz(.05), 1500, 16000) * np.exp(-T(.05) / .006), .9); put(low, 9.59, osc(120 * np.exp(-T(.25) / .12) + 34) * np.exp(-T(.25) / .06), .40)
    for i, a in enumerate((9.93, 10.005, 10.08, 10.23)): put(main, a, band(nz(.03), 3500, 14000) * np.exp(-T(.03) / .003) + tinkle(6100 + 900 * i, .03, i) * .3, .10)
    put(main, 10.36, sweepband(nz(.18), 700, 1500, .6) * np.sin(np.pi * T(.18) / .18) ** 2, .10)
    d = .385; t = T(d); scr = sweepband(nz(d), 2300, 6200, .42) * (.65 + .35 * np.sin(2 * np.pi * (140 + 120 * t / d) * t)) * env(d, (0, 0), (.03, 1), (.27, .75), (.36, .25), (d, 0)); put(main, 10.57, scr, .42); put(main, 10.57, hit(.4, [(3270, .7, .12), (5190, .5, .1)], 9), .035)
    # the click: guard meets mouth at 11.000, two contacts 7 ms apart, nothing around it
    click = hit(.9, [(1830, 1., .035), (2960, .95, .11), (4420, .85, .16), (6680, .55, .10), (9150, .35, .06), (2975, .5, .24)], 12); put(main, 10.993, band(nz(.006), 1500, 16000) * np.exp(-T(.006) / .0012), .55); put(main, 11.0, click, .40); put(main, 11.0, band(nz(.012), 900, 15000) * np.exp(-T(.012) / .0018), 1.1); put(main, 11.0, hit(.06, [(410, 1, .012)], 1), .5)
    # 11.05 the world tears
    d = 1.5; t = T(d); tear = sweepband(nz(d), 6500, 260, .9) * np.exp(-t / .30) * np.minimum(1, t / .004); put(main, 11.05, sat(tear * 3, 1.5), .85)
    put(main, 11.05, crackle(1.3, 240, 2200, 13000, 31) * np.exp(-T(1.3) / .4), 1.0)
    for i in range(46): a = 11.05 + rng.exponential(.28); put(main, min(a, 12.4), tinkle(rng.uniform(1700, 7600), .4, i), rng.uniform(.02, .07))
    put(low, 11.05, sat(osc(26 + 110 * np.exp(-T(1.6) / .09)) * np.exp(-T(1.6) / .42), 2), .85)
    # 11.25 pressure wave: an N-wave, then the rush behind it
    n = N(.018); nw = np.linspace(1, -1, n); put(main, 11.25, band(np.concatenate([nw, np.zeros(N(.2))]), 25, 6000), 1.6); d = 1.5; put(main, 11.25, band(nz(d), 60, 2600) * np.exp(-T(d) / .24), 1.7); put(low, 11.25, sat(osc(24 + 66 * np.exp(-T(2.2) / .13)) * np.exp(-T(2.2) / .60), 2.4), 1.0)
    put(main, 11.3, sweepband(nz(1.5), 1400, 180, .8) * env(1.5, (0, 0), (.1, 1), (.6, .5), (1.5, 0)), 1.0)
    # 12 far detonations, rolling
    for a, g in ((12.0, 1.), (12.34, .6), (12.71, .42), (13.2, .26)): d = 1.8; put(low, a, band(nz(d), 22, 130) * np.exp(-T(d) / .42) * np.minimum(1, T(d) / .012), 2.2 * g); put(main, a, band(nz(d), 80, 420) * np.exp(-T(d) / .38) * np.minimum(1, T(d) / .02), .75 * g)
    # VII  falling crystals
    for i in range(38): a = 12.7 + 1.9 * rng.random() ** .8; put(main, a, tinkle(rng.uniform(2300, 6900), .6, 100 + i), rng.uniform(.008, .028))
    for a, f, g in ((13.98, 3520, .075), (14.09, 4699, .055), (14.23, 5274, .04)): put(main, a, tinkle(f, .8, int(f)), g)
    # space: the dry track also excites a hall, except around the silence and the click
    gate = 1 - smooth(8.30, 8.5, tt) * (1 - smooth(9.55, 9.6, tt)) * .97; dry = band(main * gate, 160, 9000); send = np.where((tt > 9.66) & (tt < 10.99), .25, 1.) * dry; hall = verb(send, 2.6, 180, 6000, .03, 11, True); mute = 1 - smooth(8.42, 8.56, tt) * (1 - smooth(9.5, 9.56, tt)); hush = 1 - .8 * smooth(10.80, 10.95, tt) * (1 - smooth(11.0, 11.03, tt)); air += hall * (mute * hush)[:, None] * .55
    wind = np.stack([band(nz(L), 200, 1400, 1.), band(nz(L), 200, 1400, 1.)], 1) * env(L, (0, 0), (1.5, 0), (2.4, .5), (4, .35), (6.4, .45), (8.2, .1), (8.5, 0), (11.05, 0), (11.35, .9), (12.6, .4), (14.8, 0), (15, 0))[:, None]; air += wind * .16
    fin = 1 - smooth(14.5, 14.98, tt); g = np.where((tt > 8.52) & (tt < 9.49), .8, 1.); main = sat(main * .62, 1.15) * fin * g; low = sat(low * .8, 1.2) * fin; air = sat(air * .8, 1.) * fin[:, None]
    write('ult_low', low, .90); write('ult_main', main, .97); write('ult_air', air, .62)

def shots():
    def swing(d, f0, f1, g=1., ring=.05, seed=0):
        e = np.sin(np.pi * np.clip(T(d) / d, 0, 1) ** .7) ** 2.2; y = sweepband(nz(d), f0, f1, .55) * e; y = y / np.abs(y).max(); y += .35 * np.roll(sweepband(nz(d), f0 * 2.6, f1 * 2.2, .4) * e, 200); r = hit(d, [(3400 + 90 * seed, 1, .12), (5230, .6, .09)], seed) * e; return y * g + r * ring
    def pad(x, s): return np.concatenate([x, np.zeros(max(0, N(s) - len(x)))])
    write('swing1', swing(.26, 520, 1500, seed=1), .7); write('swing2', swing(.28, 430, 1750, seed=2), .7); write('swing3', swing(.22, 900, 2600, seed=3), .7); write('swing4', swing(.42, 380, 1350, seed=4), .75)
    y = pad(swing(.34, 300, 1200, seed=5), .8); put(y, .10, osc(38 + 60 * np.exp(-T(.5) / .06)) * np.exp(-T(.5) / .14), .8); put(y, .11, band(nz(.4), 80, 1600) * np.exp(-T(.4) / .07), 1.2); write('swing5', y, .85)
    for i, k in enumerate((1., 1.09, .93)):
        y = hit(.8, [(1320 * k, .8, .09), (2140 * k, .9, .16), (3480 * k, .8, .13), (5050 * k, .6, .09), (7400 * k, .35, .05)], 40 + i); put(y, 0, band(nz(.05), 700, 14000) * np.exp(-T(.05) / .006), 2.4); put(y, 0, osc(70 + 120 * np.exp(-T(.2) / .02)) * np.exp(-T(.2) / .05), 1.6); put(y, .01, crackle(.35, 90, 4000, 13000, i) * np.exp(-T(.35) / .1), .8); write('hit%d' % (i + 1), y, .85)
    s = 1.1; t = T(s); y = sat(osc(60 * 2 ** (1.6 * smooth(0, .4, t))) * np.exp(-t / .5) + .5 * osc(180 * 2 ** (1.5 * smooth(0, .35, t))) * np.exp(-t / .35), 1.6) * np.minimum(1, t / .02); y += sweepband(nz(s), 350, 3600, .6) * env(s, (0, 0), (.22, 2.2), (.34, 1), (s, 0)) + crackle(s, 40, 2000, 11000, 5) * np.exp(-t / .4) * 1.4; write('aura_on', y, .8)
    s = .7; t = T(s); y = osc(240 * 2 ** (-1.4 * t / s)) * np.exp(-t / .2) * .6 + sweepband(nz(s), 2600, 300, .6) * np.exp(-t / .16) * 1.6; write('aura_off', y * np.minimum(1, t / .01), .55)
    s = 2.; t = T(s); y = sum(g * np.sin(2 * np.pi * f * t + p) for f, g, p in ((82, 1, 0), (123, .6, 1), (164.5, .5, 2), (247, .25, 3), (411.5, .14, 4))) * (1 + .18 * np.sin(2 * np.pi * 3 * t)); n = nz(s + .25); n = band(n, 500, 3200, .8); x = np.linspace(0, 1, N(.25)); loop = n[:N(s)].copy(); loop[:N(.25)] = loop[:N(.25)] * np.sqrt(x) + n[N(s):N(s) + N(.25)] * np.sqrt(1 - x); y = y * .5 + loop * .28 * (1 + .4 * np.sin(2 * np.pi * 2 * t)); y = y * .5 / np.abs(y).max()
    with wave.open(os.path.join(OUT, 'aura_loop.wav'), 'wb') as w: w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR); w.writeframes((y * 32767).astype('<i2').tobytes())
    print('WAV aura_loop')
    s = .9; t = T(s); y = sweepband(nz(s), 3800, 260, .75) * env(s, (0, 0), (.03, 1), (.16, .6), (s, 0)) * 2 + sat(osc(34 + 150 * np.exp(-t / .05)) * np.exp(-t / .16), 2) * .9; put(y, .20, band(nz(.06), 1200, 15000) * np.exp(-T(.06) / .008), 1.6); put(y, .20, hit(.5, [(3100, .5, .1), (4700, .4, .08)], 7), .5); write('dash', y, .85)
    s = .75; t = T(s); y = sweepband(nz(s), 2400, 700, .5) * env(s, (0, 0), (.04, 1), (.3, .5), (s, 0)) * 1.6 + osc(620 * 2 ** (-1.5 * t / s)) * np.exp(-t / .2) * .3; write('wave', y, .6)
    s = .75; y = pad(sweepband(nz(.24), 2400, 7200, .45) * env(.24, (0, 0), (.04, .7), (.2, 1), (.24, 0)) * 1.3, s); put(y, .20, hit(.55, [(2870, .9, .2), (4310, .8, .15), (6120, .6, .1), (8350, .4, .07)], 6), .5); write('draw', y, .6)
    s = 3.2; t = T(s); y = band(nz(s), 24, 320) * np.exp(-t / .7) * np.minimum(1, t / .02) + sat(osc(26 + 40 * np.exp(-t / .2)) * np.exp(-t / .8), 2) * .6; write('far_boom', y, .9)
    y = hit(.9, [(740, .7, .12), (1480, .8, .18), (2960, .5, .1)], 3) * .7 + pad(sweepband(nz(.3), 900, 2600, .5) * env(.3, (0, 0), (.1, 1), (.3, 0)), .9); write('level', np.concatenate([y[:N(.16)], y * .9 + np.pad(y, (0, 0))])[:N(1.)], .6)

if __name__ == '__main__':
    a = sys.argv[sys.argv.index('--') + 1:] if '--' in sys.argv else ['ult', 'shots']; t = time.time()
    for q in a: globals()[q]()
    print('SOUND %.1fs' % (time.time() - t))
