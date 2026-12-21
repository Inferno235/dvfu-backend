package app.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;

import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;

import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    // Ошибки предметной области
    @ExceptionHandler(ShopException.class)
    public ResponseEntity<Map<String, String>> handleShop(
            ShopException exception
    ) {

        HttpStatus status = switch (exception.kind()) {

            case INVALID -> HttpStatus.BAD_REQUEST;

            case MISSING -> HttpStatus.NOT_FOUND;

            case CONFLICT -> HttpStatus.CONFLICT;
        };

        return ResponseEntity
                .status(status)
                .body(Map.of(
                        "error",
                        exception.getMessage()
                ));
    }


    // Ошибки валидации DTO
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> handleValidation(
            MethodArgumentNotValidException exception
    ) {

        String message = exception.getBindingResult()
                .getFieldErrors()
                .stream()
                .findFirst()
                .map(error ->
                        error.getField() + ": " +
                                error.getDefaultMessage())
                .orElse("Invalid request");

        return ResponseEntity
                .badRequest()
                .body(Map.of("error", message));
    }


    // Ошибки JSON и параметров запроса
    @ExceptionHandler({
            HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class,
            HandlerMethodValidationException.class
    })
    public ResponseEntity<Map<String, String>> handleBadRequest(
            Exception exception
    ) {

        return ResponseEntity
                .badRequest()
                .body(Map.of(
                        "error",
                        "Invalid request"
                ));
    }
}