# Development notes

For maintainers. Players only need the [README](../README.md).

## Releasing

1. Set `mod_version` in `gradle.properties` and add the version to
   `CHANGELOG.md`.
2. On GitHub, open Releases → Draft a new release, create the tag `v` +
   the version on the branch being released, and publish. Use `v0.1.1` for
   `main` (26.4.1) `v0.1.1+1.21.1` for the `mc/1.21.1` branch and `v0.1.1+1.20.1` for
   `mc/1.20.1`, so each
   Minecraft version gets its own release.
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
