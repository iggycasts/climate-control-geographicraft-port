package io.github.geoclimate.worldgen;

import io.github.geoclimate.config.GeoClimateConfig;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.NoiseRouter;

/**
 * Bakes settings into a world's noise settings, and combines GeoClimate with another
 * overworld. In 1.21.1 the aquifer functions are part of the noise router, so rewriting
 * the router covers them too. Named references are kept unless something beneath them
 * changes (see {@link ReferenceVisitor}).
 */
public final class WorldSettings {
    private static final ResourceKey<DensityFunction> VANILLA_CONTINENTS =
        ResourceKey.create(Registries.DENSITY_FUNCTION, ResourceLocation.withDefaultNamespace("overworld/continents"));
    private static final ResourceKey<DensityFunction> VANILLA_TEMPERATURE =
        ResourceKey.create(Registries.DENSITY_FUNCTION, ResourceLocation.withDefaultNamespace("overworld/temperature"));

    private WorldSettings() {}

    private static boolean isOurs(DensityFunction function) {
        return function instanceof LandmassFunction || function instanceof ClimateFunction;
    }

    /** Whether a GeoClimate function is anywhere beneath {@code function}, references included. */
    private static boolean contains(DensityFunction function, Predicate<DensityFunction> test) {
        boolean[] found = {false};
        function.mapAll(f -> {
            if (test.test(f)) found[0] = true;
            return f;
        });
        return found[0];
    }

    /** Whether any of the given named references is beneath {@code function}. */
    private static boolean referencesAny(DensityFunction function, ResourceKey<DensityFunction> a, ResourceKey<DensityFunction> b) {
        boolean[] found = {false};
        function.mapAll(new ReferenceVisitor() {
            @Override
            public DensityFunction visitReference(DensityFunctions.HolderHolder reference) {
                if (reference.function().is(a) || reference.function().is(b)) found[0] = true;
                return found[0] ? reference : null;
            }

            @Override
            public DensityFunction apply(DensityFunction f) {
                return f;
            }
        });
        return found[0];
    }

    public static NoiseGeneratorSettings apply(NoiseGeneratorSettings noise, GeoClimateConfig settings) {
        GeoClimateConfig frozen = settings.copy().sanitized();
        Map<Holder<DensityFunction>, Boolean> relevant = new IdentityHashMap<>();
        ReferenceVisitor visitor = new ReferenceVisitor() {
            @Override
            public DensityFunction visitReference(DensityFunctions.HolderHolder reference) {
                boolean changes = relevant.computeIfAbsent(reference.function(), h -> contains(h.value(), WorldSettings::isOurs));
                return changes ? null : reference;
            }

            @Override
            public DensityFunction apply(DensityFunction f) {
                if (f instanceof LandmassFunction landmasses) return landmasses.withSettings(frozen);
                if (f instanceof ClimateFunction climate) return climate.withSettings(frozen);
                return f;
            }
        };
        return withRouter(noise, mapRouter(noise.noiseRouter(), f -> contains(f, WorldSettings::isOurs) ? f.mapAll(visitor) : f, null));
    }

    /**
     * Another overworld's noise settings with GeoClimate's continentalness and temperature:
     * every reference to {@code minecraft:overworld/continents} or
     * {@code minecraft:overworld/temperature} is replaced, and the router's temperature is
     * GeoClimate's (vanilla 1.21.1 writes it inline, not as a reference).
     */
    public static NoiseGeneratorSettings redirect(NoiseGeneratorSettings noise, DensityFunction continents, DensityFunction temperature) {
        ReferenceVisitor visitor = new ReferenceVisitor() {
            @Override
            public DensityFunction visitReference(DensityFunctions.HolderHolder reference) {
                if (reference.function().is(VANILLA_CONTINENTS)) return continents;
                if (reference.function().is(VANILLA_TEMPERATURE)) return temperature;
                return referencesAny(reference.function().value(), VANILLA_CONTINENTS, VANILLA_TEMPERATURE) ? null : reference;
            }

            @Override
            public DensityFunction apply(DensityFunction f) {
                return f;
            }
        };
        NoiseRouter router = mapRouter(
            noise.noiseRouter(),
            f -> referencesAny(f, VANILLA_CONTINENTS, VANILLA_TEMPERATURE) || isReference(f) ? f.mapAll(visitor) : f,
            temperature
        );
        return withRouter(noise, router);
    }

    private static boolean isReference(DensityFunction f) {
        return f instanceof DensityFunctions.HolderHolder h && (h.function().is(VANILLA_CONTINENTS) || h.function().is(VANILLA_TEMPERATURE));
    }

    /** The settings baked into these noise settings, if any. */
    public static Optional<GeoClimateConfig> find(NoiseGeneratorSettings noise) {
        Optional<GeoClimateConfig>[] found = new Optional[] {Optional.empty()};
        mapRouter(noise.noiseRouter(), f -> {
            if (found[0].isEmpty()) {
                f.mapAll(g -> {
                    if (found[0].isEmpty() && g instanceof LandmassFunction l && l.settings().isPresent()) found[0] = l.settings();
                    if (found[0].isEmpty() && g instanceof ClimateFunction c && c.settings().isPresent()) found[0] = c.settings();
                    return g;
                });
            }
            return f;
        }, null);
        return found[0].map(GeoClimateConfig::copy);
    }

    /** Whether these noise settings contain GeoClimate's functions at all. */
    public static boolean isGeoClimate(NoiseGeneratorSettings noise) {
        boolean[] found = {false};
        mapRouter(noise.noiseRouter(), f -> {
            if (!found[0] && contains(f, WorldSettings::isOurs)) found[0] = true;
            return f;
        }, null);
        return found[0];
    }

    private static NoiseRouter mapRouter(NoiseRouter r, UnaryOperator<DensityFunction> op, DensityFunction temperatureOverride) {
        return new NoiseRouter(
            op.apply(r.barrierNoise()),
            op.apply(r.fluidLevelFloodednessNoise()),
            op.apply(r.fluidLevelSpreadNoise()),
            op.apply(r.lavaNoise()),
            temperatureOverride != null ? temperatureOverride : op.apply(r.temperature()),
            op.apply(r.vegetation()),
            op.apply(r.continents()),
            op.apply(r.erosion()),
            op.apply(r.depth()),
            op.apply(r.ridges()),
            op.apply(r.initialDensityWithoutJaggedness()),
            op.apply(r.finalDensity()),
            op.apply(r.veinToggle()),
            op.apply(r.veinRidged()),
            op.apply(r.veinGap())
        );
    }

    private static NoiseGeneratorSettings withRouter(NoiseGeneratorSettings noise, NoiseRouter router) {
        return new NoiseGeneratorSettings(
            noise.noiseSettings(),
            noise.defaultBlock(),
            noise.defaultFluid(),
            router,
            noise.surfaceRule(),
            noise.spawnTarget(),
            noise.seaLevel(),
            noise.disableMobGeneration(),
            noise.aquifersEnabled(),
            noise.oreVeinsEnabled(),
            noise.useLegacyRandomSource()
        );
    }
}
