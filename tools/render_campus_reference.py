"""Create an orthographic review camera in memory; never write back to the supplied blend."""
import bpy, sys
from pathlib import Path
out=Path(sys.argv[-1])
sc=bpy.context.scene
# Camera uses +Y as image-up. The source model labels X east and Y north.
cd=bpy.data.cameras.new("Calibration orthographic camera")
cam=bpy.data.objects.new("Calibration orthographic camera",cd)
sc.collection.objects.link(cam)
cam.location=(-1.052,-3.156,600)
cam.rotation_euler=(0,0,0)
cd.type='ORTHO'
cd.ortho_scale=850
cd.clip_end=1100
sc.camera=cam
sc.render.engine="BLENDER_WORKBENCH"
sc.render.use_sequencer=False
sc.render.use_compositing=False
sc.render.resolution_x=1870; sc.render.resolution_y=1210;sc.render.resolution_percentage=100
sc.render.film_transparent=False
sc.view_settings.view_transform="Standard"
sc.render.image_settings.file_format='JPEG'
sc.render.image_settings.quality=90
s=sc.display.shading
s.light='STUDIO'; s.color_type='TEXTURE';s.show_shadows=True; s.show_cavity=True;s.cavity_type='WORLD';s.cavity_ridge_factor=.7;s.cavity_valley_factor=.8
s.background_type='WORLD'
sc.world.color=(.33,.37,.40)
sc.view_settings.exposure=.52
sc.view_settings.gamma=1.0
for material in bpy.data.materials:
    if material.node_tree:
        texture=next((n for n in material.node_tree.nodes if n.type=='TEX_IMAGE' and n.image and n.image.name=='campus-surfaces'),None)
        if texture:
            material.node_tree.nodes.active=texture
        else:
            # Workbench otherwise displays purple normal maps as surface colours.
            for node in list(material.node_tree.nodes):
                if node.type=='TEX_IMAGE' and node.image and any(
                        name in node.image.name.lower() for name in ("normal","rough","height")):
                    material.node_tree.nodes.remove(node)
# Workbench cannot evaluate the ponds' layered ripple shader. Show a flat water
# swatch on these measured faces so their shorelines and boardwalk slots stay legible.
water=bpy.data.materials.new("Orthographic reference | water")
water.diffuse_color=(.22,.40,.39,1)
for name in ("Water | north reflecting pond","Water | south planted pond",
             "CC PLAZA | 04 Water | continuous rippled rectangle","AA West basin | 02 Rippled water surface"):
    obj=bpy.data.objects.get(name)
    if obj:
        for slot in obj.material_slots:
            slot.material=water
sc.display.render_aa='FXAA'
sc.render.filepath=str(out/'model-orthographic.jpg')
bpy.ops.render.render(write_still=True)
print('CAM',cd.type,cd.ortho_scale, list(cam.location))
