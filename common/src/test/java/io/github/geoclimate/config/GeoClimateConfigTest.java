package io.github.geoclimate.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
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

    /** Settings saved into world data read back identically, and equal copies compare equal. */
    @Test
    void worldDataRoundTrip() {
        GeoClimateConfig original = new GeoClimateConfig();
        original.spawnLandmass = "large_island";
        original.largeContinentFrequency = 0;
        original.bandedClimateWidth = 3000;
        original.localTemperatureVariation = 0.35;
        JsonElement saved = GeoClimateConfig.CODEC.encodeStart(JsonOps.INSTANCE, original).result().orElseThrow();
        GeoClimateConfig loaded = GeoClimateConfig.CODEC.parse(JsonOps.INSTANCE, saved).result().orElseThrow();
        assertEquals(original, loaded);
        assertEquals(original.hashCode(), loaded.hashCode());
        assertEquals(original, original.copy());
        org.junit.jupiter.api.Assertions.assertNotEquals(new GeoClimateConfig(), loaded);
    }

    /** World data saved by an older version (missing fields, old names) still loads. */
    @Test
    void worldDataToleratesOldFields() {
        GeoClimateConfig loaded = GeoClimateConfig.CODEC
            .parse(JsonOps.INSTANCE, JsonParser.parseString("{\"forceStartContinent\": false, \"hotIncidence\": 5}"))
            .result().orElseThrow();
        assertEquals("none", loaded.spawnLandmass);
        assertEquals(5, loaded.hotIncidence);
        assertEquals(new GeoClimateConfig().coolIncidence, loaded.coolIncidence);
    }

    /**
     * World data is saved as NBT, where booleans become bytes. Settings must survive that
     * round trip (a customized world failed to reopen before this was handled).
     */
    @Test
    void nbtRoundTrip() {
        GeoClimateConfig original = new GeoClimateConfig();
        original.separateLandmasses = false;
        original.extremeClimateSeparation = true;
        original.spawnLandmass = "medium_continent";
        original.localTemperatureVariation = 0.35;
        net.minecraft.nbt.Tag saved = GeoClimateConfig.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, original).result().orElseThrow();
        GeoClimateConfig loaded = GeoClimateConfig.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, saved).result().orElseThrow();
        assertEquals(original, loaded);
    }

    @Test
    void frozenOceansDefaultsAndValidation() {
        GeoClimateConfig defaults = GeoClimateConfig.fromJson(JsonParser.parseString("{}")).sanitized();
        assertEquals("coastal", defaults.frozenOceans);
        assertEquals(256, defaults.seaIceReach);
        assertEquals("full", GeoClimateConfig.fromJson(JsonParser.parseString("{\"frozenOceans\": \" FULL \"}")).sanitized().frozenOceans);
        assertEquals("coastal", GeoClimateConfig.fromJson(JsonParser.parseString("{\"frozenOceans\": \"glacial\"}")).sanitized().frozenOceans);
    }
}
