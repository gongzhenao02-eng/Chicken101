# DKU Online / original façade finish maps

Eight material families, each with a 512 × 512 base-color, tangent-space normal and roughness image. The maps were generated as seamless textures from periodic noise and directional grains. No university photo pixels are embedded in these maps. The campus model combines grayscale albedo maps with its original material tints; the swatch sheet demonstrates representative tints, not separate tint textures.

| Finish | Real-world repeat (width × height) | Reference-led use |
|---|---:|---|
| Honed limestone | 1.73 × 1.54 m | Pale matte panels and reveals in DKU’s Academic, Community, Administration and housing exterior photos. Secondary/private elevations stay approximate. |
| Bedded limestone | 2.45 × 1.90 m | Fine depositional lines in the pale horizontal cladding vocabulary of Innovation and WHU–Duke. Structural courses are separate geometry. |
| Cast concrete | 2.40 × 2.10 m | Subtle pinholes and mottling on concrete base, slab and utility surfaces. Not a claim about the exact prefabrication method. |
| Thermal granite | 1.28 × 1.28 m | Mineral flecks on exterior threshold stone, stairs and entrance paving. Existing site paving texture remains. |
| Brushed metal | 0.66 × 0.47 m | Directional micrograin on window frames, louvers, cap flashing and the South Entrance shells. |
| Powder coat | 0.34 × 0.34 m | Fine coated finish for existing red housing lounge panels, ivory coating, and painted utility metal. Red applies only to the original red elements. |
| Warm timber | 2.90 × 0.72 m | Warm soffit and side reveal in the Innovation Building photo, plus existing wood elements. Represents the appearance, not confirmation of an exact species or veneer product. |
| Roof membrane | 1.87 × 1.65 m | Provisional subdued roof finish for existing modeled membrane. Most tops are not shown at close range in the published photos. |

**Sources for visual design:** [Academic Building](https://www.dukekunshan.edu.cn/images/uploads/2024/01/ab-7-1.jpg), [Innovation exterior](https://www.dukekunshan.edu.cn/images/uploads/2024/01/ib-3.jpg), [WHU–Duke](https://www.dukekunshan.edu.cn/images/uploads/2024/01/whu-duke-2.jpg), [Administration façade](https://www.dukekunshan.edu.cn/images/uploads/2024/01/ADBVC-4.jpg), [DKU Phase II project](https://perkinswill.com/project/duke-kunshan-university-phase-ii-campus/), [DKU Phase II campus photo coverage](https://news.dukekunshan.edu.cn/campus-news/a-look-inside-duke-kunshans-bigger-and-better-campus/). The building audit in the app identifies other direct, family and massing-only views. Unsupported material specifications are kept approximate.

**Reuse:** Base images use sRGB and are neutral multipliers: multiply by an appropriate base tint in linear color space. Normal and roughness maps are non-color data; use repeat sampling and a seam-free tangent-space UV projection. The Blender sources pack these maps and the browser GLB embeds them (roughness is packed by the exporter into glTF’s green channel). With the included Python script, regenerate using NumPy and Pillow. No provider account is required.
