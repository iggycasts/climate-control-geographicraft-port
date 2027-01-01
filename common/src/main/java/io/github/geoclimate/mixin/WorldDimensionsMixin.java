package io.github.geoclimate.mixin;

import io.github.geoclimate.worldgen.DataPackOverworld;
import net.minecraft.core.Registry;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.WorldDimensions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * bake() lets a data pack's dimension files override the world's own. For a GeoClimate
 * world, bake GeoClimate's adjusted overworld instead (see {@link DataPackOverworld}).
 * Runs on world creation, world loading and servers.
 */
@Mixin(WorldDimensions.class)
public abstract class WorldDimensionsMixin {
    /** The adjusted dimensions are baked with the normal bake(); this stops that call adjusting again. */
    @Unique
    private static final ThreadLocal<Boolean> geoclimate$baking = ThreadLocal.withInitial(() -> false);

    @Inject(method = "bake", at = @At("HEAD"), cancellable = true)
    private void geoclimate$combineDataPackOverworld(Registry<LevelStem> dataPackDimensions, CallbackInfoReturnable<WorldDimensions.Complete> cir) {
        if (geoclimate$baking.get()) {
            return;
        }
        DataPackOverworld.combine((WorldDimensions) (Object) this, dataPackDimensions).ifPresent(result -> {
            geoclimate$baking.set(true);
            try {
                cir.setReturnValue(result.dimensions().bake(result.dataPackDimensions()));
            } finally {
                geoclimate$baking.set(false);
            }
        });
    }
}
