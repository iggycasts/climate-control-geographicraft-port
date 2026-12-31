package io.github.geoclimate.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Settings read from {@code config/geoclimate.json}. Names follow the original
 * Climate Control config where an equivalent exists. Distances are in blocks.
 *
 * <p>These values are read when a world's generator is built, so changing them
 * changes chunks generated afterwards in existing worlds too.
 */
public final class GeoClimateConfig {
    private static final Logger LOGGER = LoggerFactory.getLogger("geoclimate");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static volatile GeoClimateConfig current = new GeoClimateConfig();

    // ---- Climate zones ----
    /** Width of latitude climate bands along Z. 0 or less uses climate zones instead. */
    public int bandedClimateWidth = 0;
    /** Shifts the bands by this many bands. Positive moves them toward +Z. */
    public int bandedClimateOffset = 0;
    /** Typical width of one climate zone when bands are off. */
    public int climateZoneSize = 1536;
    public int hotIncidence = 3;
    public int warmIncidence = 2;
    public int coolIncidence = 2;
    public int snowyIncidence = 3;
    /**
     * Hot and snowy zones are always separated by a strip of milder climate. This doubles
     * the strip's width, so hot and snowy biomes take up less of the map near such borders.
     */
    public boolean extremeClimateSeparation = false;
    /** How far zone and band borders wander from straight lines. */
    public int climateBorderWobble = 320;
    /** Width over which temperature blends from one zone to the next. */
    public int climateTransitionWidth = 128;
    /** 0..1: how much vanilla temperature noise varies the climate inside a zone. */
    public double localTemperatureVariation = 0.9;

    // ---- Oceans and land ----
    /** Landmasses per thousand grid cells; each category's cell is its own length. */
    public int largeContinentFrequency = 40;
    public int mediumContinentFrequency = 100;
    public int smallContinentFrequency = 60;
    public int largeIslandFrequency = 30;
    public int mediumIslandFrequency = 15;
    /** Cuts a channel where two landmasses overlap, so they stay separate. */
    public boolean separateLandmasses = true;
    /** Each round above 1 makes landmasses 25% larger. */
    public int landExpansionRounds = 1;
    /** Places a small continent at the spawn offset. */
    public boolean forceStartContinent = true;
    public int xSpawnOffset = 0;
    public int zSpawnOffset = 0;
    /** Mushroom islands per thousand deep-ocean cells. */
    public int mushroomIslandIncidence = 10;
    /** How far coastlines wander from the landmass outline. */
    public int coastWobble = 256;

    public static GeoClimateConfig get() {
        return current;
    }

    public static void set(GeoClimateConfig config) {
        current = config.sanitized();
    }

    /** Reads the file, or writes the defaults to it if it does not exist. A broken file keeps the defaults. */
    public static void load(Path file) {
        GeoClimateConfig config = new GeoClimateConfig();
        if (Files.exists(file)) {
            try (Reader reader = Files.newBufferedReader(file)) {
                GeoClimateConfig read = GSON.fromJson(reader, GeoClimateConfig.class);
                if (read != null) {
                    config = read;
                }
            } catch (IOException | JsonParseException e) {
                LOGGER.error("Could not read {}; using default settings", file, e);
            }
        }
        set(config);
        try {
            Files.createDirectories(file.getParent());
            try (Writer writer = Files.newBufferedWriter(file)) {
                GSON.toJson(current, writer);
            }
        } catch (IOException e) {
            LOGGER.warn("Could not write {}", file, e);
        }
    }

    GeoClimateConfig sanitized() {
        GeoClimateConfig c = this;
        c.climateZoneSize = Math.max(64, c.climateZoneSize);
        c.hotIncidence = Math.max(0, c.hotIncidence);
        c.warmIncidence = Math.max(0, c.warmIncidence);
        c.coolIncidence = Math.max(0, c.coolIncidence);
        c.snowyIncidence = Math.max(0, c.snowyIncidence);
        if (c.hotIncidence + c.warmIncidence + c.coolIncidence + c.snowyIncidence == 0) {
            c.warmIncidence = 1;
        }
        c.climateBorderWobble = Math.max(0, c.climateBorderWobble);
        c.climateTransitionWidth = Math.max(1, c.climateTransitionWidth);
        c.localTemperatureVariation = Math.clamp(c.localTemperatureVariation, 0.0, 1.0);
        c.largeContinentFrequency = Math.clamp(c.largeContinentFrequency, 0, 1000);
        c.mediumContinentFrequency = Math.clamp(c.mediumContinentFrequency, 0, 1000);
        c.smallContinentFrequency = Math.clamp(c.smallContinentFrequency, 0, 1000);
        c.largeIslandFrequency = Math.clamp(c.largeIslandFrequency, 0, 1000);
        c.mediumIslandFrequency = Math.clamp(c.mediumIslandFrequency, 0, 1000);
        c.landExpansionRounds = Math.clamp(c.landExpansionRounds, 0, 8);
        c.mushroomIslandIncidence = Math.clamp(c.mushroomIslandIncidence, 0, 1000);
        c.coastWobble = Math.max(0, c.coastWobble);
        return c;
    }
}
