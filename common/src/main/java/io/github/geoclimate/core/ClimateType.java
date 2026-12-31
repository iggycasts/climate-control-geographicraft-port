package io.github.geoclimate.core;

/**
 * The four climates of the original mod, with the band of vanilla temperature
 * values each one maps to. Vanilla temperature bands (OverworldBiomeBuilder) are
 * frozen [-1,-0.45], cold [-0.45,-0.15], temperate [-0.15,0.2], warm [0.2,0.55], hot [0.55,1].
 */
public enum ClimateType {
    /** savanna, desert, badlands: vanilla warm and hot */
    HOT(0.2F, 1.0F),
    /** forest, plains, jungle, swamp: vanilla temperate and warm */
    WARM(-0.15F, 0.55F),
    /** forest, taiga, dark forest: vanilla cold and temperate */
    COOL(-0.45F, 0.2F),
    /** snowy biomes: vanilla frozen */
    SNOWY(-1.0F, -0.45F);

    public final float min;
    public final float max;

    ClimateType(float min, float max) {
        this.min = min;
        this.max = max;
    }

    /** Temperature inside this climate for a local variation {@code t} in [0, 1]. */
    public float temperature(float t) {
        return this.min + (this.max - this.min) * t;
    }

    public boolean isExtremePairWith(ClimateType other) {
        return (this == HOT && other == SNOWY) || (this == SNOWY && other == HOT);
    }
}
