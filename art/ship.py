"""blender -b --factory-startup -P art/ship.py -- <folder with the built bosses> <game assets folder> <names> [boss or folk]
Packs what build.py made for the game: the mesh with its corners in the order they are drawn and only the differences written down,
so that the jar can squeeze it."""
import os, struct, sys
import numpy as np
FROM, TO, NAMES, WHERE = (sys.argv[sys.argv.index('--') + 1:] + ['boss'])[:4]


def halves(a):
    """Differences from corner to corner, low bytes first and then the high ones."""
    a = np.asarray(a).astype(np.int64)
    d = np.diff(a, prepend=0)
    z = np.where(d < 0, -2 * d - 1, 2 * d) & 0x1FFFF
    if z.max() > 65535:                                     # wraps around inside 16 bits instead
        d = ((d + 32768) & 0xFFFF) - 32768
        z = np.where(d < 0, -2 * d - 1, 2 * d)
    return (z & 255).astype(np.uint8).tobytes() + (z >> 8).astype(np.uint8).tobytes()


def small(a):
    return (np.diff(np.asarray(a).astype(np.int64), prepend=0) & 255).astype(np.uint8).tobytes()


for name in NAMES.split(','):
    raw = open(os.path.join(FROM, 'boss', name + '.afm'), 'rb').read()
    assert raw[:4] == b'AFM2', name
    n, = struct.unpack_from('>H', raw, 4)
    at, bones = 6, []
    for _ in range(n):
        l = raw[at]
        word = raw[at + 1:at + 1 + l]
        bones.append((word, struct.unpack_from('>h3f', raw, at + 1 + l)))
        at += 1 + l + 14
    corners, = struct.unpack_from('>I', raw, at)
    row = np.dtype([('p', '>i2', 3), ('n', 'i1', 3), ('uv', '>u2', 2), ('a', 'u1'), ('b', 'u1'), ('w', 'u1'), ('c', 'u1'), ('x', 'u1'), ('metal', 'u1'), ('rough', 'u1')])
    v = np.frombuffer(raw, row, corners, at + 4)
    at += 4 + corners * row.itemsize
    faces, solid = struct.unpack_from('>II', raw, at)
    q = np.frombuffer(raw, '>u4', faces * 4, at + 8).astype(np.int64).reshape(-1, 4)
    # corners in the order of their first use, so that every index is a small step back from the newest one
    flat = q.ravel()
    _, first = np.unique(flat, return_index=True)
    order = flat[np.sort(first)]
    new = np.empty(corners, np.int64)
    new[order] = np.arange(len(order))
    v, q = v[order], new[q]
    corners = len(order)
    high = np.maximum.accumulate(np.concatenate([[-1], q.ravel()]))[:-1]
    back = high + 1 - q.ravel()                             # 0: the next new corner
    varint = bytearray()
    for k in back.tolist():
        while k > 127:
            varint.append(k & 127 | 128)
            k >>= 7
        varint.append(k)
    p = v['p'].astype(np.float64) / 2048
    words = [b[0].decode() for b in bones]
    blade, tip, base = -1, np.zeros(3), np.zeros(3)
    if 'held.R' in words:
        h = words.index('held.R')
        o = np.array(bones[h][1][1:])
        d = p - o
        far = np.linalg.norm(d, axis=1)
        ok = (v['a'] == h) & (v['w'] < 128) & (far > .5) & (d[:, 2] > 0)
        if ok.any():
            i = np.argmax(np.where(ok, far, 0))
            blade, tip = h, p[i]
            base = o + (tip - o) * .35
    low, top = p[:, 1].min(), p[:, 1].max()
    wide = np.linalg.norm(p[:, [0, 2]], axis=1).max()
    out = bytearray(b'AFM3') + struct.pack('>H', n)
    for word, rest in bones:
        out += struct.pack('>B', len(word)) + word + struct.pack('>h3f', *rest)
    out += struct.pack('>h6f3f', blade, *tip, *base, low, top, wide)
    out += struct.pack('>III', corners, faces, solid)
    for k in range(3):
        out += halves(v['p'][:, k])
    for k in range(3):
        out += small(v['n'][:, k])
    for k in range(2):
        out += halves(v['uv'][:, k])
    for k in ('a', 'b', 'c', 'w', 'x', 'metal', 'rough'):
        out += small(v[k])
    out += struct.pack('>I', len(varint)) + varint
    path = os.path.join(TO, WHERE, name + '.afm')
    os.makedirs(os.path.dirname(path), exist_ok=True)
    open(path, 'wb').write(out)
    import zlib
    print('SHIPPED %s %d corners %d quads, %.2f MB, %.2f MB squeezed, low %.2f top %.2f wide %.2f, blade %s' % (name, corners, faces, len(out) / 1e6, len(zlib.compress(bytes(out), 6)) / 1e6, low, top, wide, words[blade] if blade >= 0 else '-'), flush=True)