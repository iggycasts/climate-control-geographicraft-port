package io.github.geoclimate.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.geoclimate.config.GeoClimateConfig;
import java.util.EnumMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ClimateMapTest {
    private static final FakeNoise LOCAL = new FakeNoise(0.3, 700.0);
    private static final FakeNoise WOBBLE_X = new FakeNoise(1.9, 512.0);
    private static final FakeNoise WOBBLE_Z = new FakeNoise(4.1, 512.0);

    private static GeoClimateConfig defaults() {
        GeoClimateConfig.set(new GeoClimateConfig());
        return GeoClimateConfig.get();
    }

    private static float temperature(ClimateMap map, double x, double z) {
        return map.temperature(x, z, LOCAL.at(x, z), WOBBLE_X.at(x, z), WOBBLE_Z.at(x, z));
    }

    @Test
    void bandsFollowTheOriginalOrder() {
        GeoClimateConfig config = defaults();
        config.bandedClimateWidth = 1000;
        config.climateBorderWobble = 0;
        ClimateMap map = new ClimateMap(1L, config);
        ClimateType[] expected = {
            ClimateType.WARM, ClimateType.HOT, ClimateType.WARM, ClimateType.COOL, ClimateType.SNOWY, ClimateType.COOL
        };
        for (int band = -12; band < 12; band++) {
            double z = band * 1000 + 500;
            assertEquals(expected[Math.floorMod(band, 6)], map.climateAt(12345, z, 0, 0), "band " + band);
        }
    }

    @Test
    void bandOffsetShiftsBands() {
        GeoClimateConfig config = defaults();
        config.bandedClimateWidth = 1000;
        config.bandedClimateOffset = 1;
        config.climateBorderWobble = 0;
        ClimateMap map = new ClimateMap(1L, config);
        assertEquals(ClimateType.HOT, map.climateAt(0, 500, 0, 0));
    }

    @Test
    void temperatureStaysInRange() {
        for (int banded : new int[] {0, 800}) {
            GeoClimateConfig config = defaults();
            config.bandedClimateWidth = banded;
            ClimateMap map = new ClimateMap(3L, config);
            for (int i = 0; i < 300; i++) {
                for (int j = 0; j < 300; j++) {
                    float t = temperature(map, i * 311.0 - 40_000, j * 311.0 - 40_000);
                    assertTrue(t >= -1.0F && t <= 1.0F, "out of range: " + t);
                }
            }
        }
    }

    private static Map<ClimateType, Double> mix(GeoClimateConfig config) {
        ClimateMap map = new ClimateMap(11L, config);
        Map<ClimateType, Double> share = new EnumMap<>(ClimateType.class);
        for (ClimateType type : ClimateType.values()) share.put(type, 0.0);
        int total = 400 * 400;
        for (int i = 0; i < 400; i++) {
            for (int j = 0; j < 400; j++) {
                share.merge(map.climateAt(i * 1013.0, j * 1013.0, 0, 0), 1.0 / total, Double::sum);
            }
        }
        return share;
    }

    /** Without both hot and snowy there is nothing to keep apart, so the mix follows the incidences exactly. */
    @Test
    void incidencesSetTheMix() {
        GeoClimateConfig config = defaults();
        config.hotIncidence = 3;
        config.warmIncidence = 2;
        config.coolIncidence = 5;
        config.snowyIncidence = 0;
        Map<ClimateType, Double> share = mix(config);
        assertEquals(0.3, share.get(ClimateType.HOT), 0.03);
        assertEquals(0.2, share.get(ClimateType.WARM), 0.03);
        assertEquals(0.5, share.get(ClimateType.COOL), 0.03);
    }

    /** Zones keep the incidence mix: separation only changes temperatures near borders. */
    @Test
    void defaultMixMatchesIncidences() {
        Map<ClimateType, Double> share = mix(defaults());
        assertEquals(0.3, share.get(ClimateType.HOT), 0.03);
        assertEquals(0.2, share.get(ClimateType.WARM), 0.03);
        assertEquals(0.2, share.get(ClimateType.COOL), 0.03);
        assertEquals(0.3, share.get(ClimateType.SNOWY), 0.03);
    }

    @Test
    void zeroIncidenceRemovesAClimate() {
        GeoClimateConfig config = defaults();
        config.snowyIncidence = 0;
        ClimateMap map = new ClimateMap(11L, config);
        for (int i = 0; i < 200; i++) {
            for (int j = 0; j < 200; j++) {
                assertTrue(map.climateAt(i * 1013.0, j * 1013.0, 0, 0) != ClimateType.SNOWY);
            }
        }
    }

    /** Bands blend smoothly: no large temperature step between samples 4 blocks apart. */
    @Test
    void bandsHaveNoSteps() {
        GeoClimateConfig config = defaults();
        config.bandedClimateWidth = 900;
        ClimateMap map = new ClimateMap(5L, config);
        float worst = 0;
        float previous = Float.NaN;
        for (int step = 0; step < 40_000; step++) {
            double z = step * 4.0 - 80_000;
            float t = temperature(map, 777, z);
            if (!Float.isNaN(previous)) worst = Math.max(worst, Math.abs(t - previous));
            previous = t;
        }
        assertTrue(worst < 0.05F, "largest step: " + worst);
    }

    /**
     * Zones blend across each border. Where three zones meet the second-nearest zone can
     * switch, which may leave a small step, so allow a tiny fraction of larger steps.
     */
    @Test
    void zonesRarelyStep() {
        ClimateMap map = new ClimateMap(5L, defaults());
        int big = 0;
        int samples = 0;
        for (int line = 0; line < 5; line++) {
            float previous = Float.NaN;
            for (int step = 0; step < 40_000; step++) {
                double x = step * 4.0 - 80_000;
                double z = line * 2711.0 + step * 0.7;
                float t = temperature(map, x, z);
                if (!Float.isNaN(previous)) {
                    samples++;
                    if (Math.abs(t - previous) > 0.1F) big++;
                }
                previous = t;
            }
        }
        assertTrue(big < samples / 1000, big + " large steps in " + samples + " samples");
    }

    /**
     * Across every hot/snowy border, frozen temperatures (below -0.45) and hot ones (above
     * 0.55) stay at least MIN_GAP blocks apart, for any local variation, so frozen and hot
     * biomes never touch.
     */
    @Test
    void hotAndSnowyNeverTouch() {
        final double minGap = 96.0;
        for (boolean extreme : new boolean[] {false, true}) {
            GeoClimateConfig config = defaults();
            config.climateBorderWobble = 0;
            config.extremeClimateSeparation = extreme;
            ClimateMap map = new ClimateMap(8L, config);
            int borders = 0;
            double closest = Double.MAX_VALUE;
            for (int i = 0; i < 4000; i++) {
                for (int j = 0; j < 100; j++) {
                    double x = i * 16.0;
                    double z = j * 1280.0;
                    if (!map.climateAt(x, z, 0, 0).isExtremePairWith(map.climateAt(x + 16.0, z, 0, 0))) {
                        continue;
                    }
                    borders++;
                    for (double local = -1.0; local <= 1.0; local += 0.25) {
                        double lastFrozen = Double.NaN;
                        double lastHot = Double.NaN;
                        for (double offset = -600; offset <= 600; offset += 4) {
                            float t = map.temperature(x + offset, z, local, 0, 0);
                            if (t < -0.45F) {
                                lastFrozen = offset;
                                if (!Double.isNaN(lastHot)) closest = Math.min(closest, offset - lastHot);
                            } else if (t > 0.55F) {
                                lastHot = offset;
                                if (!Double.isNaN(lastFrozen)) closest = Math.min(closest, offset - lastFrozen);
                            }
                        }
                    }
                }
            }
            System.out.printf("extreme=%s: %d hot/snowy borders, closest frozen-to-hot gap %.0f blocks%n", extreme, borders, closest);
            assertTrue(borders > 10, "test area crossed only " + borders + " hot/snowy borders");
            assertTrue(closest >= minGap, "frozen and hot temperatures only " + closest + " blocks apart (extreme=" + extreme + ")");
        }
    }
}
