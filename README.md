# GeoClimate

Continents, oceans and climate zones you can configure, for Minecraft 26.4.1 on
**Fabric** and **NeoForge**. An unofficial successor to
[Climate Control / Geographicraft](https://github.com/Zeno410/Geographicraft)
by Zeno410, rewritten for the noise-based world generator Minecraft has used
since 1.18. Licensed LGPL-3.0-or-later, like the original (see `NOTICE.md`).

| Climate zones (default) | Latitude bands (`bandedClimateWidth: 2000`) |
|---|---|
| ![zones](docs/map-zones.png) | ![bands](docs/map-bands.png) |

Both maps are 32,768 blocks across, seed 12345, rendered in game with
`/geoclimate map 16384`. Blue is ocean (darker is deeper, pale blue is frozen).
Land is coloured by climate: white snowy, teal cold, green temperate,
yellow-green warm, orange hot.

## Downloading a build

Every push is built by GitHub Actions. Open the repository's **Actions** tab,
click the newest successful **Build** run, and download **geoclimate-fabric** or
**geoclimate-neoforge** under *Artifacts*. Each downloads as a zip holding one
jar; unzip it and put the jar in `.minecraft/mods`. The Fabric jar also needs
[Fabric API](https://modrinth.com/mod/fabric-api).

## Using it

- **Single player:** Create World → World → World Type → **GeoClimate**, then
  **Customize** to change any setting for that world (see below).
- **Server:** in `server.properties`, before the world is created:
  `level-type=geoclimate\:geoclimate`
- **Settings file:** `config/geoclimate.json`, written with defaults on first
  start. It provides the starting values on the Customize screen, and the
  settings for worlds created without it (servers).
- **Preview:** `/geoclimate map [radius]` (operators) writes a PNG of the area
  around you into the world folder without generating any chunks.
- **Check:** `/geoclimate info` says whether GeoClimate is generating the
  current dimension, and from which settings.

Only the overworld changes. The Nether and End are vanilla.

## Customize screen

| | |
|---|---|
| ![customize](docs/customize-screen.png) | ![tooltip](docs/customize-tooltip.png) |

Every setting below is on the Customize button of the GeoClimate world type.
Hover over one for what it does. Landmass frequencies are shown as the share
of regions that get one (for example, "Large Continents: 16%" means 16% of
16,000 × 16,000-block regions hold a large continent). Climate weights show
the share of zones they produce.

**Done** saves the settings into that world, in its
`data/minecraft/world_gen_settings.dat`. Each customized world keeps its own
settings, and later edits to the config file don't change it. **Defaults**
restores GeoClimate's built-in defaults, and **Cancel** or Escape leaves the
world as it was. Worlds created without the screen (for example, servers)
read `config/geoclimate.json` each time they start.

## Settings

Names match the original config where one exists. Distances are in blocks.
On the Customize screen, "Small Islands" is `mediumIslandFrequency` (the
original's smallest size).

| Setting | Default | What it does |
|---|---|---|
| `bandedClimateWidth` | 0 | Above 0: climate depends on latitude (Z), in the original's repeating order warm, hot, warm, cool, snowy, cool. 0 uses zones instead. |
| `bandedClimateOffset` | 0 | Shifts the bands by this many bands. |
| `climateZoneSize` | 1536 | Typical width of one climate zone. |
| `hotIncidence` / `warmIncidence` / `coolIncidence` / `snowyIncidence` | 3 / 2 / 2 / 3 | Relative share of each climate among zones. |
| `extremeClimateSeparation` | false | Hot and snowy are always separated by a milder strip; this doubles its width. |
| `climateBorderWobble` | 320 | How far zone and band borders wander from straight lines. |
| `climateTransitionWidth` | 128 | Distance over which temperature blends between zones. |
| `localTemperatureVariation` | 0.9 | 0–1: variety inside a zone (a hot zone has savanna and desert). |
| `frozenOceans` | `coastal` | Which seas in snowy climates freeze: `none` (cold but open), `coastal` (only near land) or `full` (all of them; this can make ice sheets thousands of blocks wide). The original's `frozenIcecaps` was none or full. |
| `seaIceReach` | 256 | With `coastal`, how far from land sea ice reaches. |
| `largeContinentFrequency` | 40 | Large continents (about 16000 × 8000), per thousand grid cells. |
| `mediumContinentFrequency` | 100 | Medium continents (about 8000 × 4000). |
| `smallContinentFrequency` | 60 | Small continents (about 4000 × 2000). |
| `largeIslandFrequency` | 30 | Large islands (about 1000 × 500). |
| `mediumIslandFrequency` | 15 | Medium islands (about 500 × 250). |
| `separateLandmasses` | true | Cuts a channel where two landmasses overlap. |
| `landExpansionRounds` | 1 | Each round above 1 makes landmasses 25% larger. |
| `spawnLandmass` | `small_continent` | The landmass at spawn: `none`, `medium_island`, `large_island`, `small_continent`, `medium_continent` or `large_continent`. It's placed whatever the frequencies are, so it can be the only landmass of its kind. Replaces the original's `forceStartContinent` (old files with that set to `false` are read as `none`). |
| `xSpawnOffset` / `zSpawnOffset` | 0 | Where the spawn landmass is centred. |
| `mushroomIslandIncidence` | 10 | Mushroom islands, only in open ocean. |
| `coastWobble` | 256 | How far coastlines wander from the landmass outline. |

With the defaults about a quarter of the world is land.

### Example: an island world with one continent

Islands everywhere and a single small continent at spawn:

```json
{
  "largeContinentFrequency": 0,
  "mediumContinentFrequency": 0,
  "smallContinentFrequency": 0,
  "largeIslandFrequency": 60,
  "mediumIslandFrequency": 60,
  "spawnLandmass": "small_continent"
}
```

Settings left out keep their defaults.

![island world](docs/map-island-world.png)

### Not ported yet

From the original: per-biome frequency settings and modded-biome packages,
mountain chains, river reduction and wider rivers, wide beaches, village biome
control, random biomes, and applying the changes to the Default world type
(`suppressInStandardWorlds` etc.). GeoClimate is a separate world type instead.

## Other world generation mods

Mods and data packs that replace the whole overworld (they ship their own
`dimension/overworld.json`; Terralith is one) normally win over any world type,
so in vanilla they would silently replace GeoClimate. In a world created as
GeoClimate, GeoClimate combines with them instead: their terrain shaping,
biomes and surface, with GeoClimate's continents and climate. This is tested
with Terralith 3.0.0 on Fabric and NeoForge. `/geoclimate info` shows whether
it's active.

Terralith switches some special terrain (arches, craters, calderas, spikes,
skylands) on and off by temperature. GeoClimate's climate zones change
temperature faster than vanilla does, so these features can end abruptly at a
climate border. A higher **Border Blending** (`climateTransitionWidth`) softens
this.

Add such mods before creating the world. In Minecraft 26.4.1, changing an
existing world's overworld generator (for example, adding Terralith to a world
that already has chunks) can crash chunk generation. That happens with or
without GeoClimate.

## How it works

Since 1.18 the overworld is driven by noise values. Biomes are picked from
temperature, humidity, continentalness, erosion, depth and weirdness, and
terrain height follows continentalness. GeoClimate replaces two of them:

- **Continentalness** (`geoclimate:landmasses`, `core/LandmassLayout`): rotated
  ellipses on jittered grids, one grid per size category, roughened by noise.
  The signed distance to the nearest coast is turned into continentalness, so
  terrain, beaches and ocean depth all follow the landmass layout.
- **Temperature** (`geoclimate:climate`, `core/ClimateMap`): latitude bands or
  random climate zones, each mapped to a range of vanilla temperatures, blended
  smoothly across borders.

Everything else (erosion, rivers, caves, mountains, structures) is vanilla. The
`GeoClimate` world preset uses noise settings `geoclimate:overworld`. At build
time, `generateWorldgenData` copies the vanilla overworld noise settings and
every terrain function that depends on continentalness or temperature into
the `geoclimate` namespace, redirected to the two replacements. Because they
come from the Minecraft jar being built against, they stay in step with that
version.

## Building

Needs JDK 25.

```bash
./gradlew build
```

Jars land in `fabric/build/libs/` and `neoforge/build/libs/`. The Fabric jar
needs Fabric API.

```bash
./gradlew :common:test
```

```bash
./gradlew :fabric:runServer
```

| Folder | Contents |
|---|---|
| `common/` | All logic, against vanilla classes only (via NeoForm). Compiled into both jars. |
| `common/src/main/java/.../core/` | Pure-Java generators, unit-tested without Minecraft. |
| `fabric/`, `neoforge/` | Thin entry points: register the two density function types and the command, load the config. |

Versions live in `gradle.properties`.

## Releasing

1. Set `mod_version` in `gradle.properties` and add the version to
   `CHANGELOG.md`.
2. On GitHub, open Releases → Draft a new release, create the tag `v` +
   the version (for example `v0.1.1`) on `main`, paste the changelog entry,
   and publish.
3. The Release workflow builds both jars from that tag and attaches them to
   the release within a few minutes. It refuses to attach anything unless the
   release's tag or title matches `mod_version`.
4. If the jars don't appear, run it by hand: Actions → Release → Run
   workflow, and enter the release's tag.

## Backporting

Every version since 1.18 uses the same noise-driven generator, so the
generators in `core/` port unchanged. What differs per version:

- **Density function API.** 26.4.1 compiles functions into `DensitySampler`s.
  Older versions such as 1.21 use `compute(FunctionContext)` / `fillArray`. Only
  `LandmassFunction` and `ClimateFunction` (about 100 lines each) touch it.
- **Noise JSON format.** 26.4.1 noise files use `base_octave` / `octave_count`.
  Older versions such as 1.21 use `firstOctave` / `amplitudes`. That affects the three
  files in `data/geoclimate/worldgen/noise/`.
- **Names.** Older versions are obfuscated and need Mojang mappings, and some
  classes were renamed (older versions have `ResourceLocation` where 26.x has
  `Identifier`, for example).
- **Loader APIs.** Command registration and registries changed a little.

Copying the terrain functions needs no changes, because `generateWorldgenData`
reads them from whichever Minecraft jar is being built against.
