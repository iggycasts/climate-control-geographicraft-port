package io.github.geoclimate.mixin;

import io.github.geoclimate.GeoClimate;
import io.github.geoclimate.worldgen.DefaultWorlds;
import net.minecraft.core.HolderLookup;
import net.minecraft.server.dedicated.DedicatedServerProperties;
import net.minecraft.world.level.levelgen.WorldDimensions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A dedicated server builds a new world's dimensions from level-type here, and only when no
 * world exists yet, so a Default (level-type=minecraft:normal) world becomes GeoClimate.
 */
@Mixin(DedicatedServerProperties.class)
public abstract class DedicatedServerPropertiesMixin {
    @Inject(method = "createDimensions", at = @At("RETURN"), cancellable = true)
    private void geoclimate$defaultWorld(HolderLookup.Provider registries, CallbackInfoReturnable<WorldDimensions> cir) {
        if (DefaultWorlds.enabled() && DefaultWorlds.isVanillaDefault(cir.getReturnValue().overworld())) {
            GeoClimate.LOGGER.info("Creating the Default world with GeoClimate (set applyToDefaultWorlds to false in config/geoclimate.json to turn this off)");
            cir.setReturnValue(DefaultWorlds.toGeoClimate(registries, cir.getReturnValue()));
        }
    }
}
