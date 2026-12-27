"""blender -b --python textures.py -- [noise] [detail] [icons]   Tileable noise volume, surface detail map and item icons."""
import sys, os, math; HERE = os.path.dirname(os.path.abspath(__file__)); ROOT = os.path.dirname(os.path.dirname(HERE)); sys.path.insert(0, HERE)
import bpy, numpy as np
OUT = os.path.join(ROOT, 'Assets', 'Textures'); os.makedirs(OUT, exist_ok=True)
fade = lambda t: t * t * t * (t * (t * 6 - 15) + 10)

def perlin3(n, f, seed):
    rng = np.random.default_rng(seed); g = rng.normal(size=(f, f, f, 3)); g /= np.linalg.norm(g, axis=-1, keepdims=True); x = np.arange(n) * f / n; i = x.astype(int); t = x - i; u = fade(t); r = 0
    for a in (0, 1):
        for b in (0, 1):
            for c in (0, 1):
                G = g[((i + a) % f)[:, None, None], ((i + b) % f)[None, :, None], ((i + c) % f)[None, None, :]]
                d = G[..., 0] * (t - a)[:, None, None] + G[..., 1] * (t - b)[None, :, None] + G[..., 2] * (t - c)[None, None, :]
                r = r + d * (u if a else 1 - u)[:, None, None] * (u if b else 1 - u)[None, :, None] * (u if c else 1 - u)[None, None, :]
    return r
def worley3(n, f, seed):
    rng = np.random.default_rng(seed); p = rng.random((f, f, f, 3)); x = np.arange(n) * f / n; X = np.stack(np.meshgrid(x, x, x, indexing='ij'), -1); I = X.astype(int); m = np.full((n, n, n), 9.)
    for a in (-1, 0, 1):
        for b in (-1, 0, 1):
            for c in (-1, 0, 1):
                J = I + (a, b, c); q = p[J[..., 0] % f, J[..., 1] % f, J[..., 2] % f] + J - X; m = np.minimum(m, (q * q).sum(-1))
    return np.sqrt(m)
def norm(a): lo, hi = np.percentile(a, (.2, 99.8)); return np.clip((a - lo) / (hi - lo), 0, 1)

def noise():
    n = 64; fb = lambda s: norm(sum(perlin3(n, f, s + f) * w for f, w in ((4, 1), (8, .5), (16, .25), (32, .12))))
    V = np.stack([fb(1), 1 - norm(worley3(n, 5, 7) * .7 + worley3(n, 11, 9) * .3), fb(200), norm(perlin3(n, 16, 5) + .6 * perlin3(n, 32, 6))], -1)
    (V * 255).round().astype(np.uint8).tofile(os.path.join(OUT, 'noise64.bin')); print('NOISE', V.mean((0, 1, 2)))

def png(name, A):
    h, w = A.shape[:2]; im = bpy.data.images.new(name, w, h, alpha=True); im.colorspace_settings.name = 'Non-Color'; im.alpha_mode = 'CHANNEL_PACKED'; im.pixels.foreach_set(A[::-1].astype(np.float32).ravel()); im.filepath_raw = os.path.join(OUT, name + '.png'); im.file_format = 'PNG'; im.save()

def detail():
    n = 512; rng = np.random.default_rng(3); yy, xx = np.meshgrid(np.arange(n), np.arange(n), indexing='ij')
    scratch = np.zeros((n, n))
    for k in range(1500):          # short, mostly aligned wear marks
        a = rng.normal(0, .35) if rng.random() < .8 else rng.random() * 3.14; L = int(rng.uniform(12, 90) * (3 if rng.random() < .05 else 1)); x0, y0 = rng.random(2) * n; s = np.arange(L); d = rng.uniform(.15, 1) * np.sin(np.pi * (s + .5) / L)
        X = (x0 + s * math.cos(a)).astype(int) % n; Y = (y0 + s * math.sin(a) + 3 * np.sin(s / 40)).astype(int) % n; scratch[Y, X] = np.maximum(scratch[Y, X], d)
    scratch = (scratch * 2 + np.roll(scratch, 1, 0) + np.roll(scratch, -1, 0)) / 3
    def cells(f, seed, second=False):
        r = np.random.default_rng(seed); p = r.random((f, f, 2)); X = np.stack([yy, xx], -1) * f / n; I = X.astype(int); D = []
        for a in (-1, 0, 1):
            for b in (-1, 0, 1): J = I + (a, b); q = p[J[..., 0] % f, J[..., 1] % f] + J - X; D.append(np.sqrt((q * q).sum(-1)))
        D = np.sort(np.stack(D), 0); return D[1] - D[0] if second else D[0]
    hammer = norm(cells(14, 4) * .7 + cells(26, 5) * .3)                                   # shallow forging dimples
    leather = norm(np.minimum(cells(46, 8, True), .35)) * .75 + norm(np.minimum(cells(90, 9, True), .3)) * .25
    u, v = xx * 2 * np.pi * 48 / n, yy * 2 * np.pi * 48 / n; weave = np.where((np.floor(xx * 48 / n) + np.floor(yy * 48 / n)) % 2 == 0, np.abs(np.sin(u / 2)), np.abs(np.sin(v / 2))) * .8 + .2 * rng.random((n, n))
    png('detail', np.stack([norm(scratch), hammer, leather, weave], -1)); print('DETAIL')

def icons():
    from forge import fresh, collection, make_object, studio
    import sword; from mathutils import Matrix, Vector
    for t in (1, 2, 3):
        fresh(); c = collection('icon'); p = sword.sword(t); o = make_object('s', p, c, 32); s = bpy.context.scene
        o.matrix_world = Matrix.Rotation(math.radians(-45), 4, 'Y') @ Matrix.Rotation(math.radians(90), 4, 'X') @ Matrix.Rotation(math.radians(12), 4, 'Y') @ Matrix.Diagonal((2.3, 1, 2.3, 1)) @ Matrix.Translation((0, -.52, 0))
        # sword +Y ends up on the up-right diagonal of the picture
        cam = bpy.data.objects.new('cam', bpy.data.cameras.new('cam')); c.objects.link(cam); cam.location = (0, -5, 0); cam.rotation_euler = (math.radians(90), 0, 0); cam.data.type = 'ORTHO'; cam.data.ortho_scale = 1.32; s.camera = cam
        for loc, e, col in (((-3, -3, 4), 420, (1, 1, 1)), ((4, -4, 1), 260, (.55, .75, 1)), ((0, 3, 3), 300, (.6, .8, 1))):
            l = bpy.data.objects.new('l', bpy.data.lights.new('l', 'AREA')); l.data.energy = e; l.data.size = 3; l.data.color = col; l.location = loc; l.rotation_euler = (-Vector(loc)).to_track_quat('-Z', 'Y').to_euler(); c.objects.link(l)
        w = bpy.data.worlds.new('w'); s.world = w; w.use_nodes = True; w.node_tree.nodes['Background'].inputs[0].default_value = (.35, .42, .55, 1); w.node_tree.nodes['Background'].inputs[1].default_value = .8
        s.render.engine = 'BLENDER_EEVEE'; s.render.film_transparent = True; s.render.resolution_x = s.render.resolution_y = 128; s.render.image_settings.file_format = 'PNG'; s.render.image_settings.color_mode = 'RGBA'; s.view_settings.view_transform = 'Standard'; s.render.filepath = os.path.join(OUT, 'sword_%d.png' % t); bpy.ops.render.render(write_still=True); print('ICON', t)

if __name__ == '__main__':
    a = sys.argv[sys.argv.index('--') + 1:] if '--' in sys.argv else ['noise', 'detail', 'icons']
    for q in a: globals()[q]()
