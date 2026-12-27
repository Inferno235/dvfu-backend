#!/usr/bin/env bash

set -euo pipefail

BASE_URL="${BASE_URL:-http://localhost:8080}"

TEMP_DIR=$(mktemp -d .requests.XXXXXX)

trap 'rm -rf "$TEMP_DIR"' EXIT

RESPONSE_FILE="$TEMP_DIR/response.json"

SUFFIX="$(date +%s)-$$"

PHONE="Phone-$SUFFIX"
CABLE="Cable-$SUFFIX"

BODY=""
PASSED=0

request() {
    local method="$1"
    local path="$2"
    local expected="$3"
    local data="${4:-}"
    local accept="${5:-application/json}"

    local args=(
        -sS
        --max-time 15
        -X "$method"
        -H "Content-Type: application/json"
        -H "Accept: $accept"
        -o "$RESPONSE_FILE"
        -w "%{http_code}"
    )

    if [[ -n "$data" ]]; then
        args+=(--data-binary "$data")
    fi

    local actual

    actual=$(curl "${args[@]}" "$BASE_URL$path")

    BODY=$(cat "$RESPONSE_FILE")

    echo "$method $path -> $actual"
    echo "$BODY"

    if [[ "$actual" != "$expected" ]]; then
        echo "FAILED: expected $expected, got $actual"
        exit 1
    fi

    PASSED=$((PASSED + 1))
}

get_id() {
    local id

    id=$(printf '%s' "$BODY" |
        sed -nE 's/^[[:space:]]*\{[[:space:]]*"id"[[:space:]]*:[[:space:]]*([0-9]+).*/\1/p')

    if [[ ! "$id" =~ ^[0-9]+$ ]]; then
        echo "Cannot extract resource ID" >&2
        exit 1
    fi

    echo "$id"
}

assert_contains() {
    if [[ "$BODY" != *"$1"* ]]; then
        echo "FAILED: response does not contain $1"
        exit 1
    fi
}

echo "=== PING ==="

request GET /ping 200

assert_contains '"message":"pong"'

echo "=== PRODUCTS ==="

request POST /products 201 \
    "{\"name\":\"$PHONE\",\"price\":100,\"stock\":20}"

PRODUCT_ID=$(get_id)

request POST /products 201 \
    "{\"name\":\"$CABLE\",\"price\":5,\"stock\":0}"

CABLE_ID=$(get_id)

request GET /products 200

request GET "/products/$PRODUCT_ID" 200

assert_contains "$PHONE"

request GET "/products?name=$PHONE" 200

assert_contains "$PHONE"

request GET "/products?inStock=true" 200

request GET "/products?inStock=false" 200

request GET "/products?name=$PHONE&inStock=true" 200

assert_contains "$PHONE"

request PUT "/products/$PRODUCT_ID" 200 \
    "{\"name\":\"$PHONE\",\"price\":200,\"stock\":20}"

request DELETE "/products/$CABLE_ID" 204

request GET "/products/$CABLE_ID" 404

request DELETE "/products/$CABLE_ID" 404

echo "=== INVALID PRODUCTS ==="

request POST /products 400 \
    '{"name":"Invalid","price":0,"stock":10}'

request POST /products 400 \
    '{"name":"Invalid","price":-10,"stock":10}'

request POST /products 400 \
    '{"name":"Invalid","price":100,"stock":-1}'

request POST /products 400 \
    '{"name":"","price":100,"stock":10}'

request POST /products 400 \
    '{"name":"Invalid","price":100}'

request POST /products 400 \
    '{"name":"Invalid","price":1.123,"stock":10}'

request POST /products 400 \
    '{"name":"Invalid","price":100,"stock":1.5}'

request POST /products 400 \
    '{"name":"Invalid","price":100,"stock":10,"unknown":123}'

request POST /products 400 \
    '{"name":'

request GET "/products?inStock=maybe" 400

request GET /products/-1 400

request GET /products/abc 400

request PATCH "/products/$PRODUCT_ID" 405

request POST /products 400 \
    '{"name":123,"price":1,"stock":2}'

request POST /products 400 \
    '{"name":12.5,"price":1,"stock":2}'

request POST /products 400 \
    '{"name":true,"price":1,"stock":2}'

request POST /products 400 \
    '{"name":[],"price":1,"stock":2}'

request POST /products 400 \
    '{"name":{},"price":1,"stock":2}'

request PUT "/products/$PRODUCT_ID" 400 \
    '{"name":123,"price":1,"stock":2}'

request POST /products 400 \
    '{"name":"a\u0000b","price":1,"stock":2}'

request PUT "/products/$PRODUCT_ID" 400 \
    '{"name":"a\u0000b","price":1,"stock":2}'

echo "=== ORDERS ==="

request POST /orders 201 \
    "{\"productId\":$PRODUCT_ID,\"quantity\":2,\"type\":\"RETAIL\"}"

RETAIL_ID=$(get_id)

request POST /orders 201 \
    "{\"productId\":$PRODUCT_ID,\"quantity\":10,\"type\":\"WHOLESALE\"}"

WHOLESALE_ID=$(get_id)

request POST /orders 201 \
    "{\"productId\":$PRODUCT_ID,\"quantity\":1,\"type\":\"RETAIL\"}"

DELETE_ORDER_ID=$(get_id)

request GET /orders 200

request GET "/orders/$RETAIL_ID" 200

assert_contains '"product":{'
assert_contains "$PHONE"
assert_contains '"completedAt":null'

request GET "/orders?type=WHOLESALE" 200

request GET "/orders?status=NEW" 200

request GET "/orders?productId=$PRODUCT_ID" 200

assert_contains "$PHONE"

request PUT "/orders/$RETAIL_ID" 200 \
    "{\"productId\":$PRODUCT_ID,\"quantity\":3,\"type\":\"RETAIL\"}"

request DELETE "/orders/$DELETE_ORDER_ID" 204

request GET "/orders/$DELETE_ORDER_ID" 404

request DELETE "/products/$PRODUCT_ID" 409

echo "=== CHECKOUT ==="

request POST "/orders/$RETAIL_ID/checkout" 200

assert_contains '"status":"COMPLETED"'
assert_contains '"total":600.00'

request POST "/orders/$RETAIL_ID/checkout" 409

request PUT "/orders/$RETAIL_ID" 409 \
    "{\"productId\":$PRODUCT_ID,\"quantity\":1,\"type\":\"RETAIL\"}"

request DELETE "/orders/$RETAIL_ID" 409

request POST "/orders/$WHOLESALE_ID/checkout" 200

assert_contains '"status":"COMPLETED"'
assert_contains '"total":1700.00'

request GET "/products/$PRODUCT_ID" 200

assert_contains '"stock":7'

echo "=== INVALID ORDERS ==="

request POST /orders 400 \
    "{\"productId\":$PRODUCT_ID,\"quantity\":9,\"type\":\"WHOLESALE\"}"

request POST /orders 400 \
    "{\"productId\":$PRODUCT_ID,\"quantity\":10,\"type\":\"RETAIL\"}"

request POST /orders 400 \
    "{\"productId\":$PRODUCT_ID,\"quantity\":0,\"type\":\"RETAIL\"}"

request POST /orders 400 \
    "{\"productId\":$PRODUCT_ID,\"quantity\":2,\"type\":\"UNKNOWN\"}"

request POST /orders 400 \
    "{\"productId\":$PRODUCT_ID,\"quantity\":2}"

request POST /orders 400 \
    "{\"productId\":$PRODUCT_ID,\"quantity\":2,\"type\":0}"

request POST /orders 404 \
    "{\"productId\":$CABLE_ID,\"quantity\":2,\"type\":\"RETAIL\"}"

request POST "/orders/$DELETE_ORDER_ID/checkout" 404

echo "=== INSUFFICIENT STOCK ==="

request POST /orders 201 \
    "{\"productId\":$PRODUCT_ID,\"quantity\":10,\"type\":\"WHOLESALE\"}"

LARGE_ORDER_ID=$(get_id)

request POST "/orders/$LARGE_ORDER_ID/checkout" 409

request GET "/orders/$LARGE_ORDER_ID" 200

assert_contains '"status":"NEW"'
assert_contains '"total":null'
assert_contains '"completedAt":null'

request GET "/products/$PRODUCT_ID" 200

assert_contains '"stock":7'

request DELETE "/orders/$LARGE_ORDER_ID" 204

echo "=== QUERY PARAMETERS ==="

request GET "/orders?status=COMPLETED" 200

request GET "/orders?type=UNKNOWN" 400

request GET "/products?unknown=123" 400

request GET "/orders?unknown=123" 400

request GET "/products?name=Phone&name=Cable" 400

request GET "/products?inStock=true&inStock=false" 400

request GET "/orders?type=RETAIL&type=WHOLESALE" 400

request GET "/orders?productId=1&productId=2" 400

request GET "/products/$PRODUCT_ID?name=Phone" 400

request POST "/orders/$RETAIL_ID/checkout?unknown=123" 400

request GET /unknown 404

echo "=== REQUEST SIZE ==="

BIG_FILE="$TEMP_DIR/large.json"

{
    printf '{"name":"'
    head -c 70000 /dev/zero | tr '\000' 'x'
    printf '","price":100,"stock":10}'
} > "$BIG_FILE"

request POST /products 413 "@$BIG_FILE"

request POST /orders 413 "@$BIG_FILE"

request GET /ping 200

echo "=== CONTENT NEGOTIATION ==="

request POST /orders 201 \
    "{\"productId\":$PRODUCT_ID,\"quantity\":1,\"type\":\"RETAIL\"}"

ACCEPT_ORDER_ID=$(get_id)

request POST "/orders/$ACCEPT_ORDER_ID/checkout" \
    406 "" "application/xml"

request GET "/orders/$ACCEPT_ORDER_ID" 200

assert_contains '"status":"NEW"'

request GET "/products/$PRODUCT_ID" 200

assert_contains '"stock":7'

request POST "/orders/$ACCEPT_ORDER_ID/checkout" 200

assert_contains '"status":"COMPLETED"'

request GET "/products/$PRODUCT_ID" 200

assert_contains '"stock":6'

request GET "/orders/$ACCEPT_ORDER_ID" 200

assert_contains '"status":"COMPLETED"'
assert_contains '"product":{'
assert_contains "$PHONE"

request GET /ping 200

echo
echo "All tests passed!"
echo "Successful requests: $PASSED"