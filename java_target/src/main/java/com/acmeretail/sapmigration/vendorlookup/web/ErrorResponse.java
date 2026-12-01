package com.acmeretail.sapmigration.vendorlookup.web;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import java.util.List;

/**
 * OpenAPI ErrorResponse: return_code 1=not found, 2=auth error, 4=validation/bad request.
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record ErrorResponse(int returnCode, String returnMessage, List<String> details) {

    public ErrorResponse(int returnCode, String returnMessage) {
        this(returnCode, returnMessage, List.of());
    }
}
