package io.github.geoclimate.core;

import io.github.geoclimate.config.GeoClimateConfig;

/**
 * Decides the climate of every position and turns it into a vanilla temperature value.
 *
 * <p>Two modes, as in the original mod:
 * <ul>
 *   <li><b>Banded</b> ({@code bandedClimateWidth > 0}): climate depends on latitude (Z), in the
 *       repeating order warm, hot, warm, cool, snowy, cool.</li>
 *   <li><b>Zones</b>: the world is split into irregular cells of about {@code climateZoneSize},
 *       each given a climate at random, weighted by the four incidence settings.</li>
 * </ul>
 * Inside a climate, vanilla temperature noise still varies the value, so a hot zone holds
 * both savanna and desert. Temperature blends across borders, so neighbouring biomes step
 * through intermediate temperatures instead of jumping. Hot and snowy zones never touch
 * (see {@link #zoneClimate}).
 */
public final class ClimateMap {
    /** Band order from the original GenLayerBandedClimate. */
    static final ClimateType[] BANDS = {
        ClimateType.WARM, ClimateType.HOT, ClimateType.WARM, ClimateType.COOL, ClimateType.SNOWY, ClimateType.COOL
    };

    private final long seed;
    private final int bandWidth;
    private final int bandOffset;
    private final double zoneSize;
    private final ClimateType[] weighted;
    private final double wobble;
    private final double transition;
    private final boolean separateExtremes;
    private final double variation;
    private final String frozenOceans;
    private final double seaIceReach;

    public ClimateMap(long seed, GeoClimateConfig config) {
        this.seed = seed;
        this.bandWidth = config.bandedClimateWidth;
        this.bandOffset = config.bandedClimateOffset;
        this.zoneSize = config.climateZoneSize;
        int total = config.hotIncidence + config.warmIncidence + config.coolIncidence + config.snowyIncidence;
        this.weighted = new ClimateType[total];
        int i = 0;
        for (int n = 0; n < config.hotIncidence; n++) this.weighted[i++] = ClimateType.HOT;
        for (int n = 0; n < config.warmIncidence; n++) this.weighted[i++] = ClimateType.WARM;
        for (int n = 0; n < config.coolIncidence; n++) this.weighted[i++] = ClimateType.COOL;
        for (int n = 0; n < config.snowyIncidence; n++) this.weighted[i++] = ClimateType.SNOWY;
        this.wobble = config.climateBorderWobble;
        // Bands blend toward one neighbour per half band, so a transition wider than half a
        // band would leave a step in the middle of the band.
        this.transition = this.bandWidth > 0
            ? Math.min(config.climateTransitionWidth, this.bandWidth / 2.0)
            : config.climateTransitionWidth;
        this.separateExtremes = config.extremeClimateSeparation;
        this.variation = config.localTemperatureVariation;
        this.frozenOceans = config.frozenOceans;
        this.seaIceReach = config.seaIceReach;
    }

    public boolean banded() {
        return this.bandWidth > 0;
    }

    /**
     * Temperature at a block position.
     *
     * @param localTemperature vanilla temperature noise here, roughly [-1, 1]
     * @param wobbleX noise roughly [-1, 1] that bends borders along X
     * @param wobbleZ noise roughly [-1, 1] that bends borders along Z
     */
    public float temperature(double x, double z, double localTemperature, double wobbleX, double wobbleZ) {
        float t = (float) Maths.clamp(0.5 + 0.5 * this.variation * localTemperature / 0.6, 0.0, 1.0);
        double wx = x + this.wobble * wobbleX;
        double wz = z + this.wobble * wobbleZ;
        return this.banded() ? this.bandTemperature(wz, t) : this.zoneTemperature(wx, wz, t);
    }

    /**
     * Just above vanilla's frozen band (-0.45), so a sea held here is cold ocean, not frozen.
     */
    static final float UNFROZEN_SEA = -0.44F;
    /** Distance over which sea ice fades out beyond its reach, so there is no step. */
    static final double SEA_ICE_FADE = 64.0;

    /**
     * Keeps seas from freezing far from land. Vanilla picks ocean biomes by temperature
     * alone, and a snowy climate is always below freezing, so without this every sea in a
     * snowy zone becomes one solid ice sheet. Land is never changed.
     *
     * @param coastDistance signed distance to the nearest coast: negative at sea
     */
    public float seaTemperature(float temperature, double coastDistance) {
        if (coastDistance >= 0.0 || temperature >= UNFROZEN_SEA || "full".equals(this.frozenOceans)) {
            return temperature;
        }
        double allowed = "coastal".equals(this.frozenOceans) ? this.seaIceReach : 0.0;
        double t = Maths.clamp((-coastDistance - allowed) / SEA_ICE_FADE, 0.0, 1.0);
        double thaw = t * t * (3.0 - 2.0 * t);
        return (float) (temperature + (UNFROZEN_SEA - temperature) * thaw);
    }

    /** The climate at a position, ignoring border blending. Used by tests and the preview tool. */
    public ClimateType climateAt(double x, double z, double wobbleX, double wobbleZ) {
        double wx = x + this.wobble * wobbleX;
        double wz = z + this.wobble * wobbleZ;
        if (this.banded()) {
            return BANDS[this.bandIndex(wz)];
        }
        return this.nearestZone(wx, wz);
    }

    // ---- bands ----

    private int bandIndex(double z) {
        long band = Math.floorDiv((long) Math.floor(z), this.bandWidth) + this.bandOffset;
        return (int) Math.floorMod(band, BANDS.length);
    }

    private float bandTemperature(double z, float t) {
        int index = this.bandIndex(z);
        ClimateType here = BANDS[index];
        double inBand = Math.floorMod((long) Math.floor(z), this.bandWidth) + (z - Math.floor(z));
        // Blend with whichever neighbouring band is nearer.
        boolean towardNext = inBand > this.bandWidth * 0.5;
        double edgeDistance = towardNext ? this.bandWidth - inBand : inBand;
        ClimateType neighbour = BANDS[Math.floorMod(index + (towardNext ? 1 : -1), BANDS.length)];
        return this.blend(here, neighbour, 2.0 * edgeDistance, t);
    }

    // ---- zones ----

    /** Zone sites closer than this to the nearest one take part in blending; others weigh nothing. */
    private static final int ZONE_WINDOW = 2;
    /** Hot/snowy borders blend over this many times the normal transition width... */
    static final double EXTREME_WIDTH = 3.0;
    /** ...or this many with extremeClimateSeparation on. */
    static final double EXTREME_SEPARATED_WIDTH = 6.0;

    private double siteX(long hash, int cellX) {
        return (cellX + 0.1 + 0.8 * Hash.unit(hash, 0)) * this.zoneSize;
    }

    private double siteZ(long hash, int cellZ) {
        return (cellZ + 0.1 + 0.8 * Hash.unit(hash, 1)) * this.zoneSize;
    }

    private ClimateType rolledClimate(int cellX, int cellZ) {
        long h = Hash.cell(this.seed, cellX, cellZ, 200);
        return this.weighted[(int) (Hash.unit(h, 2) * this.weighted.length)];
    }

    private ClimateType zoneClimate(int cellX, int cellZ) {
        return this.rolledClimate(cellX, cellZ);
    }

    private ClimateType nearestZone(double x, double z) {
        int cx = (int) Math.floor(x / this.zoneSize);
        int cz = (int) Math.floor(z / this.zoneSize);
        double best = Double.MAX_VALUE;
        int bestX = cx;
        int bestZ = cz;
        for (int dx = -ZONE_WINDOW; dx <= ZONE_WINDOW; dx++) {
            for (int dz = -ZONE_WINDOW; dz <= ZONE_WINDOW; dz++) {
                long h = Hash.cell(this.seed, cx + dx, cz + dz, 200);
                double ox = x - this.siteX(h, cx + dx);
                double oz = z - this.siteZ(h, cz + dz);
                double d = ox * ox + oz * oz;
                if (d < best) {
                    best = d;
                    bestX = cx + dx;
                    bestZ = cz + dz;
                }
            }
        }
        return this.zoneClimate(bestX, bestZ);
    }

    /**
     * Soft nearest-zone blend: each zone's temperature is weighted by
     * exp(-(d - nearest) / tau), so it is the nearest zone's alone away from borders and
     * an even mix exactly on a border, with no steps where three zones meet.
     *
     * <p>Where hot and snowy zones meet, tau is widened so a strip of milder temperatures
     * (temperate and cold biomes) separates them, as the original mod never let hot and
     * snowy climates touch. How much hot and snowy are mixed here is measured first with
     * an already wide tau, so the widening fades in smoothly.
     */
    private float zoneTemperature(double x, double z, float t) {
        int cx = (int) Math.floor(x / this.zoneSize);
        int cz = (int) Math.floor(z / this.zoneSize);
        int n = 2 * ZONE_WINDOW + 1;
        double[] excess = new double[n * n];
        ClimateType[] climate = new ClimateType[n * n];
        double nearest = Double.MAX_VALUE;
        for (int dx = -ZONE_WINDOW; dx <= ZONE_WINDOW; dx++) {
            for (int dz = -ZONE_WINDOW; dz <= ZONE_WINDOW; dz++) {
                int k = (dx + ZONE_WINDOW) * n + dz + ZONE_WINDOW;
                long h = Hash.cell(this.seed, cx + dx, cz + dz, 200);
                double ox = x - this.siteX(h, cx + dx);
                double oz = z - this.siteZ(h, cz + dz);
                excess[k] = Math.sqrt(ox * ox + oz * oz);
                climate[k] = this.zoneClimate(cx + dx, cz + dz);
                nearest = Math.min(nearest, excess[k]);
            }
        }
        for (int k = 0; k < excess.length; k++) {
            excess[k] -= nearest;
        }
        // d2 - d1 is twice the distance to a border, so tau = width / 2 makes the
        // neighbour's weight fall to about e^-4 at one transition width from the border.
        double tau = this.transition * 0.5;
        double factor = this.separateExtremes ? EXTREME_SEPARATED_WIDTH : EXTREME_WIDTH;
        double hot = 0.0;
        double snowy = 0.0;
        double all = 0.0;
        for (int k = 0; k < excess.length; k++) {
            double w = Math.exp(-excess[k] / (tau * factor));
            all += w;
            if (climate[k] == ClimateType.HOT) hot += w;
            else if (climate[k] == ClimateType.SNOWY) snowy += w;
        }
        // 1 where hot and snowy are evenly mixed, 0 where either is absent.
        double clash = 4.0 * (hot / all) * (snowy / all);
        double localTau = tau * (1.0 + (factor - 1.0) * Math.min(1.0, clash * 4.0));
        double sum = 0.0;
        double weights = 0.0;
        for (int k = 0; k < excess.length; k++) {
            if (excess[k] > 12.0 * localTau) {
                continue;
            }
            double w = Math.exp(-excess[k] / localTau);
            sum += w * climate[k].temperature(t);
            weights += w;
        }
        return (float) (sum / weights);
    }

    /**
     * Temperature near a border between {@code here} and {@code other}, where
     * {@code twiceBorderDistance} is twice the distance to the border.
     */
    private float blend(ClimateType here, ClimateType other, double twiceBorderDistance, float t) {
        float a = here.temperature(t);
        if (here == other) {
            return a;
        }
        double s = Maths.clamp(twiceBorderDistance / (2.0 * this.transition), 0.0, 1.0);
        // At the border s = 0 and the two sides meet at their average.
        double w = 0.5 + 0.5 * s * s * (3.0 - 2.0 * s);
        float b = other.temperature(t);
        return (float) (b + (a - b) * w);
    }
}
