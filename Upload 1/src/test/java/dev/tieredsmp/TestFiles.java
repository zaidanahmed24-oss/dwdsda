package dev.tieredsmp;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/** Reads files of the plugin jar in tests. */
public final class TestFiles {

    private TestFiles() {
    }

    /**
     * Returns the default config.
     *
     * @return the content of the bundled {@code config.yml}
     */
    public static String bundledConfig() {
        try (InputStream in = TestFiles.class.getClassLoader().getResourceAsStream("config.yml")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException failed) {
            throw new UncheckedIOException(failed);
        }
    }
}
