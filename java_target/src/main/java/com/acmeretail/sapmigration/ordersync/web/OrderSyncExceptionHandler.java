package com.acmeretail.sapmigration.ordersync.web;

import com.acmeretail.sapmigration.ordersync.service.IdocParseException;
import java.util.List;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;

/**
 * Maps malformed order-sync / IDoc payloads to 400 {@link OrderSyncErrorResponse}.
 */
@RestControllerAdvice(assignableTypes = {OrderSyncController.class, IdocParseController.class})
public class OrderSyncExceptionHandler {

    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public OrderSyncErrorResponse handleUnreadable(HttpMessageNotReadableException ex) {
        return new OrderSyncErrorResponse(OrderSyncErrorResponse.VALIDATION_ERROR,
                "Malformed request payload",
                List.of(String.valueOf(ex.getMostSpecificCause().getMessage())));
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public OrderSyncErrorResponse handleValidation(HandlerMethodValidationException ex) {
        List<String> details = ex.getParameterValidationResults().stream()
                .flatMap(result -> result.getResolvableErrors().stream()
                        .map(error -> describe(result.getContainerIndex(), error)))
                .toList();
        return new OrderSyncErrorResponse(OrderSyncErrorResponse.VALIDATION_ERROR,
                "Request validation failed", details);
    }

    @ExceptionHandler(IdocParseException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public OrderSyncErrorResponse handleIdocParse(IdocParseException ex) {
        return new OrderSyncErrorResponse(OrderSyncErrorResponse.VALIDATION_ERROR,
                "Malformed IDoc segment payload", List.of(ex.getMessage()));
    }

    private static String describe(Integer index, MessageSourceResolvable error) {
        String field = error instanceof FieldError fieldError
                ? fieldError.getField() : null;
        String prefix = index == null ? "" : "[" + index + "]";
        if (field != null) {
            prefix = prefix + "." + field;
        }
        return (prefix.isEmpty() ? "" : prefix + ": ") + error.getDefaultMessage();
    }
}
