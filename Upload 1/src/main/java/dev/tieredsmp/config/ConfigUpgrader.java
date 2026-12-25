package dev.tieredsmp.config;

import dev.tieredsmp.config.yaml.YamlDocument;
import java.util.List;
import java.util.Set;
import org.jetbrains.annotations.NotNull;

/**
 * Brings an older {@code config.yml} up to date.
 *
 * <p>Options that were added in a newer plugin version are copied into the user's file together with their comments.
 * Nothing the user wrote is changed or removed.
 */
public final class ConfigUpgrader {

    /** The key that stores the version of the file. */
    public static final String VERSION_KEY = "config-version";

    /**
     * Sections whose entries are chosen by the user. When a user deleted the tier "epic" or the heart value of rank 39
     * on purpose, an upgrade must not bring it back.
     */
    private static final Set<String> OWNED_BY_USER = Set.of(
            "ranks.tiers",
            "bonuses.hearts.values",
            "bonuses.potion-duration.values",
            "bonuses.experience.values",
            "bonuses.extra-inventory.values");

    /**
     * Adds missing options to a file.
     *
     * @param userText      the file on disk
     * @param bundledText   the file inside the plugin jar
     * @param targetVersion the version to write into the upgraded file
     * @return the new text and the options that were added
     */
    public @NotNull Result upgrade(@NotNull String userText, @NotNull String bundledText, int targetVersion) {
        YamlDocument document = YamlDocument.parse(userText);
        List<String> added = document.addMissing(YamlDocument.parse(bundledText), OWNED_BY_USER);
        document.set(VERSION_KEY, targetVersion);
        return new Result(document.render(), added);
    }

    /**
     * The outcome of an upgrade.
     *
     * @param text       the upgraded file content
     * @param addedPaths dotted paths of the options that were added
     */
    public record Result(@NotNull String text, @NotNull List<String> addedPaths) {
    }
}
