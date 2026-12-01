package com.acmeretail.sapmigration.ordersync.web;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import java.util.List;

/**
 * {@code ErrorResponse} schema from api/openapi.yaml.
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record OrderSyncErrorResponse(int returnCode, String returnMessage, List<String> details) {

    static final int VALIDATION_ERROR = 4;
}
