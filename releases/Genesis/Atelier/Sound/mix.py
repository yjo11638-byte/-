"""Render two sample-synchronous mono game stems from the original Sound effect.
Python 3.10+ and NumPy. No VSTs or network access required.
"""
from pathlib import Path
import wave
import numpy as np

HERE = Path(__file__).resolve().parent
TARGET = HERE.parents[1] / "Genesis" / "assets"
RATE = 44100
N = RATE * 15
T = np.arange(N) / RATE
two_pi = 2.0 * np.pi
rng = np.random.default_rng(851001)


def smooth(a, b, t=T):
    u = np.clip((t-a) / (b-a), 0, 1)
    return u*u*(3-2*u)


def band(x, low, high, power=4):
    """Zero-phase damping at both ends of the frequency range."""
    f = np.fft.rfftfreq(len(x), 1/RATE)
    filt = 1/np.sqrt((1+(f/high)**(2*power))*(1+(low/np.maximum(0.01, f))**(2*power)))
    return np.fft.irfft(np.fft.rfft(x)*filt, n=len(x))


def timed_source():
    with wave.open(str(HERE / 'firmament.wav'), 'rb') as src:
        assert (src.getframerate(), src.getnchannels(), src.getsampwidth()) == (48000, 2, 2)
        buf = np.frombuffer(src.readframes(src.getnframes()), dtype='<i2').reshape(-1, 2)/32768
    # Move the rock rumble forward. Tighten the final intake, anchor the blast.
    source_indices = np.interp(T, [0, 1.9, 3.5, 8, 9.3, 10.35, 15],
                                  [0.46, 2.66, 3.5, 8, 9.41, 10.397, 15.047])*48000
    out = np.zeros((N, 2))
    half = 16
    for start in range(0, N, 16000):
        idx = source_indices[start:start+16000, None]
        where = np.floor(idx).astype(int) + np.arange(1-half, 1+half)
        dx = where-idx
        kernel = np.sinc(0.78*dx) * (0.5+0.5*np.cos(np.pi*dx/half))
        kernel /= kernel.sum(axis=1, keepdims=True)
        out[start:start+len(idx)] = np.einsum("ij,ijk->ik", kernel, buf[where.clip(0, len(buf)-1)])
    # Remove subsonics. Allow room for the initial hairline fracture.
    level = np.interp(T, [0, .3, 1.6, 2.4, 3.4, 5, 8, 9.3, 10.35, 13, 15],
                          [0, 19, 7, 2, .70, .67, .69, .64, 1.13, 1.52, 1.60])
    return [band(channel*level, 28, 16700) for channel in out.T]


def spray(length, low, high):
    z = band(rng.normal(size=length), low, high, 2)
    return z / np.std(z)


def tail(x, length=.96):
    """Diffuse early and late returns of the foley, kept out of the dry stem."""
    size = int(length*RATE)
    z = spray(size, 110, 6400)
    z *= np.exp(-5.0*np.arange(size)/size)
    z[:round(.032*RATE)] = 0.
    z /= np.linalg.norm(z)
    n = len(x)+size
    return np.fft.irfft(np.fft.rfft(x,n)*np.fft.rfft(z,n), n)[:len(x)]


def strike(track, when, decay, strength, low, high, attack=.001):
    j = round(when*RATE)
    stop = min(len(track), j+round(6*decay*RATE))
    t = np.arange(stop-j)/RATE
    shape = np.exp(-t/decay)*smooth(0, attack, t)*smooth(t[-1], t[-1]*.89, t)
    track[j:stop] += strength*shape*spray(len(t), low, high)


def glint(track, when, pitch, amount, decay):
    """An inharmonic cluster in the shape of a glass stress sound."""
    j = round(when*RATE)
    stop = min(len(track), j+round(6*decay*RATE))
    t = np.arange(stop-j)/RATE
    for k, gain in [(1.,1.), (1.026,.44), (1.478,.32), (2.173,.19), (3.34,.115)]:
        track[j:stop] += (gain*amount*smooth(0, .0025, t)*np.exp(-t*k/decay) *
                          np.sin(two_pi*pitch*(k*t-.00016*np.exp(-t/.016))))


def render():
    left, right = timed_source()
    center = .5*(left+right)
    space = .5*(left-right)
    bass = band(center, 25, 117, 2)
    foley, detail = np.zeros(N), np.zeros(N)
    # Filaments of light, then the irregular sound of grit rising.
    glint(detail, .21, 1831, .006, .74)
    glint(detail, .53, 3710, .0026, .59)
    strike(detail, .03, .55, .012, 140, 930, .34)
    for k in range(34):
        at = rng.uniform(.42, 2.19)
        strike(foley, at, rng.uniform(.004, .04), rng.uniform(.002, .009)*at,
               280, rng.uniform(750, 3900))
    # A deep crack at the onset of the rift. Smaller fragments shear above it.
    strike(foley, 1.81, .32, .053, 98, 430, .219)
    strike(foley, 2.015, .09, .013, 480, 6900, .007)
    strike(foley, 2.017, .49, .068, 40, 97, .127)
    for at in [2.078, 2.19, 2.263, 2.31, 2.54]:
        strike(foley, at, .067, .018, 195, rng.uniform(950,2800))
    # A distant scratch of bronze accelerates toward the alignment.
    detail += .007*spray(N, 820, 2820)*smooth(5.1,7.89)*smooth(8.01,7.89)
    glint(foley, 7.891, 823, .029, .37)
    strike(foley, 7.885, .073, .042, 390, 5600)
    strike(foley, 7.875, .14, .078, 62, 165)
    for k in range(9):
        strike(foley, rng.uniform(8.12, 8.85), .025, .024, 770, 3260)
    detail += .022*spray(N, 390, 3070)*smooth(8.28,9.22)*smooth(9.3,9.22)
    # A tiny bright pressure release is heard at the flash. The thunder is delayed.
    glint(foley, 10.006, 2251, .014, .105)
    strike(foley, 10.005, .016, .024, 1400, 9600)
    strike(foley, 10.350, .14, .091, 85, 386, .003)
    strike(foley, 10.352, .054, .046, 560, 6300)
    strike(foley, 10.385, .37, .037, 170, 1170, .048)
    for at in [10.549, 10.58, 10.79, 11.026, 11.1, 11.21, 11.5, 11.76]:
        strike(foley, at, .1, .018/(at-9.85), 240, 1820)
    for k in range(13):
        at = rng.uniform(12.03, 14.25)
        glint(detail, at, rng.uniform(1940, 4180), .003*(15-at)/3, rng.uniform(.084,.36))
    early = (foley+detail)*(T < 9.3)
    late = (foley+detail)*(T >= 10)
    echo = tail(early,1.48)*(T < 9.3) + tail(late,1.74)*(T >= 10)
    # Preserve the presence of the celestial bass at a distance.
    origin = .79*center-.18*bass + foley
    veil = .21*center+.18*bass+.32*space + detail + .24*echo
    # Do not let a reverb tail or resampler enter the rest.
    envelope = smooth(0,.05)*smooth(15,14.54)*(smooth(9.3,9.24)+smooth(10.,10.004))
    peak = np.max([np.abs(x*envelope) for x in [veil,origin,veil+origin]])
    gain = .82/peak
    for name, audio in [('veil', veil),('origin', origin)]:
        pcm = np.rint((audio*envelope*gain)*32767).astype('<i2')
        assert not pcm[round(9.30*RATE):10*RATE].any()
        TARGET.mkdir(exist_ok=True,parents=True)
        with wave.open(str(TARGET / (name+'.wav')), 'wb') as dst:
            dst.setparams((1, 2, RATE, 0, 'NONE', 'not compressed'))
            dst.writeframes(pcm.tobytes())
        print(name, len(pcm), 'samples, peak', np.max(np.abs(pcm))/32768)


if __name__ == "__main__":
    render()
