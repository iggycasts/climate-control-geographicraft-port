package io.github.geoclimate.mixin;

import io.github.geoclimate.client.DefaultWorldChoice;
import io.github.geoclimate.worldgen.DefaultWorlds;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** When Create New World is pressed, a Default overworld becomes GeoClimate (unless switched off for this world). */
@Mixin(CreateWorldScreen.class)
public abstract class CreateWorldScreenMixin {
    @Inject(method = "onCreate", at = @At("HEAD"))
    private void geoclimate$defaultWorld(CallbackInfo ci) {
        WorldCreationUiState state = ((CreateWorldScreen) (Object) this).getUiState();
        if (DefaultWorlds.enabled() && !DefaultWorldChoice.optedOut(state)
            && DefaultWorlds.isVanillaDefault(state.getSettings().selectedDimensions().overworld())) {
            state.updateDimensions(DefaultWorlds::toGeoClimate);
        }
    }
}
