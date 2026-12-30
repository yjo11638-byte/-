"""Sounds of weakness, of the wound clock and of the collapse. "crack": a shield breaks in two. "tick": an hour of the
clock lights up. "rewind": its hands run back for one second and stop dead. "shatter": it breaks into the second blow.
"collapse": what a singularity has swallowed comes back out of one point. "gather" of fuse.py comes right before it.
Run after fuse.py. Requires NumPy and ffmpeg.   python omen.py [folder]"""
from pathlib import Path
import sys
import numpy as np
from links import read, write, weigh, sounds, rate
from fuse import noise, room

TAU = 2 * np.pi
def span(seconds): n = int(seconds * rate); return n, np.arange(n) / rate
def close(y, t, seconds): return y * np.clip((t[-1] - t) / seconds, 0, 1)
def glide(t, low, high, fall): return np.sin(TAU * np.cumsum(low + (high - low) * np.exp(-t / fall)) / rate)
def pings(n, t, rng, count, first, spread, low, high, level):
    """Splinters that fall one after the other."""
    y = np.zeros(n)
    for _ in range(count):
        i = int((first + abs(rng.normal(0, spread))) * rate)
        if i >= n - 200: continue
        s = t[:n - i]; w = TAU * rng.uniform(low, high)
        y[i:] += level * rng.uniform(.4, 1.) * (np.sin(w * s) + .45 * np.sin(1.53 * w * s) + .2 * np.sin(2.71 * w * s)) * np.exp(-s / rng.uniform(.015, .080))
    return y
def click(t, at, pitch, level, decay=.007):
    s = np.maximum(0, t - at); on = t >= at
    return on * level * (np.sin(TAU * pitch * s) + .7 * np.sin(TAU * 1.71 * pitch * s + 1) + .5 * np.sin(TAU * .23 * pitch * s)) * np.exp(-s / decay)

def crack():
    n, t = span(.62); rng = np.random.default_rng(71)
    y = noise(n, 1800, 9500, 72) * np.exp(-t / .011) * 1.1 + noise(n, 420, 2600, 73) * np.exp(-t / .034) * .7 + np.tanh(2 * glide(t, 96, 330, .018) * np.exp(-t / .055)) * .55
    for at, a in ((.043, .55), (.071, .40), (.124, .30)): s = np.maximum(0, t - at); y += (t >= at) * a * noise(n, 1500, 8000, int(at * 1e4)) * np.exp(-s / .008)
    y += sum(a * np.sin(TAU * f * t + k) * np.exp(-t / d) for k, (f, a, d) in enumerate(((1244, .16, .16), (2093, .13, .12), (3322, .10, .09), (4699, .07, .07))))
    return close(room(y + pings(n, t, rng, 9, .05, .09, 2400, 6400, .10), 74, .019, .11), t, .12)

def tick():
    n, t = span(.20)
    return close(room(click(t, 0, 1720, .8) + click(t, .046, 1290, .34, .006) + noise(n, 1500, 7000, 81) * np.exp(-t / .0035) * .5, 82, .013, .09, 6), t, .05)

def rewind():
    n, t = span(1.02); v = np.clip(t / 1., 0, 1); y = np.zeros(n); at = 0.; gap = .150
    while at < .985:                                                   # every tick is played backwards, and they come faster and faster
        i, j = int(at * rate), int(min(1., at + gap) * rate); s = np.arange(j - i) / rate; back = s[-1] - s; u = at / 1.
        y[i:j] += (.30 + .55 * u) * (np.sin(TAU * (1150 + 1500 * u) * s) + .6 * np.sin(TAU * (1980 + 2300 * u) * s)) * np.exp(-back / (.016 + .012 * (1 - u)))
        at += gap; gap = max(.020, gap * .845)
    y += np.sin(TAU * np.cumsum(147 * 2 ** (2.0 * v ** 1.6)) / rate) * v ** 2.2 * .42 + noise(n, 900, 7200, 91) * v ** 3.4 * .75 + noise(n, 180, 900, 92) * v ** 2 * .30
    return y * np.clip((1. - t) / .006, 0, 1) * np.clip(t / .01, 0, 1)

def shatter():
    n, t = span(1.45); rng = np.random.default_rng(101)
    body = np.tanh(2.4 * glide(t, 58, 236, .030) * np.exp(-t / .150) * (1 - np.exp(-t / .001))) * .72 + noise(n, 90, 700, 102) * np.exp(-t / .085) * .55
    snap = noise(n, 2100, 11000, 103) * np.exp(-t / .013) * 1.1 + noise(n, 800, 4600, 104) * np.exp(-t / .052) * .65
    bell = sum(a * np.sin(TAU * 440 * k * t + k) * np.exp(-t / d) for k, a, d in ((1, .30, .62), (1.189, .16, .55), (2.0, .22, .46), (2.76, .17, .33), (4.07, .12, .26), (5.43, .09, .18)))
    y = room(body + snap + bell * (1 - np.exp(-t / .003)) + pings(n, t, rng, 46, .03, .26, 2100, 8200, .13), 105, .025, .15)
    return close(y, t, .25)

def collapse():
    n, t = span(2.35); rng = np.random.default_rng(111)
    boom = np.tanh(2.6 * glide(t, 33, 168, .062) * np.exp(-t / .46) * (1 - np.exp(-t / .0018))) * .78 + .30 * np.sin(TAU * np.cumsum(66 + 60 * np.exp(-t / .09)) / rate) * np.exp(-t / .38)
    wash = noise(n, 45, 360, 112) * np.exp(-t / .34) * .95 + noise(n, 300, 1700, 113) * np.exp(-t / .16) * .60
    snap = noise(n, 1500, 9000, 114) * np.exp(-t / .024) * .95
    ring = sum(a * np.sin(TAU * 73.42 * k * t + k * k) * np.exp(-t / d) for k, a, d in ((1, .20, 1.05), (2, .24, .90), (3, .20, .72), (4.02, .15, .60), (5.99, .10, .44), (9.03, .06, .30)))
    after = noise(n, 60, 520, 115) * np.exp(-((t - .42) / .16) ** 2) * .34                                # the wave comes back from the ground
    y = room(boom + wash + snap + ring * (1 - np.exp(-t / .008)) + after + pings(n, t, rng, 34, .16, .42, 1500, 6200, .085), 116, .037, .17)
    return close(y, t, .4)

if __name__ == '__main__':
    dest = Path(sys.argv[1]) if len(sys.argv) > 1 else sounds; dest.mkdir(parents=True, exist_ok=True)
    loud = max(weigh(read(sounds / f'astral_{10 + k}.ogg')) for k in range(1, 7))
    for name, y, share in (('crack', crack(), .22), ('tick', tick(), .05), ('rewind', rewind(), .30), ('shatter', shatter(), .95), ('collapse', collapse(), 1.35)):
        for _ in range(8): y = y * np.sqrt(loud * share / weigh(y)); y = np.tanh(y * 1.08) / 1.08
        y = np.clip(y, -.985, .985); write(dest / f'{name}.ogg', y); print(name, f'{len(y) / rate:.2f}s peak {np.max(np.abs(y)):.2f} weight {weigh(y):.1f} of {loud:.1f}')
