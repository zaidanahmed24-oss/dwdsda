package dev.tieredsmp.config;

import org.jetbrains.annotations.NotNull;

/** Thrown when {@code config.yml} cannot be read at all, for example because of a wrong indentation. */
public class ConfigException extends Exception {

    private static final long serialVersionUID = 1L;

    /**
     * Creates the exception.
     *
     * @param message what is wrong, readable for the admin
     * @param cause   the original exception
     */
    public ConfigException(@NotNull String message, @NotNull Throwable cause) {
        super(message, cause);
    }
}
