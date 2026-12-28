"""python art/voices.py <folder for wav files>
The murmur of the little people: no words, only soft syllables, made from a buzzing throat and three resonances."""
import math, os, sys, wave
import numpy as np

RATE = 44100
VOWEL = {'a': (800, 1250, 2700), 'o': (480, 880, 2600), 'e': (520, 1900, 2650), 'i': (330, 2300, 3000), 'u': (360, 800, 2400), 'm': (260, 1000, 2200)}


def resonate(x, f, width):
    """One moving resonance; f gives its place for every sample."""
    out = np.zeros_like(x)
    r = math.exp(-math.pi * width / RATE)
    a, b = 0.0, 0.0
    c = 2 * r * np.cos(2 * np.pi * f / RATE)
    g = (1 - r) * np.sqrt(1 - 2 * r * np.cos(4 * np.pi * f / RATE) + r * r)
    for i in range(len(x)):
        y = g[i] * x[i] + c[i] * a - r * r * b
        out[i] = y
        a, b = y, a
    return out


def say(parts, base, size, seed, breath=.05):
    """parts: (vowels from-to, seconds, pitch at start, pitch at end, loudness, soft start with closed lips)"""
    rnd = np.random.default_rng(seed)
    pitch, loud, forms = [], [], [[], [], []]
    for vowels, sec, p0, p1, amp, closed in parts:
        n = int(sec * RATE)
        t = np.linspace(0, 1, n)
        pitch.append(base * (p0 + (p1 - p0) * t))
        env = np.sin(np.pi * np.clip(t, 0, 1) ** .6) ** .7
        loud.append(env * amp * np.where(t < .22, .45, 1) if closed else env * amp)
        a, b = VOWEL[vowels[0]], VOWEL[vowels[-1]]
        for k in range(3):
            f = a[k] + (b[k] - a[k]) * t
            if closed:
                w = np.clip(t / .25, 0, 1)
                f = VOWEL['m'][k] * (1 - w) + f * w
            forms[k].append(f * size)
    pitch, loud = np.concatenate(pitch), np.concatenate(loud)
    forms = [np.concatenate(f) for f in forms]
    soft = np.ones(500) / 500
    loud = np.convolve(loud, soft, 'same')
    forms = [np.convolve(np.pad(f, 250, 'edge'), soft, 'same')[250:-250] for f in forms]
    time = np.arange(len(pitch)) / RATE
    pitch = pitch * (1 + .012 * np.sin(2 * np.pi * 5.6 * time + seed))
    phase = np.cumsum(pitch / RATE) % 1
    throat = np.where(phase < .55, np.sin(np.pi * phase / .55) ** 2, 0) - .27
    throat = np.diff(throat, prepend=throat[0]) * 12 + throat * .5 + rnd.normal(0, breath, len(time))
    out = sum(resonate(throat, f, w) * g for f, w, g in zip(forms, (90, 120, 180), (1.0, .62, .30)))
    out = out * loud
    out = np.concatenate([out, np.zeros(int(.05 * RATE))])
    return out / np.abs(out).max() * .72


def line(kind, seed):
    """A few syllables with a friendly melody."""
    rnd = np.random.default_rng(seed)
    tunes = [(1.0, 1.18), (1.12, .96, 1.22), (1.05, 1.25, .98), (1.2, 1.0), (.98, 1.12, 1.30, 1.04)]
    tune = tunes[seed % 5]
    out = []
    for i, p in enumerate(tune):
        v = ''.join(rnd.choice(list('aoeiu'), 2))
        last = i == len(tune) - 1
        out.append((v, (.19 if last else .115) + rnd.uniform(0, .03), p, p * (1.08 if last and seed % 2 else .95), 1 if i == 0 or last else .85, rnd.random() < .6))
    return out


if __name__ == '__main__':
    folder = sys.argv[1]
    os.makedirs(folder, exist_ok=True)
    made = {}
    for i in range(5):
        made[f'woman{i}'] = say(line('w', 10 + i), 318, 1.20, 10 + i)
        made[f'man{i}'] = say(line('m', 30 + i), 176, 1.04, 30 + i)
    made['yes0'] = say([('ea', .10, 1.0, 1.1, .9, True), ('ai', .20, 1.25, 1.5, 1, False)], 290, 1.18, 51)
    made['yes1'] = say([('oa', .09, 1.0, 1.05, .9, True), ('a', .10, 1.2, 1.25, .9, True), ('ei', .18, 1.45, 1.6, 1, False)], 275, 1.18, 52)
    made['no0'] = say([('uo', .13, 1.1, 1.0, 1, True), ('u', .22, .92, .74, .9, True)], 285, 1.18, 61)
    made['no1'] = say([('eo', .11, 1.15, 1.05, 1, False), ('ou', .24, .95, .72, .9, True)], 270, 1.18, 62)
    for name, x in made.items():
        with wave.open(os.path.join(folder, name + '.wav'), 'wb') as f:
            f.setnchannels(1), f.setsampwidth(2), f.setframerate(RATE)
            f.writeframes((np.clip(x, -1, 1) * 32767).astype('<i2').tobytes())
        print(name, f'{len(x) / RATE:.2f}s', 'loudness %.2f' % np.sqrt((x ** 2).mean()))
