package com.acmeretail.sapmigration.ordersync.service;

/**
 * Raised when a raw IDoc segment carries a value that cannot be converted (e.g. a malformed
 * DATUM or MENGE).
 */
public class IdocParseException extends IllegalArgumentException {

    public IdocParseException(String message, Throwable cause) {
        super(message, cause);
    }
}
