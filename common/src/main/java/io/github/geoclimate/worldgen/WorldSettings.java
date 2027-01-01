package io.github.geoclimate.worldgen;

import io.github.geoclimate.config.GeoClimateConfig;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunctions;
import net.minecraft.world.level.levelgen.densityfunction.DfRewriteRule;

/**
 * Bakes a set of settings into a world's noise settings, so the world keeps them in its
 * own generator data instead of reading the config file.
 *
 * <p>The GeoClimate functions are reached through named references (offset, depth,
 * final_density, ...). Rewriting through a reference copies it inline only if something
 * beneath it changed, so the result inlines just the functions that lead to GeoClimate's
 * two functions and keeps every other reference as it was.
 */
public final class WorldSettings {
    private WorldSettings() {}

    public static NoiseGeneratorSettings apply(NoiseGeneratorSettings noise, GeoClimateConfig settings) {
        GeoClimateConfig frozen = settings.copy().sanitized();
        Map<DensityFunction, DensityFunction> done = new IdentityHashMap<>();
        DfRewriteRule rule = new DfRewriteRule() {
            @Override
            public DensityFunction rewrite(DensityFunction function) {
                DensityFunction result = done.get(function);
                if (result == null) {
                    if (function instanceof LandmassFunction landmasses) {
                        result = landmasses.withSettings(frozen);
                    } else if (function instanceof ClimateFunction climate) {
                        result = climate.withSettings(frozen);
                    } else {
                        result = function.rewriteChildren(this);
                    }
                    done.put(function, result);
                }
                return result;
            }
        };
        return withRouter(noise, noise.noiseRouter().rewrite(rule));
    }

    /**
     * Another overworld's noise settings with its continentalness and temperature taken
     * from GeoClimate: every reference to {@code minecraft:overworld/continents} or
     * {@code minecraft:overworld/temperature}, however deep (terrain shape, erosion, biome
     * inputs), is replaced by the given functions. Everything else stays as it was.
     */
    public static NoiseGeneratorSettings redirect(NoiseGeneratorSettings noise, DensityFunction continents, DensityFunction temperature) {
        Map<DensityFunction, DensityFunction> done = new IdentityHashMap<>();
        DfRewriteRule rule = new DfRewriteRule() {
            @Override
            public DensityFunction rewrite(DensityFunction function) {
                DensityFunction result = done.get(function);
                if (result == null) {
                    if (function instanceof DensityFunctions.HolderHolder holder && holder.function().is(VANILLA_CONTINENTS)) {
                        result = continents;
                    } else if (function instanceof DensityFunctions.HolderHolder holder && holder.function().is(VANILLA_TEMPERATURE)) {
                        result = temperature;
                    } else {
                        result = function.rewriteChildren(this);
                    }
                    done.put(function, result);
                }
                return result;
            }
        };
        return withRouter(noise, noise.noiseRouter().rewrite(rule));
    }

    private static final net.minecraft.resources.ResourceKey<DensityFunction> VANILLA_CONTINENTS = net.minecraft.resources.ResourceKey.create(
        net.minecraft.core.registries.Registries.DENSITY_FUNCTION, net.minecraft.resources.Identifier.withDefaultNamespace("overworld/continents"));
    private static final net.minecraft.resources.ResourceKey<DensityFunction> VANILLA_TEMPERATURE = net.minecraft.resources.ResourceKey.create(
        net.minecraft.core.registries.Registries.DENSITY_FUNCTION, net.minecraft.resources.Identifier.withDefaultNamespace("overworld/temperature"));

    private static NoiseGeneratorSettings withRouter(NoiseGeneratorSettings noise, NoiseRouter router) {
        return new NoiseGeneratorSettings(
            noise.noiseSettings(),
            noise.defaultFluid(),
            router,
            noise.materialRule(),
            noise.spawnTarget(),
            noise.seaLevel(),
            noise.disableMobGeneration(),
            noise.aquifers(),
            noise.useLegacyRandomSource(),
            noise.debugFunctions()
        );
    }

    /** The settings baked into these noise settings, if any. */
    public static Optional<GeoClimateConfig> find(NoiseGeneratorSettings noise) {
        Optional<GeoClimateConfig>[] found = new Optional[] {Optional.empty()};
        Map<DensityFunction, Boolean> seen = new IdentityHashMap<>();
        DfRewriteRule visitor = new DfRewriteRule() {
            @Override
            public DensityFunction rewrite(DensityFunction function) {
                if (found[0].isPresent() || seen.put(function, Boolean.TRUE) != null) {
                    return function;
                }
                if (function instanceof LandmassFunction landmasses && landmasses.settings().isPresent()) {
                    found[0] = landmasses.settings();
                } else if (function instanceof ClimateFunction climate && climate.settings().isPresent()) {
                    found[0] = climate.settings();
                } else {
                    function.rewriteChildren(this);
                }
                return function;
            }
        };
        noise.noiseRouter().rewrite(visitor);
        return found[0].map(GeoClimateConfig::copy);
    }

    /** Whether these noise settings contain GeoClimate's functions at all. */
    public static boolean isGeoClimate(NoiseGeneratorSettings noise) {
        boolean[] found = {false};
        Map<DensityFunction, Boolean> seen = new IdentityHashMap<>();
        DfRewriteRule visitor = new DfRewriteRule() {
            @Override
            public DensityFunction rewrite(DensityFunction function) {
                if (found[0] || seen.put(function, Boolean.TRUE) != null) {
                    return function;
                }
                if (function instanceof LandmassFunction || function instanceof ClimateFunction) {
                    found[0] = true;
                } else {
                    function.rewriteChildren(this);
                }
                return function;
            }
        };
        noise.noiseRouter().rewrite(visitor);
        return found[0];
    }
}
