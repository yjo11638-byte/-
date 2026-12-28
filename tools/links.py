"""The sounds of combinations: 36 links (one for every ordered pair of skills) and 6 notes (one per skill).
A link is the second skill's own sound, coloured by the first: its spectrum, its rhythm, its attack,
and a tone that glides from the first skill's note to the second's. A chant's notes make its melody.
Everything is derived from the sounds of foley.py. Run after it. Requires NumPy and ffmpeg.
python links.py [folder]   writes somewhere else for a look
"""
from pathlib import Path
import subprocess, sys
import numpy as np

here = Path(__file__).resolve().parent
sounds = here.parent / 'src/main/resources/assets/aetherfall/sounds'
rate = 48000
# D minor pentatonic: any order of skills stays in tune.
NOTE = {2: 0, 5: 3, 4: 5, 3: 7, 6: 10, 1: 12}
BASE = 587.33

def pitch(skill): return BASE * 2 ** (NOTE[skill] / 12)

def read(path):
    raw = subprocess.run(['ffmpeg', '-loglevel', 'error', '-i', str(path), '-f', 'f32le', '-ac', '1', '-ar', str(rate), '-'],
                         capture_output=True, check=True).stdout
    return np.frombuffer(raw, '<f4').astype(float)

def write(path, y, quality='6'):
    assert np.isfinite(y).all() and np.max(np.abs(y)) < 1
    subprocess.run(['ffmpeg', '-loglevel', 'error', '-y', '-f', 's16le', '-ar', str(rate), '-ac', '1', '-i', '-',
                    '-map_metadata', '-1', '-fflags', '+bitexact', '-flags:a', '+bitexact', '-c:a', 'libvorbis', '-q:a', quality, str(path)],
                   input=(y * 32760).astype('<i2').tobytes(), check=True)

def weigh(x):
    """Energy as the ear weighs it: little of the lowest bass, a little more of the presence range."""
    f = np.fft.rfftfreq(len(x), 1 / rate); s = np.abs(np.fft.rfft(x)) ** 2 / len(x)
    k = f ** 2 / (f ** 2 + 60. ** 2) * (1 + .58 * f ** 2 / (f ** 2 + 1500. ** 2)) ** 2
    return np.sum(s * k)

def follow(x, seconds):
    """Smooth amplitude envelope."""
    n = max(3, int(seconds * rate) | 1); w = np.hanning(n); w /= w.sum()
    return np.sqrt(np.maximum(1e-9, np.convolve(x * x, w, 'same')))

def spectrum(x, f):
    """Average spectrum smoothed over a third of an octave, read at the frequencies f."""
    n = 4096; hop = 1024; win = np.hanning(n); x = np.pad(x, (0, n)); acc = 0
    for i in range(0, len(x) - n, hop): acc = acc + np.abs(np.fft.rfft(x[i:i + n] * win)) ** 2
    axis = np.fft.rfftfreq(n, 1 / rate); grid = np.geomspace(30, 20000, 120); level = []
    for g in grid:
        w = np.exp(-(np.log2(np.maximum(axis, 1) / g) / .17) ** 2); level.append(np.sum(acc * w) / np.sum(w))
    return np.exp(np.interp(np.log(np.maximum(f, 30)), np.log(grid), np.log(np.array(level) + 1e-9)))

def coloured(b, a, share, most=18):
    """b with a part of a's average spectrum."""
    f = np.fft.rfftfreq(len(b), 1 / rate); h = (spectrum(a, f) / spectrum(b, f)) ** (share / 2)
    h /= np.exp(np.mean(np.log(h[(f > 80) & (f < 6000)]))); h = np.clip(h, 10 ** (-most / 20), 10 ** (most / 20))
    return np.fft.irfft(np.fft.rfft(b) * h, len(b))

def beat(a, n):
    """The quick part of a's envelope: the ticks of a clock, the blows of a volley, the turns of a whirl."""
    g = follow(a, .012) / follow(a, .16); g = g / np.mean(g); g = np.pad(g, (0, max(0, n - len(g))), constant_values=1)[:n]
    fade = np.linspace(1, 0, min(n, len(a))); g[:len(fade)] = 1 + (g[:len(fade)] - 1) * fade
    return np.clip(g, .35, 2.6)

def glide(one, two, n, at):
    """A thin tone from one note to the other, with a third partial of the second."""
    t = np.arange(n) / rate; m = 1 / (1 + np.exp(-(t - at) / .022)); f = pitch(one) * (pitch(two) / pitch(one)) ** m
    p = 2 * np.pi * np.cumsum(f) / rate; env = np.minimum(1, t / .03) * np.exp(-np.maximum(0, t - at) / .19)
    return (np.sin(p) + .32 * np.sin(2.0 * p + .4) * np.exp(-t / .16) + .16 * np.sin(3.01 * p)) * env

def link(one, two, own):
    a, b = own[one], own[two]; lead = int(.085 * rate); n = lead + len(b); y = np.zeros(n); t = np.arange(n) / rate
    # What was there is drawn in ...
    k = min(len(a), int(.24 * rate)); back = a[:k][::-1] * np.linspace(0, 1, k) ** 2.4; back = back[-lead - int(.012 * rate):]
    y[:len(back)] += back * np.minimum(1, np.linspace(1, 0, len(back)) * 8) * .62
    # ... and becomes the next thing, which keeps the colour and the rhythm of the first.
    body = coloured(b, a, .85) * beat(a, len(b)) ** .8 if one != two else b * 1.
    body *= np.sqrt(weigh(b) / weigh(body)); y[lead:] += body
    if one == two: # a skill that follows itself strikes twice, the second time a fifth higher
        d = int(.092 * rate); src = np.arange(0, len(b) - 1, 1.4983); up = np.interp(src, np.arange(len(b)), b)
        m = min(len(up), n - lead - d); y[lead + d:lead + d + m] += up[:m] * .66
    head = a[:int(.42 * rate)] * np.exp(-np.arange(min(len(a), int(.42 * rate))) / rate / .15); m = min(len(head), n - lead); y[lead:lead + m] += head[:m] * (.52 if one != two else .2)
    y += glide(one, two, n, .085 + .055) * .14
    f = np.fft.rfftfreq(n, 1 / rate); y = np.fft.irfft(np.fft.rfft(y) / np.sqrt(1 + (f / 4700) ** 6), n)
    y *= np.clip(t / .0015, 0, 1) * np.clip((n / rate - t) / .07, 0, 1)
    # As loud as the second skill is on its own.
    for _ in range(6):
        y *= np.sqrt(weigh(b) / weigh(y)); y = np.tanh(y * 1.08) / 1.08
    return np.clip(y, -.985, .985)

def note(skill):
    f0 = pitch(skill); n = int({1: .62, 2: .95, 3: .78, 4: .60, 5: .90, 6: .55}[skill] * rate); t = np.arange(n) / rate; rng = np.random.default_rng(77 + skill)
    def tone(ratio, level, decay, attack=.002, bend=0): return level * np.sin(2 * np.pi * np.cumsum(f0 * ratio * (1 + bend * np.exp(-t / .03))) / rate) * (1 - np.exp(-t / attack)) * np.exp(-t / decay)
    def air(low, high, level, attack, decay):
        f = np.fft.rfftfreq(n, 1 / rate); x = np.fft.irfft(np.fft.rfft(rng.normal(size=n)) * np.exp(-(f / high) ** 2) * (1 - np.exp(-(f / low) ** 2)), n)
        return level * x / np.std(x) / 3 * (1 - np.exp(-t / attack)) * np.exp(-t / decay)
    y = {1: lambda: tone(1, .8, .16) + tone(2.756, .30, .07) + tone(5.404, .12, .03) + air(2500, 7000, .22, .0008, .012),        # glass
         2: lambda: tone(.5, .55, .34, .03, -.05) + tone(1, .75, .26, .02, -.03) + tone(1.5, .22, .18, .03) + air(90, 500, .25, .04, .16),  # bowl
         3: lambda: tone(1, .7, .20) + tone(2.005, .34, .13) + tone(3.02, .24, .09) + tone(4.16, .13, .05) + tone(1.007, .30, .22),  # steel
         4: lambda: tone(1, .75, .13, .010, .06) + tone(2, .16, .07, .008) + air(500, 2600, .55, .012, .075),                       # breath
         5: lambda: tone(.9955, .5, .28, .018) + tone(1.0045, .5, .28, .018) + tone(2.0, .20, .18, .03) + tone(1.498, .16, .22, .04),  # two at once
         6: lambda: tone(1, .75, .13) + tone(2.41, .30, .06) + tone(3.93, .15, .035) + air(1800, 6000, .60, .0005, .005)}[skill]()       # clockwork
    wet = np.zeros(n)
    for j in range(9):
        d = int(rate * (.019 + .017 * j + rng.uniform(0, .006))); wet[d:] += y[:-d] * .13 * np.exp(-j * .22)
    y = y + wet; f = np.fft.rfftfreq(n, 1 / rate); y = np.fft.irfft(np.fft.rfft(y) / np.sqrt(1 + (f / 5200) ** 6), n)
    y *= np.clip((n / rate - t) / .09, 0, 1); y *= np.sqrt(36. / weigh(y)); return np.clip(y / max(1, np.max(np.abs(y)) / .93), -.95, .95)

if __name__ == '__main__':
    dest = Path(sys.argv[1]) if len(sys.argv) > 1 else sounds; dest.mkdir(parents=True, exist_ok=True)
    own = {k: read(sounds / f'astral_{10 + k}.ogg') for k in range(1, 7)}
    for one in range(1, 7):
        write(dest / f'note_{one}.ogg', note(one))
        for two in range(1, 7): write(dest / f'link_{one}{two}.ogg', link(one, two, own))
    print('36 links and 6 notes in', dest)
