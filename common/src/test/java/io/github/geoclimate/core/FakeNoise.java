package io.github.geoclimate.core;

/** Smooth, deterministic stand-in for vanilla noise in tests: a few summed sine waves, roughly [-1, 1]. */
final class FakeNoise {
    private final double phase;
    private final double scale;

    FakeNoise(double phase, double scale) {
        this.phase = phase;
        this.scale = scale;
    }

    double at(double x, double z) {
        double u = x / this.scale;
        double v = z / this.scale;
        return 0.5 * Math.sin(u + this.phase) * Math.cos(v * 0.8 - this.phase)
            + 0.3 * Math.sin(u * 2.3 + v * 1.7 + 2 * this.phase)
            + 0.2 * Math.cos(u * 5.1 - v * 4.3 + this.phase);
    }
}
