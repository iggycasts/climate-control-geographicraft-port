package io.github.geoclimate.mixin;

import io.github.geoclimate.worldgen.ReferenceVisitor;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Lets a {@link ReferenceVisitor} replace or keep a named reference instead of it always being inlined. */
@Mixin(DensityFunctions.HolderHolder.class)
public abstract class HolderHolderMixin {
    @Inject(method = "mapAll", at = @At("HEAD"), cancellable = true)
    private void geoclimate$visitReference(DensityFunction.Visitor visitor, CallbackInfoReturnable<DensityFunction> cir) {
        if (visitor instanceof ReferenceVisitor references) {
            DensityFunction replacement = references.visitReference((DensityFunctions.HolderHolder) (Object) this);
            if (replacement != null) {
                cir.setReturnValue(replacement);
            }
        }
    }
}
