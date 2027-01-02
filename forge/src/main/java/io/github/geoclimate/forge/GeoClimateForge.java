package io.github.geoclimate.forge;

import com.mojang.serialization.Codec;
import io.github.geoclimate.GeoClimate;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.DeferredRegister;

@Mod(GeoClimate.MOD_ID)
public final class GeoClimateForge {
    private static final DeferredRegister<Codec<? extends DensityFunction>> DENSITY_FUNCTION_TYPES =
        DeferredRegister.create(Registries.DENSITY_FUNCTION_TYPE, GeoClimate.MOD_ID);

    public GeoClimateForge() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        GeoClimate.registerDensityFunctionTypes((name, codec) -> DENSITY_FUNCTION_TYPES.register(name, () -> codec));
        DENSITY_FUNCTION_TYPES.register(modBus);
        MinecraftForge.EVENT_BUS.addListener((RegisterCommandsEvent event) -> GeoClimate.registerCommands(event.getDispatcher()));
        GeoClimate.init(FMLPaths.CONFIGDIR.get());
    }
}
