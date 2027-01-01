package io.github.it2281337.lastpulse.client;

import com.mojang.logging.LogUtils;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Properties;

/** Client-only preferences. Stored as readable percentages and corner names. */
public final class DisplayOptions {
    private static final String[] KEYS = {"scale", "position", "opacity", "effects", "ragdoll", "treatment"};
    private static final List<List<String>> VALUES = List.of(
            List.of("75", "100", "125", "150"),
            List.of("tl", "tr", "br", "bl"),
            List.of("0", "25", "50", "75", "90", "100"),
            List.of("0", "25", "50", "75", "100"),
            List.of("0", "16", "32", "48"),
            List.of("interactive", "simple"));
    private static final int[] selected = {1, 0, 4, 2, 2, 0};
    static int range() { return Integer.parseInt(value(4)); }
    static boolean interactive() { return selected[5] == 0; }
    private static final Path FILE = FMLPaths.CONFIGDIR.get().resolve("lastpulse-display.properties");

    static {
        if (Files.isRegularFile(FILE)) {
            var prefs = new Properties();
            try (var stream = Files.newInputStream(FILE)) {
                prefs.load(stream);
                for (int i = 0; i < KEYS.length; i++) {
                    int index = VALUES.get(i).indexOf(prefs.getProperty(KEYS[i], ""));
                    if (index >= 0) selected[i] = index;
                }
            } catch (IOException | IllegalArgumentException e) {
                LogUtils.getLogger().warn("Could not load Last Pulse display preferences", e);
            }
        }
    }

    private DisplayOptions() {}

    private static String value(int index) {
        return VALUES.get(index).get(selected[index]);
    }

    public static void cycle(int index, int direction) {
        selected[index] = Math.floorMod(selected[index] + Integer.signum(direction), VALUES.get(index).size());
        var prefs = new Properties();
        for (int i = 0; i < KEYS.length; i++) prefs.setProperty(KEYS[i], value(i));
        var pending = FILE.resolveSibling("lastpulse-display.properties.tmp");
        try {
            Files.createDirectories(FILE.getParent());
            try (var stream = Files.newOutputStream(pending)) {
                prefs.store(stream, "Last Pulse");
            }
            Files.move(pending, FILE, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            LogUtils.getLogger().warn("Could not save Last Pulse display preferences", e);
        }
    }

    public static Component label(int index) {
        Object display = index == 1 ? Component.translatable("lastpulse.hud." + value(index)) : value(index);
        return Component.translatable("lastpulse.hud." + KEYS[index], display);
    }

    static float scale() { return Integer.parseInt(value(0)) / 100f; }
    static int corner() { return selected[1]; }
    static int alpha() { return Math.round(Integer.parseInt(value(2)) * 2.55f); }
    public static float intensity() { return Integer.parseInt(value(3)) / 100f; }
}
