package com.acmeretail.sapmigration.inventoryreport.web;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import java.util.List;

/**
 * Inventory report error body ({@code ErrorResponse} in api/openapi.yaml).
 *
 * @param returnCode    ABAP/RFC-style code (1=not found, 2=auth error, 4=validation/bad request)
 * @param returnMessage human-readable message
 * @param details       optional field or validation error details
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record ErrorResponse(int returnCode, String returnMessage, List<String> details) {

    public static final int VALIDATION_ERROR = 4;

    public ErrorResponse {
        details = details == null ? List.of() : List.copyOf(details);
    }
}
