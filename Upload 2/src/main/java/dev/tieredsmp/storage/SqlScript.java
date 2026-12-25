package dev.tieredsmp.storage;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.jetbrains.annotations.NotNull;

/** Splits a SQL file into single statements, because JDBC runs only one statement at a time. */
final class SqlScript {

    private SqlScript() {
    }

    /**
     * Prepares a schema file.
     *
     * @param script      the content of the file
     * @param tablePrefix replaces {@code {prefix}}
     * @return the statements without comments
     */
    static @NotNull List<String> statements(@NotNull String script, @NotNull String tablePrefix) {
        String withoutComments = script.lines()
                .map(line -> line.contains("--") ? line.substring(0, line.indexOf("--")) : line)
                .collect(Collectors.joining("\n"));
        return Arrays.stream(withoutComments.replace("{prefix}", tablePrefix).split(";"))
                .map(String::strip)
                .filter(statement -> !statement.isEmpty())
                .toList();
    }
}
