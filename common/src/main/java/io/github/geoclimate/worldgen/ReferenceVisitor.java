package io.github.geoclimate.worldgen;

import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;

/**
 * A visitor that sees named references before 1.21.1's mapAll inlines them (it always
 * does, losing the name). Hooked in by HolderHolderMixin.
 */
public interface ReferenceVisitor extends DensityFunction.Visitor {
    /** Return what replaces this reference, or null to inline it and carry on as vanilla does. */
    DensityFunction visitReference(DensityFunctions.HolderHolder reference);
}
