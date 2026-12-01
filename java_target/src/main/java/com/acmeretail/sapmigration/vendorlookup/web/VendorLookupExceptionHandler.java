package com.acmeretail.sapmigration.vendorlookup.web;

import com.acmeretail.sapmigration.vendorlookup.service.AuthorizationException;
import com.acmeretail.sapmigration.vendorlookup.service.VendorNotFoundException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Maps ABAP EXCEPTIONS of Z_RFC_VENDOR_LOOKUP to HTTP status codes.
 */
@RestControllerAdvice(assignableTypes = VendorLookupController.class)
public class VendorLookupExceptionHandler {

    /** ABAP RAISE vendor_not_found, EV_RETURN_CODE = 1. */
    @ExceptionHandler(VendorNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorResponse vendorNotFound(VendorNotFoundException e) {
        return new ErrorResponse(1, e.getMessage());
    }

    /** ABAP RAISE authorization_failed, EV_RETURN_CODE = 2. */
    @ExceptionHandler(AuthorizationException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public ErrorResponse authorizationFailed(AuthorizationException e) {
        return new ErrorResponse(2, e.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse invalidRequest(MethodArgumentNotValidException e) {
        List<String> details = e.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .toList();
        return new ErrorResponse(4, "Invalid vendor lookup request", details);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse unreadableRequest(HttpMessageNotReadableException e) {
        return new ErrorResponse(4, "Malformed vendor lookup request");
    }
}
