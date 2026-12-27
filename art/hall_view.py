"""Opens the hall ready to look at: lit view, no clutter, and a list of the bosses in the side bar (key N)."""
import bpy
from mathutils import Vector


def area():
    for w in bpy.context.window_manager.windows:
        for a in w.screen.areas:
            if a.type == 'VIEW_3D':
                return w, a, next(r for r in a.regions if r.type == 'WINDOW')


def look(name):
    """Stand where the camera stands, but free to turn around the boss with the mouse."""
    cam = bpy.data.objects[name]
    v = area()[1].spaces.active
    aim = Vector(cam['aim'])
    v.lens = cam.data.lens * 2
    r = v.region_3d
    r.view_perspective = 'PERSP'
    r.view_location, r.view_rotation, r.view_distance = aim, cam.matrix_world.to_quaternion(), (cam.matrix_world.translation - aim).length


class BossLook(bpy.types.Operator):
    bl_idname = 'aether.look'
    bl_label = '보스 보기'
    camera: bpy.props.StringProperty()

    def execute(self, ctx):
        look(self.camera)
        return {'FINISHED'}


class BossList(bpy.types.Panel):
    bl_label = 'Aetherfall 보스'
    bl_idname = 'VIEW3D_PT_aether'
    bl_space_type, bl_region_type, bl_category = 'VIEW_3D', 'UI', '보스'

    def draw(self, ctx):
        c = self.layout.column(align=True)
        c.scale_y = 1.25
        for o in sorted((o for o in ctx.scene.objects if o.type == 'CAMERA'), key=lambda o: o.get('boss', '') != ''):
            c.operator('aether.look', text=o.name.replace('카메라 ', ''), icon='WORLD' if 'boss' not in o else 'ARMATURE_DATA').camera = o.name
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
    v.clip_end = 600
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