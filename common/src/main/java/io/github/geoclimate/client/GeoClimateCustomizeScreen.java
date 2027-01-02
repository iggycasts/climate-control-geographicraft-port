package io.github.geoclimate.client;

import io.github.geoclimate.core.Maths;
import com.mojang.serialization.Codec;
import io.github.geoclimate.config.GeoClimateConfig;
import io.github.geoclimate.core.LandmassLayout;
import io.github.geoclimate.core.LandmassLayout.Category;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.IntFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.OptionsList;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/**
 * The GeoClimate world type's Customize screen: every setting from the config file, with a
 * tooltip on each explaining what it does in concrete terms. Done bakes the settings into
 * the world being created; Cancel and Escape leave it as it was.
 */
public final class GeoClimateCustomizeScreen extends Screen {
    private static final String KEY = "geoclimate.customize.";
    private static final List<String> SPAWN_LANDMASSES =
        List.of("none", "medium_island", "large_island", "small_continent", "medium_continent", "large_continent");
    private static final List<String> LAYOUTS = List.of("zones", "bands");
    private static final GeoClimateConfig DEFAULTS = new GeoClimateConfig();

    private final Screen lastScreen;
    private final Consumer<GeoClimateConfig> onDone;
    private OptionsList list;
    private final GeoClimateConfig base;

    // Land and oceans
    private final OptionInstance<Integer> landSize;
    private final OptionInstance<Integer> largeContinents;
    private final OptionInstance<Integer> mediumContinents;
    private final OptionInstance<Integer> smallContinents;
    private final OptionInstance<Integer> largeIslands;
    private final OptionInstance<Integer> mediumIslands;
    private final OptionInstance<String> spawnLandmass;
    private final OptionInstance<Boolean> separateLandmasses;
    private final OptionInstance<Integer> mushroomIslands;
    private final OptionInstance<Integer> coastWobble;
    private final OptionInstance<Integer> spawnX;
    private final OptionInstance<Integer> spawnZ;

    // Climate
    private final OptionInstance<String> climateLayout;
    private final OptionInstance<Integer> bandWidth;
    private final OptionInstance<Integer> bandOffset;
    private final OptionInstance<Integer> zoneSize;
    private final OptionInstance<Integer> hot;
    private final OptionInstance<Integer> warm;
    private final OptionInstance<Integer> cool;
    private final OptionInstance<Integer> snowy;
    private final OptionInstance<Boolean> extremeSeparation;
    private final OptionInstance<Integer> borderWobble;
    private final OptionInstance<Integer> transition;
    private final OptionInstance<Integer> variation;
    private final OptionInstance<String> frozenOceans;
    private final OptionInstance<Integer> seaIceReach;

    public GeoClimateCustomizeScreen(Screen parent, GeoClimateConfig initial, Consumer<GeoClimateConfig> onDone) {
        super(Component.translatable(KEY + "title"));
        this.lastScreen = parent;
        this.onDone = onDone;
        this.base = initial.copy().sanitized();
        GeoClimateConfig c = this.base;

        this.landSize = stepped("land_size", 0, 8, 1, c.landExpansionRounds,
            v -> percent(LandmassLayout.landScale(v)),
            v -> Component.translatable(KEY + "land_size.tooltip", percent(LandmassLayout.landScale(v)), percent(LandmassLayout.landScale(DEFAULTS.landExpansionRounds))));
        this.largeContinents = frequency("large_continents", Category.LARGE_CONTINENT, c.largeContinentFrequency, DEFAULTS.largeContinentFrequency);
        this.mediumContinents = frequency("medium_continents", Category.MEDIUM_CONTINENT, c.mediumContinentFrequency, DEFAULTS.mediumContinentFrequency);
        this.smallContinents = frequency("small_continents", Category.SMALL_CONTINENT, c.smallContinentFrequency, DEFAULTS.smallContinentFrequency);
        this.largeIslands = frequency("large_islands", Category.LARGE_ISLAND, c.largeIslandFrequency, DEFAULTS.largeIslandFrequency);
        this.mediumIslands = frequency("medium_islands", Category.MEDIUM_ISLAND, c.mediumIslandFrequency, DEFAULTS.mediumIslandFrequency);
        this.spawnLandmass = choice("spawn_landmass", SPAWN_LANDMASSES, c.spawnLandmass,
            v -> Component.translatable(KEY + "spawn_landmass.tooltip", Component.translatable(KEY + "spawn_landmass." + v)));
        this.separateLandmasses = toggle("separate_landmasses", c.separateLandmasses, DEFAULTS.separateLandmasses);
        this.mushroomIslands = stepped("mushroom_islands", 0, 100, 1, c.mushroomIslandIncidence,
            v -> percent(LandmassLayout.mushroomChance(v)),
            v -> Component.translatable(KEY + "mushroom_islands.tooltip", percent(LandmassLayout.mushroomChance(v)), blocks(LandmassLayout.MUSHROOM_CELL), percent(LandmassLayout.mushroomChance(DEFAULTS.mushroomIslandIncidence))));
        this.coastWobble = stepped("coast_wobble", 0, 1024, 16, c.coastWobble, GeoClimateCustomizeScreen::blocksLabel,
            v -> Component.translatable(KEY + "coast_wobble.tooltip", blocks(DEFAULTS.coastWobble)));
        this.spawnX = stepped("spawn_x", -50000, 50000, 500, c.xSpawnOffset, GeoClimateCustomizeScreen::blocksLabel,
            v -> Component.translatable(KEY + "spawn_offset.tooltip"));
        this.spawnZ = stepped("spawn_z", -50000, 50000, 500, c.zSpawnOffset, GeoClimateCustomizeScreen::blocksLabel,
            v -> Component.translatable(KEY + "spawn_offset.tooltip"));

        this.climateLayout = choice("layout", LAYOUTS, c.bandedClimateWidth > 0 ? "bands" : "zones",
            v -> Component.translatable(KEY + "layout." + v + ".tooltip"));
        this.bandWidth = stepped("band_width", 500, 20000, 250, c.bandedClimateWidth > 0 ? c.bandedClimateWidth : 2000,
            GeoClimateCustomizeScreen::blocksLabel,
            v -> Component.translatable(KEY + "band_width.tooltip", blocks(6L * v)));
        this.bandOffset = stepped("band_offset", -5, 5, 1, c.bandedClimateOffset, v -> Component.literal(Integer.toString(v)),
            v -> Component.translatable(KEY + "band_offset.tooltip"));
        this.zoneSize = stepped("zone_size", 256, 8192, 128, c.climateZoneSize, GeoClimateCustomizeScreen::blocksLabel,
            v -> Component.translatable(KEY + "zone_size.tooltip", blocks(DEFAULTS.climateZoneSize)));
        this.hot = incidence("hot", c.hotIncidence, DEFAULTS.hotIncidence);
        this.warm = incidence("warm", c.warmIncidence, DEFAULTS.warmIncidence);
        this.cool = incidence("cool", c.coolIncidence, DEFAULTS.coolIncidence);
        this.snowy = incidence("snowy", c.snowyIncidence, DEFAULTS.snowyIncidence);
        this.extremeSeparation = toggle("extreme_separation", c.extremeClimateSeparation, DEFAULTS.extremeClimateSeparation);
        this.borderWobble = stepped("border_wobble", 0, 1024, 16, c.climateBorderWobble, GeoClimateCustomizeScreen::blocksLabel,
            v -> Component.translatable(KEY + "border_wobble.tooltip", blocks(DEFAULTS.climateBorderWobble)));
        this.transition = stepped("transition", 16, 1024, 16, c.climateTransitionWidth, GeoClimateCustomizeScreen::blocksLabel,
            v -> Component.translatable(KEY + "transition.tooltip", blocks(DEFAULTS.climateTransitionWidth)));
        this.variation = stepped("variation", 0, 100, 5, (int) Math.round(c.localTemperatureVariation * 100),
            v -> Component.literal(v + "%"),
            v -> Component.translatable(KEY + "variation.tooltip", Math.round(DEFAULTS.localTemperatureVariation * 100) + "%"));
        this.frozenOceans = choice("frozen_oceans", GeoClimateConfig.FROZEN_OCEAN_MODES, c.frozenOceans,
            v -> Component.translatable(KEY + "frozen_oceans." + v + ".tooltip"));
        this.seaIceReach = stepped("sea_ice_reach", 0, 1024, 16, c.seaIceReach, GeoClimateCustomizeScreen::blocksLabel,
            v -> Component.translatable(KEY + "sea_ice_reach.tooltip", blocks(DEFAULTS.seaIceReach)));
    }

    /**
     * 1.20.1 has no ready-made options screen layout, so this one builds its own: the options
     * list between a title line and a row of buttons. The list can only hold options, so the
     * Land and Oceans rows come first and Climate follows, without section headings.
     */
    @Override
    protected void init() {
        this.list = new OptionsList(this.minecraft, this.width, this.height, 32, this.height - 32, 25);
        this.list.addSmall(this.spawnLandmass, this.landSize);
        this.list.addSmall(this.largeContinents, this.mediumContinents);
        this.list.addSmall(this.smallContinents, this.largeIslands);
        this.list.addSmall(this.mediumIslands, this.mushroomIslands);
        this.list.addSmall(this.separateLandmasses, this.coastWobble);
        this.list.addSmall(this.spawnX, this.spawnZ);
        this.list.addSmall(this.climateLayout, this.zoneSize);
        this.list.addSmall(this.bandWidth, this.bandOffset);
        this.list.addSmall(this.hot, this.warm);
        this.list.addSmall(this.cool, this.snowy);
        this.list.addSmall(this.extremeSeparation, this.variation);
        this.list.addSmall(this.borderWobble, this.transition);
        this.list.addSmall(this.frozenOceans, this.seaIceReach);
        this.addWidget(this.list);

        int y = this.height - 27;
        int left = this.width / 2 - 154;
        this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> this.done()).bounds(left, y, 100, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable(KEY + "reset"), b -> this.resetToDefaults())
            .tooltip(Tooltip.create(Component.translatable(KEY + "reset.tooltip"))).bounds(left + 104, y, 100, 20).build());
        this.addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, b -> this.onClose()).bounds(left + 208, y, 100, 20).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics);
        this.list.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 8, 0xFFFFFF);
        graphics.drawCenteredString(this.font, Component.translatable(KEY + "sections"), this.width / 2, 20, 0xA0A0A0);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    /** Escape and Cancel leave the world's settings unchanged. */
    @Override
    public void onClose() {
        this.minecraft.setScreen(this.lastScreen);
    }

    private void done() {
        this.onDone.accept(this.read());
        this.minecraft.setScreen(this.lastScreen);
    }

    private void resetToDefaults() {
        this.minecraft.setScreen(new GeoClimateCustomizeScreen(this.lastScreen, new GeoClimateConfig(), this.onDone));
    }

    /** The settings as shown, on top of the starting values (so nothing is lost if a field has no control). */
    GeoClimateConfig read() {
        GeoClimateConfig c = this.base.copy();
        c.landExpansionRounds = this.landSize.get();
        c.largeContinentFrequency = this.largeContinents.get();
        c.mediumContinentFrequency = this.mediumContinents.get();
        c.smallContinentFrequency = this.smallContinents.get();
        c.largeIslandFrequency = this.largeIslands.get();
        c.mediumIslandFrequency = this.mediumIslands.get();
        c.spawnLandmass = this.spawnLandmass.get();
        c.separateLandmasses = this.separateLandmasses.get();
        c.mushroomIslandIncidence = this.mushroomIslands.get();
        c.coastWobble = this.coastWobble.get();
        c.xSpawnOffset = this.spawnX.get();
        c.zSpawnOffset = this.spawnZ.get();
        c.bandedClimateWidth = "bands".equals(this.climateLayout.get()) ? this.bandWidth.get() : 0;
        c.bandedClimateOffset = this.bandOffset.get();
        c.climateZoneSize = this.zoneSize.get();
        c.hotIncidence = this.hot.get();
        c.warmIncidence = this.warm.get();
        c.coolIncidence = this.cool.get();
        c.snowyIncidence = this.snowy.get();
        c.extremeClimateSeparation = this.extremeSeparation.get();
        c.climateBorderWobble = this.borderWobble.get();
        c.climateTransitionWidth = this.transition.get();
        c.localTemperatureVariation = this.variation.get() / 100.0;
        c.frozenOceans = this.frozenOceans.get();
        c.seaIceReach = this.seaIceReach.get();
        return c.sanitized();
    }

    // ---- option builders ----

    /**
     * A landmass frequency, shown as the share of grid regions that get one (the
     * original's per-thousand value times 0.4), with the landmass's size in the tooltip.
     */
    private OptionInstance<Integer> frequency(String name, Category category, int value, int defaultValue) {
        return new OptionInstance<>(
            KEY + name,
            v -> {
                double scale = LandmassLayout.landScale(this.landSize.get());
                return Tooltip.create(Component.translatable(
                    KEY + "frequency.tooltip",
                    Component.translatable(KEY + name + ".what"),
                    blocks(category.length() * scale),
                    blocks(category.width() * scale),
                    percent(LandmassLayout.landmassChance(v)),
                    blocks(category.length() * scale),
                    percent(LandmassLayout.landmassChance(defaultValue))
                ));
            },
            (caption, v) -> Options.genericValueLabel(caption, percent(LandmassLayout.landmassChance(v))),
            // The slider moves in whole percent; the stored value is the original's per-thousand number.
            new OptionInstance.IntRange(0, 100).xmap(
                pct -> (int) Math.round(pct / (LandmassLayout.FREQUENCY_TO_CHANCE * 100)),
                freq -> (int) Math.round(LandmassLayout.landmassChance(freq) * 100)
            ),
            Codec.INT,
            Maths.clamp(value, 0, 250),
            v -> {}
        );
    }

    /** A climate's weight among zones; the tooltip gives its resulting share. */
    private OptionInstance<Integer> incidence(String name, int value, int defaultValue) {
        return stepped(name, 0, 10, 1, value, v -> Component.literal(Integer.toString(v)), v -> {
            int total = this.hot.get() + this.warm.get() + this.cool.get() + this.snowy.get();
            String share = total == 0 ? "0%" : Math.round(100.0 * v / total) + "%";
            return Component.translatable(KEY + name + ".tooltip", share, defaultValue);
        });
    }

    private static OptionInstance<Integer> stepped(String name, int min, int max, int step, int value, IntFunction<Component> label, IntFunction<Component> tooltip) {
        return new OptionInstance<>(
            KEY + name,
            v -> Tooltip.create(tooltip.apply(v)),
            (caption, v) -> Options.genericValueLabel(caption, label.apply(v)),
            new OptionInstance.IntRange(Math.floorDiv(min, step), Math.floorDiv(max, step)).xmap(i -> i * step, v -> Math.round((float) v / step)),
            Codec.INT,
            Maths.clamp(value, min, max),
            v -> {}
        );
    }

    private static OptionInstance<Boolean> toggle(String name, boolean value, boolean defaultValue) {
        return OptionInstance.createBoolean(
            KEY + name,
            v -> Tooltip.create(Component.translatable(KEY + name + ".tooltip", defaultValue ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF)),
            value
        );
    }

    private static OptionInstance<String> choice(String name, List<String> choices, String value, java.util.function.Function<String, Component> tooltip) {
        return new OptionInstance<>(
            KEY + name,
            v -> Tooltip.create(tooltip.apply(v)),
            // Cycle buttons add "Caption: " themselves, so this is just the value.
            (caption, v) -> Component.translatable(KEY + name + "." + v),
            new OptionInstance.Enum<>(choices, Codec.STRING),
            choices.contains(value) ? value : choices.get(0),
            v -> {}
        );
    }

    // ---- formatting ----

    private static Component percent(double fraction) {
        return Component.literal(Math.round(fraction * 100) + "%");
    }

    private static String blocks(double blocks) {
        return String.format(Locale.ROOT, "%,d", Math.round(blocks));
    }

    private static Component blocksLabel(int blocks) {
        return Component.translatable(KEY + "blocks", blocks(blocks));
    }
}
