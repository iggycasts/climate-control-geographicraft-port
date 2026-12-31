package io.github.geoclimate;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.serialization.MapCodec;
import io.github.geoclimate.command.MapCommand;
import io.github.geoclimate.config.GeoClimateConfig;
import io.github.geoclimate.worldgen.ClimateFunction;
import io.github.geoclimate.worldgen.LandmassFunction;
import java.nio.file.Path;
import java.util.function.BiConsumer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Loader-independent entry point. Each loader calls {@link #init} once at startup. */
public final class GeoClimate {
    public static final String MOD_ID = "geoclimate";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private GeoClimate() {}

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    public static void init(Path configDir) {
        GeoClimateConfig.load(configDir.resolve(MOD_ID + ".json"));
        LOGGER.info("GeoClimate loaded");
    }

    /** Hands each density function type to the loader's registration mechanism. */
    public static void registerDensityFunctionTypes(BiConsumer<String, MapCodec<? extends DensityFunction>> register) {
        register.accept("landmasses", LandmassFunction.CODEC);
        register.accept("climate", ClimateFunction.CODEC);
    }

    public static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
        MapCommand.register(dispatcher);
    }
}
