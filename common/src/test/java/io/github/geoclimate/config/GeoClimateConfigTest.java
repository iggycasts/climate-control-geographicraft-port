package io.github.geoclimate.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GeoClimateConfigTest {
    private static String spawnLandmassFrom(String json) {
        return GeoClimateConfig.fromJson(JsonParser.parseString(json)).sanitized().spawnLandmass;
    }

    @Test
    void defaultIsSmallContinent() {
        assertEquals("small_continent", spawnLandmassFrom("{}"));
    }

    @Test
    void oldForceStartContinentIsCarriedOver() {
        assertEquals("none", spawnLandmassFrom("{\"forceStartContinent\": false}"));
        assertEquals("small_continent", spawnLandmassFrom("{\"forceStartContinent\": true}"));
        // When both are present the new setting wins.
        assertEquals("large_island", spawnLandmassFrom("{\"forceStartContinent\": false, \"spawnLandmass\": \"large_island\"}"));
    }

    @Test
    void namesAreForgivingAboutCaseAndSpaces() {
        assertEquals("medium_continent", spawnLandmassFrom("{\"spawnLandmass\": \" Medium_Continent \"}"));
        assertEquals("none", spawnLandmassFrom("{\"spawnLandmass\": \"NONE\"}"));
    }

    @Test
    void unknownNameFallsBackToDefault() {
        assertEquals("small_continent", spawnLandmassFrom("{\"spawnLandmass\": \"huge_continent\"}"));
    }

    /** Loading rewrites the file with the new name, so the old key does not linger. */
    @Test
    void loadRewritesOldFile(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("geoclimate.json");
        Files.writeString(file, "{\"forceStartContinent\": false, \"coastWobble\": 100}");
        GeoClimateConfig.load(file);
        String written = Files.readString(file);
        assertEquals(false, written.contains("forceStartContinent"), written);
        assertEquals(true, written.contains("\"spawnLandmass\": \"none\""), written);
        assertEquals(100, GeoClimateConfig.get().coastWobble);
        GeoClimateConfig.set(new GeoClimateConfig());
    }
}
