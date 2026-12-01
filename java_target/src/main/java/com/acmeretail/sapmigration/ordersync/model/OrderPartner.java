package com.acmeretail.sapmigration.ordersync.model;

import jakarta.validation.constraints.NotNull;

/**
 * Partner in the order — maps to BAPIPARNR / E1EDKA1 segment.
 *
 * @param role   partner function (PARVW)
 * @param number partner number (PARTN)
 */
public record OrderPartner(@NotNull PartnerRole role, @NotNull String number) {
}
