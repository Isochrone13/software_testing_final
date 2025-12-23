package org.example.core;

import java.io.IOException;
import java.io.InputStream;
import java.time.Duration;
import java.util.Properties;

public final class Config {
    // Храним все значения из config.properties в памяти в виде key=value
    private static final Properties PROPS = new Properties();

    static {
        // Загружаем config.properties один раз из classpath, чтобы дальше просто читать ключи
        try (InputStream is = Config.class.getClassLoader().getResourceAsStream("config.properties")) {
            // Если файл не найден — лучше упасть сразу понятной ошибкой,
            // чем потом ловить NPE/пустые значения где-нибудь в тестах.
            if (is == null) {
                throw new IllegalStateException("config.properties not found in classpath");
            }
            PROPS.load(is);
        } catch (IOException e) {
            // Без конфига тесты не будут стартовать
            throw new RuntimeException("Failed to load config.properties", e);
        }
    }

    private Config() {
        // Запрещаем создание экземпляров
    }

    public static String get(String key) {
        // 1) Сначала пробуем System properties (то есть -Dkey=value при запуске).
        String sys = System.getProperty(key);
        if (sys != null && !sys.isBlank()) {
            return sys.trim();
        }

        // 2) Если -D не задан, берём из config.properties.
        String fromFile = PROPS.getProperty(key);

        // Ошибка при отсутствии ключа
        if (fromFile == null) {
            throw new IllegalArgumentException("Missing config key: " + key);
        }

        return fromFile.trim();
    }

    public static String getOrNull(String key) {
        // если значения нет - возвращаем null
        String sys = System.getProperty(key);
        if (sys != null && !sys.isBlank()) return sys.trim();

        String fromFile = PROPS.getProperty(key);
        if (fromFile == null || fromFile.isBlank()) return null;

        return fromFile.trim();
    }

    public static boolean getBool(String key) {
        return Boolean.parseBoolean(get(key));
    }

    public static Duration getDurationSeconds(String key) {
        // Таймауты в конфиге храним как секунды
        return Duration.ofSeconds(Long.parseLong(get(key)));
    }

    public static void requireNonBlank(String key, String value) {
        // Утилита для проверок обязательных парамеров
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Config value is required: " + key);
        }
    }
}
