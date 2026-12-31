package io.github.geoclimate.neoforge;

import com.mojang.serialization.MapCodec;
import io.github.geoclimate.GeoClimate;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(GeoClimate.MOD_ID)
public final class GeoClimateNeoForge {
    private static final DeferredRegister<MapCodec<? extends DensityFunction>> DENSITY_FUNCTION_TYPES =
        DeferredRegister.create(Registries.DENSITY_FUNCTION_TYPE, GeoClimate.MOD_ID);

    public GeoClimateNeoForge(IEventBus modBus) {
        GeoClimate.registerDensityFunctionTypes((name, codec) -> DENSITY_FUNCTION_TYPES.register(name, () -> codec));
        DENSITY_FUNCTION_TYPES.register(modBus);
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event) -> GeoClimate.registerCommands(event.getDispatcher()));
        GeoClimate.init(FMLPaths.CONFIGDIR.get());
    }
}
