import bpy
import math
import os

OUT_DIR = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "res", "drawable-nodpi"))
os.makedirs(OUT_DIR, exist_ok=True)


def reset_scene():
    bpy.ops.wm.read_factory_settings(use_empty=True)
    scene = bpy.context.scene
    # Use EEVEE for fast, clean studio clay renders
    scene.render.engine = 'BLENDER_EEVEE_NEXT' if 'BLENDER_EEVEE_NEXT' in bpy.types.RenderSettings.bl_rna.properties['engine'].enum_items else 'BLENDER_EEVEE'
    scene.render.film_transparent = True
    scene.render.image_settings.file_format = 'PNG'
    scene.render.image_settings.color_mode = 'RGBA'
    scene.render.resolution_x = 512
    scene.render.resolution_y = 512
    scene.render.resolution_percentage = 100

    # World ambient
    world = bpy.data.worlds.new("World")
    scene.world = world
    world.use_nodes = True
    bg = world.node_tree.nodes.get("Background")
    if bg:
        bg.inputs[0].default_value = (0.95, 0.96, 1.0, 1.0)
        bg.inputs[1].default_value = 0.55

    # Camera
    cam_data = bpy.data.cameras.new("Cam")
    cam_data.lens = 45
    cam = bpy.data.objects.new("Cam", cam_data)
    scene.collection.objects.link(cam)
    cam.location = (0, -5.2, 0.5)
    cam.rotation_euler = (math.radians(85), 0, 0)
    scene.camera = cam

    # 3-Point Studio Lighting
    def add_light(name, ltype, loc, energy, size=2.0, color=(1, 1, 1)):
        ld = bpy.data.lights.new(name, type=ltype)
        ld.energy = energy
        ld.color = color
        if hasattr(ld, "size"):
            ld.size = size
        lo = bpy.data.objects.new(name, ld)
        lo.location = loc
        scene.collection.objects.link(lo)
        # Point at origin
        direction = -lo.location
        lo.rotation_euler = direction.to_track_quat('-Z', 'Y').to_euler()

    add_light("Key", 'AREA', (-3.0, -3.5, 4.0), 420, size=3.5, color=(1.0, 0.98, 0.95))
    add_light("Fill", 'AREA', (3.5, -2.5, 1.5), 140, size=4.0, color=(0.85, 0.92, 1.0))
    add_light("Rim", 'AREA', (1.0, 3.5, 3.5), 260, size=2.5, color=(1.0, 1.0, 1.0))


def make_mat(name, base_color, roughness=0.45, metallic=0.0, emission=0.0, alpha=1.0):
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    bsdf = mat.node_tree.nodes.get("Principled BSDF")
    bsdf.inputs["Base Color"].default_value = (*base_color, 1.0)
    bsdf.inputs["Roughness"].default_value = roughness
    bsdf.inputs["Metallic"].default_value = metallic
    if "Alpha" in bsdf.inputs:
        bsdf.inputs["Alpha"].default_value = alpha
    if emission > 0 and "Emission Color" in bsdf.inputs:
        bsdf.inputs["Emission Color"].default_value = (*base_color, 1.0)
        bsdf.inputs["Emission Strength"].default_value = emission
    return mat


def add_smooth_sphere(name, loc, radius, mat):
    bpy.ops.mesh.primitive_uv_sphere_add(segments=48, ring_count=32, radius=radius, location=loc)
    obj = bpy.context.active_object
    obj.name = name
    bpy.ops.object.shade_smooth()
    obj.data.materials.append(mat)
    return obj


def render_to(filename):
    bpy.context.scene.render.filepath = os.path.join(OUT_DIR, filename)
    bpy.ops.render.render(write_still=True)


def build_sun():
    reset_scene()
    mat = make_mat("CoralSun", (1.0, 0.22, 0.16), roughness=0.32, emission=0.18)
    add_smooth_sphere("Sun", (0, 0, 0.1), 1.35, mat)
    render_to("asset_3d_sun.png")


def build_cloud(filename, color):
    reset_scene()
    mat = make_mat("ClayCloud", color, roughness=0.58)
    puffs = [
        ((0.0, 0.0, 0.22), 0.92),
        ((-0.88, 0.12, -0.05), 0.72),
        ((0.92, 0.10, -0.02), 0.74),
        ((-0.38, -0.18, 0.48), 0.56),
        ((0.42, -0.14, 0.42), 0.52),
    ]
    for idx, (loc, rad) in enumerate(puffs):
        add_smooth_sphere(f"Puff_{idx}", loc, rad, mat)
    render_to(filename)


def build_moon():
    reset_scene()
    mat = make_mat("Moon", (0.86, 0.88, 0.93), roughness=0.72)
    add_smooth_sphere("MoonSphere", (0, 0, 0.1), 1.3, mat)
    render_to("asset_3d_moon.png")


def build_precip_slab():
    reset_scene()
    cam = bpy.context.scene.camera
    cam.location = (3.4, -3.6, 2.7)
    direction = -cam.location
    cam.rotation_euler = direction.to_track_quat('-Z', 'Y').to_euler()

    rock_mat = make_mat("DarkRock", (0.09, 0.10, 0.12), roughness=0.65)
    water_mat = make_mat("WaterCap", (0.18, 0.68, 1.0), roughness=0.12, emission=0.08)
    drop_mat = make_mat("RainDrop", (0.28, 0.76, 1.0), roughness=0.1, emission=0.15)

    # Faceted rock base
    bpy.ops.mesh.primitive_cube_add(size=1.8, location=(0, 0, -0.45))
    rock = bpy.context.active_object
    rock.scale = (1.0, 1.0, 0.42)
    bpy.ops.object.modifier_add(type='BEVEL')
    rock.modifiers["Bevel"].width = 0.08
    rock.modifiers["Bevel"].segments = 2
    rock.data.materials.append(rock_mat)

    # Water slab on top
    bpy.ops.mesh.primitive_cube_add(size=1.82, location=(0, 0, 0.06))
    water = bpy.context.active_object
    water.scale = (1.0, 1.0, 0.14)
    bpy.ops.object.modifier_add(type='BEVEL')
    water.modifiers["Bevel"].width = 0.05
    water.modifiers["Bevel"].segments = 3
    bpy.ops.object.shade_smooth()
    water.data.materials.append(water_mat)

    # 3D raindrops above slab
    drop_locs = [(-0.5, -0.2, 1.1), (0.3, 0.2, 1.35), (0.0, -0.4, 0.85), (0.55, -0.1, 1.0), (-0.25, 0.45, 1.2)]
    for idx, loc in enumerate(drop_locs):
        bpy.ops.mesh.primitive_cylinder_add(vertices=24, radius=0.055, depth=0.34, location=loc)
        d = bpy.context.active_object
        bpy.ops.object.shade_smooth()
        d.data.materials.append(drop_mat)

    render_to("asset_3d_precip_slab.png")


def build_pin_and_coin():
    # Glossy 3D Red Location Pin
    reset_scene()
    pin_mat = make_mat("RedPin", (1.0, 0.18, 0.14), roughness=0.18)
    add_smooth_sphere("PinHead", (0, 0, 0.45), 0.78, pin_mat)
    bpy.ops.mesh.primitive_cone_add(vertices=48, radius1=0.58, radius2=0.04, depth=1.15, location=(0, 0, -0.35), rotation=(math.radians(180), 0, 0))
    cone = bpy.context.active_object
    bpy.ops.object.shade_smooth()
    cone.data.materials.append(pin_mat)
    render_to("asset_3d_pin.png")

    # Metallic 3D Gold Coin
    reset_scene()
    gold_mat = make_mat("GoldCoin", (1.0, 0.76, 0.18), roughness=0.22, metallic=0.92)
    bpy.ops.mesh.primitive_cylinder_add(vertices=64, radius=1.25, depth=0.26, location=(0, 0, 0.1), rotation=(math.radians(72), math.radians(-18), 0))
    coin = bpy.context.active_object
    bpy.ops.object.modifier_add(type='BEVEL')
    coin.modifiers["Bevel"].width = 0.06
    coin.modifiers["Bevel"].segments = 4
    bpy.ops.object.shade_smooth()
    coin.data.materials.append(gold_mat)
    render_to("asset_3d_coin.png")


if __name__ == "__main__":
    build_sun()
    build_cloud("asset_3d_cloud_dark.png", (0.16, 0.17, 0.21))
    build_cloud("asset_3d_cloud_pink.png", (1.0, 0.30, 0.65))
    build_moon()
    build_precip_slab()
    build_pin_and_coin()
    print("Rendered all Blender 3D assets to:", OUT_DIR)
