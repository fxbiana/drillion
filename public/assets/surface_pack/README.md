# Drillion surface pack

137 separate PNGs, including animation variants and 6 optional alternatives. The first ten standalone generated assets are preserved under short filenames. Remaining assets were extracted from the approved atlas and are prototype-quality; inspect edges, seams, scale and animation alignment. Some frames may need refinement.

Copy the folders to public/assets/surface. Render with image-rendering: pixelated. Layer sky, mountains, forest, terrain, structures, drill, effects and HUD. Move clouds horizontally; anchor trees at bottom center and sway gently; emit smoke above chimney with upward drift and fade; flicker windows and lanterns; cycle drill frames at 8–12 fps while descending. Use CSS or Canvas for cable extension and glow. Pause motion when reduced motion is requested.

The sky has baked clouds; separate cloud sprites add independent motion. Pulley and window art is baked into some base sprites, drill frames include cables, and minecart standalone sprites include short tracks. For fully independent animation, use separate overlays or mask/redraw those areas. Bush and flag each have three frames, not four. No claim of seamless tiling or finished animation registration. Birds, independent drill body/bit, track-only art, and other checklist items absent from the manifest remain unfinished.

manifest.json contains actual filenames and dimensions. The alternatives folder is optional; mining_camp_alt is a composite decoration, not independently animated.
