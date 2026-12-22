"""
Blender 5.3 Asset Generator for Roadside Market (Minecraft Fabric 26.3).
Generates:
  1. High-detail hard-surface .obj block models with baked AO + procedural PBR UV textures (512x512)
  2. Cycles-rendered 3D item icons (128x128 RGBA) and mod icon (256x256 RGBA)
  3. Studio preview renders (512x512) in tools/renders/ for visual inspection.

Run with:
  blender.exe --background --python tools/blender_generate_assets.py
"""

import math
import os
import bmesh
import bpy
from mathutils import Euler, Matrix, Vector

SCRIPT_DIR = os.path.dirname(os.path.abspath(__file__))
PROJECT_ROOT = os.path.dirname(SCRIPT_DIR)
ASSETS_DIR = os.path.join(PROJECT_ROOT, "src", "main", "resources", "assets", "roadside_market")
OBJ_DIR = os.path.join(ASSETS_DIR, "models", "obj")
BLOCK_TEX_DIR = os.path.join(ASSETS_DIR, "textures", "block")
ITEM_TEX_DIR = os.path.join(ASSETS_DIR, "textures", "item")
RENDER_DIR = os.path.join(SCRIPT_DIR, "renders")

for d in (OBJ_DIR, BLOCK_TEX_DIR, ITEM_TEX_DIR, RENDER_DIR):
    os.makedirs(d, exist_ok=True)


# ---------------------------------------------------------------------------
# Scene & Cycles Setup
# ---------------------------------------------------------------------------

def clear_scene():
    bpy.ops.wm.read_factory_settings(use_empty=True)


def setup_cycles(samples=32):
    scene = bpy.context.scene
    scene.render.engine = 'CYCLES'
    scene.cycles.device = 'CPU'
    scene.cycles.samples = samples
    scene.cycles.use_denoising = True
    scene.cycles.max_bounces = 6
    scene.cycles.diffuse_bounces = 3
    scene.cycles.glossy_bounces = 3
    scene.view_settings.view_transform = 'Standard'
    scene.view_settings.look = 'None'

    # Clean bright neutral studio world for baking & preview
    world = bpy.data.worlds.new("StudioWorld")
    scene.world = world
    world.use_nodes = True
    nt = world.node_tree
    nt.nodes.clear()
    out = nt.nodes.new("ShaderNodeOutputWorld")
    bg = nt.nodes.new("ShaderNodeBackground")
    bg.inputs["Color"].default_value = (0.78, 0.80, 0.84, 1.0)
    bg.inputs["Strength"].default_value = 0.95
    nt.links.new(bg.outputs["Background"], out.inputs["Surface"])


def add_studio_lights():
    # Soft key light from front-top-left + subtle fill from right
    def make_area(name, loc, rot_deg, energy, size, color=(1.0, 0.98, 0.95)):
        ldata = bpy.data.lights.new(name=name, type='AREA')
        ldata.energy = energy
        ldata.size = size
        ldata.color = color
        lobj = bpy.data.objects.new(name, ldata)
        bpy.context.collection.objects.link(lobj)
        lobj.location = loc
        lobj.rotation_euler = tuple(math.radians(a) for a in rot_deg)
        return lobj

    make_area("KeyLight", (-2.2, -2.6, 2.8), (48, 0, -36), 140, 2.2, (1.0, 0.97, 0.92))
    make_area("FillLight", (2.6, -1.8, 2.0), (58, 0, 52), 70, 2.8, (0.85, 0.92, 1.0))
    make_area("RimLight", (0.2, 2.5, 2.4), (-52, 0, 180), 85, 2.0, (0.95, 0.97, 1.0))


# ---------------------------------------------------------------------------
# Procedural Material Library (Blender 5.3 Principled BSDF)
# ---------------------------------------------------------------------------

def make_pbr_mat(name, color, roughness=0.45, metallic=0.0, noise_scale=28.0,
                 noise_strength=0.08, emission_color=None, emission_strength=0.0,
                 coat=0.0, alpha=1.0, stripe_pattern=None):
    mat = bpy.data.materials.new(name=name)
    mat.use_nodes = True
    nt = mat.node_tree
    nt.nodes.clear()

    out = nt.nodes.new("ShaderNodeOutputMaterial")
    bsdf = nt.nodes.new("ShaderNodeBsdfPrincipled")
    bsdf.inputs["Roughness"].default_value = roughness
    bsdf.inputs["Metallic"].default_value = metallic
    if "Coat Weight" in bsdf.inputs:
        bsdf.inputs["Coat Weight"].default_value = coat
    if "Alpha" in bsdf.inputs:
        bsdf.inputs["Alpha"].default_value = alpha

    tex_coord = nt.nodes.new("ShaderNodeTexCoord")

    # Procedural surface micro-variation + subtle bump
    noise = nt.nodes.new("ShaderNodeTexNoise")
    noise.inputs["Scale"].default_value = noise_scale
    noise.inputs["Detail"].default_value = 6.0
    noise.inputs["Roughness"].default_value = 0.6
    nt.links.new(tex_coord.outputs["Object"], noise.inputs["Vector"])

    # Color modulation around base color
    c_dark = (
        max(0.0, color[0] * (1.0 - noise_strength)),
        max(0.0, color[1] * (1.0 - noise_strength)),
        max(0.0, color[2] * (1.0 - noise_strength)),
        1.0,
    )
    c_light = (
        min(1.0, color[0] * (1.0 + noise_strength)),
        min(1.0, color[1] * (1.0 + noise_strength)),
        min(1.0, color[2] * (1.0 + noise_strength)),
        1.0,
    )

    mix_col = nt.nodes.new("ShaderNodeMix")
    mix_col.data_type = 'RGBA'
    mix_col.inputs[6].default_value = c_dark
    mix_col.inputs[7].default_value = c_light
    nt.links.new(noise.outputs["Fac"], mix_col.inputs[0])

    if stripe_pattern == "wood":
        wave = nt.nodes.new("ShaderNodeTexWave")
        wave.wave_type = 'BANDS'
        wave.bands_direction = 'X'
        wave.inputs["Scale"].default_value = 12.0
        wave.inputs["Distortion"].default_value = 4.5
        wave.inputs["Detail"].default_value = 4.0
        nt.links.new(tex_coord.outputs["Object"], wave.inputs["Vector"])

        wood_mix = nt.nodes.new("ShaderNodeMix")
        wood_mix.data_type = 'RGBA'
        wood_mix.inputs[6].default_value = (color[0] * 0.72, color[1] * 0.68, color[2] * 0.62, 1.0)
        wood_mix.inputs[7].default_value = (min(1.0, color[0] * 1.12), min(1.0, color[1] * 1.08), min(1.0, color[2] * 1.04), 1.0)
        nt.links.new(wave.outputs["Fac"], wood_mix.inputs[0])
        nt.links.new(wood_mix.outputs[2], bsdf.inputs["Base Color"])
    elif stripe_pattern == "screen_ui":
        # Crisp glowing UI scanlines / cart bars for screens & signs
        wave = nt.nodes.new("ShaderNodeTexWave")
        wave.wave_type = 'BANDS'
        wave.bands_direction = 'Z'
        wave.inputs["Scale"].default_value = 18.0
        wave.inputs["Distortion"].default_value = 0.2
        nt.links.new(tex_coord.outputs["Object"], wave.inputs["Vector"])

        scr_mix = nt.nodes.new("ShaderNodeMix")
        scr_mix.data_type = 'RGBA'
        scr_mix.inputs[6].default_value = (color[0] * 0.75, color[1] * 0.75, color[2] * 0.75, 1.0)
        scr_mix.inputs[7].default_value = (min(1.0, color[0] * 1.25), min(1.0, color[1] * 1.25), min(1.0, color[2] * 1.25), 1.0)
        nt.links.new(wave.outputs["Fac"], scr_mix.inputs[0])
        nt.links.new(scr_mix.outputs[2], bsdf.inputs["Base Color"])
        if emission_color and "Emission Color" in bsdf.inputs:
            nt.links.new(scr_mix.outputs[2], bsdf.inputs["Emission Color"])
            bsdf.inputs["Emission Strength"].default_value = emission_strength
    else:
        nt.links.new(mix_col.outputs[2], bsdf.inputs["Base Color"])

    if emission_color is not None and stripe_pattern != "screen_ui":
        if "Emission Color" in bsdf.inputs:
            bsdf.inputs["Emission Color"].default_value = (*emission_color, 1.0)
            bsdf.inputs["Emission Strength"].default_value = emission_strength

    # Subtle bump
    bump = nt.nodes.new("ShaderNodeBump")
    bump.inputs["Strength"].default_value = 0.05 if metallic < 0.5 else 0.025
    bump.inputs["Distance"].default_value = 0.004
    nt.links.new(noise.outputs["Fac"], bump.inputs["Height"])
    nt.links.new(bump.outputs["Normal"], bsdf.inputs["Normal"])

    nt.links.new(bsdf.outputs["BSDF"], out.inputs["Surface"])
    return mat


def get_palette():
    return {
        "dark_steel": make_pbr_mat("dark_steel", (0.11, 0.13, 0.16), roughness=0.35, metallic=0.82),
        "charcoal": make_pbr_mat("charcoal", (0.07, 0.08, 0.10), roughness=0.52, metallic=0.35),
        "brushed_alu": make_pbr_mat("brushed_alu", (0.64, 0.68, 0.72), roughness=0.28, metallic=0.88),
        "teal_paint": make_pbr_mat("teal_paint", (0.07, 0.42, 0.48), roughness=0.30, metallic=0.22, coat=0.35),
        "crimson_paint": make_pbr_mat("crimson_paint", (0.68, 0.11, 0.13), roughness=0.32, metallic=0.18, coat=0.3),
        "navy_paint": make_pbr_mat("navy_paint", (0.09, 0.18, 0.34), roughness=0.32, metallic=0.25, coat=0.3),
        "cream_panel": make_pbr_mat("cream_panel", (0.86, 0.84, 0.78), roughness=0.40, metallic=0.05),
        "oak_wood": make_pbr_mat("oak_wood", (0.50, 0.32, 0.16), roughness=0.55, metallic=0.0, stripe_pattern="wood"),
        "dark_walnut": make_pbr_mat("dark_walnut", (0.24, 0.14, 0.07), roughness=0.50, metallic=0.0, stripe_pattern="wood"),
        "kraft": make_pbr_mat("kraft", (0.58, 0.42, 0.24), roughness=0.78, metallic=0.0, noise_scale=42.0, noise_strength=0.12),
        "tape": make_pbr_mat("tape", (0.76, 0.65, 0.42), roughness=0.38, metallic=0.0),
        "quartz": make_pbr_mat("quartz", (0.82, 0.83, 0.84), roughness=0.22, metallic=0.05, noise_scale=48.0, noise_strength=0.06, coat=0.4),
        "brass": make_pbr_mat("brass", (0.78, 0.58, 0.18), roughness=0.24, metallic=0.92),
        "gold": make_pbr_mat("gold", (0.94, 0.72, 0.16), roughness=0.18, metallic=0.96),
        "glass_tint": make_pbr_mat("glass_tint", (0.45, 0.72, 0.82), roughness=0.10, metallic=0.05, coat=0.8),
        "neon_cyan": make_pbr_mat("neon_cyan", (0.12, 0.88, 0.96), roughness=0.15, emission_color=(0.12, 0.88, 0.96), emission_strength=2.4, stripe_pattern="screen_ui"),
        "neon_amber": make_pbr_mat("neon_amber", (0.98, 0.64, 0.10), roughness=0.15, emission_color=(0.98, 0.64, 0.10), emission_strength=2.2),
        "neon_green": make_pbr_mat("neon_green", (0.14, 0.92, 0.42), roughness=0.15, emission_color=(0.14, 0.92, 0.42), emission_strength=2.0),
        "neon_red": make_pbr_mat("neon_red", (0.95, 0.16, 0.18), roughness=0.15, emission_color=(0.95, 0.16, 0.18), emission_strength=2.0),
        "white_led": make_pbr_mat("white_led", (0.96, 0.97, 1.0), roughness=0.20, emission_color=(0.95, 0.97, 1.0), emission_strength=1.4),
        "paper": make_pbr_mat("paper", (0.94, 0.93, 0.89), roughness=0.68, metallic=0.0),
        "crimson_cloth": make_pbr_mat("crimson_cloth", (0.58, 0.08, 0.11), roughness=0.72, metallic=0.0),
        "sapphire": make_pbr_mat("sapphire", (0.06, 0.24, 0.68), roughness=0.18, metallic=0.65, coat=0.5),
        "espresso": make_pbr_mat("espresso", (0.20, 0.11, 0.06), roughness=0.32, metallic=0.0),
        "soda_teal": make_pbr_mat("soda_teal", (0.05, 0.64, 0.68), roughness=0.20, metallic=0.78, coat=0.35),
    }


# ---------------------------------------------------------------------------
# Mesh Construction Helpers (in Blender coords: X[-0.5..0.5], Y[-0.5..0.5] (-Y=front), Z[0..h])
# ---------------------------------------------------------------------------

class ModelBuilder:
    def __init__(self, name, palette):
        self.name = name
        self.palette = palette
        self.parts = []

    def _assign_mat(self, obj, mat_key):
        obj.data.materials.clear()
        obj.data.materials.append(self.palette[mat_key])

    def box(self, size, center, mat_key, bevel=0.0, rot_deg=(0, 0, 0)):
        """Add a box centered at `center` (x,y,z) with dimensions `size` (sx,sy,sz)."""
        bm = bmesh.new()
        bmesh.ops.create_cube(bm, size=1.0)
        bmesh.ops.scale(bm, vec=size, verts=bm.verts)
        if bevel > 0.0:
            bmesh.ops.bevel(
                bm,
                geom=list(bm.edges),
                offset=bevel,
                segments=2,
                profile=0.5,
                affect='EDGES',
                clamp_overlap=True,
            )
        mesh = bpy.data.meshes.new(f"{self.name}_box")
        bm.to_mesh(mesh)
        bm.free()

        obj = bpy.data.objects.new(f"{self.name}_part", mesh)
        bpy.context.collection.objects.link(obj)
        obj.location = center
        obj.rotation_euler = tuple(math.radians(a) for a in rot_deg)
        self._assign_mat(obj, mat_key)
        self.parts.append(obj)
        return obj

    def cylinder(self, radius, depth, center, mat_key, segments=14, rot_deg=(0, 0, 0), bevel_cap=0.0):
        bm = bmesh.new()
        bmesh.ops.create_cone(
            bm,
            cap_ends=True,
            cap_tris=False,
            segments=segments,
            radius1=radius,
            radius2=radius,
            depth=depth,
        )
        if bevel_cap > 0.0:
            cap_edges = [e for e in bm.edges if abs(e.verts[0].co.z - e.verts[1].co.z) < 1e-4]
            if cap_edges:
                bmesh.ops.bevel(bm, geom=cap_edges, offset=bevel_cap, segments=1, affect='EDGES', clamp_overlap=True)
        mesh = bpy.data.meshes.new(f"{self.name}_cyl")
        bm.to_mesh(mesh)
        bm.free()

        obj = bpy.data.objects.new(f"{self.name}_part", mesh)
        bpy.context.collection.objects.link(obj)
        obj.location = center
        obj.rotation_euler = tuple(math.radians(a) for a in rot_deg)
        self._assign_mat(obj, mat_key)
        self.parts.append(obj)
        return obj

    def frustum(self, r1, r2, depth, center, mat_key, segments=16, rot_deg=(0, 0, 0)):
        bm = bmesh.new()
        bmesh.ops.create_cone(
            bm,
            cap_ends=True,
            cap_tris=False,
            segments=segments,
            radius1=r1,
            radius2=r2,
            depth=depth,
        )
        mesh = bpy.data.meshes.new(f"{self.name}_frus")
        bm.to_mesh(mesh)
        bm.free()

        obj = bpy.data.objects.new(f"{self.name}_part", mesh)
        bpy.context.collection.objects.link(obj)
        obj.location = center
        obj.rotation_euler = tuple(math.radians(a) for a in rot_deg)
        self._assign_mat(obj, mat_key)
        self.parts.append(obj)
        return obj

    def join(self, clean_ngons=True):
        bpy.ops.object.select_all(action='DESELECT')
        for p in self.parts:
            p.select_set(True)
        bpy.context.view_layer.objects.active = self.parts[0]
        bpy.ops.object.join()
        joined = bpy.context.active_object
        joined.name = self.name
        bpy.ops.object.transform_apply(location=True, rotation=True, scale=True)

        if clean_ngons:
            # Convert only polygons with >4 verts to tris, keeping clean quads as quads!
            bm = bmesh.new()
            bm.from_mesh(joined.data)
            ngons = [f for f in bm.faces if len(f.verts) > 4]
            if ngons:
                bmesh.ops.triangulate(bm, faces=ngons)
            bmesh.ops.recalc_face_normals(bm, faces=list(bm.faces))
            bm.to_mesh(joined.data)
            bm.free()
        return joined


# ---------------------------------------------------------------------------
# Block Model Builders (centered at X=0, Y=0, Z>=0; -Y = Front/North)
# ---------------------------------------------------------------------------

def build_vending_machine(pal):
    b = ModelBuilder("vending_machine", pal)
    # 4 corner leveling feet
    for sx in (-0.32, 0.32):
        for sy in (-0.28, 0.28):
            b.cylinder(0.04, 0.04, (sx, sy, 0.02), "charcoal", segments=8)

    # Main outer cabinet (x:0.84, y:0.74, z:1.40) -> z from 0.04 to 1.44
    # Non-overlapping shell segments forming recessed front display bay
    b.box((0.84, 0.56, 1.40), (0.0, 0.09, 0.74), "teal_paint", bevel=0.015)    # rear body (y:-0.19..0.37)
    b.box((0.84, 0.20, 0.14), (0.0, -0.295, 1.37), "teal_paint", bevel=0.01)   # top header (z:1.30..1.44)
    b.box((0.84, 0.20, 0.32), (0.0, -0.295, 0.20), "dark_steel", bevel=0.01)   # lower base (z:0.04..0.36)
    b.box((0.08, 0.20, 0.935), (-0.38, -0.295, 0.83), "teal_paint", bevel=0.008) # left pillar (z:0.362..1.298)
    b.box((0.18, 0.20, 0.935), (0.33, -0.295, 0.83), "teal_paint", bevel=0.008)  # right column (z:0.362..1.298)

    # Top glowing "24/7" marquee strip
    b.box((0.72, 0.03, 0.09), (0.0, -0.398, 1.37), "neon_cyan", bevel=0.005)
    b.box((0.76, 0.02, 0.11), (0.0, -0.388, 1.37), "brushed_alu")

    # Recessed dark interior display wall + top internal LED bar
    b.box((0.56, 0.04, 0.94), (-0.06, -0.19, 0.84), "charcoal")
    b.box((0.52, 0.04, 0.025), (-0.06, -0.24, 1.28), "white_led")

    # 3 shelves with 3D bottles, cans, and snack boxes inside
    shelf_zs = (1.06, 0.80, 0.54)
    for idx, sz in enumerate(shelf_zs):
        b.box((0.54, 0.14, 0.02), (-0.06, -0.24, sz), "brushed_alu")
        for slot in range(4):
            px = -0.24 + slot * 0.12
            if idx == 0:
                # Chilled soda cans
                mat = "soda_teal" if slot % 2 == 0 else "crimson_paint"
                b.cylinder(0.036, 0.12, (px, -0.24, sz + 0.07), mat, segments=10, bevel_cap=0.004)
                b.cylinder(0.034, 0.015, (px, -0.24, sz + 0.132), "brushed_alu", segments=10)
            elif idx == 1:
                # Coffee cups & amber bottles
                mat = "espresso" if slot % 2 == 0 else "neon_amber"
                b.frustum(0.028, 0.036, 0.11, (px, -0.24, sz + 0.065), mat, segments=10)
                b.cylinder(0.038, 0.02, (px, -0.24, sz + 0.125), "cream_panel", segments=10)
            else:
                # Snack boxes
                mat = "kraft" if slot % 2 == 0 else "crimson_paint"
                b.box((0.075, 0.08, 0.11), (px, -0.24, sz + 0.065), mat, bevel=0.006)
                b.box((0.06, 0.084, 0.03), (px, -0.24, sz + 0.075), "gold")

    # Glass showcase frame & thin accent panes
    b.box((0.58, 0.02, 0.025), (-0.06, -0.39, 1.29), "brushed_alu")
    b.box((0.58, 0.02, 0.025), (-0.06, -0.39, 0.37), "brushed_alu")
    b.box((0.025, 0.02, 0.94), (-0.34, -0.39, 0.83), "brushed_alu")
    b.box((0.025, 0.02, 0.94), (0.22, -0.39, 0.83), "brushed_alu")

    # Right control panel: OLED display, keypad, coin slot, card reader
    b.box((0.12, 0.02, 0.10), (0.33, -0.402, 1.08), "neon_cyan", bevel=0.004)
    b.box((0.13, 0.015, 0.11), (0.33, -0.392, 1.08), "dark_steel")
    # Keypad buttons (3x3)
    for r in range(3):
        for c in range(3):
            b.box((0.022, 0.02, 0.022), (0.295 + c * 0.035, -0.402, 0.86 + r * 0.035), "brushed_alu")
    # Coin acceptor & contactless reader
    b.box((0.05, 0.025, 0.08), (0.33, -0.40, 0.72), "brass", bevel=0.003)
    b.box((0.09, 0.025, 0.06), (0.33, -0.40, 0.58), "neon_green", bevel=0.003)

    # Pickup dispenser chute at bottom
    b.box((0.54, 0.06, 0.18), (-0.06, -0.388, 0.21), "charcoal", bevel=0.008)
    b.box((0.48, 0.02, 0.11), (-0.06, -0.412, 0.21), "brushed_alu", rot_deg=(12, 0, 0))

    # Side cooling vents
    for i in range(4):
        b.box((0.02, 0.24, 0.025), (-0.425, 0.12, 0.22 + i * 0.06), "charcoal")
        b.box((0.02, 0.24, 0.025), (0.425, 0.12, 0.22 + i * 0.06), "charcoal")

    return b.join()


def build_order_terminal(pal):
    b = ModelBuilder("order_terminal", pal)
    # Sturdy base plate & pedestal column
    b.box((0.82, 0.74, 0.06), (0.0, 0.02, 0.03), "dark_steel", bevel=0.01)
    b.box((0.72, 0.64, 0.36), (0.0, 0.02, 0.24), "navy_paint", bevel=0.015)
    b.box((0.84, 0.76, 0.06), (0.0, 0.02, 0.45), "quartz", bevel=0.012)  # Counter desk top

    # Vertical kiosk spine at rear
    b.box((0.38, 0.22, 0.42), (0.0, 0.18, 0.69), "dark_steel", bevel=0.012)

    # Angled touchscreen monitor housing + glowing UI screen
    b.box((0.54, 0.06, 0.36), (0.0, 0.02, 0.78), "charcoal", bevel=0.012, rot_deg=(-28, 0, 0))
    b.box((0.46, 0.02, 0.28), (0.0, -0.006, 0.79), "neon_cyan", bevel=0.004, rot_deg=(-28, 0, 0))

    # Top status LED bar
    b.box((0.36, 0.03, 0.03), (0.0, 0.08, 0.96), "neon_green", bevel=0.005)

    # Card & coin reader module on right side of desk
    b.box((0.16, 0.20, 0.08), (0.28, -0.14, 0.52), "dark_steel", bevel=0.008)
    b.box((0.11, 0.08, 0.02), (0.28, -0.16, 0.562), "neon_green")
    b.box((0.06, 0.03, 0.04), (0.28, -0.24, 0.52), "brass")  # Coin slot

    # Thermal receipt printer & paper tongue on left side of desk
    b.box((0.18, 0.20, 0.10), (-0.27, -0.12, 0.53), "brushed_alu", bevel=0.008)
    b.box((0.11, 0.08, 0.012), (-0.27, -0.24, 0.525), "paper", rot_deg=(18, 0, 0))

    # Barcode scanner stand in front
    b.cylinder(0.035, 0.03, (0.0, -0.22, 0.495), "charcoal", segments=10)
    b.box((0.05, 0.12, 0.04), (0.0, -0.20, 0.56), "dark_steel", bevel=0.006, rot_deg=(24, 0, 0))
    b.box((0.04, 0.015, 0.025), (0.0, -0.255, 0.54), "neon_red", rot_deg=(24, 0, 0))

    return b.join()


def build_delivery_mailbox(pal):
    b = ModelBuilder("delivery_mailbox", pal)
    # Flanged ground base & heavy steel post
    b.box((0.36, 0.36, 0.05), (0.0, 0.0, 0.025), "dark_steel", bevel=0.008)
    for sx in (-0.13, 0.13):
        for sy in (-0.13, 0.13):
            b.cylinder(0.02, 0.02, (sx, sy, 0.055), "brushed_alu", segments=6)
    b.box((0.14, 0.14, 0.58), (0.0, 0.0, 0.34), "dark_steel", bevel=0.01)
    # Mounting bracket collar
    b.box((0.38, 0.44, 0.05), (0.0, 0.0, 0.64), "brushed_alu", bevel=0.008)

    # Main parcel mailbox body
    b.box((0.46, 0.54, 0.34), (0.0, 0.0, 0.83), "navy_paint", bevel=0.014)
    # Brushed aluminum rain trim collar
    b.box((0.49, 0.57, 0.03), (0.0, 0.0, 1.015), "brushed_alu", bevel=0.006)
    # Curved weatherproof roof cap resting cleanly on collar
    b.cylinder(0.225, 0.535, (0.0, 0.0, 1.03), "navy_paint", segments=16, rot_deg=(90, 0, 0))

    # Front hinged parcel drop door + brass handle + lock plate
    b.box((0.38, 0.04, 0.28), (0.0, -0.275, 0.84), "cream_panel", bevel=0.01)
    b.box((0.14, 0.03, 0.035), (0.0, -0.30, 0.91), "brass", bevel=0.004)
    b.box((0.28, 0.02, 0.05), (0.0, -0.295, 0.77), "crimson_paint")

    # Side "PARCEL POST" plaque & upright status flag
    b.box((0.02, 0.32, 0.12), (-0.235, 0.0, 0.85), "gold", bevel=0.004)
    b.cylinder(0.018, 0.04, (0.245, -0.10, 0.84), "brushed_alu", segments=8, rot_deg=(0, 90, 0))
    b.box((0.02, 0.04, 0.24), (0.265, -0.10, 0.94), "neon_red", bevel=0.004)
    b.box((0.02, 0.10, 0.07), (0.265, -0.05, 1.03), "neon_red", bevel=0.004)

    return b.join()


def build_parcel_crate(pal):
    b = ModelBuilder("parcel_crate", pal)
    # Main reinforced cardboard/wood body
    b.box((0.68, 0.68, 0.56), (0.0, 0.0, 0.29), "kraft", bevel=0.012)
    # Bottom pallet runners
    for sx in (-0.24, 0.0, 0.24):
        b.box((0.10, 0.70, 0.04), (sx, 0.0, 0.02), "oak_wood", bevel=0.004)

    # 8 protective steel/brass corner brackets
    for sx in (-0.32, 0.32):
        for sy in (-0.32, 0.32):
            for sz in (0.07, 0.54):
                b.box((0.11, 0.11, 0.09), (sx, sy, sz), "dark_steel", bevel=0.006)

    # Top packing tape seam + cross-straps
    b.box((0.14, 0.70, 0.015), (0.0, 0.0, 0.574), "tape")
    b.box((0.70, 0.06, 0.58), (0.0, -0.16, 0.30), "teal_paint", bevel=0.004)
    b.box((0.70, 0.06, 0.58), (0.0, 0.16, 0.30), "teal_paint", bevel=0.004)

    # Shipping label sticker on front & top with barcode accent
    b.box((0.26, 0.015, 0.18), (0.10, -0.345, 0.32), "paper", bevel=0.002)
    b.box((0.18, 0.018, 0.04), (0.10, -0.348, 0.27), "charcoal")
    b.box((0.24, 0.18, 0.015), (-0.12, 0.08, 0.578), "paper", bevel=0.002)
    b.box((0.08, 0.08, 0.02), (-0.12, -0.346, 0.42), "crimson_paint", bevel=0.004)

    return b.join()


def build_market_display_counter(pal):
    b = ModelBuilder("market_display_counter", pal)
    # Recessed dark base kickplate
    b.box((0.96, 0.88, 0.10), (0.0, 0.02, 0.05), "dark_walnut")
    # Oak cabinet body
    b.box((1.00, 0.94, 0.62), (0.0, 0.0, 0.41), "oak_wood", bevel=0.008)
    # Front decorative recessed drawer/door panels + brass handles
    for sx in (-0.25, 0.25):
        b.box((0.40, 0.03, 0.48), (sx, -0.475, 0.41), "dark_walnut", bevel=0.006)
        b.box((0.12, 0.025, 0.025), (sx, -0.495, 0.55), "brass", bevel=0.004)

    # Overhanging quartz counter slab
    b.box((1.00, 1.00, 0.08), (0.0, 0.0, 0.76), "quartz", bevel=0.01)

    # Raised glass display hood & metal corner stanchions
    for sx in (-0.44, 0.44):
        for sy in (-0.40, 0.36):
            b.cylinder(0.022, 0.20, (sx, sy, 0.89), "brushed_alu", segments=8)
    b.box((0.92, 0.80, 0.025), (0.0, -0.02, 0.985), "glass_tint", bevel=0.004)
    b.box((0.92, 0.025, 0.18), (0.0, -0.41, 0.89), "glass_tint")
    # Brass front price-tag rail
    b.box((0.92, 0.03, 0.035), (0.0, -0.44, 0.82), "brass", bevel=0.004)

    return b.join()


def build_market_sign(pal):
    b = ModelBuilder("market_sign", pal)
    # Back wall mounting plate & struts (attached to +Y in Blender => +Z in MC wall face)
    b.box((0.88, 0.06, 0.58), (0.0, 0.45, 0.50), "dark_steel", bevel=0.01)
    for sx in (-0.34, 0.34):
        b.box((0.08, 0.14, 0.08), (sx, 0.40, 0.70), "brushed_alu", bevel=0.006)
        b.box((0.08, 0.14, 0.08), (sx, 0.40, 0.30), "brushed_alu", bevel=0.006)

    # Heavy beveled marquee frame
    b.box((0.96, 0.14, 0.68), (0.0, 0.30, 0.50), "navy_paint", bevel=0.018)
    # Glowing light-box face
    b.box((0.86, 0.04, 0.56), (0.0, 0.23, 0.50), "white_led", bevel=0.006)

    # Top & bottom neon accent bars
    b.box((0.88, 0.05, 0.045), (0.0, 0.215, 0.77), "neon_cyan", bevel=0.006)
    b.box((0.88, 0.05, 0.045), (0.0, 0.215, 0.23), "neon_amber", bevel=0.006)

    # 3D stylized "24/7" & shopping cart chevron emblem bars on the sign face
    b.box((0.18, 0.03, 0.22), (-0.24, 0.205, 0.51), "crimson_paint", bevel=0.005)
    b.box((0.18, 0.03, 0.22), (0.0, 0.205, 0.51), "teal_paint", bevel=0.005)
    b.box((0.18, 0.03, 0.22), (0.24, 0.205, 0.51), "neon_amber", bevel=0.005)

    return b.join()


# ---------------------------------------------------------------------------
# UV Unwrap + Cycles Bake + OBJ Export + Studio Preview Render
# ---------------------------------------------------------------------------

def bake_and_export_block(builder_fn, name, pal):
    clear_scene()
    setup_cycles(samples=32)
    pal = get_palette()
    add_studio_lights()

    obj = builder_fn(pal)

    # Create 512x512 bake target image
    tex_name = f"{name}.png"
    tex_path = os.path.join(BLOCK_TEX_DIR, tex_name)
    img = bpy.data.images.new(name, width=512, height=512, alpha=False)

    # Smart UV Project with clean island padding so baked pixels never bleed
    bpy.ops.object.select_all(action='DESELECT')
    obj.select_set(True)
    bpy.context.view_layer.objects.active = obj
    bpy.ops.object.mode_set(mode='EDIT')
    bpy.ops.mesh.select_all(action='SELECT')
    bpy.ops.uv.smart_project(angle_limit=math.radians(55.0), island_margin=0.025)
    bpy.ops.object.mode_set(mode='OBJECT')

    # Inject active Image Texture node into every material on the object for Cycles baking
    for mat in obj.data.materials:
        if mat and mat.use_nodes:
            tex_node = mat.node_tree.nodes.new("ShaderNodeTexImage")
            tex_node.image = img
            mat.node_tree.nodes.active = tex_node

    # Bake COMBINED with soft neutral studio lighting + AO feel
    bpy.context.scene.cycles.samples = 24
    bpy.context.scene.cycles.bake_type = 'COMBINED'
    bpy.context.scene.render.bake.margin = 4
    bpy.ops.object.bake(type='COMBINED')

    img.filepath_raw = tex_path
    img.file_format = 'PNG'
    img.save()

    # Export OBJ mapped to Minecraft coordinates:
    # Blender: X[-0.5..0.5], Y[-0.5..0.5] (-Y=front), Z[0..h]
    # Shift object by (+0.5, +0.5, 0.0) in Blender so after axis swap:
    #   Blender +X -> MC +X [0..1]
    #   Blender +Z -> MC +Y [0..h]
    #   Blender +Y -> MC +Z [0..1] (with front at -Y -> +Z? Wait: let's verify!)
    # With forward_axis='Z', up_axis='Y':
    #   Blender (X, Y, Z) -> OBJ (X, Z, Y)
    #   Wait: in MC, North/Front is -Z! So Blender -Y (front) -> OBJ -Z (front)!
    #   Therefore Blender Y in [-0.5..0.5] maps directly to OBJ Z in [-0.5..0.5],
    #   and shifting in Blender by (+0.5, +0.5, 0.0) puts everything in [0..1] x [0..h] x [0..1]
    #   with front face at Z ≈ 0 (North)!
    # With forward_axis='Z', up_axis='Y' in Blender 5.3:
    # Blender (-X, Z, Y) maps to OBJ (X, Y, Z).
    # So shifting by (-0.5, +0.5, 0.0) in Blender puts OBJ cleanly in [0..1] x [0..h] x [0..1]
    # with front face (-Y in Blender) at Z ≈ 0 (Minecraft North = -Z)!
    obj.location = (-0.5, 0.5, 0.0)
    bpy.ops.object.transform_apply(location=True, rotation=False, scale=False)

    obj_path = os.path.join(OBJ_DIR, f"{name}.obj")
    bpy.ops.wm.obj_export(
        filepath=obj_path,
        export_selected_objects=True,
        forward_axis='Z',
        up_axis='Y',
        global_scale=1.0,
        apply_modifiers=True,
        export_uv=True,
        export_normals=True,
        export_materials=False,
        export_triangulated_mesh=False,
    )

    # Render studio preview for visual inspection
    render_preview(obj, os.path.join(RENDER_DIR, f"preview_{name}.png"))
    print(f"[BLENDER] Exported block OBJ + baked UV texture: {name} -> {obj_path}, {tex_path}")


def render_preview(target_obj, out_path, res=512, transparent=False):
    scene = bpy.context.scene
    # Compute bounding center
    coords = [target_obj.matrix_world @ Vector(c) for c in target_obj.bound_box]
    center = sum(coords, Vector()) / 8.0
    extent = max(
        max(c.x for c in coords) - min(c.x for c in coords),
        max(c.y for c in coords) - min(c.y for c in coords),
        max(c.z for c in coords) - min(c.z for c in coords),
        0.5,
    )

    cam_data = bpy.data.cameras.new("PreviewCam")
    cam_data.lens = 48
    cam_obj = bpy.data.objects.new("PreviewCam", cam_data)
    bpy.context.collection.objects.link(cam_obj)

    cam_pos = center + Vector((extent * 1.45, -extent * 1.75, extent * 1.05))
    cam_obj.location = cam_pos
    direction = center - cam_pos
    cam_obj.rotation_euler = direction.to_track_quat('-Z', 'Y').to_euler()
    scene.camera = cam_obj

    scene.render.resolution_x = res
    scene.render.resolution_y = res
    scene.render.film_transparent = transparent
    scene.render.image_settings.file_format = 'PNG'
    scene.render.image_settings.color_mode = 'RGBA' if transparent else 'RGB'
    scene.render.filepath = out_path
    scene.cycles.samples = 48 if transparent else 32
    bpy.ops.render.render(write_still=True)

    bpy.data.objects.remove(cam_obj, do_unlink=True)
    bpy.data.cameras.remove(cam_data)


# ---------------------------------------------------------------------------
# Item Icon 3D Models & Transparent Studio Renders (128x128 RGBA)
# ---------------------------------------------------------------------------

def render_icon(builder_fn, out_path, res=128, cam_offset=(0.0, -1.65, 0.35), ortho_scale=1.15):
    clear_scene()
    setup_cycles(samples=64)
    pal = get_palette()
    add_studio_lights()

    obj = builder_fn(pal)
    coords = [obj.matrix_world @ Vector(c) for c in obj.bound_box]
    center = sum(coords, Vector()) / 8.0

    cam_data = bpy.data.cameras.new("IconCam")
    cam_data.type = 'ORTHO'
    cam_data.ortho_scale = ortho_scale
    cam_obj = bpy.data.objects.new("IconCam", cam_data)
    bpy.context.collection.objects.link(cam_obj)
    cam_pos = center + Vector(cam_offset)
    cam_obj.location = cam_pos
    cam_obj.rotation_euler = (center - cam_pos).to_track_quat('-Z', 'Y').to_euler()

    scene = bpy.context.scene
    scene.camera = cam_obj
    scene.render.resolution_x = res
    scene.render.resolution_y = res
    scene.render.film_transparent = True
    scene.render.image_settings.file_format = 'PNG'
    scene.render.image_settings.color_mode = 'RGBA'
    scene.render.filepath = out_path
    bpy.ops.render.render(write_still=True)
    print(f"[BLENDER] Rendered 3D icon: {out_path}")


def icon_market_coin(pal):
    b = ModelBuilder("market_coin", pal)
    # Outer milled gold coin body
    b.cylinder(0.42, 0.08, (0, 0, 0), "gold", segments=28, rot_deg=(90, 0, 0), bevel_cap=0.015)
    # Inner recessed brass face
    b.cylinder(0.32, 0.09, (0, 0, 0), "brass", segments=24, rot_deg=(90, 0, 0))
    # Raised central market diamond emblem
    b.box((0.20, 0.11, 0.20), (0, 0, 0), "gold", bevel=0.015, rot_deg=(0, 45, 0))
    b.box((0.09, 0.12, 0.09), (0, 0, 0), "neon_cyan", bevel=0.008, rot_deg=(0, 45, 0))
    # Milled rim notches
    for i in range(16):
        ang = i * (2 * math.pi / 16)
        b.box((0.03, 0.07, 0.04), (0.42 * math.cos(ang), 0, 0.42 * math.sin(ang)), "gold", rot_deg=(0, -math.degrees(ang), 0))
    obj = b.join()
    obj.rotation_euler = (math.radians(16), math.radians(-24), math.radians(8))
    bpy.ops.object.transform_apply(rotation=True)
    return obj


def icon_market_credit_card(pal):
    b = ModelBuilder("market_credit_card", pal)
    b.box((0.86, 0.045, 0.56), (0, 0, 0), "sapphire", bevel=0.02)
    b.box((0.865, 0.048, 0.09), (0, 0, 0.14), "dark_steel")  # Stripe
    b.box((0.15, 0.055, 0.12), (-0.23, 0, 0.02), "gold", bevel=0.008)  # EMV chip
    b.box((0.22, 0.052, 0.05), (0.20, 0, -0.15), "neon_cyan", bevel=0.005)
    b.box((0.36, 0.052, 0.035), (-0.14, 0, -0.15), "cream_panel")
    obj = b.join()
    obj.rotation_euler = (math.radians(20), math.radians(-28), math.radians(12))
    bpy.ops.object.transform_apply(rotation=True)
    return obj


def icon_all_in_one_catalog(pal):
    b = ModelBuilder("all_in_one_catalog", pal)
    # Hardcover book
    b.box((0.64, 0.14, 0.80), (0, 0, 0), "crimson_cloth", bevel=0.015)
    b.box((0.58, 0.10, 0.72), (0.04, 0, 0), "paper")  # Page block
    b.box((0.645, 0.145, 0.12), (0, 0, 0.24), "gold", bevel=0.006)
    b.box((0.22, 0.155, 0.22), (0.02, 0, -0.04), "gold", bevel=0.01, rot_deg=(0, 45, 0))
    b.box((0.06, 0.155, 0.18), (0.16, 0, -0.44), "neon_cyan")  # Bookmark ribbon
    obj = b.join()
    obj.rotation_euler = (math.radians(22), math.radians(-26), math.radians(10))
    bpy.ops.object.transform_apply(rotation=True)
    return obj


def icon_order_receipt(pal):
    b = ModelBuilder("order_receipt", pal)
    b.box((0.56, 0.025, 0.82), (0, 0, 0), "paper", bevel=0.006)
    for idx, z in enumerate((0.24, 0.14, 0.04, -0.06)):
        b.box((0.40 - (idx % 2) * 0.10, 0.03, 0.032), (-0.04, 0, z), "charcoal")
    b.box((0.30, 0.032, 0.12), (0.02, 0, -0.24), "neon_green", bevel=0.005, rot_deg=(0, 12, 0))
    obj = b.join()
    obj.rotation_euler = (math.radians(16), math.radians(-22), math.radians(6))
    bpy.ops.object.transform_apply(rotation=True)
    return obj


def icon_market_coffee(pal):
    b = ModelBuilder("market_coffee", pal)
    b.frustum(0.20, 0.28, 0.66, (0, 0, 0), "cream_panel", segments=20)
    b.frustum(0.225, 0.265, 0.30, (0, 0, -0.04), "kraft", segments=20)
    b.cylinder(0.30, 0.07, (0, 0, 0.36), "espresso", segments=20, bevel_cap=0.01)
    b.cylinder(0.26, 0.06, (0, 0, 0.41), "charcoal", segments=20, bevel_cap=0.008)
    b.box((0.12, 0.27, 0.12), (0, 0, -0.02), "gold", bevel=0.005, rot_deg=(0, 45, 0))
    obj = b.join()
    obj.rotation_euler = (math.radians(18), math.radians(-20), 0)
    bpy.ops.object.transform_apply(rotation=True)
    return obj


def icon_market_soda(pal):
    b = ModelBuilder("market_soda", pal)
    b.cylinder(0.24, 0.68, (0, 0, 0), "soda_teal", segments=24, bevel_cap=0.015)
    b.cylinder(0.22, 0.04, (0, 0, 0.35), "brushed_alu", segments=24)
    b.cylinder(0.22, 0.04, (0, 0, -0.35), "brushed_alu", segments=24)
    b.cylinder(0.246, 0.22, (0, 0, 0.02), "neon_cyan", segments=24)
    b.box((0.10, 0.16, 0.02), (0, 0, 0.375), "brushed_alu")
    obj = b.join()
    obj.rotation_euler = (math.radians(20), math.radians(-24), math.radians(12))
    bpy.ops.object.transform_apply(rotation=True)
    return obj


def icon_market_phone(pal):
    b = ModelBuilder("market_phone", pal)
    # Titanium / dark-steel unibody frame
    b.box((0.48, 0.065, 0.88), (0, 0, 0), "dark_steel", bevel=0.028)
    # Brushed aluminum chamfered side rails
    b.box((0.495, 0.032, 0.82), (0, 0, 0), "brushed_alu", bevel=0.012)
    # Side power & volume buttons
    b.box((0.025, 0.022, 0.11), (0.25, 0, 0.14), "gold", bevel=0.004)
    b.box((0.025, 0.022, 0.08), (-0.25, 0, 0.18), "brushed_alu", bevel=0.004)
    b.box((0.025, 0.022, 0.08), (-0.25, 0, 0.06), "brushed_alu", bevel=0.004)

    # Edge-to-edge glowing AMOLED display
    b.box((0.42, 0.018, 0.78), (0, -0.028, 0.0), "navy_paint", bevel=0.01)
    # Dynamic Island / speaker notch
    b.box((0.15, 0.022, 0.036), (0, -0.031, 0.34), "charcoal", bevel=0.008)

    # Crisp Market App UI on screen
    b.box((0.36, 0.022, 0.12), (0, -0.031, 0.21), "neon_cyan", bevel=0.006)       # Top banner
    b.box((0.16, 0.022, 0.15), (-0.095, -0.031, 0.03), "gold", bevel=0.006)       # Tile 1
    b.box((0.16, 0.022, 0.15), (0.095, -0.031, 0.03), "crimson_paint", bevel=0.006) # Tile 2
    b.box((0.16, 0.022, 0.15), (-0.095, -0.031, -0.14), "teal_paint", bevel=0.006) # Tile 3
    b.box((0.16, 0.022, 0.15), (0.095, -0.031, -0.14), "neon_amber", bevel=0.006)  # Tile 4
    b.box((0.36, 0.022, 0.09), (0, -0.031, -0.30), "neon_green", bevel=0.006)     # Order button

    obj = b.join()
    obj.rotation_euler = (math.radians(16), math.radians(-24), math.radians(10))
    bpy.ops.object.transform_apply(rotation=True)
    return obj


def icon_market_wallet(pal):
    b = ModelBuilder("market_wallet", pal)
    # Rich dark-walnut leather bi-fold wallet
    b.box((0.76, 0.14, 0.54), (0, 0, 0), "dark_walnut", bevel=0.025)
    b.box((0.78, 0.15, 0.08), (0, 0, 0.12), "oak_wood", bevel=0.01)
    # Gold clasp & coin peeking out
    b.box((0.18, 0.17, 0.14), (0.28, 0, 0.0), "gold", bevel=0.012)
    b.cylinder(0.18, 0.04, (-0.10, 0.0, 0.28), "gold", segments=20, rot_deg=(90, 0, 0), bevel_cap=0.008)
    obj = b.join()
    obj.rotation_euler = (math.radians(18), math.radians(-24), math.radians(10))
    bpy.ops.object.transform_apply(rotation=True)
    return obj


def icon_market_phone(pal):
    b = ModelBuilder("market_phone", pal)
    # Original low-poly road-market handset; deliberately simple and not tied to an installed mod/model.
    b.box((0.52, 0.11, 0.78), (0, 0, 0), "charcoal", bevel=0.035)
    b.box((0.43, 0.025, 0.64), (0, -0.07, 0.015), "navy_paint", bevel=0.018)
    b.box((0.31, 0.026, 0.30), (0, -0.085, 0.15), "neon_cyan", bevel=0.012)
    b.box((0.22, 0.028, 0.055), (0, -0.088, -0.16), "brushed_alu", bevel=0.008)
    b.box((0.16, 0.025, 0.055), (0, -0.088, -0.26), "brushed_alu", bevel=0.008)
    b.box((0.075, 0.020, 0.075), (-0.16, -0.087, 0.31), "neon_green", bevel=0.006)
    b.box((0.075, 0.020, 0.075), (0.16, -0.087, 0.31), "neon_red", bevel=0.006)
    obj = b.join()
    obj.rotation_euler = (math.radians(18), math.radians(-28), math.radians(8))
    bpy.ops.object.transform_apply(rotation=True)
    return obj


def build_mod_icon(pal):
    # Dramatic 3D miniature composition of crate + coin + glowing sign (zero overlap)
    b = ModelBuilder("mod_icon", pal)
    b.box((0.54, 0.54, 0.44), (-0.12, 0.08, -0.02), "kraft", bevel=0.015)
    b.box((0.56, 0.06, 0.46), (-0.12, 0.08, -0.02), "teal_paint")
    b.box((0.11, 0.56, 0.02), (-0.12, 0.08, 0.21), "tape")
    b.cylinder(0.22, 0.055, (0.34, -0.22, 0.04), "gold", segments=24, rot_deg=(78, 0, -22), bevel_cap=0.01)
    b.cylinder(0.15, 0.062, (0.34, -0.22, 0.04), "brass", segments=20, rot_deg=(78, 0, -22))
    b.box((0.58, 0.06, 0.22), (-0.08, -0.10, 0.38), "navy_paint", bevel=0.012)
    b.box((0.50, 0.07, 0.14), (-0.08, -0.10, 0.38), "neon_cyan", bevel=0.006)
    obj = b.join()
    obj.rotation_euler = (math.radians(18), math.radians(-26), math.radians(8))
    bpy.ops.object.transform_apply(rotation=True)
    return obj


def main():
    block_builders = [
        ("vending_machine", build_vending_machine),
        ("order_terminal", build_order_terminal),
        ("delivery_mailbox", build_delivery_mailbox),
        ("parcel_crate", build_parcel_crate),
        ("market_display_counter", build_market_display_counter),
        ("market_sign", build_market_sign),
    ]
    for name, fn in block_builders:
        bake_and_export_block(fn, name, None)

    icon_builders = [
        ("market_coin", icon_market_coin, 128, 1.05),
        ("market_credit_card", icon_market_credit_card, 128, 1.10),
        ("all_in_one_catalog", icon_all_in_one_catalog, 128, 1.10),
        ("market_phone", icon_market_phone, 128, 1.10),
        ("order_receipt", icon_order_receipt, 128, 1.05),
        ("market_coffee", icon_market_coffee, 128, 1.05),
        ("market_soda", icon_market_soda, 128, 1.05),
    ]
    for name, fn, res, ortho in icon_builders:
        render_icon(fn, os.path.join(ITEM_TEX_DIR, f"{name}.png"), res=res, ortho_scale=ortho)

    render_icon(build_mod_icon, os.path.join(ASSETS_DIR, "icon.png"), res=256, cam_offset=(0.0, -2.0, 0.5), ortho_scale=1.25)
    print("[BLENDER] ALL ASSETS GENERATED SUCCESSFULLY!")


if __name__ == "__main__":
    main()
