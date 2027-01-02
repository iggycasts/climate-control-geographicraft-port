package io.github.geoclimate.worldgen;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.geoclimate.config.GeoClimateConfig;
import io.github.geoclimate.core.ClimateMap;
import io.github.geoclimate.core.LandmassLayout;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;

/**
 * {@code geoclimate:climate}: temperature from {@link ClimateMap}.
 * {@code temperature} is vanilla temperature noise for variation inside a climate;
 * {@code wobble_x} and {@code wobble_z} are noises in roughly [-1, 1] that bend borders.
 * {@code continents} (optional) is GeoClimate's continentalness, used to keep seas far from
 * land from freezing (see {@link ClimateMap#seaTemperature}).
 * {@code seed_noise} provides the world seed (see {@link WorldSeed}).
 * {@code settings} (optional) are this world's own settings, written when the world was
 * customized at creation; without them the config file's settings are used.
 */
public final class ClimateFunction implements DensityFunction {
    public static final MapCodec<ClimateFunction> MAP_CODEC = RecordCodecBuilder.mapCodec(
        i -> i.group(
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("temperature").forGetter(ClimateFunction::temperature),
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("wobble_x").forGetter(ClimateFunction::wobbleX),
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("wobble_z").forGetter(ClimateFunction::wobbleZ),
                DensityFunction.HOLDER_HELPER_CODEC.optionalFieldOf("continents", DensityFunctions.zero()).forGetter(ClimateFunction::continents),
                DensityFunction.NoiseHolder.CODEC.fieldOf("seed_noise").forGetter(ClimateFunction::seedNoise),
                GeoClimateConfig.CODEC.optionalFieldOf("settings").forGetter(ClimateFunction::settings)
            )
            .apply(i, ClimateFunction::new)
    );
    public static final KeyDispatchDataCodec<ClimateFunction> CODEC = KeyDispatchDataCodec.of(MAP_CODEC);
    private static final long SALT = 0x434C494DL;

    private final DensityFunction temperature;
    private final DensityFunction wobbleX;
    private final DensityFunction wobbleZ;
    private final DensityFunction continents;
    private final DensityFunction.NoiseHolder seedNoise;
    private final Optional<GeoClimateConfig> settings;
    private final boolean hasContinents;
    /** Built once the world's noises exist; null in the unbound copy read from data. */
    private final ClimateMap map;

    public ClimateFunction(
        DensityFunction temperature, DensityFunction wobbleX, DensityFunction wobbleZ, DensityFunction continents,
        DensityFunction.NoiseHolder seedNoise, Optional<GeoClimateConfig> settings
    ) {
        this.temperature = temperature;
        this.wobbleX = wobbleX;
        this.wobbleZ = wobbleZ;
        this.continents = continents;
        this.seedNoise = seedNoise;
        this.settings = settings;
        this.hasContinents = !continents.equals(DensityFunctions.zero());
        Long seed = WorldSeed.of(seedNoise, SALT);
        this.map = seed == null ? null : new ClimateMap(seed, settings.orElseGet(GeoClimateConfig::get));
    }

    public DensityFunction temperature() { return this.temperature; }
    public DensityFunction wobbleX() { return this.wobbleX; }
    public DensityFunction wobbleZ() { return this.wobbleZ; }
    public DensityFunction continents() { return this.continents; }
    public DensityFunction.NoiseHolder seedNoise() { return this.seedNoise; }
    public Optional<GeoClimateConfig> settings() { return this.settings; }

    public ClimateFunction withSettings(GeoClimateConfig settings) {
        return new ClimateFunction(this.temperature, this.wobbleX, this.wobbleZ, this.continents, this.seedNoise, Optional.of(settings));
    }

    @Override
    public double compute(DensityFunction.FunctionContext context) {
        if (this.map == null) {
            return 0.0;
        }
        float value = this.map.temperature(
            context.blockX(), context.blockZ(), this.temperature.compute(context), this.wobbleX.compute(context), this.wobbleZ.compute(context)
        );
        if (this.hasContinents) {
            value = this.map.seaTemperature(value, LandmassLayout.coastDistanceFromContinentalness(this.continents.compute(context)));
        }
        return value;
    }

    @Override
    public void fillArray(double[] values, DensityFunction.ContextProvider provider) {
        provider.fillAllDirectly(values, this);
    }

    @Override
    public DensityFunction mapAll(DensityFunction.Visitor visitor) {
        return visitor.apply(new ClimateFunction(
            this.temperature.mapAll(visitor), this.wobbleX.mapAll(visitor), this.wobbleZ.mapAll(visitor),
            this.continents.mapAll(visitor), visitor.visitNoise(this.seedNoise), this.settings
        ));
    }

    @Override
    public double minValue() { return -1.0; }

    @Override
    public double maxValue() { return 1.0; }

    @Override
    public KeyDispatchDataCodec<? extends DensityFunction> codec() { return CODEC; }

    @Override
    public boolean equals(Object o) {
        return o instanceof ClimateFunction f && this.temperature.equals(f.temperature) && this.wobbleX.equals(f.wobbleX)
            && this.wobbleZ.equals(f.wobbleZ) && this.continents.equals(f.continents) && this.seedNoise.equals(f.seedNoise)
            && this.settings.equals(f.settings);
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.temperature, this.wobbleX, this.wobbleZ, this.continents, this.seedNoise, this.settings);
    }
}
