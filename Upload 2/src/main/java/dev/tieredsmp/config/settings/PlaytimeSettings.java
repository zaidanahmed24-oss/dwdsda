package dev.tieredsmp.config.settings;

import dev.tieredsmp.config.SectionReader;

/**
 * The {@code playtime} section.
 *
 * @param importMinecraftStatistic whether new players start with the time Minecraft itself has counted
 */
public record PlaytimeSettings(boolean importMinecraftStatistic) {

    static PlaytimeSettings read(SectionReader in) {
        return new PlaytimeSettings(in.flag("import-minecraft-statistic"));
    }
}
