package app.controller;

import app.dto.ProductRequest;
import app.model.Product;
import app.service.ShopService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.MediaType;

import java.util.List;

@RestController
@RequestMapping(
        value = "/products",
        produces = MediaType.APPLICATION_JSON_VALUE
)
public class ProductController {

    private final ShopService service;

    public ProductController(ShopService service) {
        this.service = service;
    }


    @GetMapping
    public List<Product> getAll(
            @RequestParam(required = false) String name,
            @RequestParam(required = false) Boolean inStock
    ) {

        return service.products(name, inStock);
    }


    @GetMapping("/{id}")
    public Product getById(
            @PathVariable @Positive int id
    ) {

        return service.product(id);
    }


    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Product create(
            @Valid @RequestBody ProductRequest request
    ) {

        return service.createProduct(
                request.name(),
                request.price(),
                request.stock()
        );
    }


    @PutMapping("/{id}")
    public Product update(
            @PathVariable @Positive int id,
            @Valid @RequestBody ProductRequest request
    ) {

        return service.updateProduct(
                id,
                request.name(),
                request.price(),
                request.stock()
        );
    }


    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @PathVariable @Positive int id
    ) {

        service.deleteProduct(id);
    }
}