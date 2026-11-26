package com.alejandria.bookstore.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.util.Map;

public final class DatabaseConfig {
    private static volatile HikariDataSource dataSource;

    private DatabaseConfig() {
    }

    public static HikariDataSource getDataSource() {
        HikariDataSource current = dataSource;
        if (current == null) {
            synchronized (DatabaseConfig.class) {
                current = dataSource;
                if (current == null) {
                    current = new HikariDataSource(createConfig(System.getenv()));
                    dataSource = current;
                }
            }
        }
        return current;
    }

    public static synchronized void close() {
        if (dataSource != null) {
            dataSource.close();
            dataSource = null;
        }
    }

    static HikariConfig createConfig(Map<String, String> environment) {
        HikariConfig config = new HikariConfig();
        String host = required(environment, "DB_HOST");
        String port = required(environment, "DB_PORT");
        String database = required(environment, "DB_NAME");
        config.setJdbcUrl("jdbc:postgresql://" + host + ":" + port + "/" + database);
        config.setDriverClassName("org.postgresql.Driver");
        config.setUsername(required(environment, "DB_USER"));
        config.setPassword(required(environment, "DB_PASSWORD"));
        config.setMaximumPoolSize(Integer.parseInt(required(environment, "DB_POOL_MAX_SIZE")));
        config.setPoolName("AlejandriaPool");
        return config;
    }

    private static String required(Map<String, String> environment, String name) {
        String value = environment.get(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Required database setting is missing: " + name);
        }
        return value;
    }
}