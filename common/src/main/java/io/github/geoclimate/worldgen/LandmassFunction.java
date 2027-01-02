package io.github.geoclimate.worldgen;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.geoclimate.config.GeoClimateConfig;
import io.github.geoclimate.core.LandmassLayout;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;

/**
 * {@code geoclimate:landmasses}: continentalness from {@link LandmassLayout}.
 * {@code detail} is a broad noise in roughly [-1, 1] that bends coastlines;
 * {@code roughness} (optional) is a finer one that breaks them up;
 * {@code seed_noise} provides the world seed (see {@link WorldSeed}).
 * {@code settings} (optional) are this world's own settings, written when the world was
 * customized at creation; without them the config file's settings are used.
 */
public final class LandmassFunction implements DensityFunction {
    public static final MapCodec<LandmassFunction> MAP_CODEC = RecordCodecBuilder.mapCodec(
        i -> i.group(
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("detail").forGetter(LandmassFunction::detail),
                DensityFunction.HOLDER_HELPER_CODEC.optionalFieldOf("roughness", DensityFunctions.zero()).forGetter(LandmassFunction::roughness),
                DensityFunction.NoiseHolder.CODEC.fieldOf("seed_noise").forGetter(LandmassFunction::seedNoise),
                GeoClimateConfig.CODEC.optionalFieldOf("settings").forGetter(LandmassFunction::settings)
            )
            .apply(i, LandmassFunction::new)
    );
    public static final KeyDispatchDataCodec<LandmassFunction> CODEC = KeyDispatchDataCodec.of(MAP_CODEC);
    private static final long SALT = 0x4C414E44L;

    private final DensityFunction detail;
    private final DensityFunction roughness;
    private final DensityFunction.NoiseHolder seedNoise;
    private final Optional<GeoClimateConfig> settings;
    /** Built once the world's noises exist; null in the unbound copy read from data. */
    private final LandmassLayout layout;

    public LandmassFunction(DensityFunction detail, DensityFunction roughness, DensityFunction.NoiseHolder seedNoise, Optional<GeoClimateConfig> settings) {
        this.detail = detail;
        this.roughness = roughness;
        this.seedNoise = seedNoise;
        this.settings = settings;
        Long seed = WorldSeed.of(seedNoise, SALT);
        this.layout = seed == null ? null : new LandmassLayout(seed, settings.orElseGet(GeoClimateConfig::get));
    }

    public DensityFunction detail() { return this.detail; }
    public DensityFunction roughness() { return this.roughness; }
    public DensityFunction.NoiseHolder seedNoise() { return this.seedNoise; }
    public Optional<GeoClimateConfig> settings() { return this.settings; }

    public LandmassFunction withSettings(GeoClimateConfig settings) {
        return new LandmassFunction(this.detail, this.roughness, this.seedNoise, Optional.of(settings));
    }

    @Override
    public double compute(DensityFunction.FunctionContext context) {
        if (this.layout == null) {
            return 0.0;
        }
        return this.layout.continentalness(context.blockX(), context.blockZ(), this.detail.compute(context), this.roughness.compute(context));
    }

    @Override
    public void fillArray(double[] values, DensityFunction.ContextProvider provider) {
        provider.fillAllDirectly(values, this);
    }

    @Override
    public DensityFunction mapAll(DensityFunction.Visitor visitor) {
        return visitor.apply(new LandmassFunction(
            this.detail.mapAll(visitor), this.roughness.mapAll(visitor), visitor.visitNoise(this.seedNoise), this.settings
        ));
    }

    @Override
    public double minValue() { return -1.2; }

    @Override
    public double maxValue() { return 1.0; }

    @Override
    public KeyDispatchDataCodec<? extends DensityFunction> codec() { return CODEC; }

    // Value equality: world generation shares caches between equal functions.
    @Override
    public boolean equals(Object o) {
        return o instanceof LandmassFunction f && this.detail.equals(f.detail) && this.roughness.equals(f.roughness)
            && this.seedNoise.equals(f.seedNoise) && this.settings.equals(f.settings);
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.detail, this.roughness, this.seedNoise, this.settings);
    }
}
