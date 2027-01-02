package io.github.geoclimate.mixin;

import io.github.geoclimate.client.GeoClimatePresetEditor;
import net.minecraft.client.gui.screens.worldselection.PresetEditor;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.Holder;
import net.minecraft.world.level.levelgen.presets.WorldPreset;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Vanilla keeps world type editors in a fixed map (Superflat and Single Biome only), so
 * GeoClimate answers for its own world type where the world creation screen asks.
 */
@Mixin(WorldCreationUiState.class)
public abstract class WorldCreationUiStateMixin {
    /** Enables the Customize button and opens GeoClimate's screen from it. */
    @Inject(method = "getPresetEditor", at = @At("HEAD"), cancellable = true)
    private void geoclimate$getPresetEditor(CallbackInfoReturnable<PresetEditor> cir) {
        Holder<WorldPreset> preset = ((WorldCreationUiState) (Object) this).getWorldType().preset();
        if (preset != null && preset.is(GeoClimatePresetEditor.PRESET)) {
            cir.setReturnValue(GeoClimatePresetEditor.INSTANCE);
        }
    }
}
