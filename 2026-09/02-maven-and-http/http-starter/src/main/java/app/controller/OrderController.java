package app.controller;

import app.dto.OrderRequest;
import app.dto.OrderResponse;
import app.dto.OrderDetailsResponse;

import app.model.OrderType;
import app.model.OrderStatus;

import app.service.ShopService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.MediaType;

import java.util.List;

@RestController
@RequestMapping(
        value = "/orders",
        produces = MediaType.APPLICATION_JSON_VALUE
)
public class OrderController {

    private final ShopService service;

    public OrderController(ShopService service) {
        this.service = service;
    }


    @GetMapping
    public List<OrderDetailsResponse> orders(
            @RequestParam(required = false) OrderType type,
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(required = false) @Positive Integer productId
    ) {
        return service
                .ordersWithProducts(type, status, productId)
                .stream()
                .map(OrderDetailsResponse::from)
                .toList();
    }


    @GetMapping("/{id}")
    public OrderDetailsResponse order(
            @PathVariable @Positive int id
    ) {
        return OrderDetailsResponse.from(
                service.orderDetails(id)
        );
    }


    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse create(
            @Valid @RequestBody OrderRequest request
    ) {

        return OrderResponse.from(
                service.createOrder(
                        request.productId(),
                        request.quantity(),
                        request.type()
                )
        );
    }


    @PutMapping("/{id}")
    public OrderResponse update(
            @PathVariable @Positive int id,
            @Valid @RequestBody OrderRequest request
    ) {

        return OrderResponse.from(
                service.updateOrder(
                        id,
                        request.productId(),
                        request.quantity(),
                        request.type()
                )
        );
    }


    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @PathVariable @Positive int id
    ) {

        service.deleteOrder(id);
    }


    @PostMapping("/{id}/checkout")
    public OrderResponse checkout(
            @PathVariable @Positive int id
    ) {

        return OrderResponse.from(
                service.checkout(id)
        );
    }
}