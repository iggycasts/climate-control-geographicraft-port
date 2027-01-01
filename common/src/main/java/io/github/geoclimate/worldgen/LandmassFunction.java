package io.github.geoclimate.worldgen;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.geoclimate.GeoClimate;
import io.github.geoclimate.config.GeoClimateConfig;
import io.github.geoclimate.core.LandmassLayout;
import java.util.Optional;
import net.minecraft.util.Interval;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunctions;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.DfRewriteRule;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.densityfunction.ScopedDensityBuffer;

/**
 * {@code geoclimate:landmasses}: continentalness from {@link LandmassLayout}.
 * {@code detail} is a broad noise in roughly [-1, 1] that bends coastlines;
 * {@code roughness} (optional) is a finer one that breaks them up.
 * {@code settings} (optional) are this world's own settings, written when the world was
 * customized at creation; without them the config file's settings are used.
 */
public record LandmassFunction(DensityFunction detail, DensityFunction roughness, Optional<GeoClimateConfig> settings) implements DensityFunction {
    public static final MapCodec<LandmassFunction> CODEC = RecordCodecBuilder.mapCodec(
        i -> i.group(
                DensityFunction.CODEC.fieldOf("detail").forGetter(LandmassFunction::detail),
                DensityFunction.CODEC.optionalFieldOf("roughness", DensityFunctions.zero()).forGetter(LandmassFunction::roughness),
                GeoClimateConfig.CODEC.optionalFieldOf("settings").forGetter(LandmassFunction::settings)
            )
            .apply(i, LandmassFunction::new)
    );

    public LandmassFunction withSettings(GeoClimateConfig settings) {
        return new LandmassFunction(this.detail, this.roughness, Optional.of(settings));
    }

    @Override
    public DensitySampler compileSampler(DensityFunction.CompileContext context) {
        long seed = context.createRandom(GeoClimate.id("landmasses")).nextLong();
        return new Sampler(
            new LandmassLayout(seed, this.settings.orElseGet(GeoClimateConfig::get)),
            this.detail.compileSampler(context),
            this.roughness.compileSampler(context)
        );
    }

    @Override
    public DensityFunction rewriteChildren(DfRewriteRule rule) {
        DensityFunction detail = rule.rewrite(this.detail);
        DensityFunction roughness = rule.rewrite(this.roughness);
        return detail == this.detail && roughness == this.roughness ? this : new LandmassFunction(detail, roughness, this.settings);
    }

    @Override
    public Interval range() {
        return Interval.of(-1.2F, 1.0F);
    }

    @Override
    public @DensityFunction.Axes int domainAxes() {
        return AXIS_X | AXIS_Z | this.detail.domainAxes() | this.roughness.domainAxes();
    }

    @Override
    public MapCodec<LandmassFunction> codec() {
        return CODEC;
    }

    private record Sampler(LandmassLayout layout, DensitySampler detail, DensitySampler roughness) implements DensitySampler {
        @Override
        public void sampleVolume(SamplerContext context, DensityBuffer outputBuffer, DensityVolume volume) {
            DensityVolume flat = Columns.flatten(volume);
            try (ScopedDensityBuffer detail = context.acquireBuffer(flat);
                 ScopedDensityBuffer roughness = context.acquireBuffer(flat)) {
                this.detail.sampleVolume(context, detail, flat);
                this.roughness.sampleVolume(context, roughness, flat);
                int sizeY = volume.sizeY();
                for (int x = 0; x < volume.sizeX(); x++) {
                    int blockX = volume.blockX(x);
                    for (int z = 0; z < volume.sizeZ(); z++) {
                        int column = z + x * volume.sizeZ();
                        float value = this.layout.continentalness(blockX, volume.blockZ(z), detail.get(column), roughness.get(column));
                        outputBuffer.setRange(column * sizeY, sizeY, value);
                    }
                }
            }
        }

        @Override
        public float sampleValue(SamplerContext context, int blockX, int blockY, int blockZ) {
            return this.layout.continentalness(
                blockX, blockZ,
                this.detail.sampleValue(context, blockX, blockY, blockZ),
                this.roughness.sampleValue(context, blockX, blockY, blockZ)
            );
        }
    }
}
