package io.github.geoclimate.command;

import com.mojang.brigadier.CommandDispatcher;

import io.github.geoclimate.GeoClimate;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.NoiseBiomeResolver;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;

/**
 * {@code /geoclimate map [radius]}: renders the surface biomes around the caller to a PNG
 * in the world folder, from the same biome source the world generator uses, without
 * generating any chunks. Oceans are blue (darker is deeper), land is coloured by climate:
 * white snowy, teal cold, green temperate, yellow-green warm, orange hot.
 */
public final class MapCommand {
    private static final int SIZE = 1024;

    private MapCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
            Commands.literal(GeoClimate.MOD_ID)
                .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                .then(Commands.literal("info").executes(c -> info(c.getSource())))
                .then(Commands.literal("map")
                    .executes(c -> start(c.getSource(), 8192))
                    .then(Commands.argument("radius", IntegerArgument.integer(512, 65536))
                        .executes(c -> start(c.getSource(), IntegerArgument.getInteger(c, "radius")))))
        );
    }

    /** Reports whether this dimension actually generates with GeoClimate, and from which settings. */
    private static int info(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        var generator = level.getChunkSource().getGenerator();
        String settingsName = "(not a noise generator)";
        boolean geoclimate = false;
        String origin = "";
        if (generator instanceof net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator noise) {
            var holder = noise.generatorSettings();
            settingsName = holder.unwrapKey().map(k -> k.identifier().toString()).orElse("built for this world");
            geoclimate = io.github.geoclimate.worldgen.WorldSettings.isGeoClimate(holder.value());
            origin = io.github.geoclimate.worldgen.WorldSettings.find(holder.value()).isPresent()
                ? "settings saved in this world" : "settings from config/geoclimate.json";
        }
        String biomes = generator.getBiomeSource().getClass().getSimpleName();
        String message = geoclimate
            ? "GeoClimate is generating " + level.dimension().identifier() + " (noise settings " + settingsName + ", " + origin + ", biome source " + biomes + ")."
            : "GeoClimate is NOT generating " + level.dimension().identifier() + ": it uses noise settings " + settingsName + " (biome source " + biomes + ").";
        GeoClimate.LOGGER.info(message);
        source.sendSuccess(() -> Component.literal(message), false);
        return geoclimate ? 1 : 0;
    }

    private static int start(CommandSourceStack source, int radius) {
        ServerLevel level = source.getLevel();
        MinecraftServer server = source.getServer();
        Vec3 position = source.getPosition();
        int centerX = (int) Math.floor(position.x);
        int centerZ = (int) Math.floor(position.z);
        RandomState randomState = level.getChunkSource().randomState();
        NoiseBiomeResolver biomes = level.getChunkSource().getGenerator().getBiomeSource().createUncachedResolver(randomState);
        Climate.Sampler climate = randomState.createClimateSampler(SamplerContext.EMPTY_UNCACHED);
        Path file = server.getWorldPath(LevelResource.ROOT)
            .resolve("geoclimate-map_" + centerX + "_" + centerZ + "_r" + radius + ".png");
        source.sendSuccess(() -> Component.literal("Rendering a " + (2 * radius) + "-block map..."), false);
        Thread thread = new Thread(() -> {
            try {
                render(biomes, climate, centerX, centerZ, radius, file);
                server.executeIfPossible(() -> source.sendSuccess(() -> Component.literal("Map written to " + file.toAbsolutePath().normalize()), false));
            } catch (Exception e) {
                GeoClimate.LOGGER.error("Map rendering failed", e);
                server.executeIfPossible(() -> source.sendFailure(Component.literal("Map rendering failed: " + e)));
            }
        }, "GeoClimate map");
        thread.setDaemon(true);
        thread.start();
        return 1;
    }

    static void render(NoiseBiomeResolver biomes, Climate.Sampler climate, int centerX, int centerZ, int radius, Path file) throws IOException {
        BufferedImage image = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_RGB);
        double step = 2.0 * radius / SIZE;
        // Above any terrain, so the biome lookup returns surface biomes rather than cave ones.
        int quartY = QuartPos.fromBlock(256);
        for (int px = 0; px < SIZE; px++) {
            int quartX = QuartPos.fromBlock((int) Math.floor(centerX - radius + px * step));
            for (int pz = 0; pz < SIZE; pz++) {
                int quartZ = QuartPos.fromBlock((int) Math.floor(centerZ - radius + pz * step));
                Holder<Biome> biome = biomes.getNoiseBiome(quartX, quartY, quartZ);
                Climate.TargetPoint point = climate.sample(quartX, quartY, quartZ);
                image.setRGB(px, pz, color(biome, point));
            }
        }
        // Mark the centre.
        for (int d = -6; d <= 6; d++) {
            image.setRGB(SIZE / 2 + d, SIZE / 2, 0xFF0000);
            image.setRGB(SIZE / 2, SIZE / 2 + d, 0xFF0000);
        }
        Files.createDirectories(file.getParent());
        ImageIO.write(image, "png", file.toFile());
    }

    private static int color(Holder<Biome> biome, Climate.TargetPoint point) {
        String name = biome.unwrapKey().map(key -> key.identifier().getPath()).orElse("");
        float temperature = Climate.unquantizeCoord(point.temperature());
        if (name.contains("mushroom")) return 0xC040C0;
        if (name.contains("frozen") && (name.contains("ocean") || name.contains("river"))) return 0xA0C8F0;
        if (name.contains("deep") && name.contains("ocean")) return 0x102A70;
        if (name.contains("ocean")) return 0x2050B0;
        if (name.contains("river")) return 0x4080E0;
        if (name.contains("beach") || name.contains("shore")) return 0xE8DCA0;
        if (temperature < -0.45F) return 0xF4F4F4;
        if (temperature < -0.15F) return 0x3C8C78;
        if (temperature < 0.2F) return 0x4CA040;
        if (temperature < 0.55F) return 0xA8B840;
        return 0xE08A30;
    }
}
