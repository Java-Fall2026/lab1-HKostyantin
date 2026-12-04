package ua.library.io;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Properties;

public class AppProperties {
    private final Properties properties;

    public AppProperties(Properties properties) {
        this.properties = new Properties();
        this.properties.putAll(properties);
    }

    public static AppProperties load() throws IOException {
        try (InputStream input = AppProperties.class.getResourceAsStream("/app.properties")) {
            if (input == null) throw new IOException("Configuration app.properties not found");
            Properties properties = new Properties();
            properties.load(new InputStreamReader(input, StandardCharsets.UTF_8));
            return new AppProperties(properties);
        }
    }

    public Path path(String key) {
        String value = properties.getProperty(key);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Missing configuration key: " + key);
        }
        return Path.of(value.trim());
    }
}
