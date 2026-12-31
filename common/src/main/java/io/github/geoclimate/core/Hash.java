package io.github.geoclimate.core;

/** Stateless, seed-stable hashing for grid cells. Same inputs give the same output on every machine. */
public final class Hash {
    private Hash() {}

    public static long mix(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    public static long cell(long seed, int cellX, int cellZ, int salt) {
        long h = mix(seed ^ 0x9E3779B97F4A7C15L * (salt + 1));
        h = mix(h ^ cellX * 0xC2B2AE3D27D4EB4FL);
        return mix(h ^ cellZ * 0x165667B19E3779F9L);
    }

    /** Uniform double in [0, 1) taken from the {@code index}-th draw for a hash. */
    public static double unit(long hash, int index) {
        return (mix(hash + index * 0x9E3779B97F4A7C15L) >>> 11) * 0x1.0p-53;
    }
}
