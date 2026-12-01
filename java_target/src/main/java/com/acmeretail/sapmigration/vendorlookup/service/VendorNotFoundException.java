package com.acmeretail.sapmigration.vendorlookup.service;

/**
 * Replaces ABAP RAISE vendor_not_found (Python: VendorNotFoundError).
 */
public class VendorNotFoundException extends RuntimeException {

    private final String vendorNumber;

    public VendorNotFoundException(String vendorNumber) {
        super("Vendor " + vendorNumber + " not found");
        this.vendorNumber = vendorNumber;
    }

    public String getVendorNumber() {
        return vendorNumber;
    }
}
