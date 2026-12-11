package app.controller;

import app.dto.OrderRequest;
import app.dto.OrderResponse;

import app.model.OrderType;
import app.model.OrderStatus;

import app.service.ShopService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/orders")
public class OrderController {

    private final ShopService service;

    public OrderController(ShopService service) {
        this.service = service;
    }


    @GetMapping
    public List<OrderResponse> getAll(
            @RequestParam(required = false)
            OrderType type,

            @RequestParam(required = false)
            OrderStatus status,

            @RequestParam(required = false)
            @Positive Integer productId
    ) {

        synchronized (service) {

            return service.orders(type, status, productId)
                    .stream()
                    .map(OrderResponse::from)
                    .toList();
        }
    }


    @GetMapping("/{id}")
    public OrderResponse getById(
            @PathVariable @Positive int id
    ) {

        synchronized (service) {

            return OrderResponse.from(
                    service.order(id)
            );
        }
    }


    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse create(
            @Valid @RequestBody OrderRequest request
    ) {

        synchronized (service) {

            return OrderResponse.from(
                    service.createOrder(
                            request.productId(),
                            request.quantity(),
                            request.type()
                    )
            );
        }
    }


    @PutMapping("/{id}")
    public OrderResponse update(
            @PathVariable @Positive int id,
            @Valid @RequestBody OrderRequest request
    ) {

        synchronized (service) {

            return OrderResponse.from(
                    service.updateOrder(
                            id,
                            request.productId(),
                            request.quantity(),
                            request.type()
                    )
            );
        }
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

        synchronized (service) {

            return OrderResponse.from(
                    service.checkout(id)
            );
        }
    }
}