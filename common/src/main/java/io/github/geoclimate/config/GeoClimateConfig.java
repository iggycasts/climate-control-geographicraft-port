package io.github.geoclimate.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.JsonOps;
import io.github.geoclimate.core.LandmassLayout;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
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
    static final String DEFAULT_SPAWN_LANDMASS = "small_continent";

    /**
     * Stores a full set of settings inside world data (the world's generator in level.dat),
     * using the same field names as the config file. Missing fields take their defaults and
     * old names are migrated, exactly as when reading the file.
     */
    public static final Codec<GeoClimateConfig> CODEC = Codec.PASSTHROUGH.comapFlatMap(
        dynamic -> {
            try {
                GeoClimateConfig config = fromJson(booleansFromNumbers(dynamic.convert(JsonOps.INSTANCE).getValue()));
                return config == null ? DataResult.error(() -> "GeoClimate settings are empty") : DataResult.success(config.sanitized());
            } catch (RuntimeException e) {
                return DataResult.error(() -> "Invalid GeoClimate settings: " + e.getMessage());
            }
        },
        config -> new Dynamic<>(JsonOps.INSTANCE, GSON.toJsonTree(config))
    );
    static final String NO_SPAWN_LANDMASS = "none";
    static final String DEFAULT_FROZEN_OCEANS = "coastal";
    public static final java.util.List<String> FROZEN_OCEAN_MODES = java.util.List.of("none", "coastal", "full");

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
    /**
     * New worlds of the Default world type use GeoClimate (like the original, whose
     * suppressInStandardWorlds was off by default). Existing worlds never change.
     */
    public boolean applyToDefaultWorlds = true;
    /** 0..1: how much vanilla temperature noise varies the climate inside a zone. */
    public double localTemperatureVariation = 0.9;
    /**
     * Which seas in cold climates may freeze: {@code none} (seas stay just above freezing),
     * {@code coastal} (only within {@link #seaIceReach} of land) or {@code full} (every sea in
     * a snowy climate). The original mod's frozenIcecaps was the choice between none and full.
     */
    public String frozenOceans = DEFAULT_FROZEN_OCEANS;
    /** With coastal frozen oceans, how far from land sea ice reaches. */
    public int seaIceReach = 256;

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
    /**
     * The landmass placed at the spawn offset, whatever the frequencies are: {@code none},
     * {@code medium_island}, {@code large_island}, {@code small_continent},
     * {@code medium_continent} or {@code large_continent}. Replaces the original's
     * forceStartContinent; a file with {@code "forceStartContinent": false} is read as {@code none}.
     */
    public String spawnLandmass = DEFAULT_SPAWN_LANDMASS;
    public int xSpawnOffset = 0;
    public int zSpawnOffset = 0;
    /** Mushroom islands per thousand deep-ocean cells. */
    public int mushroomIslandIncidence = 10;
    /** How far coastlines wander from the landmass outline. */
    public int coastWobble = 256;

    public static GeoClimateConfig get() {
        return current;
    }

    /** An independent copy, safe to edit. */
    public GeoClimateConfig copy() {
        return GSON.fromJson(GSON.toJsonTree(this), GeoClimateConfig.class);
    }

    // Value equality matters: world generation deduplicates identical functions by equals().
    @Override
    public boolean equals(Object other) {
        return other instanceof GeoClimateConfig config && GSON.toJsonTree(this).equals(GSON.toJsonTree(config));
    }

    @Override
    public int hashCode() {
        return GSON.toJsonTree(this).hashCode();
    }

    public static void set(GeoClimateConfig config) {
        current = config.sanitized();
    }

    /** Reads the file, or writes the defaults to it if it does not exist. A broken file keeps the defaults. */
    public static void load(Path file) {
        GeoClimateConfig config = new GeoClimateConfig();
        if (Files.exists(file)) {
            try (Reader reader = Files.newBufferedReader(file)) {
                GeoClimateConfig read = fromJson(JsonParser.parseReader(reader));
                if (read != null) {
                    config = read;
                }
            } catch (IOException | JsonParseException | IllegalStateException | UnsupportedOperationException e) {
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

    /**
     * World data is NBT, which has no boolean type: true and false are saved as the bytes 1
     * and 0 and come back as numbers. Turns them back into booleans for the boolean fields.
     */
    static JsonElement booleansFromNumbers(JsonElement json) {
        if (json != null && json.isJsonObject()) {
            JsonObject object = json.getAsJsonObject();
            for (java.lang.reflect.Field field : GeoClimateConfig.class.getFields()) {
                JsonElement value = object.get(field.getName());
                if (field.getType() == boolean.class && value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()) {
                    object.addProperty(field.getName(), value.getAsDouble() != 0.0);
                }
            }
        }
        return json;
    }

    /** Parses a config, carrying older setting names over to their replacements. */
    static GeoClimateConfig fromJson(JsonElement json) {
        if (json != null && json.isJsonObject()) {
            JsonObject object = json.getAsJsonObject();
            JsonElement oldStart = object.remove("forceStartContinent");
            if (oldStart != null && !object.has("spawnLandmass")) {
                object.addProperty("spawnLandmass", oldStart.getAsBoolean() ? DEFAULT_SPAWN_LANDMASS : NO_SPAWN_LANDMASS);
            }
        }
        return GSON.fromJson(json, GeoClimateConfig.class);
    }

    public GeoClimateConfig sanitized() {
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
        String spawn = c.spawnLandmass == null ? "" : c.spawnLandmass.trim().toLowerCase(Locale.ROOT);
        if (!spawn.equals(NO_SPAWN_LANDMASS) && LandmassLayout.Category.fromConfigName(spawn) == null) {
            LOGGER.warn("Unknown spawnLandmass \"{}\"; use none, medium_island, large_island, small_continent, "
                + "medium_continent or large_continent. Using {}.", c.spawnLandmass, DEFAULT_SPAWN_LANDMASS);
            spawn = DEFAULT_SPAWN_LANDMASS;
        }
        c.spawnLandmass = spawn;
        String frozen = c.frozenOceans == null ? "" : c.frozenOceans.trim().toLowerCase(Locale.ROOT);
        if (!FROZEN_OCEAN_MODES.contains(frozen)) {
            LOGGER.warn("Unknown frozenOceans \"{}\"; use none, coastal or full. Using {}.", c.frozenOceans, DEFAULT_FROZEN_OCEANS);
            frozen = DEFAULT_FROZEN_OCEANS;
        }
        c.frozenOceans = frozen;
        c.seaIceReach = Math.clamp(c.seaIceReach, 0, 4096);
        return c;
    }
}
