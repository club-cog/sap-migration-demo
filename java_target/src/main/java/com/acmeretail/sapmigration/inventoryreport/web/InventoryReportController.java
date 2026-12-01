package com.acmeretail.sapmigration.inventoryreport.web;

import com.acmeretail.sapmigration.inventoryreport.model.InventoryFilters;
import com.acmeretail.sapmigration.inventoryreport.model.InventoryReportResponse;
import com.acmeretail.sapmigration.inventoryreport.service.InventoryReportService;
import com.acmeretail.sapmigration.repository.DemoDataRepository;
import jakarta.validation.constraints.Min;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * {@code GET /api/inventory-report} — replaces the Z_INVENTORY_REPORT selection screen and ALV grid.
 */
@RestController
@RequestMapping("/api")
public class InventoryReportController {

    private final DemoDataRepository repository;
    private final InventoryReportService service;

    public InventoryReportController(DemoDataRepository repository, InventoryReportService service) {
        this.repository = repository;
        this.service = service;
    }

    @GetMapping("/inventory-report")
    public InventoryReportResponse getInventoryReport(
            @RequestParam(name = "plants", required = false) List<String> plants,
            @RequestParam(name = "storage_locations", required = false) List<String> storageLocations,
            @RequestParam(name = "material_groups", required = false) List<String> materialGroups,
            @RequestParam(name = "material_types", required = false) List<String> materialTypes,
            @RequestParam(name = "stale_days", defaultValue = "90") @Min(1) int staleDays,
            @RequestParam(name = "show_critical", defaultValue = "true") boolean showCritical,
            @RequestParam(name = "show_warning", defaultValue = "true") boolean showWarning,
            @RequestParam(name = "show_healthy", defaultValue = "false") boolean showHealthy) {
        InventoryFilters filters = new InventoryFilters(
                plants, storageLocations, materialGroups, materialTypes,
                staleDays, showCritical, showWarning, showHealthy);

        // ABAP: PERFORM fetch_inventory_data.
        List<Map<String, Object>> rows =
                service.selectRows(repository.findAllInventoryRows(), filters);
        return service.generateInventoryReport(rows, filters);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ErrorResponse> handleValidation(HandlerMethodValidationException ex) {
        List<String> details = ex.getParameterValidationResults().stream()
                .flatMap(result -> result.getResolvableErrors().stream()
                        .map(error -> parameterName(result) + ": " + error.getDefaultMessage()))
                .toList();
        return badRequest(details);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        return badRequest(List.of(ex.getName() + ": invalid value '" + ex.getValue() + "'"));
    }

    private static String parameterName(ParameterValidationResult result) {
        RequestParam requestParam = result.getMethodParameter().getParameterAnnotation(RequestParam.class);
        return requestParam != null ? requestParam.name() : result.getMethodParameter().getParameterName();
    }

    private static ResponseEntity<ErrorResponse> badRequest(List<String> details) {
        return ResponseEntity.badRequest()
                .body(new ErrorResponse(
                        ErrorResponse.VALIDATION_ERROR, "Invalid filter parameters", details));
    }
}
