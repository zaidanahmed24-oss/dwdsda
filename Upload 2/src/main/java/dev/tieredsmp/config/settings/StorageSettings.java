package dev.tieredsmp.config.settings;

import dev.tieredsmp.config.SectionReader;
import org.jetbrains.annotations.NotNull;

/**
 * The {@code storage} section. Changes only take effect after a restart.
 *
 * @param type        which database is used
 * @param tablePrefix text in front of every table name
 * @param sqliteFile  file name of the SQLite database
 * @param mysql       connection details for MySQL and MariaDB
 */
public record StorageSettings(@NotNull Type type, @NotNull String tablePrefix, @NotNull String sqliteFile,
                              @NotNull MySql mysql) {

    /** The supported databases. */
    public enum Type {
        /** A file in the plugin folder. */
        SQLITE,
        /** A MySQL or MariaDB server. */
        MYSQL
    }

    /**
     * Connection details of a MySQL or MariaDB server.
     *
     * @param host     address of the server
     * @param port     port of the server
     * @param database name of the database
     * @param username account name
     * @param password account password
     * @param useSsl   whether the connection is encrypted
     */
    public record MySql(@NotNull String host, int port, @NotNull String database, @NotNull String username,
                        @NotNull String password, boolean useSsl) {

        /** Leaves the password out, so it can never end up in a log file. */
        @Override
        public @NotNull String toString() {
            return username + "@" + host + ":" + port + "/" + database;
        }
    }

    static StorageSettings read(SectionReader in) {
        String prefix = in.text("table-prefix");
        // The prefix becomes part of SQL statements, so only harmless characters are allowed.
        if (!prefix.matches("[A-Za-z0-9_]{0,32}")) {
            in.report("table-prefix", prefix, "up to 32 letters, digits or underscores");
            prefix = "tieredsmp_";
        }
        String file = in.section("sqlite").text("file");
        if (!file.matches("[A-Za-z0-9_.-]+") || file.contains("..")) {
            in.section("sqlite").report("file", file, "a simple file name such as data.db");
            file = "data.db";
        }
        SectionReader mysql = in.section("mysql");
        return new StorageSettings(in.constant("type", Type.class), prefix, file,
                new MySql(mysql.text("host"), mysql.integer("port", 1, 65535), mysql.text("database"),
                        mysql.text("username"), mysql.text("password"), mysql.flag("use-ssl")));
    }
}
