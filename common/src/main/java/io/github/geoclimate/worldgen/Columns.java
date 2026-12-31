package io.github.geoclimate.worldgen;

import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;

/** Helpers for density functions that only vary with X and Z. */
final class Columns {
    private Columns() {}

    /** The same X/Z grid as {@code volume}, one sample high. Index of (x, z) is {@code z + x * sizeZ}. */
    static DensityVolume flatten(DensityVolume volume) {
        return new DensityVolume(
            volume.sizeX(), 1, volume.sizeZ(),
            volume.minBlockX(), volume.minBlockY(), volume.minBlockZ(),
            volume.stepBlockX(), volume.stepBlockY(), volume.stepBlockZ()
        );
    }
}
