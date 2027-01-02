package io.github.geoclimate.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.geoclimate.client.GeoClimatePresetEditor;
import java.util.Map;
import java.util.Optional;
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
        } else if (preset != null && preset.is(net.minecraft.world.level.levelgen.presets.WorldPresets.NORMAL) && io.github.geoclimate.worldgen.DefaultWorlds.enabled()) {
            cir.setReturnValue(GeoClimatePresetEditor.DEFAULT_WORLD);
        }
    }

    /** Keeps a customized GeoClimate world type when data packs change, as vanilla does for Superflat. */
    @WrapOperation(
        method = "updatePresetLists",
        at = @At(value = "INVOKE", target = "Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;")
    )
    private Object geoclimate$isCustomizable(Map<?, ?> editors, Object key, Operation<Object> original) {
        Object editor = original.call(editors, key);
        return editor == null && Optional.of(GeoClimatePresetEditor.PRESET).equals(key) ? GeoClimatePresetEditor.INSTANCE : editor;
    }
}
