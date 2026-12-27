# Lycanitary

Standalone, lightweight Iris shader pack for Minecraft 1.21.1. The GLSL is authored for this project and does not bundle Complementary or Photon files.

## Install

Zip the contents of `Lycanitary/` (so `shaders/` and `pack.mcmeta` are at the archive root), place the zip in `.minecraft/shaderpacks`, then select **Lycanitary** in Iris. Iris is optional for the mod itself and is required only to load this shader pack.

## Current effects

- Darkens low-light caves and ruins using the player's sampled eye light.
- Gives the End a cooler, darker grade and a restrained distance haze.
- Adds a warm grade to the Nether and a pulsing red cast inside `lycanitesreborn:kraken_interior`.
- Adds slow, restrained arena effects: drifting embers and heat haze in the Nether, cold star motes and radial refraction in the End, underwater silt and current ripples in the Kraken interior, and violet spores with moving haze in the Veil. Quiet Dream receives a very subdued mist treatment.
- Uses scene depth to keep realm haze on world geometry, soften motes against nearby surfaces and leave the open sky clear. Cave grading now protects torchlight and emissive highlights while deepening shadowed areas.
- Exposes a `Boss Realm Atmosphere` setting in Iris so players can tone down or disable these effects.
- Adds a small depth-aware screen-space glow around bright pixels. Neighboring surfaces at different depths do not bleed into each other.
- Makes the mod's shadow, ember and End ores pulse softly, with narrow animated highlights that travel across the bright veins. Tune this with `Unholy Nightmares Ore Shimmer` in Iris.
- Tints the view underwater and adds a restrained vignette. Both effects can be reduced in shader settings.
- Provides Low, Medium and High option profiles. Medium is the default.

## Limits

This pass adds the drifting motes and haze in screen space, so they do not depend on particle entities and do not need per-tick world scans. It does not yet identify Lycanites entities or ores as separate render layers, so boss rims and ore-only bloom still need a later geometry pass. Ancient City areas receive the cave treatment rather than a structure-specific override. Test the pack with Iris in each dimension before shipping it as a release asset.
