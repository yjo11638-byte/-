"""Two sounds of long chants: "gather", in which everything is drawn into one point, and "fuse", in
which it breaks out of there. While fuse sounds, the notes of links.py ring as one chord.
And the burst of three marks, "seal": a short blow, the ring of struck metal, and half a second later its pieces.
Run after links.py. Requires NumPy and ffmpeg.   python fuse.py [folder]"""
from pathlib import Path
import sys
import numpy as np
from links import read, write, weigh, sounds, rate

def noise(n, low, high, seed):
    f = np.fft.rfftfreq(n, 1 / rate); x = np.random.default_rng(seed).normal(size=n)
    x = np.fft.irfft(np.fft.rfft(x) * np.exp(-(f / high) ** 2) * (1 - np.exp(-(f / low) ** 2)), n); return x / np.std(x) / 3

def room(y, seed, size=.031, level=.16, count=11):
    rng = np.random.default_rng(seed); wet = np.zeros(len(y))
    for j in range(count):
        d = int(rate * (size * (1 + .83 * j) + rng.uniform(0, .008))); wet[d:] += y[:-d] * level * np.exp(-.21 * j) * (-1) ** (j % 3 == 1)
    return y + wet

def gather():
    n = int(.30 * rate); t = np.arange(n) / rate; v = t / t[-1]; rise = v ** 2.6 * np.clip((n / rate - t) / .012, 0, 1)
    f = 98 * 2 ** (2.6 * v ** 1.7); p = 2 * np.pi * np.cumsum(f) / rate
    air = noise(n, 300, 1500, 5) * (1 - v) + noise(n, 1200, 6500, 6) * v
    return rise * (.55 * np.sin(p) + .25 * np.sin(2.003 * p) + .9 * air)

def fuse():
    n = int(1.7 * rate); t = np.arange(n) / rate
    f = 44 + 118 * np.exp(-t / .045); boom = np.sin(2 * np.pi * np.cumsum(f) / rate) * np.exp(-t / .30) * (1 - np.exp(-t / .0015))
    body = np.tanh(2.2 * boom) * .62 + noise(n, 60, 420, 8) * np.exp(-t / .16) * .75
    crack = noise(n, 1500, 9000, 9) * np.exp(-t / .020) * .95 + noise(n, 500, 3200, 10) * np.exp(-t / .075) * .55
    ring = sum(a * np.sin(2 * np.pi * 146.83 * k * t + k) * np.exp(-t / d) for k, a, d in ((1, .30, .75), (2, .26, .62), (3, .20, .55), (4.02, .12, .42), (6.03, .08, .33), (8.09, .05, .25)))
    dust = noise(n, 4200, 12000, 11) * np.exp(-t / .42) * (1 - np.exp(-t / .05)) * (.10 + .09 * np.sin(2 * np.pi * 13 * t) ** 8)
    y = room(body + crack + ring * (1 - np.exp(-t / .006)) + dust, 12); return y * np.clip((n / rate - t) / .25, 0, 1)

def seal():
    n = int(1.35 * rate); t = np.arange(n) / rate; rng = np.random.default_rng(31)
    f = 55 + 210 * np.exp(-t / .032); boom = np.sin(2 * np.pi * np.cumsum(f) / rate) * np.exp(-t / .19) * (1 - np.exp(-t / .001))
    body = np.tanh(2.8 * boom) * .80 + noise(n, 80, 620, 32) * np.exp(-t / .10) * .70
    crack = noise(n, 1900, 10500, 33) * np.exp(-t / .016) * 1.05 + noise(n, 650, 4200, 34) * np.exp(-t / .060) * .60
    bell = sum(a * np.sin(2 * np.pi * 293.66 * k * t + k) * np.exp(-t / d) for k, a, d in ((1, .30, .55), (2.01, .24, .46), (2.76, .20, .34), (4.03, .13, .28), (5.40, .11, .20), (8.93, .07, .12)))
    bits = np.zeros(n)
    for _ in range(26):
        at = .47 + abs(rng.normal(0, .13)); i = int(at * rate); s = t[:n - i]; w = 2 * np.pi * rng.uniform(2300, 7600)
        bits[i:] += rng.uniform(.05, .15) * (np.sin(w * s) + .5 * np.sin(1.51 * w * s)) * np.exp(-s / rng.uniform(.018, .075))
    y = room(body + crack + bell * (1 - np.exp(-t / .004)) + bits, 35, .023, .14); return y * np.clip((n / rate - t) / .2, 0, 1)

if __name__ == '__main__':
    dest = Path(sys.argv[1]) if len(sys.argv) > 1 else sounds; dest.mkdir(parents=True, exist_ok=True)
    loud = max(weigh(read(sounds / f'astral_{10 + k}.ogg')) for k in range(1, 7))
    for name, y, share in (('gather', gather(), .30), ('fuse', fuse(), 1.15), ('seal', seal(), 1.05)):
        for _ in range(8): y = y * np.sqrt(loud * share / weigh(y)); y = np.tanh(y * 1.08) / 1.08
        y = np.clip(y, -.985, .985); write(dest / f'{name}.ogg', y); print(name, f'{len(y) / rate:.2f}s peak {np.max(np.abs(y)):.2f} weight {weigh(y):.1f} of {loud:.1f}')
