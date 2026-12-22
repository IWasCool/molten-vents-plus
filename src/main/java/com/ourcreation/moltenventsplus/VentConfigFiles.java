package com.ourcreation.moltenventsplus;

import com.mojang.logging.LogUtils;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;

/** File names can change independently of the registry and saved-world namespace. */
final class VentConfigFiles {
    private VentConfigFiles() {}

    static String migrate(Path directory, String side) {
        String suffix = "-" + side + ".toml";
        String name = "molten_vents_plus" + suffix;
        Path current = directory.resolve(name);
        Path legacy = directory.resolve(MoltenVentsPlus.MODID + suffix);
        if (Files.exists(current) || !Files.isRegularFile(legacy)) return name;

        try {
            Files.move(legacy, current);
        } catch (FileAlreadyExistsException alreadyMigrated) {
            // Another process created the new file. Never overwrite it.
        } catch (IOException failure) {
            LogUtils.getLogger().warn("Could not migrate {} to {}. Using the existing settings.", legacy, current, failure);
            return legacy.getFileName().toString();
        }
        return name;
    }
}
