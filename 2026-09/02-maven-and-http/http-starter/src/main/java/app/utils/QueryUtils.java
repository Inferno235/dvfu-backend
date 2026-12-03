package app.utils;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

import java.util.HashMap;
import java.util.Map;

import static app.exception.HttpError.bad;

public final class QueryUtils {

    private QueryUtils() {
    }

    // Проверка положительного ID
    public static int positive(String value) {

        int number = Integer.parseInt(value);

        if (number <= 0) {
            throw bad("Positive id required");
        }

        return number;
    }

    // Получение логического значения
    public static Boolean bool(String value) {

        if (value == null) {
            return null;
        }

        if (!value.equals("true") &&
                !value.equals("false")) {

            throw bad("Expected true or false");
        }

        return Boolean.valueOf(value);
    }

    // Преобразование строки в enum
    public static <T extends Enum<T>> T en(
            Class<T> type,
            String value
    ) {

        return value == null
                ? null
                : Enum.valueOf(type, value);
    }

    // Разбор параметров URL
    public static Map<String, String> query(
            String raw
    ) {

        Map<String, String> map = new HashMap<>();

        if (raw == null || raw.isEmpty()) {
            return map;
        }

        for (String part : raw.split("&", -1)) {

            String[] pair = part.split("=", 2);

            if (pair.length != 2) {
                throw bad("Invalid query");
            }

            String key = URLDecoder.decode(
                    pair[0],
                    StandardCharsets.UTF_8
            );

            String value = URLDecoder.decode(
                    pair[1],
                    StandardCharsets.UTF_8
            );

            if (map.putIfAbsent(key, value) != null) {
                throw bad("Duplicate query parameter");
            }
        }

        return map;
    }
}