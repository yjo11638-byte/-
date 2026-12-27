"""Opens the hall ready to look at: lit view, no clutter, and a list of the bosses in the side bar (key N)."""
import bpy
from mathutils import Vector


def area():
    for w in bpy.context.window_manager.windows:
        for a in w.screen.areas:
            if a.type == 'VIEW_3D':
                return w, a, next(r for r in a.regions if r.type == 'WINDOW')


def show(label):
    """Only one boss on its own stage, or all of them together."""
    for q in bpy.context.window_manager.windows[0].view_layer.layer_collection.children:
        q.hide_viewport = q.name.endswith(' 무대') if label is None else q.name not in (label, label + ' 무대')
    n = bpy.context.scene.world.node_tree.nodes.get('반사')
    if n:
        n.inputs[1].default_value = .55 if label is None else .30


def look(name):
    """Stand where the camera stands, but free to turn around the boss with the mouse."""
    cam = bpy.data.objects[name]
    v = area()[1].spaces.active
    aim = Vector(cam['aim'])
    v.lens = cam.data.lens * 2
    r = v.region_3d
    r.view_perspective = 'PERSP'
    turn, far = cam.matrix_world.to_quaternion(), (cam.matrix_world.translation - aim).length
    far *= 1.20 if name == '카메라 전체' else 1.08
    aim += turn @ Vector((far * 36 / cam.data.lens * .078, 0, 0))      # the list covers the right edge, so everything moves a little to the left
    r.view_location, r.view_rotation, r.view_distance = aim, turn, far


def bosses():
    return sorted((c.name for c in bpy.context.scene.collection.children if c.name + ' 무대' in bpy.context.scene.collection.children))


class BossLook(bpy.types.Operator):
    bl_idname = 'aether.look'
    bl_label = '보스 보기'
    bl_description = '이 보스만 전용 무대에 세우고 앞으로 갑니다'
    boss: bpy.props.StringProperty()
    view: bpy.props.StringProperty()

    def execute(self, ctx):
        show(self.boss or None)
        look('카메라 ' + (self.view + ' ' if self.view else '') + (self.boss or '전체'))
        ctx.window_manager['aether_boss'] = self.boss
        return {'FINISHED'}


class BossList(bpy.types.Panel):
    bl_label = 'Aetherfall 보스'
    bl_idname = 'VIEW3D_PT_aether'
    bl_space_type, bl_region_type, bl_category = 'VIEW_3D', 'UI', '보스'

    def draw(self, ctx):
        now = ctx.window_manager.get('aether_boss', '')
        c = self.layout.column(align=True)
        c.scale_y = 1.2
        c.operator('aether.look', text='전체 보기', icon='WORLD', depress=not now).boss = ''
        for n in bosses():
            c.operator('aether.look', text=n, icon='ARMATURE_DATA', depress=n == now).boss = n
        if now:
            r = self.layout.row(align=True)
            for text, view in (('올려다보기', ''), ('전신', '전신'), ('얼굴', '얼굴')):
                q = r.operator('aether.look', text=text)
                q.boss, q.view = now, view
        self.layout.operator('screen.animation_play', text='숨쉬는 동작 재생 / 정지', icon='PLAY')

def ready():
    got = area()
    if not got:
        return .3
    w, a, r = got
    v = a.spaces.active
    v.shading.type = 'RENDERED'
    v.shading.use_compositor = 'ALWAYS'
    v.overlay.show_overlays = False
    v.show_gizmo = False
    v.show_region_ui = True
    v.clip_end = 800
    show(None)
    look('카메라 전체')
    bpy.app.timers.register(tab, first_interval=1.0)
    return None


def tab():
    for q in area()[1].regions:
        if q.type == 'UI':
            q.active_panel_category = '보스'
            q.tag_redraw()
    return None


for c in (BossLook, BossList):
    bpy.utils.register_class(c)
bpy.app.timers.register(ready, first_interval=.6)
