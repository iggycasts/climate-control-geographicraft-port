package io.github.geoclimate.fabric;

import io.github.geoclimate.GeoClimate;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;

public final class GeoClimateFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        GeoClimate.registerDensityFunctionTypes(
            (name, codec) -> Registry.register(BuiltInRegistries.DENSITY_FUNCTION_TYPE, GeoClimate.id(name), codec)
        );
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> GeoClimate.registerCommands(dispatcher));
        GeoClimate.init(FabricLoader.getInstance().getConfigDir());
    }
}
