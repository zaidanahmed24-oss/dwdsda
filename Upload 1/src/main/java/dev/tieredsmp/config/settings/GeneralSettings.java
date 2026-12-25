package dev.tieredsmp.config.settings;

import dev.tieredsmp.config.SectionReader;
import org.jetbrains.annotations.NotNull;

/**
 * The {@code general} section.
 *
 * @param prefix          text shown for {@code <prefix>}
 * @param debug           whether detailed logging is on
 * @param autoSaveSeconds time between two automatic saves
 * @param watchConfigFile whether the config reloads itself after it was edited
 */
public record GeneralSettings(@NotNull String prefix, boolean debug, int autoSaveSeconds, boolean watchConfigFile) {

    static GeneralSettings read(SectionReader in) {
        return new GeneralSettings(in.text("prefix"), in.flag("debug"), in.integer("auto-save-seconds", 5, 3600),
                in.flag("watch-config-file"));
    }
}
