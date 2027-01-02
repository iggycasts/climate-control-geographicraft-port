package io.github.geoclimate.core;

import io.github.geoclimate.config.GeoClimateConfig;
import java.util.Locale;

/**
 * Places continents and islands as rotated ellipses on jittered grids, one grid per
 * size category, and turns the distance to the nearest coast into a vanilla
 * continentalness value. Terrain height and ocean/coast/inland biomes all follow
 * continentalness, so this one value decides where land is.
 *
 * <p>Vanilla continentalness bands (OverworldBiomeBuilder): mushroom fields
 * [-1.2,-1.05], deep ocean [-1.05,-0.455], ocean [-0.455,-0.19], coast [-0.19,-0.11],
 * inland above -0.11.
 */
public final class LandmassLayout {
    /** Continentalness at the coastline itself. */
    static final float COAST = -0.16F;
    static final float MUSHROOM = -1.12F;
    /** Distance inland over which continentalness rises toward its maximum. */
    static final double INLAND_SCALE = 1200.0;
    /** Distance offshore over which continentalness falls toward deep ocean. */
    static final double OCEAN_SCALE = 450.0;
    /** Width of the channel cut between two landmasses when they are kept separate. */
    static final double CHANNEL = 48.0;
    /** Frequency per thousand times this is the chance that a grid cell holds a landmass. */
    public static final double FREQUENCY_TO_CHANCE = 4.0 / 1000.0;
    public static final double MUSHROOM_CELL = 3000.0;
    /** Largest coastline roughness, in blocks; small islands get less (see wobbled). */
    static final double ROUGHNESS = 48.0;
    /**
     * Distances are floored here, which is far enough out to sea that continentalness has
     * already reached deep ocean. Each category searches enough neighbouring cells that any
     * landmass it skips is farther than this, so skipping it never changes the result and
     * there are no seams at cell edges.
     */
    static final double OCEAN_FLOOR_DISTANCE = 2000.0;
    /** Mushroom islands only form where their centre is at least this far out to sea. */
    static final double MUSHROOM_MIN_OFFSHORE = 1200.0;

    /** Sizes of the original mod's landmass seeds, in blocks (length x width). */
    public enum Category {
        LARGE_CONTINENT(16000, 8000),
        MEDIUM_CONTINENT(8000, 4000),
        SMALL_CONTINENT(4000, 2000),
        LARGE_ISLAND(1000, 500),
        MEDIUM_ISLAND(500, 250);

        final double length;
        final double width;

        Category(double length, double width) {
            this.length = length;
            this.width = width;
        }

        /** Typical length in blocks, before landExpansionRounds scaling. */
        public double length() {
            return this.length;
        }

        /** Typical width in blocks, before landExpansionRounds scaling. */
        public double width() {
            return this.width;
        }

        /** The name used in the config file, such as {@code small_continent}. */
        public String configName() {
            return this.name().toLowerCase(Locale.ROOT);
        }

        /** The category with this config name, or null for {@code none} or an unknown name. */
        public static Category fromConfigName(String name) {
            for (Category category : values()) {
                if (category.configName().equals(name)) {
                    return category;
                }
            }
            return null;
        }
    }

    private final long seed;
    private final double[] chance = new double[Category.values().length];
    private final int[] searchRadius = new int[Category.values().length];
    private final double scale;
    private final boolean separate;
    private final double coastWobble;
    /** The landmass placed at the spawn offset, or null for none. */
    private final Category spawnLandmass;
    private final double startX;
    private final double startZ;
    private final double mushroomChance;

    public LandmassLayout(long seed, GeoClimateConfig config) {
        this.seed = seed;
        this.chance[Category.LARGE_CONTINENT.ordinal()] = landmassChance(config.largeContinentFrequency);
        this.chance[Category.MEDIUM_CONTINENT.ordinal()] = landmassChance(config.mediumContinentFrequency);
        this.chance[Category.SMALL_CONTINENT.ordinal()] = landmassChance(config.smallContinentFrequency);
        this.chance[Category.LARGE_ISLAND.ordinal()] = landmassChance(config.largeIslandFrequency);
        this.chance[Category.MEDIUM_ISLAND.ordinal()] = landmassChance(config.mediumIslandFrequency);
        this.scale = landScale(config.landExpansionRounds);
        for (Category category : Category.values()) {
            // A landmass in a cell R+1 away has its centre at least (R + 0.25) cells off and reaches
            // at most half a cell toward us, plus coast wobble and roughness (together at most
            // 0.8 half-widths, which is 0.2 cells): so it stays at least (R - 0.45) cells away.
            double cell = category.length * this.scale;
            this.searchRadius[category.ordinal()] = (int) Math.ceil(OCEAN_FLOOR_DISTANCE / cell + 0.5);
        }
        this.separate = config.separateLandmasses;
        this.coastWobble = config.coastWobble;
        this.spawnLandmass = Category.fromConfigName(config.spawnLandmass);
        this.startX = config.xSpawnOffset;
        this.startZ = config.zSpawnOffset;
        this.mushroomChance = mushroomChance(config.mushroomIslandIncidence);
    }

    /** Chance that a grid cell holds a landmass, for a frequency per thousand. */
    public static double landmassChance(int frequency) {
        return Math.min(1.0, frequency * FREQUENCY_TO_CHANCE);
    }

    /** Chance that an open-ocean {@link #MUSHROOM_CELL} cell holds a mushroom island. */
    public static double mushroomChance(int incidence) {
        return Math.min(1.0, incidence * FREQUENCY_TO_CHANCE * 2.5);
    }

    /** How much landExpansionRounds scales every landmass and its grid. */
    public static double landScale(int landExpansionRounds) {
        return 1.0 + 0.25 * (landExpansionRounds - 1);
    }

    /**
     * Continentalness at a block position.
     *
     * @param detail    broad noise in roughly [-1, 1] that bends coastlines over hundreds of blocks
     * @param roughness finer noise in roughly [-1, 1] that adds bays, headlands and broken-up islets
     */
    public float continentalness(double x, double z, double detail, double roughness) {
        double coastDistance = this.coastDistance(x, z, detail, roughness);
        float value = toContinentalness(coastDistance);
        if (this.mushroomChance > 0.0 && coastDistance < 0.0) {
            value = this.applyMushroomIsland(x, z, value);
        }
        return value;
    }

    /** Signed distance to the nearest coast in blocks: positive on land, negative at sea. */
    public double coastDistance(double x, double z, double detail, double roughness) {
        detail = Maths.clamp(detail, -1.0, 1.0);
        roughness = Maths.clamp(roughness, -1.0, 1.0);
        // Top two distances over every landmass, floored at -OCEAN_FLOOR_DISTANCE.
        double best = -OCEAN_FLOOR_DISTANCE;
        double second = -OCEAN_FLOOR_DISTANCE;
        for (Category category : Category.values()) {
            double chance = this.chance[category.ordinal()];
            if (chance <= 0.0) {
                continue;
            }
            double cell = category.length * this.scale;
            int radius = this.searchRadius[category.ordinal()];
            int cx = (int) Math.floor(x / cell);
            int cz = (int) Math.floor(z / cell);
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    long h = Hash.cell(this.seed, cx + dx, cz + dz, category.ordinal());
                    if (Hash.unit(h, 0) >= chance) {
                        continue;
                    }
                    double centerX = (cx + dx + 0.25 + 0.5 * Hash.unit(h, 1)) * cell;
                    double centerZ = (cz + dz + 0.25 + 0.5 * Hash.unit(h, 2)) * cell;
                    double halfLength = 0.5 * cell * (0.7 + 0.3 * Hash.unit(h, 3));
                    double halfWidth = 0.5 * category.width * this.scale * (0.7 + 0.3 * Hash.unit(h, 4));
                    double angle = Math.PI * Hash.unit(h, 5);
                    double d = this.wobbled(ellipseDistance(x - centerX, z - centerZ, halfLength, halfWidth, angle), halfWidth, detail, roughness);
                    if (d > best) {
                        second = best;
                        best = d;
                    } else if (d > second) {
                        second = d;
                    }
                }
            }
        }
        if (this.spawnLandmass != null) {
            // Full size for its category, long side along X. It does not count toward the
            // category's frequency and is placed whatever the frequencies are.
            Category start = this.spawnLandmass;
            double halfWidth = 0.5 * start.width * this.scale;
            double d = this.wobbled(ellipseDistance(x - this.startX, z - this.startZ, 0.5 * start.length * this.scale, halfWidth, 0.0), halfWidth, detail, roughness);
            if (d > best) {
                second = best;
                best = d;
            } else if (d > second) {
                second = d;
            }
        }
        if (this.separate) {
            // Where two landmasses overlap, (best - second) / 2 approximates the distance to the line
            // where they meet; cutting a channel there keeps them apart.
            best = Math.min(best, 0.5 * (best - second) - CHANNEL);
        }
        return best;
    }

    private double wobbled(double distance, double halfWidth, double detail, double roughness) {
        return distance
            + Math.min(this.coastWobble, 0.35 * halfWidth) * detail
            + Math.min(ROUGHNESS, 0.45 * halfWidth) * roughness;
    }

    /**
     * Approximate signed distance from a point to the edge of an ellipse centred on the
     * origin: positive inside. Outside it is the distance along the ray from the centre.
     * Inside it is {@code halfWidth * (1 - r)}, which, unlike the ray distance, does not
     * depend on direction at the centre; both are 0 on the edge, so the two halves meet.
     */
    static double ellipseDistance(double dx, double dz, double halfLength, double halfWidth, double angle) {
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        double u = dx * cos + dz * sin;
        double v = -dx * sin + dz * cos;
        double r = Math.sqrt((u / halfLength) * (u / halfLength) + (v / halfWidth) * (v / halfWidth));
        if (r <= 1.0) {
            return halfWidth * (1.0 - r);
        }
        double length = Math.sqrt(u * u + v * v);
        return length / r - length;
    }

    /**
     * The inverse of {@link #toContinentalness} for sea: the distance out to sea (negative,
     * in blocks) that this layout gives the continentalness {@code c}. Land (and the
     * coastline itself) gives 0 or more; the deepest ocean and mushroom fields come out as
     * far out to sea.
     */
    public static double coastDistanceFromContinentalness(double c) {
        if (c >= COAST) {
            return 0.0;
        }
        double fraction = Math.min((COAST - c) / 0.84, 0.999999);
        return OCEAN_SCALE * Math.log(1.0 - fraction);
    }

    static float toContinentalness(double coastDistance) {
        if (coastDistance >= 0.0) {
            return (float) (COAST + 0.9 * (1.0 - Math.exp(-coastDistance / INLAND_SCALE)));
        }
        return (float) (COAST - 0.84 * (1.0 - Math.exp(coastDistance / OCEAN_SCALE)));
    }

    private float applyMushroomIsland(double x, double z, float value) {
        int cx = (int) Math.floor(x / MUSHROOM_CELL);
        int cz = (int) Math.floor(z / MUSHROOM_CELL);
        long h = Hash.cell(this.seed, cx, cz, 100);
        if (Hash.unit(h, 0) >= this.mushroomChance) {
            return value;
        }
        double centerX = (cx + 0.2 + 0.6 * Hash.unit(h, 1)) * MUSHROOM_CELL;
        double centerZ = (cz + 0.2 + 0.6 * Hash.unit(h, 2)) * MUSHROOM_CELL;
        double radius = 120.0 + 100.0 * Hash.unit(h, 3);
        double distance = Math.sqrt((x - centerX) * (x - centerX) + (z - centerZ) * (z - centerZ));
        if (distance >= radius * 2.0) {
            return value;
        }
        // Decided by the island's centre, not this position, so an island is all there or not at all.
        if (this.coastDistance(centerX, centerZ, 0.0, 0.0) > -MUSHROOM_MIN_OFFSHORE) {
            return value;
        }
        // Blend from the surrounding ocean floor down into the mushroom fields band.
        double t = Maths.clamp((radius * 2.0 - distance) / radius, 0.0, 1.0);
        return (float) (value + (MUSHROOM - value) * t * t * (3.0 - 2.0 * t));
    }
}
