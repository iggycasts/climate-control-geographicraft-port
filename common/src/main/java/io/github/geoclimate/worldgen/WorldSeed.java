package io.github.geoclimate.worldgen;

import io.github.geoclimate.core.Hash;
import net.minecraft.world.level.levelgen.DensityFunction;

/**
 * 1.21.1 gives custom density functions no access to the world seed, but it does seed
 * every noise they declare. So each GeoClimate function declares the noise
 * {@code geoclimate:seed} and derives its own seed from a few samples of it: the same
 * world always gives the same values, and different worlds different ones.
 */
final class WorldSeed {
    private WorldSeed() {}

    /** Null until the world's noises have been created (see DensityFunction.mapAll). */
    static Long of(DensityFunction.NoiseHolder noise, long salt) {
        if (noise.noise() == null) {
            return null;
        }
        long h = Hash.mix(salt);
        for (int i = 0; i < 4; i++) {
            double v = noise.getValue(i * 1013.37 + 0.5, i * 7.25, i * 771.13 + 0.25);
            h = Hash.mix(h ^ Double.doubleToLongBits(v));
        }
        return h;
    }
}
