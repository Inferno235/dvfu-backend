package app.utils;

import app.exception.HttpError;

import com.sun.net.httpserver.HttpExchange;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.math.BigDecimal;

import static app.exception.HttpError.bad;

public final class JsonUtils {

    private static final int MAX_BODY_SIZE = 65536;

    private JsonUtils() {
    }

    // Чтение тела запроса
    public static JsonNode body(
            HttpExchange exchange,
            JsonMapper json
    ) throws IOException {

        byte[] bytes = exchange.getRequestBody()
                .readNBytes(MAX_BODY_SIZE + 1);

        if (bytes.length > MAX_BODY_SIZE) {
            throw new HttpError(
                    413,
                    "Body too large"
            );
        }

        JsonNode body = json.readTree(bytes);

        if (body == null || !body.isObject()) {
            throw bad("JSON object required");
        }

        return body;
    }

    // Проверка наличия поля
    private static JsonNode field(
            JsonNode body,
            String key
    ) {

        JsonNode value = body.get(key);

        if (value == null || value.isNull()) {
            throw bad("Missing field: " + key);
        }

        return value;
    }

    // Получение строки
    public static String str(
            JsonNode body,
            String key
    ) {

        JsonNode value = field(body, key);

        if (!value.isTextual()) {
            throw bad("Expected string: " + key);
        }

        return value.asString();
    }

    // Получение целого числа
    public static int integer(
            JsonNode body,
            String key
    ) {

        JsonNode value = field(body, key);

        if (!value.isIntegralNumber() ||
                !value.canConvertToInt()) {

            throw bad("Expected integer: " + key);
        }

        return value.intValue();
    }

    // Получение денежного значения
    public static BigDecimal decimal(
            JsonNode body,
            String key
    ) {

        JsonNode value = field(body, key);

        if (!value.isNumber()) {
            throw bad("Expected number: " + key);
        }

        return value.decimalValue();
    }
}