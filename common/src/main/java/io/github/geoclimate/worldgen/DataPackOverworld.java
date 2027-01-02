package io.github.geoclimate.worldgen;

import com.mojang.serialization.Lifecycle;
import io.github.geoclimate.GeoClimate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.WorldDimensions;

/**
 * When a world was created as GeoClimate but a data pack or mod (Terralith, for example)
 * ships its own {@code dimension/overworld.json}, vanilla uses the data pack's overworld
 * and GeoClimate silently does nothing. This combines the two instead: the data pack's
 * overworld (its terrain shaping, biomes and surface) with GeoClimate's continents and
 * climate in place of its own.
 */
public final class DataPackOverworld {
    private DataPackOverworld() {}

    /** What to bake instead: the dimensions with the combined overworld, and the data pack dimensions without theirs. */
    public record Result(WorldDimensions dimensions, Registry<LevelStem> dataPackDimensions) {}

    public static Optional<Result> combine(WorldDimensions saved, Registry<LevelStem> dataPackDimensions) {
        LevelStem ours = saved.dimensions().get(LevelStem.OVERWORLD);
        if (ours == null
            || !(ours.generator() instanceof NoiseBasedChunkGenerator geoclimate)
            || !WorldSettings.isGeoClimate(geoclimate.generatorSettings().value())) {
            return Optional.empty();
        }
        Optional<LevelStem> theirs = dataPackDimensions.getOptional(LevelStem.OVERWORLD);
        if (theirs.isEmpty()) {
            // Worlds customized before 0.1.0's aquifer fix saved settings that only reached the
            // noise router; baking them in again reaches the aquifer settings too.
            Optional<io.github.geoclimate.config.GeoClimateConfig> custom = WorldSettings.find(geoclimate.generatorSettings().value());
            if (custom.isEmpty() || geoclimate.generatorSettings().unwrapKey().isPresent()) {
                return Optional.empty();
            }
            NoiseGeneratorSettings repaired = WorldSettings.apply(geoclimate.generatorSettings().value(), custom.get());
            Map<ResourceKey<LevelStem>, LevelStem> dimensions = new LinkedHashMap<>(saved.dimensions());
            dimensions.put(LevelStem.OVERWORLD, new LevelStem(ours.type(), new NoiseBasedChunkGenerator(geoclimate.getBiomeSource(), Holder.direct(repaired))));
            return Optional.of(new Result(new WorldDimensions(dimensions), dataPackDimensions));
        }
        LevelStem replacement = ours;
        if (theirs.get().generator() instanceof NoiseBasedChunkGenerator other && !WorldSettings.isGeoClimate(other.generatorSettings().value())) {
            NoiseRouter router = geoclimate.generatorSettings().value().noiseRouter();
            NoiseGeneratorSettings combined = WorldSettings.redirect(other.generatorSettings().value(), router.continents(), router.temperature());
            if (WorldSettings.isGeoClimate(combined)) {
                GeoClimate.LOGGER.info("A data pack replaces the overworld; combining it with GeoClimate's continents and climate");
                replacement = new LevelStem(theirs.get().type(), new NoiseBasedChunkGenerator(other.getBiomeSource(), Holder.direct(combined)));
            } else {
                GeoClimate.LOGGER.warn("A data pack replaces the overworld without using minecraft:overworld/continents or temperature; keeping GeoClimate's own overworld");
            }
        } else {
            GeoClimate.LOGGER.warn("A data pack replaces the overworld with a generator GeoClimate cannot combine with; keeping GeoClimate's own overworld");
        }

        Map<ResourceKey<LevelStem>, LevelStem> dimensions = new LinkedHashMap<>(saved.dimensions());
        dimensions.put(LevelStem.OVERWORLD, replacement);
        MappedRegistry<LevelStem> withoutOverworld = new MappedRegistry<>(Registries.LEVEL_STEM, Lifecycle.stable());
        for (ResourceKey<LevelStem> key : dataPackDimensions.registryKeySet()) {
            if (!key.equals(LevelStem.OVERWORLD)) {
                withoutOverworld.register(key, dataPackDimensions.getOptional(key).orElseThrow(), dataPackDimensions.registrationInfo(key).orElse(RegistrationInfo.BUILT_IN));
            }
        }
        return Optional.of(new Result(new WorldDimensions(dimensions), withoutOverworld.freeze()));
    }
}
