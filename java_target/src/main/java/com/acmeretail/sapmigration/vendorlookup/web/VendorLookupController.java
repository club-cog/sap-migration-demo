package com.acmeretail.sapmigration.vendorlookup.web;

import com.acmeretail.sapmigration.repository.DemoDataRepository;
import com.acmeretail.sapmigration.vendorlookup.model.VendorLookupRequest;
import com.acmeretail.sapmigration.vendorlookup.model.VendorLookupResponse;
import com.acmeretail.sapmigration.vendorlookup.service.CompanyCodeAuthorityCheck;
import com.acmeretail.sapmigration.vendorlookup.service.VendorLookupService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST replacement for RFC Z_RFC_VENDOR_LOOKUP.
 */
@RestController
@RequestMapping("/api/vendors")
public class VendorLookupController {

    private final CompanyCodeAuthorityCheck authorityCheck;
    private final DemoDataRepository repository;
    private final VendorLookupService service;

    public VendorLookupController(
            CompanyCodeAuthorityCheck authorityCheck,
            DemoDataRepository repository,
            VendorLookupService service) {
        this.authorityCheck = authorityCheck;
        this.repository = repository;
        this.service = service;
    }

    @PostMapping("/lookup")
    public VendorLookupResponse lookup(@Valid @RequestBody VendorLookupRequest request) {
        // ABAP: AUTHORITY-CHECK runs before any SELECT
        authorityCheck.checkDisplay(request.companyCode());
        return service.lookupVendor(
                request,
                repository.findVendor(request.vendorNumber(), request.companyCode()).orElse(null),
                repository.findPurchaseOrdersByVendor(request.vendorNumber(), request.companyCode()));
    }
}
