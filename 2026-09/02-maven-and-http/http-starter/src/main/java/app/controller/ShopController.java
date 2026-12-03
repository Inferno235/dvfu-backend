package app.controller;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;


import tools.jackson.databind.*;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.core.JacksonException;

import app.model.*;
import app.service.ShopService;
import app.exception.ShopException;
import app.exception.HttpError;

import java.io.IOException;
import java.util.*;

import static app.exception.HttpError.bad;
import static app.utils.JsonUtils.*;
import static app.utils.QueryUtils.*;

public class ShopController implements HttpHandler {

    private final ShopService service;

    private final JsonMapper json = JsonMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
            .build();

    public ShopController(ShopService service) {
        this.service = service;
    }

    private record Result(int code, Object body) {
    }

    private static Result ok(Object object) {
        return new Result(200, object);
    }

    // Обработка HTTP-запроса
    @Override
    public void handle(HttpExchange exchange)
            throws IOException {

        try {

            Result result;

            try {

                result = route(exchange);

            } catch (ShopException e) {

                int code = switch (e.kind()) {
                    case INVALID -> 400;
                    case MISSING -> 404;
                    case CONFLICT -> 409;
                };

                result = new Result(
                        code,
                        Map.of("error", e.getMessage())
                );

            } catch (HttpError e) {

                result = new Result(
                        e.getCode(),
                        Map.of("error", e.getMessage())
                );

            } catch (IllegalArgumentException | JacksonException e) {

                result = new Result(
                        400,
                        Map.of("error", "Invalid request")
                );

            } catch (Exception e) {

                result = new Result(
                        500,
                        Map.of("error", "Internal error")
                );
            }

            // Ответ без тела при удалении ресурса
            if (result.code() == 204) {

                exchange.sendResponseHeaders(204, -1);

                return;
            }

            // Преобразование ответа в JSON
            byte[] data = json.writeValueAsBytes(
                    result.body()
            );

            exchange.getResponseHeaders().set(
                    "Content-Type",
                    "application/json; charset=utf-8"
            );

            exchange.sendResponseHeaders(
                    result.code(),
                    data.length
            );

            exchange.getResponseBody().write(data);

        } finally {

            exchange.close();
        }
    }

    // Маршрутизация запросов
    private Result route(HttpExchange exchange)
            throws IOException {

        String[] path = exchange.getRequestURI()
                .getPath()
                .split("/", -1);

        String method = exchange.getRequestMethod();

        // Проверка существования маршрута
        if (path.length < 2 ||
                (!path[1].equals("products") &&
                        !path[1].equals("orders"))) {

            throw new HttpError(
                    404,
                    "Route not found"
            );
        }

        boolean products = path[1].equals("products");

        boolean collection = path.length == 2;

        boolean checkout =
                !products &&
                        path.length == 4 &&
                        path[3].equals("checkout");

        if (!collection &&
                path.length != 3 &&
                !checkout) {

            throw new HttpError(
                    404,
                    "Route not found"
            );
        }

        int id = collection ? 0 : positive(path[2]);

        // Проверка допустимых HTTP-методов
        String allow = checkout
                ? "POST"
                : collection
                ? "GET, POST"
                : "GET, PUT, DELETE";

        if (!Arrays.asList(allow.split(", "))
                .contains(method)) {

            exchange.getResponseHeaders().set(
                    "Allow",
                    allow
            );

            throw new HttpError(
                    405,
                    "Method not allowed"
            );
        }

        // Получение параметров фильтрации
        Map<String, String> query = query(
                exchange.getRequestURI().getRawQuery()
        );

        Set<String> allowed =
                collection && method.equals("GET")
                        ? products
                        ? Set.of("name", "inStock")
                        : Set.of("type", "status", "productId")
                        : Set.of();

        if (!allowed.containsAll(query.keySet())) {

            throw bad("Unknown query parameter");
        }

        // Чтение JSON через JsonUtils
        JsonNode body =
                (method.equals("PUT") ||
                        (method.equals("POST") && !checkout))
                        ? body(exchange, json)
                        : null;

        synchronized (service) {

            // Оформление заказа
            if (checkout) {

                return ok(
                        snapshot(service.checkout(id))
                );
            }

            // Обработка запросов к товарам
            if (products) {

                return switch (method) {

                    case "GET" -> ok(
                            collection
                                    ? service.products(
                                    query.get("name"),
                                    bool(query.get("inStock"))
                            )
                                    : service.product(id)
                    );

                    case "POST" -> new Result(
                            201,
                            service.createProduct(
                                    str(body, "name"),
                                    decimal(body, "price"),
                                    integer(body, "stock")
                            )
                    );

                    case "PUT" -> ok(
                            service.updateProduct(
                                    id,
                                    str(body, "name"),
                                    decimal(body, "price"),
                                    integer(body, "stock")
                            )
                    );

                    default -> {

                        service.deleteProduct(id);

                        yield new Result(204, null);
                    }
                };
            }

            // Обработка запросов к заказам
            return switch (method) {

                case "GET" -> ok(
                        collection
                                ? service.orders(
                                        en(
                                                OrderType.class,
                                                query.get("type")
                                        ),
                                        en(
                                                OrderStatus.class,
                                                query.get("status")
                                        ),
                                        query.containsKey("productId")
                                                ? positive(
                                                query.get("productId")
                                        )
                                                : null
                                )
                                .stream()
                                .map(this::snapshot)
                                .toList()

                                : snapshot(service.order(id))
                );

                case "POST" -> new Result(
                        201,
                        snapshot(
                                service.createOrder(
                                        integer(body, "productId"),
                                        integer(body, "quantity"),
                                        OrderType.valueOf(
                                                str(body, "type")
                                        )
                                )
                        )
                );

                case "PUT" -> ok(
                        snapshot(
                                service.updateOrder(
                                        id,
                                        integer(body, "productId"),
                                        integer(body, "quantity"),
                                        OrderType.valueOf(
                                                str(body, "type")
                                        )
                                )
                        )
                );

                default -> {

                    service.deleteOrder(id);

                    yield new Result(204, null);
                }
            };
        }
    }

    // Формирование ответа с данными заказа
    private Map<String, Object> snapshot(Order order) {

        Map<String, Object> result = new LinkedHashMap<>();

        result.put("id", order.getId());
        result.put("productId", order.getProductId());
        result.put("quantity", order.getQuantity());
        result.put("type", order.getType());
        result.put("status", order.getStatus());
        result.put("total", order.getTotal());

        return result;
    }
}