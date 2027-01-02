package io.github.geoclimate.core;

/** Math.clamp for Java 17, which Minecraft 1.20.1 runs on (Math.clamp arrived in Java 21). */
public final class Maths {
    private Maths() {}

    public static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    public static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
