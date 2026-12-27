package com.lycanitesreborn.fabric;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/** All author-facing settings live under config/unholy-nightmares. */
final class ModConfigPaths {
    private static final String DIRECTORY="unholy-nightmares";
    private static final String LEGACY_DIRECTORY="lycanites-reborn";

    static Path file(String name) {
        var root=FabricLoader.getInstance().getConfigDir();
        var directory=root.resolve(DIRECTORY);
        var target=directory.resolve(name);
        var legacy=root.resolve(LEGACY_DIRECTORY).resolve(name);
        try {
            Files.createDirectories(directory);
            if (Files.notExists(target) && Files.exists(legacy)) Files.move(legacy,target);
        } catch (IOException error) {
            LycanitesFabric.LOGGER.error("Could not prepare config file {}",target,error);
        }
        return target;
    }

    private ModConfigPaths() {}
}
