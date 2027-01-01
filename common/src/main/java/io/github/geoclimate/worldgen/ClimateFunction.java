package io.github.geoclimate.worldgen;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.geoclimate.GeoClimate;
import io.github.geoclimate.config.GeoClimateConfig;
import io.github.geoclimate.core.ClimateMap;
import java.util.Optional;
import net.minecraft.util.Interval;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.DfRewriteRule;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.densityfunction.ScopedDensityBuffer;

/**
 * {@code geoclimate:climate}: temperature from {@link ClimateMap}.
 * {@code temperature} is vanilla temperature noise for variation inside a climate;
 * {@code wobble_x} and {@code wobble_z} are noises in roughly [-1, 1] that bend borders.
 * {@code settings} (optional) are this world's own settings, written when the world was
 * customized at creation; without them the config file's settings are used.
 */
public record ClimateFunction(DensityFunction temperature, DensityFunction wobbleX, DensityFunction wobbleZ, Optional<GeoClimateConfig> settings)
    implements DensityFunction {
    public static final MapCodec<ClimateFunction> CODEC = RecordCodecBuilder.mapCodec(
        i -> i.group(
                DensityFunction.CODEC.fieldOf("temperature").forGetter(ClimateFunction::temperature),
                DensityFunction.CODEC.fieldOf("wobble_x").forGetter(ClimateFunction::wobbleX),
                DensityFunction.CODEC.fieldOf("wobble_z").forGetter(ClimateFunction::wobbleZ),
                GeoClimateConfig.CODEC.optionalFieldOf("settings").forGetter(ClimateFunction::settings)
            )
            .apply(i, ClimateFunction::new)
    );

    public ClimateFunction withSettings(GeoClimateConfig settings) {
        return new ClimateFunction(this.temperature, this.wobbleX, this.wobbleZ, Optional.of(settings));
    }

    @Override
    public DensitySampler compileSampler(DensityFunction.CompileContext context) {
        long seed = context.createRandom(GeoClimate.id("climate")).nextLong();
        return new Sampler(
            new ClimateMap(seed, this.settings.orElseGet(GeoClimateConfig::get)),
            this.temperature.compileSampler(context),
            this.wobbleX.compileSampler(context),
            this.wobbleZ.compileSampler(context)
        );
    }

    @Override
    public DensityFunction rewriteChildren(DfRewriteRule rule) {
        DensityFunction temperature = rule.rewrite(this.temperature);
        DensityFunction wobbleX = rule.rewrite(this.wobbleX);
        DensityFunction wobbleZ = rule.rewrite(this.wobbleZ);
        return temperature == this.temperature && wobbleX == this.wobbleX && wobbleZ == this.wobbleZ
            ? this
            : new ClimateFunction(temperature, wobbleX, wobbleZ, this.settings);
    }

    @Override
    public Interval range() {
        return Interval.of(-1.0F, 1.0F);
    }

    @Override
    public @DensityFunction.Axes int domainAxes() {
        return AXIS_X | AXIS_Z | this.temperature.domainAxes() | this.wobbleX.domainAxes() | this.wobbleZ.domainAxes();
    }

    @Override
    public MapCodec<ClimateFunction> codec() {
        return CODEC;
    }

    private record Sampler(ClimateMap map, DensitySampler temperature, DensitySampler wobbleX, DensitySampler wobbleZ)
        implements DensitySampler {
        @Override
        public void sampleVolume(SamplerContext context, DensityBuffer outputBuffer, DensityVolume volume) {
            DensityVolume flat = Columns.flatten(volume);
            try (ScopedDensityBuffer temperature = context.acquireBuffer(flat);
                 ScopedDensityBuffer wobbleX = context.acquireBuffer(flat);
                 ScopedDensityBuffer wobbleZ = context.acquireBuffer(flat)) {
                this.temperature.sampleVolume(context, temperature, flat);
                this.wobbleX.sampleVolume(context, wobbleX, flat);
                this.wobbleZ.sampleVolume(context, wobbleZ, flat);
                int sizeY = volume.sizeY();
                for (int x = 0; x < volume.sizeX(); x++) {
                    int blockX = volume.blockX(x);
                    for (int z = 0; z < volume.sizeZ(); z++) {
                        int column = z + x * volume.sizeZ();
                        float value = this.map.temperature(
                            blockX, volume.blockZ(z), temperature.get(column), wobbleX.get(column), wobbleZ.get(column)
                        );
                        outputBuffer.setRange(column * sizeY, sizeY, value);
                    }
                }
            }
        }

        @Override
        public float sampleValue(SamplerContext context, int blockX, int blockY, int blockZ) {
            return this.map.temperature(
                blockX, blockZ,
                this.temperature.sampleValue(context, blockX, blockY, blockZ),
                this.wobbleX.sampleValue(context, blockX, blockY, blockZ),
                this.wobbleZ.sampleValue(context, blockX, blockY, blockZ)
            );
        }
    }
}
