package dev.tieredsmp.integration;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;
import org.jetbrains.annotations.NotNull;

/**
 * Facts about the jar that are written into it by the build.
 *
 * @param version    version of the plugin
 * @param repository GitHub repository the jar was compiled in, empty for a local build
 * @param commit     short id of the source code version
 */
public record BuildInfo(@NotNull String version, @NotNull String repository, @NotNull String commit) {

    /**
     * Reads the file from the jar.
     *
     * @return the build information
     */
    public static @NotNull BuildInfo load() {
        Properties properties = new Properties();
        try (InputStream in = BuildInfo.class.getClassLoader().getResourceAsStream("build-info.properties")) {
            if (in != null) {
                properties.load(in);
            }
        } catch (IOException unreadable) {
            // The information is only shown to admins. The plugin works without it.
            properties.clear();
        }
        return new BuildInfo(properties.getProperty("version", "unknown"), properties.getProperty("repository", ""),
                properties.getProperty("commit", "unknown"));
    }
}
