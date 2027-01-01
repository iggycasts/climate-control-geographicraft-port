package io.github.geoclimate.mixin;

import io.github.geoclimate.worldgen.DataPackOverworld;
import net.minecraft.core.Registry;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.WorldDimensions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * bake() lets a data pack's dimension files override the world's own. For a GeoClimate
 * world whose overworld a data pack replaces, bake the combined overworld instead
 * (see {@link DataPackOverworld}). Runs on world creation, world loading and servers.
 */
@Mixin(WorldDimensions.class)
public abstract class WorldDimensionsMixin {
    @Inject(method = "bake", at = @At("HEAD"), cancellable = true)
    private void geoclimate$combineDataPackOverworld(Registry<LevelStem> dataPackDimensions, CallbackInfoReturnable<WorldDimensions.Complete> cir) {
        DataPackOverworld.combine((WorldDimensions) (Object) this, dataPackDimensions)
            .ifPresent(result -> cir.setReturnValue(result.dimensions().bake(result.dataPackDimensions())));
    }
}
