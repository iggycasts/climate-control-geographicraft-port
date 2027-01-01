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
        return rewriteAll(noise, rule, noise.spawnTarget());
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
        return rewriteAll(noise, rule, redirectSpawnTargets(noise.spawnTarget(), continents, temperature));
    }

    /**
     * Spawn targets name their functions by registry reference (the codec allows nothing else),
     * so they can only be pointed at GeoClimate's registered functions, not at inline ones.
     * That covers worlds combined with a data pack's overworld; a customized world's spawn
     * search still uses its registered functions.
     */
    private static java.util.List<net.minecraft.world.level.levelgen.SpawnTargetPoint> redirectSpawnTargets(
        java.util.List<net.minecraft.world.level.levelgen.SpawnTargetPoint> targets, DensityFunction continents, DensityFunction temperature
    ) {
        java.util.Optional<net.minecraft.core.Holder<DensityFunction>> ourContinents = reference(continents);
        java.util.Optional<net.minecraft.core.Holder<DensityFunction>> ourTemperature = reference(temperature);
        return targets.stream().map(target -> {
            Map<net.minecraft.core.Holder<DensityFunction>, net.minecraft.world.level.biome.Climate.Parameter> parameters = new java.util.LinkedHashMap<>();
            target.parameters().forEach((function, parameter) -> {
                net.minecraft.core.Holder<DensityFunction> key = function;
                if (function.is(VANILLA_CONTINENTS) && ourContinents.isPresent()) {
                    key = ourContinents.get();
                } else if (function.is(VANILLA_TEMPERATURE) && ourTemperature.isPresent()) {
                    key = ourTemperature.get();
                }
                parameters.put(key, parameter);
            });
            return new net.minecraft.world.level.levelgen.SpawnTargetPoint(parameters);
        }).toList();
    }

    private static java.util.Optional<net.minecraft.core.Holder<DensityFunction>> reference(DensityFunction function) {
        return function instanceof DensityFunctions.HolderHolder holder && holder.function().unwrapKey().isPresent()
            ? java.util.Optional.of(holder.function())
            : java.util.Optional.empty();
    }

    private static final net.minecraft.resources.ResourceKey<DensityFunction> VANILLA_CONTINENTS = net.minecraft.resources.ResourceKey.create(
        net.minecraft.core.registries.Registries.DENSITY_FUNCTION, net.minecraft.resources.Identifier.withDefaultNamespace("overworld/continents"));
    private static final net.minecraft.resources.ResourceKey<DensityFunction> VANILLA_TEMPERATURE = net.minecraft.resources.ResourceKey.create(
        net.minecraft.core.registries.Registries.DENSITY_FUNCTION, net.minecraft.resources.Identifier.withDefaultNamespace("overworld/temperature"));

    /**
     * Applies a rewrite to every density function in the settings: the noise router, and
     * also the aquifer settings (which read surface level and depth, and so continentalness)
     * and the debug functions. Rewriting only the router left water placed for a different
     * land layout: oceans at sea level hanging over land, and walls of water.
     */
    private static NoiseGeneratorSettings rewriteAll(
        NoiseGeneratorSettings noise, DfRewriteRule rule, java.util.List<net.minecraft.world.level.levelgen.SpawnTargetPoint> spawnTarget
    ) {
        NoiseRouter router = noise.noiseRouter().rewrite(rule);
        var aquifers = noise.aquifers().map(config -> config.rewrite(rule));
        var debug = new NoiseGeneratorSettings.DebugFunctions(
            noise.debugFunctions().functions().stream()
                .map(entry -> new NoiseGeneratorSettings.DebugFunctionEntry(entry.label(), rule.rewrite(entry.function())))
                .toList()
        );
        return new NoiseGeneratorSettings(
            noise.noiseSettings(),
            noise.defaultFluid(),
            router,
            noise.materialRule(),
            spawnTarget,
            noise.seaLevel(),
            noise.disableMobGeneration(),
            aquifers,
            noise.useLegacyRandomSource(),
            debug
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
