"""Aetherfall modelling kit: shapes, painted materials, rig, texture baking and export.
Everything is built facing -Y with Z up, in blocks. Run through Blender, see build.py."""
import bpy, bmesh, math, os, random, struct, zlib
from mathutils import Vector as V, Matrix, Quaternion, Euler, noise

TAU = math.tau

# ---------------------------------------------------------------- skeleton shared by every humanoid
JOINTS = {
    'root': ((0, 0, 0), None), 'pelvis': ((0, 0, 1.00), 'root'), 'spine': ((0, 0, 1.14), 'pelvis'), 'chest': ((0, 0, 1.32), 'spine'),
    'neck': ((0, 0, 1.60), 'chest'), 'head': ((0, -.01, 1.68), 'neck'),
    'clav.L': ((.07, 0, 1.53), 'chest'), 'armU.L': ((.245, 0, 1.51), 'clav.L'), 'armL.L': ((.300, .01, 1.21), 'armU.L'), 'hand.L': ((.335, -.015, .94), 'armL.L'), 'held.L': ((.345, -.03, .85), 'hand.L'),
    'thigh.L': ((.115, 0, .97), 'pelvis'), 'shin.L': ((.135, -.012, .53), 'thigh.L'), 'foot.L': ((.145, .02, .10), 'shin.L'),
    'cape1': ((0, .15, 1.50), 'chest'), 'cape2': ((0, .20, 1.08), 'cape1'), 'cape3': ((0, .23, .66), 'cape2'),
    'skirtF': ((0, -.12, .98), 'pelvis'), 'skirtB': ((0, .12, .98), 'pelvis'), 'skirt.L': ((.17, 0, .98), 'pelvis'),
    'halo': ((0, .22, 1.72), 'chest'),
}
for _k in [k for k in JOINTS if k.endswith('.L')]:
    _p, _q = JOINTS[_k]
    JOINTS[_k[:-1] + 'R'] = ((-_p[0], _p[1], _p[2]), _q[:-1] + 'R' if _q.endswith('.L') else _q)


def J(name):
    return V(JOINTS[name][0])


def lerp(a, b, t):
    return a + (b - a) * t


def spline(pts, n):
    """Catmull-Rom through the points."""
    pts = [V(p) for p in pts]
    p = [pts[0] * 2 - pts[1]] + pts + [pts[-1] * 2 - pts[-2]]
    out = []
    for k in range(n):
        s = k / (n - 1) * (len(pts) - 1)
        i = min(int(s), len(pts) - 2)
        t = s - i
        a, b, c, d = p[i], p[i + 1], p[i + 2], p[i + 3]
        out.append(.5 * ((2 * b) + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t ** 3))
    return out


def curve(pairs, t):
    """Smooth interpolation of (t, value...) rows."""
    for i in range(len(pairs) - 1):
        a, b = pairs[i], pairs[i + 1]
        if t <= b[0] or i == len(pairs) - 2:
            k = 0 if b[0] == a[0] else max(0, min(1, (t - a[0]) / (b[0] - a[0])))
            return [lerp(x, y, k) for x, y in zip(a[1:], b[1:])]


class Sculpt:
    """Collects shapes. bone: a name, or a function position -> (bone, bone, weight of the second)."""

    def __init__(self, name, joints=None):
        self.name, self.joints, self.parts, self.mirror = name, dict(joints or JOINTS), [], False
        self.move = Matrix()
        self.charts, self.stamp, self.stamps = [], None, {}   # flat pieces (width, height, detail); equal stamps share one piece

    def j(self, n):
        return V(self.joints[n][0])

    def chart(self, w, h, detail=1.0):
        self.charts.append((max(w, .004), max(h, .004), detail))
        return len(self.charts) - 1

    def add(self, bone, mat, verts, faces, smooth=True, uv=None):
        """uv: one (chart, corners) per face; left out, the faces are unfolded by direction."""
        verts = [self.move @ V(v) for v in verts]
        key = (self.stamp, mat, len(faces)) if self.stamp else None
        if key and key in self.stamps:
            uv = self.stamps[key]
        else:
            uv = uv or self.unfold(verts, faces)
            if key:
                self.stamps[key] = uv
        self.parts.append((bone, mat, verts, faces, smooth, uv))
        if self.mirror:
            flip = (lambda b: b[:-1] + ('R' if b.endswith('.L') else 'L') if b[-2:] in ('.L', '.R') else b)
            m = (lambda p, f=bone: (lambda r: (flip(r[0]), flip(r[1]), r[2]))(f(V((-p.x, p.y, p.z))))) if callable(bone) else flip(bone)
            self.parts.append((m, mat, [V((-v.x, v.y, v.z)) for v in verts], [tuple(reversed(f)) for f in faces], smooth, [(c, q[::-1]) for c, q in uv]))

    def unfold(self, verts, faces, limit=.55):
        nor, by = [], {}
        for i, f in enumerate(faces):
            n = V()
            for k in range(len(f)):
                n += verts[f[k]].cross(verts[f[(k + 1) % len(f)]])
            nor.append(n.normalized() if n.length > 1e-12 else V((0, 0, 1)))
            for k in range(len(f)):
                by.setdefault(frozenset((f[k], f[(k + 1) % len(f)])), []).append(i)
        out, seen = [None] * len(faces), set()
        for first in range(len(faces)):
            if first in seen:
                continue
            group, todo = [], [first]
            seen.add(first)
            while todo:
                i = todo.pop()
                group.append(i)
                f = faces[i]
                for k in range(len(f)):
                    for j in by[frozenset((f[k], f[(k + 1) % len(f)]))]:
                        if j not in seen and nor[j].dot(nor[first]) > limit:
                            seen.add(j)
                            todo.append(j)
            n = nor[first]
            up = max((verts[faces[first][k]] - verts[faces[first][k - 1]] for k in range(len(faces[first]))), key=lambda e: e.length)
            y = (up - n * up.dot(n))
            y = y.normalized() if y.length > 1e-9 else n.orthogonal().normalized()
            x = y.cross(n)
            pts = {v: (verts[v].dot(x), verts[v].dot(y)) for i in group for v in faces[i]}
            u0, v0 = min(q[0] for q in pts.values()), min(q[1] for q in pts.values())
            c = self.chart(max(q[0] for q in pts.values()) - u0, max(q[1] for q in pts.values()) - v0)
            for i in group:
                out[i] = (c, [(pts[v][0] - u0, pts[v][1] - v0) for v in faces[i]])
        return out


    # ---- swept shapes
    def sweep(self, bone, mat, path, radii, n=12, up=None, power=2.0, cap=(True, True), arc=None, thick=0, twist=0, smooth=True, wave=None):
        """Loft along a path. radii: (rx, ry) per point; rx runs along `up`-perpendicular X. arc: (from, to) degrees leaves an open shell."""
        path = [V(p) for p in path]
        m = len(path)
        verts, faces = [], []
        full = arc is None
        cols = n if full else n + 1
        prev = None
        for i, c in enumerate(path):
            d = (path[min(i + 1, m - 1)] - path[max(i - 1, 0)]).normalized()
            if prev is None:
                ref = V(up) if up else (V((1, 0, 0)) if abs(d.x) < .8 else V((0, 1, 0)))
                x = (ref - d * ref.dot(d)).normalized()
            else:
                x = (prev - d * prev.dot(d)).normalized()
            prev = x
            y = d.cross(x)
            rx, ry = radii[i] if isinstance(radii[i], (tuple, list)) else (radii[i], radii[i])
            tw = twist * i / max(1, m - 1)
            layers = [(rx, ry)] if full or not thick else [(rx, ry), (max(.001, rx - thick), max(.001, ry - thick))]
            for lx, ly in layers:
                for k in range(cols):
                    a = TAU * k / n if full else math.radians(lerp(arc[0], arc[1], k / n))
                    a += tw
                    ca, sa = math.cos(a), math.sin(a)
                    e = 2 / power
                    q = 1 + (wave(a, i / max(1, m - 1)) if wave else 0)
                    verts.append(c + x * (math.copysign(abs(ca) ** e, ca) * lx * q) + y * (math.copysign(abs(sa) ** e, sa) * ly * q))
        if full:
            for i in range(m - 1):
                for k in range(n):
                    a, b = i * n + k, i * n + (k + 1) % n
                    faces.append((a, b, b + n, a + n))
            if cap[0]:
                self._cap(verts, faces, list(range(n))[::-1])
            if cap[1]:
                self._cap(verts, faces, [(m - 1) * n + k for k in range(n)])
        elif not thick:
            for i in range(m - 1):
                for k in range(n):
                    a = i * cols + k
                    faces += [(a, a + 1, a + 1 + cols, a + cols)]
        else:
            row = cols * 2
            for i in range(m - 1):
                for k in range(n):
                    a = i * row + k
                    faces.append((a, a + 1, a + 1 + row, a + row))
                    b = a + cols
                    faces.append((b + row, b + 1 + row, b + 1, b))
                for a, s in ((i * row, 0), (i * row + n, 1)):
                    b = a + cols
                    faces.append((a, a + row, b + row, b) if s == 0 else (b, b + row, a + row, a))
            for k in range(n):
                a, b = k, k + cols
                faces.append((b, b + 1, a + 1, a))
                a, b = (m - 1) * row + k, (m - 1) * row + k + cols
                faces.append((a, a + 1, b + 1, b))
        ring = lambda i: (cols if full or not thick else cols * 2) * i
        girth = max(sum((verts[ring(i) + k] - verts[ring(i) + (k + 1) % cols]).length for k in range(cols if full else cols - 1)) for i in range(m))
        run = [0]
        for i in range(m - 1):
            run.append(run[-1] + max((verts[ring(i + 1) + k] - verts[ring(i) + k]).length for k in range(0, cols, max(1, cols // 6))))
        lid = [max((verts[ring(i) + k] - path[i]).length for k in range(cols)) if full and on else 0 for i, on in ((0, cap[0]), (m - 1, cap[1]))]
        lid = [min(q, girth * .3) for q in lid]
        if full or not thick:
            c = self.chart(girth, run[-1] + sum(lid))
            uv, at = [], lambda i, k: (girth * k / n, lid[0] + run[i])
            for i in range(m - 1):
                for k in range(n):
                    a, b = at(i, k), at(i, k + 1)
                    uv.append((c, [a, b, at(i + 1, k + 1), at(i + 1, k)] if full else [a, b, at(i + 1, k + 1), at(i + 1, k)]))
            if full:
                for on, i, v in ((cap[0], 0, 0), (cap[1], m - 1, lid[0] + run[-1] + lid[1])):
                    if on:
                        for k in range(0, n - 1, 2):
                            q = [at(i, k), at(i, k + 1), at(i, min(k + 2, n)), (girth * (k + 1) / n, v)]
                            if i == 0:
                                q = [at(i, n - 1 - k), at(i, n - 2 - k), at(i, max(n - 3 - k, 0)), (girth * (n - 2 - k) / n, v)]
                            uv.append((c, q))
        else:
            uv = None
        self.add(bone, mat, verts, faces, smooth, uv if uv and len(uv) == len(faces) else None)

    @staticmethod
    def _cap(verts, faces, ring):
        c = sum((verts[i] for i in ring), V()) / len(ring)
        verts.append(c)
        k = len(verts) - 1
        for i in range(0, len(ring) - 1, 2):
            faces.append((ring[i], ring[i + 1], ring[(i + 2) % len(ring)], k))

    def limb(self, bone, mat, a, b, prof, n=12, **kw):
        """prof: rows of (t, rx, ry[, forward shift])."""
        a, b = V(a), V(b)
        self.sweep(bone, mat, [a.lerp(b, r[0]) + V((0, -(r[3] if len(r) > 3 else 0), 0)) for r in prof], [(r[1], r[2]) for r in prof], n, up=kw.pop('up', (1, 0, 0)), **kw)

    def ball(self, bone, mat, c, r, n=10, rows=6, squash=(1, 1, 1), smooth=True, rot=None):
        c = V(c)
        q = Euler([math.radians(x) for x in rot]).to_matrix() if rot else Matrix.Identity(3)
        verts, faces = [], []
        for i in range(rows + 1):
            p = math.pi * i / rows
            for k in range(n):
                a = TAU * k / n
                verts.append(c + q @ V((math.sin(p) * math.cos(a) * r * squash[0], math.sin(p) * math.sin(a) * r * squash[1], -math.cos(p) * r * squash[2])))
        for i in range(rows):
            for k in range(n):
                a, b = i * n + k, i * n + (k + 1) % n
                faces.append((a, b, b + n, a + n))
        w, h = TAU * r * max(squash[:2]) * .8, math.pi * r * (squash[2] + max(squash[:2])) / 2
        ch = self.chart(w, h)
        self.add(bone, mat, verts, faces, smooth, [(ch, [(w * k / n, h * i / rows), (w * (k + 1) / n, h * i / rows), (w * (k + 1) / n, h * (i + 1) / rows), (w * k / n, h * (i + 1) / rows)]) for i in range(rows) for k in range(n)])

    def horn(self, bone, mat, pts, r0, r1=.004, n=8, seg=12, ridges=0, power=2.0, flat=1.0):
        path = spline(pts, seg)
        rad = []
        for i in range(seg):
            t = i / (seg - 1)
            r = lerp(r0, r1, t ** .85) * (1 + (ridges * (.5 if i % 2 else -.5)))
            rad.append((r, r * flat))
        self.sweep(bone, mat, path, rad, n, power=power)

    def tube(self, bone, mat, pts, r, n=6, seg=None, closed=False):
        pts = [V(p) for p in pts]
        if closed:
            pts = pts + [pts[0]]
        self.sweep(bone, mat, spline(pts, seg) if seg else pts, [r] * (seg or len(pts)), n, cap=(not closed, not closed))

    def ring(self, bone, mat, c, axis, r, w, n=24, sect=6, flat=1.0, arc=None, x=None):
        """Torus (flat < 1 squeezes it along the axis)."""
        c, axis = V(c), V(axis).normalized()
        x = V(x) if x else (V((1, 0, 0)) if abs(axis.x) < .8 else V((0, 1, 0)))
        x = (x - axis * x.dot(axis)).normalized()
        y = axis.cross(x)
        verts, faces = [], []
        span = arc or (0, 360)
        cols = n if not arc else n + 1
        for i in range(cols):
            a = math.radians(lerp(span[0], span[1], i / n))
            d = x * math.cos(a) + y * math.sin(a)
            for k in range(sect):
                b = TAU * k / sect
                verts.append(c + d * (r + math.cos(b) * w) + axis * (math.sin(b) * w * flat))
        for i in range(n):
            for k in range(sect):
                a, b = i * sect + k, i * sect + (k + 1) % sect
                e = sect if (i + 1 < cols) else -i * sect
                faces.append((a, b, b + e, a + e))
        w, h = TAU * r * (span[1] - span[0]) / 360, TAU * w * .8
        ch = self.chart(w, h)
        self.add(bone, mat, verts, faces, True, [(ch, [(w * i / n, h * k / sect), (w * i / n, h * (k + 1) / sect), (w * (i + 1) / n, h * (k + 1) / sect), (w * (i + 1) / n, h * k / sect)]) for i in range(n) for k in range(sect)])

    # ---- plates and blades
    def box(self, bone, mat, c, size, rot=(0, 0, 0), bevel=.012, taper=(1, 1)):
        c = V(c)
        q = Euler([math.radians(x) for x in rot]).to_matrix()
        bm = bmesh.new()
        bmesh.ops.create_cube(bm, size=1)
        for v in bm.verts:
            if v.co.z > 0:
                v.co.x *= taper[0]
                v.co.y *= taper[1]
            v.co = V((v.co.x * size[0], v.co.y * size[1], v.co.z * size[2]))
        if bevel:
            bmesh.ops.bevel(bm, geom=bm.edges[:], offset=min(bevel, min(size) * .45), segments=1, affect='EDGES')
        self._bm(bone, mat, bm, c, q, False)

    def _bm(self, bone, mat, bm, c, q, smooth):
        bm.verts.ensure_lookup_table()
        bm.verts.index_update()
        self.add(bone, mat, [c + q @ v.co for v in bm.verts], [tuple(v.index for v in f.verts) for f in bm.faces], smooth)
        bm.free()

    def gem(self, bone, mat, c, r, h, n=6, axis=(0, 0, 1), low=None):
        """Cut crystal: two points with a belt."""
        c, d = V(c), V(axis).normalized()
        x = (V((1, 0, 0)) if abs(d.x) < .8 else V((0, 1, 0)))
        x = (x - d * x.dot(d)).normalized()
        y = d.cross(x)
        low = h if low is None else low
        verts = [c + d * h, c - d * low]
        for z, q in ((h * .35, .82), (-low * .1, 1.0)):
            verts += [c + d * z + (x * math.cos(TAU * k / n) + y * math.sin(TAU * k / n)) * r * q for k in range(n)]
        faces = []
        for k in range(n):
            a, b = 2 + k, 2 + (k + 1) % n
            faces += [(0, a, b), (a, a + n, b + n, b), (1, b + n, a + n)]
        self.add(bone, mat, verts, faces, False)

    def slab(self, bone, mat, outline, origin, ux, uy, thick, edge=.0, inset=.25, edge_mat=None):
        """Flat plate from a 2D outline (counter-clockwise), thin at the rim and thick inside: axe heads, blades, wing plates."""
        o, ux, uy = V(origin), V(ux).normalized(), V(uy).normalized()
        w = ux.cross(uy).normalized()
        pts = [V((p[0], p[1])) for p in outline]
        n = len(pts)
        area = sum(pts[i].x * pts[(i + 1) % n].y - pts[(i + 1) % n].x * pts[i].y for i in range(n))
        if area < 0:
            pts.reverse()
        inner = []
        for i in range(n):
            a, b, c = pts[i - 1], pts[i], pts[(i + 1) % n]
            e1, e2 = (b - a).normalized(), (c - b).normalized()
            n1, n2 = V((-e1.y, e1.x)), V((-e2.y, e2.x))
            m = (n1 + n2)
            m = m.normalized() / max(.45, m.normalized().dot(n1)) if m.length > 1e-4 else n1
            inner.append(b + m * inset)
        place = lambda p, z: o + ux * p.x + uy * p.y + w * z
        rim, face = [], []
        verts = [place(p, edge) for p in pts] + [place(p, -edge) for p in pts] + [place(p, thick) for p in inner] + [place(p, -thick) for p in inner]
        for i in range(n):
            k = (i + 1) % n
            if edge > 0:
                rim.append((i + n, k + n, k, i))
            rim.append((i, k, k + 2 * n, i + 2 * n))
            rim.append((k + n, i + n, i + 3 * n, k + 3 * n))
        from mathutils.geometry import tessellate_polygon
        for t in tessellate_polygon([[V((p.x, p.y, 0)) for p in inner]]):
            q = [inner[i] for i in t]
            if (q[1] - q[0]).cross(q[2] - q[0]) < 0:
                t = t[::-1]
            face.append(tuple(i + 2 * n for i in t))
            face.append(tuple(i + 3 * n for i in t[::-1]))
        self.add(bone, edge_mat or mat, verts, rim, False)
        self.add(bone, mat, verts, face, False)

    def blade(self, bone, mat, base, tip, wide, prof, thick, edge_mat=None):
        """Diamond section blade. prof: rows of (t, half width[, sideways shift])."""
        base, tip = V(base), V(tip)
        d = (tip - base)
        x = V(wide)
        x = (x - d.normalized() * x.dot(d.normalized())).normalized()
        z = d.normalized().cross(x)
        verts, core, rim, mid, cuv, ruv = [], [], [], [], [], []
        fat = max(r[1] for r in prof)
        sides = (self.chart(fat * 2.2, d.length), self.chart(fat * 2.2, d.length))
        across = (-1, -.55, .55, 1, .55, -.55)
        for r in prof:
            c = base + d * r[0] + x * (r[2] if len(r) > 2 else 0)
            w = r[1]
            mid.append((d.length * r[0], w))
            t = thick * min(1, .25 + w / max(q[1] for q in prof))
            verts += [c - x * w, c - x * w * .55 + z * t, c + x * w * .55 + z * t, c + x * w, c + x * w * .55 - z * t, c - x * w * .55 - z * t]
        for i in range(len(prof) - 1):
            for k in range(6):
                a, b = i * 6 + k, i * 6 + (k + 1) % 6
                (core if k in (1, 4) else rim).append((a, a + 6, b + 6, b))
                p, q = across[k], across[(k + 1) % 6]
                (cuv if k in (1, 4) else ruv).append((sides[k // 3], [(fat * 1.1 + mid[j][1] * e, mid[j][0]) for j, e in ((i, p), (i + 1, p), (i + 1, q), (i, q))]))
        k = len(verts) - 6
        rim += [(0, 1, 2, 3), (0, 3, 4, 5), (k + 3, k + 2, k + 1, k), (k + 5, k + 4, k + 3, k)]
        ruv += [(sides[0], [(fat * 1.1, h)] * 4) for h in (0, 0, d.length, d.length)]
        old = self.stamp
        self.stamp = old and old + 'core'
        self.add(bone, mat, verts, core, False, cuv)
        self.stamp = old and old + 'rim'
        self.add(bone, edge_mat or mat, verts, rim, False, ruv)
        self.stamp = old

    def sheet(self, bone, mat, fn, nu, nv, thick=.008, smooth=True, fringe=None, back=None, detail=1.0):
        """Cloth: fn(u, v) -> point. Two faces and a hem. fringe(u) shortens the bottom edge."""
        grid = []
        for i in range(nv + 1):
            for k in range(nu + 1):
                v = i / nv
                u = k / nu
                if fringe:
                    v *= 1 - fringe(u) * v ** 3
                grid.append(V(fn(u, v)))
        w = nu + 1
        nor = []
        for i in range(nv + 1):
            for k in range(nu + 1):
                a = grid[i * w + min(k + 1, nu)] - grid[i * w + max(k - 1, 0)]
                b = grid[min(i + 1, nv) * w + k] - grid[max(i - 1, 0) * w + k]
                c = a.cross(b)
                nor.append(c.normalized() if c.length > 1e-9 else V((0, 1, 0)))
        m = len(grid)
        verts = [p + q * thick * .5 for p, q in zip(grid, nor)] + [p - q * thick * .5 for p, q in zip(grid, nor)]
        faces = []
        for i in range(nv):
            for k in range(nu):
                a = i * w + k
                faces += [(a, a + 1, a + 1 + w, a + w), (a + w + m, a + 1 + w + m, a + 1 + m, a + m)]
        for i in range(nv):
            a, b = i * w, i * w + nu
            faces += [(a, a + w, a + w + m, a + m), (b + m, b + w + m, b + w, b)]
        for k in range(nu):
            a, b = k, nv * w + k
            faces += [(a + m, a + 1 + m, a + 1, a), (b, b + 1, b + 1 + m, b + m)]
        wide = max(sum((grid[i * w + k + 1] - grid[i * w + k]).length for k in range(nu)) for i in range(nv + 1))
        tall = max(sum((grid[(i + 1) * w + k] - grid[i * w + k]).length for i in range(nv)) for k in (0, nu // 2, nu))
        ch = (self.chart(wide, tall, detail), self.chart(wide, tall, detail))
        at = lambda q: (wide * (q % m % w) / nu, tall * (q % m // w) / nv)
        rear = [f[0] >= m and f[2] >= m for f in faces]
        if back:
            for want, m_ in ((False, mat), (True, back)):
                fs = [f for f, r in zip(faces, rear) if r == want]
                self.add(bone, m_, verts, fs, smooth, [(ch[want], [at(q) for q in f]) for f in fs])
        else:
            self.add(bone, mat, verts, faces, smooth, [(ch[r], [at(q) for q in f]) for f, r in zip(faces, rear)])


def chain(names, joints=None, axis=2):
    """Weights that slide from bone to bone down a chain (cape, tail, tentacle)."""
    joints = joints or JOINTS
    z = [joints[n][0][axis] for n in names]

    def at(p):
        q = p[axis]
        for i in range(len(names) - 1):
            top, low = z[i], z[i + 1]
            half = abs(top - low) * .5
            if q > low + half or (axis != 2 and False):
                return names[i], names[i], 0
            if q > low - half * .6:
                return names[i], names[i + 1], max(0, min(1, (low + half - q) / (half * 1.6)))
        return names[-1], names[-1], 0
    return at


def bend(upper, lower, z, half=.05):
    """Soft joint: weight moves from upper to lower bone around height z."""
    def at(p):
        t = max(0, min(1, (z + half - p.z) / (2 * half)))
        return upper, lower, t
    return at


# ---------------------------------------------------------------- painted materials
MATS = {}
SHADE = 0
RELIEF = False
CLASS = {'metal': (.86, .36), 'mail': (.90, .46), 'cloth': (0, .94), 'leather': (0, .62), 'fur': (0, .96), 'stone': (0, .84), 'bone': (0, .58), 'skin': (0, .56)}


def rgb(h):
    h = h.lstrip('#')
    c = [int(h[i:i + 2], 16) / 255 for i in (0, 2, 4)]
    return [x / 12.92 if x <= .04045 else ((x + .055) / 1.055) ** 2.4 for x in c]


def paint(name, dark, base, light, kind='cloth', scale=9.0, edge=.5, glow=False, wear=0.0, **more):
    MATS[name] = dict(dark=rgb(dark), base=rgb(base), light=rgb(light), kind=kind, scale=scale, edge=edge, glow=glow, wear=wear, **more)


paint('steel', '#1a1f29', '#67727f', '#e3ecf4', 'metal', 14, .9, orn=0)
paint('iron', '#0d0f14', '#363b45', '#8d98a6', 'metal', 14, .8)
paint('black', '#050608', '#171a21', '#59647a', 'metal', 12, .8)
paint('lining', '#020203', '#0b0b0f', '#26262f', 'cloth', 10, .3)
paint('gold', '#3a1c06', '#b67a22', '#ffe9a0', 'metal', 12, .9)
paint('oldgold', '#1f1408', '#74561f', '#d9b968', 'metal', 12, .8, wear=.35)
paint('bronze', '#24110a', '#8a5429', '#f0b678', 'metal', 12, .9)
paint('silver', '#2a3040', '#a3b0c2', '#ffffff', 'metal', 12, 1)
paint('leather', '#150b06', '#4a2d1b', '#8c6240', 'leather', 26, .5)
paint('darkleather', '#0b0807', '#2a201c', '#5d4a40', 'leather', 26, .5)
paint('fur', '#1c130d', '#6a4d36', '#c5a684', 'fur', 40, .2)
paint('whitefur', '#5b626e', '#c0c8d2', '#ffffff', 'fur', 40, .2)
paint('bone', '#3b2d1f', '#b9a686', '#f5ecd6', 'stone', 16, .5)
paint('skin', '#4a241a', '#b57a5a', '#eab896', 'skin', 8, .15)
paint('paleskin', '#4b4657', '#b9b2bf', '#f1eef4', 'skin', 8, .15)
paint('rock', '#0e0d10', '#37333a', '#7e7883', 'stone', 8, .6)
paint('wood', '#1a0e07', '#573821', '#94683f', 'leather', 14, .4)
paint('void', '#010103', '#05060b', '#10131f', 'skin', 8, .0)


def material(name):
    key = 'af_' + name
    if key in bpy.data.materials:
        return bpy.data.materials[key]
    p = MATS[name]
    m = bpy.data.materials.new(key)
    m.use_nodes = True
    t = m.node_tree
    N, L = t.nodes, t.links
    N.clear()
    out = N.new('ShaderNodeOutputMaterial')
    em = N.new('ShaderNodeEmission')
    L.new(em.outputs[0], out.inputs[0])

    def math_(op, a, b=None, clamp=False):
        n = N.new('ShaderNodeMath')
        n.operation = op
        n.use_clamp = clamp
        for i, x in enumerate((a, b)):
            if x is None:
                continue
            if isinstance(x, (int, float)):
                n.inputs[i].default_value = x
            else:
                L.new(x, n.inputs[i])
        return n.outputs[0]

    def mix(f, a, b, mode='MIX'):
        n = N.new('ShaderNodeMix')
        n.data_type = 'RGBA'
        n.blend_type = mode
        for i, x in ((0, f), (6, a), (7, b)):
            if isinstance(x, (int, float)):
                n.inputs[i].default_value = x
            elif isinstance(x, (list, tuple)):
                n.inputs[i].default_value = (*x, 1)
            else:
                L.new(x, n.inputs[i])
        return n.outputs[2]

    def noise_(scale, detail=4, stretch=None):
        c = N.new('ShaderNodeTexCoord')
        src = c.outputs['Object']
        if stretch:
            mp = N.new('ShaderNodeMapping')
            mp.inputs['Scale'].default_value = stretch
            L.new(src, mp.inputs[0])
            src = mp.outputs[0]
        n = N.new('ShaderNodeTexNoise')
        n.inputs['Scale'].default_value = scale
        n.inputs['Detail'].default_value = detail
        L.new(src, n.inputs['Vector'])
        return n.outputs[0]

    kind = p['kind']
    if RELIEF and not p['glow']:
        return relief(name, p, m, N, L, out, em, math_, mix, noise_)
    geo = N.new('ShaderNodeNewGeometry')
    sep = N.new('ShaderNodeSeparateXYZ')
    L.new(geo.outputs['Normal'], sep.inputs[0])
    up = math_('MULTIPLY_ADD', sep.outputs[2], .5)
    up.node.inputs[2].default_value = .5
    grain = noise_(p['scale'], 5, {'metal': (1, 1, 1), 'leather': (1, 1, 1), 'fur': (1, 1, .16), 'cloth': (1, 1, .35)}.get(kind))
    fine = noise_(p['scale'] * 5, 3)
    if p['glow']:
        k = math_('MULTIPLY_ADD', grain, 1.6)
        k.node.inputs[2].default_value = -.3
        L.new(mix(math_('ADD', k, 0, True), p['base'], p['light']), em.inputs[0])
        return m
    ao = N.new('ShaderNodeAmbientOcclusion')
    ao.samples = 12
    ao.inputs['Distance'].default_value = .22
    occ = math_('POWER', ao.outputs['AO'], 1.5)
    bev = N.new('ShaderNodeBevel')
    bev.samples = 8
    bev.inputs['Radius'].default_value = .011
    dot = N.new('ShaderNodeVectorMath')
    dot.operation = 'DOT_PRODUCT'
    L.new(bev.outputs[0], dot.inputs[0])
    L.new(geo.outputs['Normal'], dot.inputs[1])
    edge = math_('MULTIPLY', math_('SUBTRACT', 1, dot.outputs['Value']), 9.0, True)
    edge = math_('MULTIPLY', edge, math_('ADD', .55, fine), True)
    # tone: painted light from above, broken up by the grain
    if kind == 'metal':
        side = math_('ABSOLUTE', sep.outputs[0])
        band = math_('POWER', math_('SUBTRACT', 1, math_('ABSOLUTE', math_('SUBTRACT', up, .66))), 5)   # soft reflection band
        tone = math_('ADD', math_('MULTIPLY', up, .42), math_('MULTIPLY', band, .38))
        tone = math_('ADD', tone, math_('MULTIPLY', math_('SUBTRACT', grain, .5), .55))
        tone = math_('ADD', tone, math_('MULTIPLY', side, -.06))
        cut = math_('MULTIPLY', math_('SUBTRACT', noise_(p['scale'] * 2.2, 2, (6, 6, .5)), .64), 9, True)
        tone = math_('ADD', tone, math_('MULTIPLY', cut, .22))
    else:
        tone = math_('ADD', math_('MULTIPLY', up, .45), math_('MULTIPLY', math_('SUBTRACT', grain, .5), {'fur': 1.5, 'stone': 1.0, 'skin': .35}.get(kind, .7)))
        tone = math_('ADD', tone, .12)
    tone = math_('MULTIPLY', tone, math_('MULTIPLY_ADD', occ, .75))
    tone.node.inputs[1].links[0].from_node.inputs[2].default_value = .25
    ramp = N.new('ShaderNodeValToRGB')
    cr = ramp.color_ramp
    cr.elements[0].position, cr.elements[0].color = .04, (*p['dark'], 1)
    cr.elements[1].position, cr.elements[1].color = .92, (*p['light'], 1)
    e = cr.elements.new(.46)
    e.color = (*p['base'], 1)
    L.new(tone, ramp.inputs[0])
    col = ramp.outputs[0]
    if p['wear']:
        w = math_('MULTIPLY', math_('SUBTRACT', noise_(p['scale'] * .6, 6), .52), 7, True)
        col = mix(math_('MULTIPLY', w, p['wear']), col, (.05, .09, .07))
    col = mix(math_('MULTIPLY', edge, p['edge'], True), col, p['light'])
    col = mix(1.0, col, mix(occ, (.30, .28, .40), (1, 1, 1)), 'MULTIPLY')
    if SHADE:                                              # big figures get darker towards the ground
        c = N.new('ShaderNodeTexCoord')
        z = N.new('ShaderNodeSeparateXYZ')
        L.new(c.outputs['Object'], z.inputs[0])
        col = mix(1.0, col, mix(math_('DIVIDE', z.outputs[2], SHADE, True), (.46, .43, .46), (1.10, 1.07, 1.02)), 'MULTIPLY')
        old = N.new('ShaderNodeHueSaturation')
        old.inputs['Saturation'].default_value = .66
        L.new(col, old.inputs['Color'])
        col = old.outputs[0]
        patch = math_('MULTIPLY', math_('SUBTRACT', noise_(3.1, 7), .50), 6, True)
        grime = math_('MULTIPLY', patch, math_('SUBTRACT', 1.15, occ), True)
        col = mix(math_('MULTIPLY', grime, .55, True), col, (.020, .015, .012))
        if kind == 'metal':
            rust = math_('MULTIPLY', math_('SUBTRACT', noise_(5.3, 8), .56), 8, True)
            col = mix(math_('MULTIPLY', rust, .55, True), col, mix(fine, (.055, .022, .010), (.21, .085, .035)))
        elif kind == 'cloth':
            streak = math_('MULTIPLY', math_('SUBTRACT', noise_(7, 5, (3, 3, .3)), .55), 5, True)
            col = mix(math_('MULTIPLY', streak, .5, True), col, (.030, .024, .020))
    L.new(col, em.inputs[0])
    return m


def ornament():
    """A tile of engraved vines: coiled stems with leaves, drawn once and pressed into every noble metal."""
    img = bpy.data.images.get('ornament')
    if img:
        return img
    import numpy as np
    n = 512
    field = np.zeros((n, n), np.float32)
    ys, xs = np.mgrid[0:n, 0:n].astype(np.float32) / n

    def stroke(pts, r0, r1):
        for i in range(len(pts) - 1):
            (ax, ay), (bx, by) = pts[i], pts[i + 1]
            r = r0 + (r1 - r0) * i / max(1, len(pts) - 1)
            for ox in (-1, 0, 1):
                for oy in (-1, 0, 1):
                    px, py = xs - ax - ox, ys - ay - oy
                    if min(ax, bx) + ox - r > 1 or max(ax, bx) + ox + r < 0 or min(ay, by) + oy - r > 1 or max(ay, by) + oy + r < 0:
                        continue
                    dx, dy = bx - ax, by - ay
                    t = np.clip((px * dx + py * dy) / (dx * dx + dy * dy + 1e-9), 0, 1)
                    d = np.sqrt((px - t * dx) ** 2 + (py - t * dy) ** 2)
                    np.maximum(field, np.clip(1 - d / r, 0, 1) ** .6, out=field)

    def coil(cx, cy, r, a0, turn, hand):
        pts = []
        for i in range(34):
            t = i / 33
            a = a0 + hand * turn * t
            q = r * (1 - t) ** .8 + .012
            pts.append((cx + math.cos(a) * q, cy + math.sin(a) * q))
        stroke(pts, .016, .007)
        for k in (5, 10, 15, 20):                          # leaves leave the stem outwards
            x, y = pts[k]
            a = a0 + hand * turn * k / 33
            for e in (0, 1):
                b = a + hand * (.5 + .5 * e)
                l = r * (.52 - .10 * e) * (1 - k / 34)
                stroke([(x, y), (x + math.cos(b) * l * .5, y + math.sin(b) * l * .5), (x + math.cos(b + hand * .7) * l, y + math.sin(b + hand * .7) * l)], .015 - .004 * e, .002)
        x, y = pts[-1]
        stroke([(x, y), (x + .001, y)], .022, .022)
    for i in range(2):
        for j in range(2):
            h = 1 if (i + j) % 2 == 0 else -1
            coil(.25 + .5 * i, .25 + .5 * j, .20, math.pi * (.5 * h + i), 9.4, h)
    stroke([(k / 40, .5 + .045 * math.sin(TAU * k / 20)) for k in range(41)], .013, .013)
    stroke([(.5 + .045 * math.sin(TAU * k / 20), k / 40) for k in range(41)], .013, .013)
    img = bpy.data.images.new('ornament', n, n, alpha=False, float_buffer=True, is_data=True)
    rgba = np.ones((n, n, 4), np.float32)
    rgba[..., 0] = rgba[..., 1] = rgba[..., 2] = field
    img.pixels.foreach_set(rgba.ravel())
    img.pack()
    return img


def relief(name, p, m, N, L, out, em, math_, mix, noise_):
    kind = p['kind']
    val = lambda x: x

    def voronoi(scale, feature='F1', stretch=None):
        c = N.new('ShaderNodeTexCoord')
        src = c.outputs['Object']
        if stretch:
            mp = N.new('ShaderNodeMapping')
            mp.inputs['Scale'].default_value = stretch
            L.new(src, mp.inputs[0])
            src = mp.outputs[0]
        bent = N.new('ShaderNodeVectorMath')                # nothing in nature cracks in straight lines
        bent.operation = 'MULTIPLY_ADD'
        wob = N.new('ShaderNodeTexNoise')
        wob.inputs['Scale'].default_value = scale * .55
        wob.inputs['Detail'].default_value = 5
        L.new(src, wob.inputs['Vector'])
        L.new(wob.outputs['Color'], bent.inputs[0])
        bent.inputs[1].default_value = (1.5 / scale,) * 3
        L.new(src, bent.inputs[2])
        src = bent.outputs[0]
        v = N.new('ShaderNodeTexVoronoi')
        v.feature = feature
        v.inputs['Scale'].default_value = scale
        L.new(src, v.inputs['Vector'])
        return v.outputs['Distance']

    def smooth(x, a, b):
        n = N.new('ShaderNodeMapRange')
        n.interpolation_type = 'SMOOTHSTEP'
        L.new(x, n.inputs['Value'])
        n.inputs['From Min'].default_value, n.inputs['From Max'].default_value = min(a, b), max(a, b)
        n.inputs['To Min'].default_value, n.inputs['To Max'].default_value = (0, 1) if a < b else (1, 0)
        return n.outputs[0]
    add = lambda *xs: xs[0] if len(xs) == 1 else math_('ADD', xs[0], add(*xs[1:]))
    mul = lambda a, b: math_('MULTIPLY', a, b)
    geo = N.new('ShaderNodeNewGeometry')
    ao = N.new('ShaderNodeAmbientOcclusion')
    ao.samples = 16
    ao.inputs['Distance'].default_value = .16
    occ = ao.outputs['AO']
    bev = N.new('ShaderNodeBevel')
    bev.samples = 8
    bev.inputs['Radius'].default_value = .010
    dot = N.new('ShaderNodeVectorMath')
    dot.operation = 'DOT_PRODUCT'
    L.new(bev.outputs[0], dot.inputs[0])
    L.new(geo.outputs['Normal'], dot.inputs[1])
    raw = mul(math_('SUBTRACT', 1, dot.outputs['Value']), 7.0)
    grain, fine = noise_(p['scale'], 6), noise_(p['scale'] * 6, 4)
    edge = math_('MULTIPLY', raw, smooth(grain, .30, .62), True)
    patch = smooth(noise_(2.3, 6), .48, .66)
    rusty = smooth(noise_(4.1, 8), .57, .70)
    carve = None
    if kind == 'metal':
        dents = voronoi(26, 'SMOOTH_F1')
        nicks = smooth(noise_(17, 3, (9, 9, .5)), .66, .74)
        t = N.new('ShaderNodeTexCoord')
        mp = N.new('ShaderNodeMapping')
        mp.inputs['Scale'].default_value = (3.6, 3.6, 3.6)
        L.new(t.outputs['Object'], mp.inputs[0])
        im = N.new('ShaderNodeTexImage')
        im.image = ornament()
        im.projection = 'BOX'
        im.projection_blend = .25
        L.new(mp.outputs[0], im.inputs[0])
        sep = N.new('ShaderNodeSeparateColor')
        L.new(im.outputs[0], sep.inputs[0])
        worn = math_('SUBTRACT', 1, mul(rusty, .8))
        carve = mul(sep.outputs[0], worn)
        height = add(mul(dents, .55), mul(carve, p.get('orn', .42)), mul(nicks, -.35), mul(mul(rusty, fine), .9), mul(fine, .08))
        deep = .0052
    elif kind == 'mail':
        c = N.new('ShaderNodeTexCoord')
        s = N.new('ShaderNodeSeparateXYZ')
        L.new(c.outputs['Object'], s.inputs[0])
        wide, tall = 30.0, 34.0
        rows = mul(s.outputs[2], tall)
        odd = mul(math_('FLOOR', math_('MODULO', math_('ADD', rows, 400), 2)), .5)
        n_ = N.new('ShaderNodeSeparateXYZ')
        L.new(geo.outputs['Normal'], n_.inputs[0])
        front = smooth(math_('ABSOLUTE', n_.outputs[0]), .60, .78)
        across = math_('ADD', mul(add(mul(s.outputs[0], math_('SUBTRACT', 1, front)), mul(s.outputs[1], front)), wide), math_('ADD', odd, 400))
        x, y = math_('SUBTRACT', math_('FRACT', across), .5), math_('SUBTRACT', math_('FRACT', math_('ADD', rows, 400)), .5)
        r = math_('SQRT', add(mul(x, x), mul(y, y)))
        height = smooth(math_('ABSOLUTE', math_('SUBTRACT', r, .40)), .15, .02)
        carve = height
        deep = .010
    elif kind == 'cloth':
        folds = noise_(5, 3, (4, 4, .45))
        weave = noise_(60, 2, (1, 1, .12))
        height = add(mul(folds, 1.3), mul(weave, .35), mul(fine, .30))
        deep = .010
    elif kind == 'leather':
        height = add(mul(voronoi(38, 'DISTANCE_TO_EDGE'), .9), mul(grain, .8), mul(fine, .3))
        deep = .006
    elif kind == 'fur':
        height = add(mul(noise_(30, 4, (1.6, 1.6, .10)), 1.6), mul(noise_(9, 3, (1, 1, .2)), .8))
        deep = .014
    elif kind == 'stone':
        some = smooth(noise_(1.9, 4), .46, .60)
        crack = math_('SUBTRACT', 1, mul(some, smooth(voronoi(p.get('crack', 4.2), 'DISTANCE_TO_EDGE'), .030, .0)))
        small = smooth(voronoi(15, 'DISTANCE_TO_EDGE'), .0, .045)
        height = add(mul(crack, .8), mul(mul(small, patch), .4), mul(grain, 1.5), mul(noise_(2.6, 8), 1.2), mul(fine, .55))
        carve = mul(crack, 1)
        deep = .011
    elif kind == 'bone':
        some = smooth(noise_(3.1, 4), .52, .64)
        crack = math_('SUBTRACT', 1, mul(some, smooth(voronoi(13, 'DISTANCE_TO_EDGE', (1, 1, .30)), .030, .0)))
        height = add(mul(crack, .55), mul(noise_(22, 4, (2, 2, .22)), .7), mul(fine, .35))
        carve = mul(crack, 1)
        deep = .007
    else:
        height = add(mul(noise_(15, 4, (1.6, 1.6, .5)), .9), mul(fine, .25))
        deep = .006
    bump = N.new('ShaderNodeBump')
    bump.inputs['Strength'].default_value = 1
    bump.inputs['Distance'].default_value = deep * p.get('deep', 1)
    L.new(height, bump.inputs['Height'])
    L.new(bev.outputs[0], bump.inputs['Normal'])
    # colour: no painted light at all, the game lights it
    tone = add(math_('MULTIPLY_ADD', grain, .62), mul(math_('SUBTRACT', fine, .5), .25))
    tone.node.inputs[0].links[0].from_node.inputs[2].default_value = .14
    if carve is not None and kind in ('metal', 'mail'):
        tone = add(tone, mul(math_('SUBTRACT', carve, .25), .34 if kind == 'metal' else .8))
    elif carve is not None:
        tone = mul(tone, math_('MULTIPLY_ADD', carve, .55))
        tone.node.inputs[1].links[0].from_node.inputs[2].default_value = .45
    ramp = N.new('ShaderNodeValToRGB')
    cr = ramp.color_ramp
    cr.elements[0].position, cr.elements[0].color = .10, (*p['dark'], 1)
    pale = p['light'] if kind != 'cloth' else [lerp(x, y, .40) for x, y in zip(p['base'], p['light'])]
    cr.elements[1].position, cr.elements[1].color = .95, (*pale, 1)
    e = cr.elements.new(.46)
    e.color = (*p['base'], 1)
    L.new(tone, ramp.inputs[0])
    col = mix(math_('MULTIPLY', edge, min(1, p['edge'] * 1.05), True), ramp.outputs[0], pale)
    dirt = smooth(occ, .92, .35)
    col = mix(math_('MULTIPLY', dirt, .80, True), col, (.012, .010, .010))
    if SHADE:
        c = N.new('ShaderNodeTexCoord')
        z = N.new('ShaderNodeSeparateXYZ')
        L.new(c.outputs['Object'], z.inputs[0])
        col = mix(1.0, col, mix(smooth(z.outputs[2], 0, SHADE), (.55, .50, .50), (1, 1, 1)), 'MULTIPLY')
        old = N.new('ShaderNodeHueSaturation')
        old.inputs['Saturation'].default_value = p.get('sat', .82)
        L.new(col, old.inputs['Color'])
        col = old.outputs[0]
        if kind == 'metal':
            col = mix(mul(rusty, .42 + .3 * p['wear']), col, mix(fine, (.050, .020, .010), (.19, .075, .030)))
        elif kind == 'cloth':
            col = mix(mul(smooth(noise_(6, 6, (3, 3, .3)), .50, .68), .55), col, (.022, .017, .015))
        elif kind != 'mail':
            col = mix(mul(patch, .28), col, (.020, .016, .014))
    if p.get('ember'):
        hot, wide, much = p['ember'], p.get('vein', .035), p.get('much', .50)
        web = voronoi(p.get('crack', 5.0), 'DISTANCE_TO_EDGE', p.get('grainy'))
        lit = smooth(noise_(p.get('patch', 1.6), 4), 1 - much - .06, 1 - much + .10)
        line, halo_ = smooth(web, wide, .0), smooth(web, wide * 3.2, .0)
        core = mul(lit, line)
        L.new(add(height, mul(core, -1.6 if kind != 'metal' else -2.2)), bump.inputs['Height'])
        col = mix(mul(lit, mul(halo_, .85)), col, (.010, .008, .008))
        fire = N.new('ShaderNodeEmission')
        fire.name = 'ember'
        a_, b_ = rgb(hot[0]), rgb(hot[1])
        L.new(mix(1.0, mix(line, a_, b_), mix(core, (0, 0, 0), (1, 1, 1)), 'MULTIPLY'), fire.inputs[0])
        L.new(add(core, mul(mul(lit, halo_), .10)), fire.inputs[1])
    L.new(col, em.inputs[0])
    dif = N.new('ShaderNodeBsdfDiffuse')
    dif.name = 'relief'
    L.new(bump.outputs[0], dif.inputs['Normal'])
    dust = N.new('ShaderNodeEmission')                     # what light never reaches
    dust.name = 'shade'
    L.new(mul(smooth(occ, .05, 1.0), math_('MULTIPLY_ADD', math_('SUBTRACT', 1, dirt), .3)), dust.inputs[0])
    dust.inputs[0].links[0].from_node.inputs[1].links[0].from_node.inputs[2].default_value = .7
    return m


# ---------------------------------------------------------------- Blender objects
def reset():
    bpy.ops.wm.read_factory_settings(use_empty=True)
    sc = bpy.context.scene
    sc.render.engine = 'CYCLES'
    prefs = bpy.context.preferences.addons['cycles'].preferences
    for kind in ('OPTIX', 'CUDA'):
        try:
            prefs.compute_device_type = kind
            prefs.get_devices()
            if any(d.type == kind for d in prefs.devices):
                for d in prefs.devices:
                    d.use = d.type == kind
                sc.cycles.device = 'GPU'
                break
        except TypeError:
            pass
    sc.cycles.samples = 24
    sc.cycles.use_denoising = False
    sc.view_settings.view_transform = 'Standard'
    return sc


def armature(joints, name='Rig'):
    a = bpy.data.armatures.new(name)
    o = bpy.data.objects.new(name, a)
    bpy.context.collection.objects.link(o)
    bpy.context.view_layer.objects.active = o
    bpy.ops.object.mode_set(mode='EDIT')
    for n, (p, q) in joints.items():
        b = a.edit_bones.new(n)
        b.head = V(p)
        kids = [V(r[0]) for r in joints.values() if r[1] == n]
        b.tail = V(p) + V((0, 0, .12))
        if len(kids) == 1 and (kids[0] - V(p)).length > .02:
            b.tail = kids[0]
        if q:
            b.parent = a.edit_bones[q]
    bpy.ops.object.mode_set(mode='OBJECT')
    return o


def pack(charts, size, pad=2):
    """Skyline packing at the largest scale that fits."""
    def attempt(k):
        box = []
        for i, (w, h, d) in enumerate(charts):
            a, b = max(2, math.ceil(w * d * k)) + pad, max(2, math.ceil(h * d * k)) + pad
            box.append((i, a, b, False) if b <= a else (i, b, a, True))
        box.sort(key=lambda q: (-q[2], -q[1]))
        line, spot = [(0, 0, size)], {}   # x, y, width
        for i, a, b, turn in box:
            best = None
            for p in range(len(line)):
                x = line[p][0]
                if x + a > size:
                    break
                y, left, q = 0, a, p
                while left > 0:
                    y = max(y, line[q][1])
                    left -= line[q][2]
                    q += 1
                if y + b <= size and (best is None or y + b < best[0]):
                    best = (y + b, x, y)
            if best is None:
                return None
            top, x, y = best
            spot[i] = (x + pad // 2, y + pad // 2, a - pad, b - pad, turn)
            new = []
            for lx, ly, lw in line:
                if lx + lw <= x or lx >= x + a:
                    new.append((lx, ly, lw))
                    continue
                if lx < x:
                    new.append((lx, ly, x - lx))
                if lx + lw > x + a:
                    new.append((x + a, ly, lx + lw - x - a))
            new.append((x, top, a))
            line = sorted(new)
        return spot
    low, high, best = 1, size * 2, None
    for _ in range(14):
        mid = (low + high) / 2
        got = attempt(mid)
        if got:
            low, best = mid, got
        else:
            high = mid
    if not best:
        raise ValueError('texture too small for %d pieces' % len(charts))
    return best, low


def mesh(sc, rig=None, size=512):
    """One object with material slots and up to two bone weights per vertex."""
    names = []
    verts, faces, mats, smooth, weights = [], [], [], [], []
    live = sorted({c for part in sc.parts for c, _ in part[5]})         # pieces that were cut away take no room
    spots, density = pack([sc.charts[c] for c in live], size)
    spots = {c: spots[i] for i, c in enumerate(live)}
    coords = []
    for bone, mat, vs, fs, sm, uv in sc.parts:
        for f, (c, q) in zip(fs, uv):
            x, y, a, b, turn = spots[c]
            w, h, _ = sc.charts[c]
            for u, v in q:
                u, v = max(0, min(1, u / w)), max(0, min(1, v / h))
                if turn:
                    u, v = v, u
                coords += [(x + .5 + u * (a - 1)) / size, (y + .5 + v * (b - 1)) / size]
        if mat not in names:
            names.append(mat)
        used = sorted({i for f in fs for i in f})
        o = {i: k + len(verts) for k, i in enumerate(used)}
        verts += [vs[i] for i in used]
        weights += [bone(vs[i]) if callable(bone) else (bone, bone, 0) for i in used]
        for f in fs:
            faces.append([o[i] for i in f])
            mats.append(names.index(mat))
            smooth.append(sm)
    me = bpy.data.meshes.new(sc.name)
    me.from_pydata(verts, [], faces)
    me.uv_layers.new(name='UVMap').data.foreach_set('uv', coords)
    for n in names:
        me.materials.append(material(n))
    for p, m, s in zip(me.polygons, mats, smooth):
        p.material_index = m
        p.use_smooth = bool(s)
    ob = bpy.data.objects.new(sc.name, me)
    bpy.context.collection.objects.link(ob)
    for n in sc.joints:
        ob.vertex_groups.new(name=n)
    for i, (a, b, w, *more) in enumerate(weights):          # (bone, second, share) or (bone, second, share, third, share)
        c, x = more or (a, 0)
        share = {}
        for n, q in ((a, 1 - w - x), (b, w), (c, x)):
            share[n] = share.get(n, 0) + q
        for n, q in share.items():
            if q > .004:
                ob.vertex_groups[n].add([i], q, 'REPLACE')
    bm = bmesh.new()
    bm.from_mesh(me)
    if RELIEF:
        how = bm.faces.layers.int.new('how')
        bm.faces.ensure_lookup_table()
        for f, sm in zip(bm.faces, smooth):
            f[how] = {'soft': 180, True: 62}.get(sm, 34)
    bmesh.ops.remove_doubles(bm, verts=bm.verts, dist=.00002)
    bmesh.ops.dissolve_degenerate(bm, edges=bm.edges, dist=.00005)
    if not RELIEF:
        bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    else:                                                   # soft along a curve, hard over a real edge
        for f in bm.faces:
            f.smooth = True
        for e in bm.edges:
            q = e.link_faces
            e.smooth = len(q) == 2 and e.calc_face_angle(0) < math.radians(max(q[0][how], q[1][how]))
    bm.to_mesh(me)
    bm.free()

    print(f'  {len(sc.charts)} pieces at {density:.0f} px per block', flush=True)
    if rig:
        md = ob.modifiers.new('Armature', 'ARMATURE')
        md.object = rig
        ob.parent = rig
    return ob


def bake(ob, size, path):
    bpy.ops.object.select_all(action='DESELECT')
    ob.select_set(True)
    bpy.context.view_layer.objects.active = ob
    img = bpy.data.images.new(ob.name + '_tex', size, size, alpha=False)
    for m in ob.data.materials:
        n = m.node_tree.nodes.get('bake') or m.node_tree.nodes.new('ShaderNodeTexImage')
        n.name = 'bake'
        n.image = img
        m.node_tree.nodes.active = n
    bpy.context.scene.render.bake.margin = 2
    bpy.ops.object.bake(type='EMIT')
    img.filepath_raw = path
    img.file_format = 'PNG'
    img.save()
    return img


def bake_relief(ob, size, path):
    """Colour, tangent space normals with the shade in blue. Written as two pictures."""
    import numpy as np
    bpy.ops.object.select_all(action='DESELECT')
    ob.select_set(True)
    bpy.context.view_layer.objects.active = ob
    sc = bpy.context.scene
    sc.render.bake.margin = 3
    made = {}
    hot = any(MATS[m.name[3:]].get('ember') for m in ob.data.materials)
    for what, kind in (('colour', 'EMIT'), ('normal', 'NORMAL'), ('shade', 'EMIT')) + ((('ember', 'EMIT'),) if hot else ()):
        img = bpy.data.images.new(ob.name + '_' + what, size, size, alpha=False, is_data=what in ('normal', 'shade'))
        for m in ob.data.materials:
            t = m.node_tree
            n = t.nodes.get('bake') or t.nodes.new('ShaderNodeTexImage')
            n.name = 'bake'
            n.image = img
            t.nodes.active = n
            o = next(q for q in t.nodes if q.type == 'OUTPUT_MATERIAL')
            glow = MATS[m.name[3:]]['glow']
            src = next(q for q in t.nodes if q.type == 'EMISSION' and q.name not in ('shade', 'ember', 'dead'))
            if what == 'normal':
                src = t.nodes.get('relief') or t.nodes.new('ShaderNodeBsdfDiffuse')
                src.name = 'relief'
            elif what == 'ember':
                src = t.nodes.get('ember')
                if not src:
                    src = t.nodes.new('ShaderNodeEmission')
                    src.name = 'dead'
                    src.inputs[1].default_value = 0
            elif what == 'shade' and not glow:
                src = t.nodes['shade']
            elif what == 'shade':
                src = t.nodes.get('shade') or t.nodes.new('ShaderNodeEmission')
                src.name = 'shade'
            t.links.new(src.outputs[0], o.inputs[0])
        sc.cycles.samples = {'colour': 16, 'normal': 16, 'shade': 24, 'ember': 8}[what]
        bpy.ops.object.bake(type=kind)
        made[what] = img
    nor = np.empty(size * size * 4, np.float32)
    made['normal'].pixels.foreach_get(nor)
    dim = np.empty(size * size * 4, np.float32)
    made['shade'].pixels.foreach_get(dim)
    nor[2::4] = dim[0::4]
    both_ = bpy.data.images.new(ob.name + '_relief', size, size, alpha=False, is_data=True)
    both_.pixels.foreach_set(nor)
    both_.update()
    for img, p in ((made['colour'], path), (both_, path[:-4] + '_n.png')) + (((made['ember'], path[:-4] + '_e.png'),) if hot else ()):
        img.filepath_raw = p
        img.file_format = 'PNG'
        img.save()
    ob['ember'] = made['ember'].name if hot else ''
    return made['colour'], made['normal']


def finish_relief(ob, img, nor):
    """One lit material per kind of surface, close to what the game's own shader shows."""
    names = [m.name[3:] for m in ob.data.materials]
    made, slot = [], {}
    for n in names:
        p = MATS[n]
        key = 'glow_' + n if p['glow'] else n
        if key in slot:
            continue
        slot[key] = len(made)
        m = bpy.data.materials.new(ob.name + '_' + n + ('_glow' if p['glow'] else ''))
        m.use_nodes = True
        t = m.node_tree
        b = t.nodes['Principled BSDF']
        a = t.nodes.new('ShaderNodeTexImage')
        a.image = img
        t.links.new(a.outputs[0], b.inputs['Base Color'])
        q = t.nodes.new('ShaderNodeTexImage')
        q.image = nor
        w = t.nodes.new('ShaderNodeNormalMap')
        t.links.new(q.outputs[0], w.inputs['Color'])
        t.links.new(w.outputs[0], b.inputs['Normal'])
        metal, rough = CLASS[p['kind']]
        metal = p.get('metal', metal)
        b.inputs['Metallic'].default_value = metal
        b.inputs['Roughness'].default_value = p.get('rough', rough)
        if p['glow']:
            t.links.new(a.outputs[0], b.inputs['Emission Color'])
            b.inputs['Emission Strength'].default_value = 2.6
        elif p.get('ember') and ob.get('ember'):
            f = t.nodes.new('ShaderNodeTexImage')
            f.image = bpy.data.images[ob['ember']]
            t.links.new(f.outputs[0], b.inputs['Emission Color'])
            b.inputs['Emission Strength'].default_value = p.get('heat', 3.0)
        made.append(m)
        m['metal'], m['rough'] = float(metal), float(p.get('rough', rough))
    old = [p.material_index for p in ob.data.polygons]
    ob.data.materials.clear()
    for m in made:
        ob.data.materials.append(m)
    for p, i in zip(ob.data.polygons, old):
        n = names[i]
        p.material_index = slot['glow_' + n if MATS[n]['glow'] else n]


def finish(ob, img):
    """Swap the paint graphs for one lit material that uses the baked picture, for previews and portraits."""
    glow = [MATS[m.name[3:]]['glow'] for m in ob.data.materials]
    made = []
    for g in (False, True):
        m = bpy.data.materials.new(ob.name + ('_glow' if g else '_skin'))
        m.use_nodes = True
        t = m.node_tree
        b = t.nodes['Principled BSDF']
        n = t.nodes.new('ShaderNodeTexImage')
        n.image = img
        n.interpolation = 'Closest'
        t.links.new(n.outputs[0], b.inputs['Base Color'])
        b.inputs['Roughness'].default_value = .62
        t.links.new(n.outputs[0], b.inputs['Emission Color'])
        b.inputs['Emission Strength'].default_value = 1.6 if g else .10
        made.append(m)
    old = [p.material_index for p in ob.data.polygons]
    ob.data.materials.clear()
    for m in made:
        ob.data.materials.append(m)
    for p, i in zip(ob.data.polygons, old):
        p.material_index = 1 if glow[i] else 0


# ---------------------------------------------------------------- export
def gamepos(v):
    return v[0], v[2], -v[1]


def export(ob, joints, path):
    """Unique corners (position, normal, uv, two bones) and quads. Blender (x, y, z) becomes (x, z, -y)."""
    me = ob.data
    names = list(joints)
    uv = me.uv_layers.active.data
    normals = me.corner_normals
    groups = {g.index: g.name for g in ob.vertex_groups}
    glow = [n.name.endswith('_glow') for n in me.materials]
    table, rows, quads = {}, [], []

    SPAN = 2048 if RELIEF else 4096

    def corner(l, look=()):
        lo = me.loops[l]
        v = me.vertices[lo.vertex_index]
        g = sorted(((x.weight, names.index(groups[x.group])) for x in v.groups), reverse=True)[:3 if RELIEF else 2] or [(1, 0)]
        a = g[0][1]
        b = g[1][1] if len(g) > 1 else a
        whole = sum(q[0] for q in g)
        w = round(255 * g[1][0] / whole) if len(g) > 1 else 0
        if RELIEF:
            look = (g[2][1] if len(g) > 2 else a, round(255 * g[2][0] / whole) if len(g) > 2 else 0, *look)
        n = gamepos(normals[l].vector)
        u = uv[l].uv
        key = (*[round(c * SPAN) for c in gamepos(v.co)], *[max(-127, min(127, round(c * 127))) for c in n], max(0, min(65535, round(u[0] * 65535))), max(0, min(65535, round((1 - u[1]) * 65535))), a, b, w, *look)
        if key not in table:
            table[key] = len(rows)
            rows.append(key)
        return table[key]
    for p in me.polygons:
        ls = list(p.loop_indices)
        g = glow[p.material_index]
        m_ = me.materials[p.material_index]
        look = (round(255 * m_['metal']), round(255 * m_['rough'])) if RELIEF else ()
        c = [corner(l, look) for l in ls]
        if len(c) == 3:
            quads.append((g, c[0], c[1], c[2], c[2]))
        elif len(c) == 4:
            quads.append((g, *c))
        else:
            for i in range(1, len(c) - 1, 2):
                quads.append((g, c[0], c[i], c[i + 1], c[min(i + 2, len(c) - 1)]))
    quads.sort(key=lambda q: q[0])
    out = bytearray(b'AFM2' if RELIEF else b'AFM1')
    out += struct.pack('>H', len(names))
    for n in names:
        p, q = joints[n]
        b = n.encode()
        out += struct.pack('>B', len(b)) + b + struct.pack('>h3f', names.index(q) if q else -1, *gamepos(p))
    out += struct.pack('>I', len(rows))
    for r in rows:
        out += struct.pack('>3h3b2H7B' if RELIEF else '>3h3b2H3B', *r)
    solid = sum(1 for q in quads if not q[0])
    out += struct.pack('>II', len(quads), solid)
    for q in quads:
        out += struct.pack('>4I' if RELIEF else '>4H', *q[1:])
    if len(rows) > (200000 if RELIEF else 65535):
        raise ValueError(ob.name + ' has too many corners')
    os.makedirs(os.path.dirname(path), exist_ok=True)
    open(path, 'wb').write(out)
    return len(rows), len(quads)
