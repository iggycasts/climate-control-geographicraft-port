package io.github.geoclimate.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.geoclimate.config.GeoClimateConfig;
import org.junit.jupiter.api.Test;

class LandmassLayoutTest {
    private static final FakeNoise DETAIL = new FakeNoise(0.7, 900.0);
    private static final FakeNoise ROUGH = new FakeNoise(2.3, 120.0);

    private static float c(LandmassLayout layout, double x, double z) {
        return layout.continentalness(x, z, DETAIL.at(x, z), ROUGH.at(x, z));
    }

    private static GeoClimateConfig defaults() {
        GeoClimateConfig.set(new GeoClimateConfig());
        return GeoClimateConfig.get();
    }

    @Test
    void sameSeedSameWorld() {
        LandmassLayout a = new LandmassLayout(1234L, defaults());
        LandmassLayout b = new LandmassLayout(1234L, defaults());
        LandmassLayout c = new LandmassLayout(9999L, defaults());
        int differences = 0;
        for (int i = 0; i < 2000; i++) {
            double x = i * 997.0 - 1_000_000;
            double z = i * 613.0 - 600_000;
            assertEquals(c(a, x, z), c(b, x, z));
            if (c(a, x, z) != c(c, x, z)) {
                differences++;
            }
        }
        assertTrue(differences > 1000, "different seeds should give different worlds, differed at " + differences);
    }

    @Test
    void valuesStayInVanillaRange() {
        LandmassLayout layout = new LandmassLayout(42L, defaults());
        for (int i = 0; i < 400; i++) {
            for (int j = 0; j < 400; j++) {
                double x = i * 487.0 - 100_000;
                double z = j * 487.0 - 100_000;
                float c = c(layout, x, z);
                assertTrue(c >= -1.2F && c <= 1.0F, "out of range: " + c);
            }
        }
    }

    /**
     * Terrain height follows continentalness, so a jump between neighbouring samples
     * would be a cliff. Sample every 4 blocks (the noise grid) along long lines that
     * cross many grid cells and require small steps everywhere.
     */
    @Test
    void noSeamsBetweenSamples() {
        LandmassLayout layout = new LandmassLayout(7L, defaults());
        float worstStep = 0;
        for (int line = 0; line < 6; line++) {
            double z0 = line * 3301.0 - 9000;
            float previous = Float.NaN;
            for (int step = 0; step < 60_000; step++) {
                double x = step * 4.0 - 120_000;
                double z = z0 + step * 1.3;
                float c = c(layout, x, z);
                if (!Float.isNaN(previous)) {
                    worstStep = Math.max(worstStep, Math.abs(c - previous));
                }
                previous = c;
            }
        }
        assertTrue(worstStep < 0.03F, "largest step between samples 4 blocks apart: " + worstStep);
    }

    @Test
    void startContinentAtSpawn() {
        for (long seed = 0; seed < 20; seed++) {
            LandmassLayout layout = new LandmassLayout(seed, defaults());
            assertTrue(c(layout, 0, 0) > -0.11F, "spawn is not land for seed " + seed);
        }
    }

    private static GeoClimateConfig onlySpawnLandmass(String type) {
        GeoClimateConfig config = defaults();
        config.largeContinentFrequency = 0;
        config.mediumContinentFrequency = 0;
        config.smallContinentFrequency = 0;
        config.largeIslandFrequency = 0;
        config.mediumIslandFrequency = 0;
        config.mushroomIslandIncidence = 0;
        config.spawnLandmass = type;
        return config;
    }

    /**
     * With every frequency at 0 the spawn landmass is the only land, so its size can be
     * measured: land well inside its half-length along X, sea a little beyond it.
     */
    @Test
    void spawnLandmassHasItsCategorySize() {
        for (LandmassLayout.Category type : LandmassLayout.Category.values()) {
            double halfLength = type.length / 2;
            for (long seed = 0; seed < 5; seed++) {
                LandmassLayout layout = new LandmassLayout(seed, onlySpawnLandmass(type.configName()));
                assertTrue(c(layout, 0, 0) > -0.16F, type + ": spawn is sea");
                assertTrue(c(layout, 0.5 * halfLength, 0) > -0.16F, type + ": sea at half its length");
                assertTrue(c(layout, -0.5 * halfLength, 0) > -0.16F, type + ": sea at half its length");
                assertTrue(c(layout, 1.4 * halfLength, 0) < -0.16F, type + ": land beyond its length");
                assertTrue(c(layout, 0, 1.4 * type.width / 2) < -0.16F, type + ": land beyond its width");
            }
        }
    }

    @Test
    void noSpawnLandmassLeavesSpawnAtSea() {
        LandmassLayout layout = new LandmassLayout(3L, onlySpawnLandmass("none"));
        assertTrue(c(layout, 0, 0) < -0.16F);
    }

    @Test
    void spawnLandmassFollowsSpawnOffset() {
        GeoClimateConfig config = onlySpawnLandmass("large_island");
        config.xSpawnOffset = 30_000;
        config.zSpawnOffset = -12_000;
        LandmassLayout layout = new LandmassLayout(3L, config);
        assertTrue(c(layout, 30_000, -12_000) > -0.16F);
        assertTrue(c(layout, 0, 0) < -0.16F);
    }

    /** The example from the feature request: an island world with one small continent at spawn. */
    @Test
    void islandWorldWithCentralContinent() {
        GeoClimateConfig config = defaults();
        config.largeContinentFrequency = 0;
        config.mediumContinentFrequency = 0;
        config.smallContinentFrequency = 0;
        config.largeIslandFrequency = 120;
        config.mediumIslandFrequency = 120;
        config.spawnLandmass = "small_continent";
        LandmassLayout layout = new LandmassLayout(9L, config);
        assertTrue(c(layout, 0, 0) > -0.16F, "spawn is not on the continent");
        assertTrue(c(layout, 1000, 0) > -0.16F, "the continent is smaller than a small continent");
        double land = landFraction(config);
        System.out.printf("land fraction for an island world: %.3f%n", land);
        assertTrue(land > 0.02 && land < 0.25, "land fraction " + land);
    }

    @Test
    void landFractionIsAnOceanicWorld() {
        double land = landFraction(defaults());
        System.out.printf("land fraction with default settings: %.3f%n", land);
        assertTrue(land > 0.2 && land < 0.6, "land fraction " + land);
    }

    @Test
    void frequenciesControlLand() {
        GeoClimateConfig none = defaults();
        none.largeContinentFrequency = 0;
        none.mediumContinentFrequency = 0;
        none.smallContinentFrequency = 0;
        none.largeIslandFrequency = 0;
        none.mediumIslandFrequency = 0;
        none.spawnLandmass = "none";
        assertEquals(0.0, landFraction(none));

        GeoClimateConfig more = defaults();
        more.largeContinentFrequency = 200;
        assertTrue(landFraction(more) > landFraction(defaults()) + 0.1);
    }

    @Test
    void mushroomIslandsOnlyWhenEnabled() {
        assertTrue(countBelow(defaults(), -1.05F) > 0, "no mushroom islands with default incidence");
        GeoClimateConfig off = defaults();
        off.mushroomIslandIncidence = 0;
        assertEquals(0, countBelow(off, -1.05F));
    }

    @Test
    void separateLandmassesCutsChannels() {
        GeoClimateConfig merged = defaults();
        merged.separateLandmasses = false;
        assertTrue(landFraction(merged) > landFraction(defaults()), "separating should remove some land");
    }

    private static double landFraction(GeoClimateConfig config) {
        LandmassLayout layout = new LandmassLayout(2024L, config);
        int land = 0;
        int total = 0;
        for (int i = 0; i < 300; i++) {
            for (int j = 0; j < 300; j++) {
                double x = i * 701.0 - 105_000;
                double z = j * 701.0 - 105_000;
                if (c(layout, x, z) > -0.16F) {
                    land++;
                }
                total++;
            }
        }
        return land / (double) total;
    }

    private static int countBelow(GeoClimateConfig config, float threshold) {
        LandmassLayout layout = new LandmassLayout(5L, config);
        int count = 0;
        for (int i = 0; i < 500; i++) {
            for (int j = 0; j < 500; j++) {
                double x = i * 64.0 - 16_000;
                double z = j * 64.0 - 16_000;
                if (c(layout, x, z) < threshold) {
                    count++;
                }
            }
        }
        // A second, sparser pass over a wider area so a few seeds' worth of cells are seen.
        for (int i = 0; i < 400; i++) {
            for (int j = 0; j < 400; j++) {
                double x = i * 517.0 - 100_000;
                double z = j * 517.0 - 100_000;
                if (c(layout, x, z) < threshold) {
                    count++;
                }
            }
        }
        assertNotEquals(-1, count);
        return count;
    }

    /** The climate generator recovers the distance to the coast from continentalness. */
    @Test
    void coastDistanceRoundTrips() {
        for (double d = -3; d >= -3000; d *= 1.5) {
            double back = LandmassLayout.coastDistanceFromContinentalness(LandmassLayout.toContinentalness(d));
            assertEquals(d, back, Math.max(0.5, Math.abs(d) * 0.001), "distance " + d);
        }
        assertEquals(0.0, LandmassLayout.coastDistanceFromContinentalness(LandmassLayout.toContinentalness(150.0)));
        assertTrue(LandmassLayout.coastDistanceFromContinentalness(-1.12) < -3000, "mushroom fields count as far out to sea");
    }
}
