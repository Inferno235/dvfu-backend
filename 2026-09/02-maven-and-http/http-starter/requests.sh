#!/usr/bin/env bash

set -eu

BASE="http://localhost:8080"

RESPONSE=$(mktemp)
trap 'rm -f "$RESPONSE"' EXIT

req() {
    local expected=$1
    local method=$2
    local path=$3

    shift 3

    local actual

    actual=$(curl --max-time 15 -sS \
        -o "$RESPONSE" \
        -w '%{http_code}' \
        -X "$method" \
        "$BASE$path" \
        -H 'Content-Type: application/json' \
        "$@")

    echo "$method $path -> $actual"

    cat "$RESPONSE"
    echo

    if [ "$actual" != "$expected" ]; then
        echo "Expected $expected, received $actual"
        exit 1
    fi
}


# Проверка работы сервера

req 200 GET /ping


# Создание товаров

req 201 POST /products \
    -d '{"name":"Phone","price":100,"stock":20}'

req 201 POST /products \
    -d '{"name":"Cable","price":5,"stock":0}'


# Получение товаров

req 200 GET /products

req 200 GET /products/1


# Фильтрация товаров

req 200 GET '/products?name=phone'

req 200 GET '/products?inStock=true'

req 200 GET '/products?inStock=false'

req 200 GET '/products?name=phone&inStock=true'


# Изменение товара

req 200 PUT /products/1 \
    -d '{"name":"Phone","price":200,"stock":20}'


# Удаление товара

req 204 DELETE /products/2


# Несуществующий товар

req 404 GET /products/2

req 404 DELETE /products/999


# Отрицательная цена

req 400 POST /products \
    -d '{"name":"Bad","price":-1,"stock":10}'


# Нулевая цена

req 400 POST /products \
    -d '{"name":"Bad","price":0,"stock":10}'


# Отрицательное количество товара

req 400 POST /products \
    -d '{"name":"Bad","price":100,"stock":-1}'


# Пустое название

req 400 POST /products \
    -d '{"name":"","price":100,"stock":10}'


# Отсутствующее обязательное поле

req 400 POST /products \
    -d '{"name":"Bad","price":100}'


# Некорректный JSON

req 400 POST /products \
    -d '{'


# Некорректный фильтр

req 400 GET '/products?inStock=maybe'


# Некорректный идентификатор

req 400 GET /products/-1

req 400 GET /products/abc


# Неподдерживаемый HTTP-метод

req 405 PATCH /products/1


# Создание розничного заказа

req 201 POST /orders \
    -d '{"productId":1,"quantity":2,"type":"RETAIL"}'


# Создание оптового заказа

req 201 POST /orders \
    -d '{"productId":1,"quantity":10,"type":"WHOLESALE"}'


# Создание дополнительного заказа

req 201 POST /orders \
    -d '{"productId":1,"quantity":1,"type":"RETAIL"}'


# Получение заказов

req 200 GET /orders

req 200 GET /orders/1


# Фильтрация заказов

req 200 GET '/orders?type=WHOLESALE'

req 200 GET '/orders?status=NEW'

req 200 GET '/orders?productId=1'


# Изменение заказа

req 200 PUT /orders/1 \
    -d '{"productId":1,"quantity":3,"type":"RETAIL"}'


# Удаление заказа

req 204 DELETE /orders/3

req 404 GET /orders/3


# Запрет удаления связанного товара

req 409 DELETE /products/1


# Оформление розничного заказа

req 200 POST /orders/1/checkout


# Повторное оформление

req 409 POST /orders/1/checkout


# Изменение оформленного заказа

req 409 PUT /orders/1 \
    -d '{"productId":1,"quantity":1,"type":"RETAIL"}'


# Удаление оформленного заказа

req 409 DELETE /orders/1


# Оформление оптового заказа

req 200 POST /orders/2/checkout


# Проверка остатка товара

req 200 GET /products/1


# Некорректное количество для опта

req 400 POST /orders \
    -d '{"productId":1,"quantity":9,"type":"WHOLESALE"}'


# Некорректное количество для розницы

req 400 POST /orders \
    -d '{"productId":1,"quantity":10,"type":"RETAIL"}'


# Отрицательное количество

req 400 POST /orders \
    -d '{"productId":1,"quantity":-1,"type":"RETAIL"}'


# Несуществующий тип заказа

req 400 POST /orders \
    -d '{"productId":1,"quantity":1,"type":"UNKNOWN"}'


# Отсутствующий тип заказа

req 400 POST /orders \
    -d '{"productId":1,"quantity":1}'


# Заказ несуществующего товара

req 404 POST /orders \
    -d '{"productId":999,"quantity":1,"type":"RETAIL"}'


# Оформление несуществующего заказа

req 404 POST /orders/999/checkout


# Недостаточное количество товара

req 201 POST /orders \
    -d '{"productId":1,"quantity":10,"type":"WHOLESALE"}'

id=$(sed -n 's/.*"id":\([0-9]*\).*/\1/p' "$RESPONSE")

test -n "$id"

req 409 POST "/orders/$id/checkout"


# Получение оформленных заказов

req 200 GET '/orders?status=COMPLETED'


# Некорректный фильтр заказов

req 400 GET '/orders?type=UNKNOWN'


# Несуществующий маршрут

req 404 GET /unknown

# Проверка ограничения размера тела запроса

LARGE_FILE=$(mktemp)

trap 'rm -f "$RESPONSE" "$LARGE_FILE"' EXIT

large_body=$(printf '%070000d' 0)

# Большое тело запроса для товара

printf '{"name":"%s","price":100,"stock":1}' \
    "$large_body" > "$LARGE_FILE"

req 413 POST /products \
    --data-binary "@$LARGE_FILE"

# Проверка передачи тела запроса частями

req 413 POST /products \
    -H 'Transfer-Encoding: chunked' \
    --data-binary "@$LARGE_FILE"

# Большое тело запроса для заказа

printf '{"productId":1,"quantity":1,"type":"%s"}' \
    "$large_body" > "$LARGE_FILE"

req 413 POST /orders \
    --data-binary "@$LARGE_FILE"

# Проверка работоспособности сервера

req 200 GET /ping

# Проверка работоспособности сервера после ошибки

req 200 GET /ping

# Неизвестные параметры URL

req 400 GET '/products?unknown=123'

req 400 GET '/orders?unknown=123'


# Повторяющиеся параметры URL

req 400 GET '/products?name=Phone&name=Cable'

req 400 GET '/products?inStock=true&inStock=false'

req 400 GET '/orders?type=RETAIL&type=WHOLESALE'

req 400 GET '/orders?productId=1&productId=2'


# Параметры на маршрутах без фильтрации

req 400 GET '/products/1?name=Phone'

req 400 POST '/orders/1/checkout?unknown=123'


# Неизвестные поля JSON

req 400 POST /products \
    -d '{"name":"Phone","price":100,"stock":20,"unknown":123}'

req 400 POST /orders \
    -d '{"productId":1,"quantity":1,"type":"RETAIL","unknown":123}'


# Повторяющиеся поля JSON

req 400 POST /products \
    -d '{"name":"Phone","price":100,"price":200,"stock":20}'

req 400 POST /orders \
    -d '{"productId":1,"quantity":1,"quantity":2,"type":"RETAIL"}'


# Дробное количество товара

req 400 POST /products \
    -d '{"name":"Phone","price":100,"stock":2.5}'


# Число вместо типа заказа

req 400 POST /orders \
    -d '{"productId":1,"quantity":1,"type":0}'


# Лишние данные после JSON

req 400 POST /products \
    -d '{"name":"Phone","price":100,"stock":20} {}'


# Проверка работы сервера после ошибок

req 200 GET /ping

# Проверка дробных значений

req 400 POST /orders \
    -d '{"productId":1.9,"quantity":9.9,"type":"RETAIL"}'

req 400 POST /orders \
    -d '{"productId":1.9,"quantity":1,"type":"RETAIL"}'

req 400 POST /orders \
    -d '{"productId":1,"quantity":9.9,"type":"RETAIL"}'


# Создание нового заказа для проверки Accept

req 201 POST /orders \
    -d '{"productId":1,"quantity":1,"type":"RETAIL"}'

id=$(sed -n 's/.*"id":\([0-9]*\).*/\1/p' "$RESPONSE")

test -n "$id"


# Запоминаем состояние заказа

req 200 GET "/orders/$id"

order_before=$(cat "$RESPONSE")


# Запоминаем состояние товара

req 200 GET /products/1

product_before=$(cat "$RESPONSE")


# Попытка оформления с неподдерживаемым Accept

req 406 POST "/orders/$id/checkout" \
    -H 'Accept: application/xml'


# Проверяем, что заказ не изменился

req 200 GET "/orders/$id"

test "$order_before" = "$(cat "$RESPONSE")"


# Проверяем, что товар не списался

req 200 GET /products/1

test "$product_before" = "$(cat "$RESPONSE")"


# Оформление с корректным Accept

req 200 POST "/orders/$id/checkout" \
    -H 'Accept: application/json'

echo "All tests passed!"