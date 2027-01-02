package io.github.geoclimate.client;

import io.github.geoclimate.GeoClimate;
import io.github.geoclimate.config.GeoClimateConfig;
import io.github.geoclimate.worldgen.DefaultWorlds;
import io.github.geoclimate.worldgen.WorldSettings;
import java.util.Optional;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.PresetEditor;
import net.minecraft.client.gui.screens.worldselection.WorldCreationContext;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.presets.WorldPreset;

/**
 * The Customize button for the GeoClimate world type. Like vanilla's Superflat editor,
 * it replaces the overworld generator of the world being created; here the new generator
 * carries the chosen settings, so they are saved with the world.
 */
public final class GeoClimatePresetEditor implements PresetEditor {
    public static final ResourceKey<WorldPreset> PRESET = ResourceKey.create(Registries.WORLD_PRESET, GeoClimate.id("geoclimate"));
    public static final GeoClimatePresetEditor INSTANCE = new GeoClimatePresetEditor(false);
    /** For the Default world type: the same screen, plus a switch to leave this world vanilla. */
    public static final GeoClimatePresetEditor DEFAULT_WORLD = new GeoClimatePresetEditor(true);

    private final boolean defaultWorld;

    private GeoClimatePresetEditor(boolean defaultWorld) {
        this.defaultWorld = defaultWorld;
    }

    @Override
    public Screen createEditScreen(CreateWorldScreen parent, WorldCreationContext context) {
        // Reopening the editor shows what was chosen last time; otherwise the config file's values.
        GeoClimateConfig initial = currentSettings(context.selectedDimensions().overworld()).orElseGet(() -> GeoClimateConfig.get().copy());
        if (!this.defaultWorld) {
            return new GeoClimateCustomizeScreen(parent, initial, null, (chosen, on) -> parent.getUiState().updateDimensions(configurator(chosen)));
        }
        var state = parent.getUiState();
        boolean on = !DefaultWorldChoice.optedOut(state);
        return new GeoClimateCustomizeScreen(parent, initial, on, (chosen, use) -> {
            DefaultWorldChoice.set(state, use);
            if (use) {
                state.updateDimensions((registries, dimensions) -> configurator(chosen).apply(registries, DefaultWorlds.toGeoClimate(registries, dimensions)));
            } else {
                state.updateDimensions(DefaultWorlds::toVanilla);
            }
        });
    }

    private static Optional<GeoClimateConfig> currentSettings(ChunkGenerator overworld) {
        return overworld instanceof NoiseBasedChunkGenerator noise ? WorldSettings.find(noise.generatorSettings().value()) : Optional.empty();
    }

    static WorldCreationContext.DimensionsUpdater configurator(GeoClimateConfig settings) {
        return (registryAccess, dimensions) -> {
            if (!(dimensions.overworld() instanceof NoiseBasedChunkGenerator noise) || !WorldSettings.isGeoClimate(noise.generatorSettings().value())) {
                GeoClimate.LOGGER.warn("The overworld is not a GeoClimate generator; customization not applied");
                return dimensions;
            }
            ChunkGenerator generator = new NoiseBasedChunkGenerator(
                noise.getBiomeSource(), Holder.direct(WorldSettings.apply(noise.generatorSettings().value(), settings))
            );
            return dimensions.replaceOverworldGenerator(registryAccess, generator);
        };
    }
}
