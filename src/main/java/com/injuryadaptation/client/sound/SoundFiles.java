package com.injuryadaptation.client.sound;

import com.injuryadaptation.InjuryAdaptation;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.util.RandomSource;
import net.minecraftforge.fml.loading.FMLPaths;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.Nullable;

/** The player's own sounds: one folder per trigger in config/injury_adaptation/sounds. */
public final class SoundFiles {
    static final Logger LOGGER = LogManager.getLogger(InjuryAdaptation.MOD_ID);
    private static final Path ROOT = FMLPaths.CONFIGDIR.get().resolve(InjuryAdaptation.MOD_ID).resolve("sounds");

    private static final Map<SoundTrigger, List<Path>> CACHE = new EnumMap<>(SoundTrigger.class);
    private static long cachedAt;

    private SoundFiles() {}

    public static Path folder(SoundTrigger trigger) {
        Path folder = ROOT.resolve(trigger.id());
        try {
            Files.createDirectories(folder);
        } catch (IOException e) {
            LOGGER.warn("Could not create {}", folder, e);
        }
        return folder;
    }

    /** Makes a folder for every trigger, so files can also be put there by hand. */
    public static Path root() {
        for (SoundTrigger trigger : SoundTrigger.values()) folder(trigger);
        return ROOT;
    }

    public static boolean isSupported(Path file) {
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        return name.endsWith(".mp3") || name.endsWith(".ogg");
    }

    public static List<Path> list(SoundTrigger trigger) {
        try (Stream<Path> files = Files.list(folder(trigger))) {
            return files.filter(f -> Files.isRegularFile(f) && isSupported(f)).sorted().toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    /** Same as {@link #list}, but looks at the disk at most once a second; for drawing. */
    static List<Path> cached(SoundTrigger trigger) {
        long second = System.currentTimeMillis() / 1000;
        if (second != cachedAt) {
            cachedAt = second;
            CACHE.clear();
        }
        return CACHE.computeIfAbsent(trigger, SoundFiles::list);
    }

    /** One file at random when a trigger has several. */
    @Nullable
    static Path pick(SoundTrigger trigger, RandomSource random) {
        List<Path> files = list(trigger);
        return files.isEmpty() ? null : files.get(random.nextInt(files.size()));
    }

    /** Copies the file in, so the original can be moved or deleted. */
    public static boolean add(SoundTrigger trigger, Path file) {
        if (!Files.isRegularFile(file) || !isSupported(file)) return false;
        try {
            cachedAt = 0;
            Files.copy(file, folder(trigger).resolve(file.getFileName().toString()), StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (IOException e) {
            LOGGER.warn("Could not add {}", file, e);
            return false;
        }
    }

    /** Only removes the mod's own copies. */
    public static void clear(SoundTrigger trigger) {
        cachedAt = 0;
        for (Path file : list(trigger)) {
            try {
                Files.deleteIfExists(file);
            } catch (IOException e) {
                LOGGER.warn("Could not remove {}", file, e);
            }
        }
    }
}
