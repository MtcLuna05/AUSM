# Unreleased

- Fixed tilted terrain in Simple Void World on Java 8 when Botania renders the sky with shaders enabled. The view now stays level when you hide and restore the HUD with F1.

# 1.0.10

- Capped reusable shader-adapter application messages to one per adapter family per client session.
- Made the shader screen usable on runtimes without GLFW drag-and-drop support.
- Preserved BSL's `SHADOW` option in non-shadow programs during shader preprocessing.
- Preprocessed dimension mappings and resolved named shader folders using numeric IDs or registered Forge dimension type names.
- Applied dimension-specific program enable expressions to both normal and indexed shader programs, and expanded expression evaluation to support numeric comparisons.
- Kept compiled programs when reloading the same dimension, expanded the dimension cache, and enabled startup precompilation with Custom Main Menu.
- Added a choice between compiling known dimensions at startup and compiling each dimension on first visit.
- Bounded Complementary light-shaft shadow fetches to the size of the bound texture.

# 1.0.9

- Split generated 1.12.2 shader patches into a reusable visual/optimization layer and a structurally validated Complementary-family adapter, ready for additional shader-family adapters.
- Added a BSL v10 adapter with Astral Sorcery textured-sky rendering, BSL-palette legacy emitters and CPU light injection, isotropic multi-colored blocklight diffusion, and a configurable waving-distance optimization.
- Added a MakeUp Ultra Fast 9.x adapter with Astral Sorcery textured-sky rendering, legacy emissive/fluid mappings, Distant Horizons shader routing, and a configurable waving-distance optimization.
- Adapted MakeUp's integer block-entity vertex attribute to GLSL 1.20 so its terrain, entity, hand, weather, and textured programs compile on NVIDIA through AUSM.
- Kept MakeUp's `USE_BASIC_SH` compatibility switch local to its fallback wrappers, preventing Overworld shaders from being forced into the unknown-dimension lighting path.
- Made MakeUp identify grayscale star vertices only during the actual star render phase, preventing a white fixed-function sky-dome color from turning the whole sky white.
- Disabled the water attachment diagnostic during depth-only shadow rendering, avoiding invalid color-buffer reads without changing shadow output.
- Restored Entree's modded-fluid materials, Astral effect lighting/fog bypass, void star/nebula controls, Abyssal atmosphere, legacy emitter handling and emissive coating guards in generated pack patches.
- Preserved shader choices across generated-pack renames and merged legacy Entree block mappings without dropping existing IDs or multiline entries.
- Added a Curvy Pipes 1.12.2 rendering bridge for AUSM's direct Nothirium terrain path, with legacy vertex-array and shader-state handling.
- Added Astral Sorcery constellation rendering and style options to generated Complementary Unbound, Reimagined, and Euphoria AUSM patch packs.
- Replayed Astral Sorcery's native constellation layer over shader-owned skies instead of suppressing it with the replaced sky backing.
- Restored placed colored-light propagation by keeping Euphoria's alternating shadow-compute flood fill advancing every displayed frame, including TESR-only emitters and legacy Entree color IDs.
- Replaced Euphoria ACT's six-axis diffusion stencil with a face-and-edge stencil that removes the visible cross-shaped regions around placed colored lights.
- Restored Simple Void World celestial styles and finite Botania planet, ribbon, rainbow, and skybox details over the shader-owned void sky.
- Applied AbyssalCraft dimension sunlight defines before Complementary evaluates its light colors.
- Added Curvy Pipes geometry to the shader shadow pass while excluding editing previews and damage overlays.

# 1.0.8

- Corrected Distant Horizons packed-light channel handling and matched its target sizing and color upscale to the world framebuffer while keeping depth resampling nearest-neighbor.
- Cached block-layer and block-state lookups more safely, and hardened Bloom layer discovery across render-layer implementations.
- Added bounded CPU timing diagnostics for Nothirium shadow chunk compilation and selection.
- Fixed sky flicker and missing ordinary terrain in SRG-only runtimes by correcting sky and cloud mixin targets.
- Added Distant Horizons 3.3.3 shaderpack terrain and water rendering for Complementary Unbound and Reimagined, with saved terrain and hand depth and render-state restoration.
- Fixed black DH terrain by bypassing native DH antialiasing while shaderpack framebuffer overrides are active; shaderpack temporal antialiasing handles the merged terrain.
- Corrected DH block material IDs and invoked deferred DH water rendering in the AUSM pipeline.
- Fixed deferred DH depth sampling so shaderpack clouds and fog respect opaque DH terrain before water renders.
- Added a horizontal terrain coverage transition for Complementary DH rendering, including when temporal antialiasing is disabled, while preserving foreground depth and terrain where DH is missing.
- Kept shader skies rendering below vanilla's four-chunk sky threshold, without changing the terrain render distance.
- Made Complementary rainbows respect opaque DH terrain and enabled shadow-map reception on DH terrain and water within the existing shadow-map range.
- Added opaque Distant Horizons terrain shadow casting for Complementary, using a separate caster shader and light-space selection in the existing shadow map.
- Removed the automated test suite and its JUnit configuration after in-game DH shader verification.
- Ignore Complementary's reserved unused `composite2` placeholder instead of compiling it as an active shader pass.

# 1.0.7

- Fixed frozen and opaque enchantment glint, and corrected held-item glint depth and hand sway with Complementary shaders.
- Restored block-texture animation with Nothirium and Naughthirium when LoliASM's on-demand animation is enabled, while retaining Celeritas compatibility safeguards.
- Fixed frozen entity-fire textures with LoliASM's on-demand animation.
- Removed forced full skylight coordinates from shaderless terrain rendering.
- Added synthetic skylight for Abyssal Wasteland terrain with Complementary shaders while preserving block light and shadow processing.

# 1.0.6

- Restored Advanced Rocketry space-station planet and sky textures with Complementary shaders, and disabled terrestrial light shafts in space to remove the white haze.
- Fixed missing shadows on small stations and islands by scaling shadow coverage requirements to nearby terrain and checking depth missed by sparse samples.
- Excluded Alfheim light-only sections from shadow terrain coverage counts.

- Removed AUSM's vanilla client packet-handler mixin, including packet-cancellation guards and chunk-triggered tile-entity reconstruction.
- Made AUSM explicitly client-only and disabled its coremod and mixin hooks on dedicated servers. Servers do not need AUSM installed.
- Removed the Better Portals server-world repair.

# 1.0.5

- Restored in-world menu backgrounds and corrected indexed attachment blending.
- Fixed shaderless terrain, the first-person arm, and held items becoming fully bright when lightmap texturing was disabled.
- Fixed the missing crosshair with shaders and Gnetum by restoring the world image before uncached HUD elements render.

# 1.0.4

- Fixed displaced shaderless bloom after enabling and disabling shaders.
- Fixed first-person hand transparency and effects leaking through the hand with shaders enabled.
- Made texture-defined bloom use the dedicated bloom layer, including Random Things luminous blocks without shaders. Removed material-brightness extraction as an alternate bloom source.
- Fixed excess emission on GPOM double slopes and improved contained-block emission handling.
- Improved LittleTiles and CreativeCore vertex-buffer compatibility, including extended vertex layouts and cached render layers.
- Gave the shader menu a dedicated settings-page presentation and consistent top and bottom dirt bars, including when opened in-world.
- Improved Complementary patch selection and luminous-block material configuration.
- Improved Botania sky-rendering compatibility.
- Added terrain/shadow draw batching and optional GPU timing diagnostics.

## Technical Changes

- Resolve chunk-offset uniforms and attributes from the live OpenGL program instead of trusting cached numeric program IDs across shader transitions.
- Keep Minecraft's texture-unit cache synchronized with OpenGL during bloom passes and restore the block-atlas binding afterward.
- Correct hand depth compression, depth-snapshot ownership, and alpha blend state before deferred composition.
- Keep shader-property evaluation used by terrain compilation away from worker-thread OpenGL capability queries.
- Add regression coverage for texture-only bloom routing, shader menus, terrain transforms, compatibility hooks, and hand rendering.

# 1.0.3

- Fixed Complementary's lower sky flickering after terrain finishes loading.
- Fixed corrupted terrain geometry and unreliable chunk rendering on Cleanroom.
- Fixed Complementary Unbound shader compilation in affected configurations.
- Fixed the player’s initial chunk occasionally failing to render after joining a world.
- Improved Complementary patch generation so water, cloud, and material options remain available.

## Technical Changes

- Clamp the Complementary lower-horizon sky input and route shadered lower-sky geometry through the sky pass without applying shaderless fog smoothing.
- Restore each terrain VBO’s own extended vertex layout immediately before it is drawn, including Cleanroom paths that bypass the normal terrain hook.
- Preprocess Complementary Unbound’s late `pi` declaration before dependent includes, and retain direct Complementary program sources rather than overlaying incompatible Euphoria programs.
- Queue a one-time client chunk refresh after the player’s first position packet.
- Keep the Java 8 and Java 25 artifacts aligned for these rendering and shader-compatibility fixes.
