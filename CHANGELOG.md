# Changelog

## 0.1.2 — unreleased

- **GeoClimate in Default worlds.** New worlds of the Default world type now use
  GeoClimate, on single player and dedicated servers. The Customize button works
  for Default worlds, with a **Use GeoClimate** switch to keep one world vanilla,
  and `applyToDefaultWorlds` in the config file turns it off for all new worlds.
  Existing worlds never change. Works with Terralith the same way as the
  GeoClimate world type.

## 0.1.1 — first release

GeoClimate brings Climate Control / Geographicraft's control over continents,
oceans and climate to Minecraft **26.4.1**, on **Fabric** and **NeoForge**.
It's a rewrite for the noise-based world generator Minecraft has used since
1.18, not a port of the old code.

### Customize it in game

- **Everything is in the world creation menu now.** Pick World Type →
  **GeoClimate**, then press **Customize**. Every setting is on one screen,
  grouped into Land and Oceans and Climate, with a tooltip on each.
- **Numbers that mean something.** Landmass frequencies are shown as the share
  of regions that get one ("Large Continents: 16%" means 16% of 16,000 ×
  16,000-block regions hold a large continent). Tooltips give each
  landmass's size, and climate weights show the share of zones they produce.
- **Settings belong to the world.** What you choose is saved with that world,
  so each world keeps its own geography and later edits to the config file
  don't change it. `config/geoclimate.json` still exists: it sets the
  starting values on the Customize screen, and the settings for worlds made
  without it, such as servers (`level-type=geoclimate:geoclimate`).

### Geography

- **Continents and islands in five sizes**, from huge continents about
  16,000 × 8,000 blocks down to small islands that break into archipelagos,
  each with its own frequency.
- **Keep Landmasses Apart** cuts channels where landmasses would merge, and
  **Landmass Size** scales everything up or down.
- **New: choose what you spawn on.** Spawn On picks the landmass at spawn
  (none, small or large island, or small, medium or large continent),
  whatever the other sliders say. Set every continent to 0% and spawn on a
  small continent for an island world with one landmass in the middle.
- **Mushroom islands** only in open ocean, **coastline wobble** for bays and
  peninsulas, and a **spawn offset** to move the spawn landmass.

### Climate

- **Climate zones or latitude bands.** Zones split the world into irregular
  hot, warm, cool and snowy regions weighted by your settings. Bands repeat
  warm, hot, warm, cool, snowy, cool from north to south, like the original.
- **Smooth borders.** Climates blend into each other, and hot and snowy zones
  are always kept apart by a milder strip. **Wide Climate Buffers** doubles
  it.
- **New: Frozen Oceans** (None / Near Coasts / Everywhere) and **Sea Ice
  Reach**. Snowy seas no longer have to become endless ice sheets: by
  default, sea ice only forms within 256 blocks of land, with open cold water
  further out.
- Zone size, border wobble, border blending and variety within zones are all
  adjustable.

### Works with other world generation mods

- **Terralith, and other mods that replace the overworld, now combine with
  GeoClimate** instead of silently replacing it. You get their biomes,
  terrain shaping and surfaces on GeoClimate's continents and climate. Tested
  with Terralith 3.0.0, and with Terralith plus Biomes O' Plenty.
- Add such mods **before** creating a world. Changing an existing world's
  generator can crash chunk generation in 26.4.1, with or without GeoClimate.

### Tools

- `/geoclimate map [radius]` saves a top-down map of land and climate around
  you into the world folder, without generating chunks.
- `/geoclimate info` tells you whether GeoClimate is generating the world
  you're in, and from which settings.

### Known limitations

- Not ported yet from the original: per-biome frequency settings, mountain
  chains, river and beach options, village biome control, and applying
  GeoClimate to the Default world type.
- Terralith turns some special terrain (arches, craters, spikes) on and off
  by temperature, so these can end abruptly at a climate border. A higher
  Border Blending softens this.
- Servers can't use the Customize screen; they use the config file.
