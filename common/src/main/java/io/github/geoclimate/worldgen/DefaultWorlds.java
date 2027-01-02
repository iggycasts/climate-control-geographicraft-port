package io.github.geoclimate.worldgen;

import io.github.geoclimate.GeoClimate;
import io.github.geoclimate.config.GeoClimateConfig;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.WorldDimensions;

/**
 * GeoClimate in the Default world type. Only ever applied while a new world is being created
 * (the Create World screen and a dedicated server's first start), so existing worlds never
 * change: each world saves its own generator, and a world saved as vanilla stays vanilla.
 */
public final class DefaultWorlds {
    public static final ResourceKey<NoiseGeneratorSettings> GEOCLIMATE_OVERWORLD =
        ResourceKey.create(Registries.NOISE_SETTINGS, GeoClimate.id("overworld"));

    private DefaultWorlds() {}

    public static boolean enabled() {
        return GeoClimateConfig.get().applyToDefaultWorlds;
    }

    /** The Default world type's overworld: vanilla's overworld noise settings with its multi-noise biomes. */
    public static boolean isVanillaDefault(ChunkGenerator generator) {
        return generator instanceof NoiseBasedChunkGenerator noise
            && noise.generatorSettings().is(NoiseGeneratorSettings.OVERWORLD)
            && noise.getBiomeSource() instanceof MultiNoiseBiomeSource;
    }

    /** The same dimensions with a Default overworld switched to GeoClimate; anything else unchanged. */
    public static WorldDimensions toGeoClimate(HolderLookup.Provider registries, WorldDimensions dimensions) {
        return swap(registries, dimensions, GEOCLIMATE_OVERWORLD, isVanillaDefault(dimensions.overworld()));
    }

    /** Undoes {@link #toGeoClimate}: a GeoClimate overworld goes back to vanilla's Default overworld. */
    public static WorldDimensions toVanilla(HolderLookup.Provider registries, WorldDimensions dimensions) {
        boolean ours = dimensions.overworld() instanceof NoiseBasedChunkGenerator noise && WorldSettings.isGeoClimate(noise.generatorSettings().value());
        return swap(registries, dimensions, NoiseGeneratorSettings.OVERWORLD, ours);
    }

    private static WorldDimensions swap(
        HolderLookup.Provider registries, WorldDimensions dimensions, ResourceKey<NoiseGeneratorSettings> target, boolean applies
    ) {
        if (!applies || !(dimensions.overworld() instanceof NoiseBasedChunkGenerator noise)) {
            return dimensions;
        }
        Optional<? extends Holder<NoiseGeneratorSettings>> settings = registries.lookupOrThrow(Registries.NOISE_SETTINGS).get(target);
        if (settings.isEmpty()) {
            GeoClimate.LOGGER.warn("Noise settings {} are missing; leaving the overworld as it is", target.identifier());
            return dimensions;
        }
        return dimensions.replaceOverworldGenerator(registries, new NoiseBasedChunkGenerator(noise.getBiomeSource(), settings.get()));
    }
}
