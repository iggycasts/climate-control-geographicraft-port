package io.github.geoclimate.client;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;

/** Default worlds the player switched GeoClimate off for on the Customize screen, per Create World screen. */
public final class DefaultWorldChoice {
    private static final Map<WorldCreationUiState, Boolean> OPTED_OUT = Collections.synchronizedMap(new WeakHashMap<>());

    private DefaultWorldChoice() {}

    public static boolean optedOut(WorldCreationUiState state) {
        return OPTED_OUT.getOrDefault(state, false);
    }

    static void set(WorldCreationUiState state, boolean useGeoClimate) {
        OPTED_OUT.put(state, !useGeoClimate);
    }
}
