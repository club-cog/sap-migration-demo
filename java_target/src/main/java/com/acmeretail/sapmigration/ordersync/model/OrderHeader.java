package com.acmeretail.sapmigration.ordersync.model;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.List;

/**
 * Order header — maps to E1EDK01 + E1EDK03 + E1EDKA1 segments.
 *
 * <p>Combines data from multiple IDoc segments into a single structure, replacing the ABAP
 * {@code ty_order_header} type and its incremental population across FORM
 * parse_header_segment / parse_date_segment / parse_partner_segment.
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record OrderHeader(
        String documentType,
        @NotNull String salesOrg,
        @NotNull String distributionChannel,
        @NotNull String division,
        @NotNull String soldToParty,
        String shipToParty,
        String customerPoNumber,
        LocalDate customerPoDate,
        LocalDate requestedDeliveryDate,
        LocalDate pricingDate,
        String currency,
        String incoterms1,
        String incoterms2,
        List<@Valid @NotNull OrderPartner> partners,
        List<@Valid @NotNull OrderItem> items) {

    public static final String DEFAULT_DOCUMENT_TYPE = "ZOR";
    public static final String DEFAULT_CURRENCY = "USD";

    public OrderHeader {
        if (documentType == null) {
            documentType = DEFAULT_DOCUMENT_TYPE;
        }
        if (currency == null) {
            currency = DEFAULT_CURRENCY;
        }
        partners = partners == null ? List.of() : List.copyOf(partners);
        items = items == null ? List.of() : List.copyOf(items);
    }

    public OrderHeader withSoldToParty(String newSoldToParty) {
        return new OrderHeader(documentType, salesOrg, distributionChannel, division,
                newSoldToParty, shipToParty, customerPoNumber, customerPoDate,
                requestedDeliveryDate, pricingDate, currency, incoterms1, incoterms2,
                partners, items);
    }

    public OrderHeader withSalesOrg(String newSalesOrg) {
        return new OrderHeader(documentType, newSalesOrg, distributionChannel, division,
                soldToParty, shipToParty, customerPoNumber, customerPoDate,
                requestedDeliveryDate, pricingDate, currency, incoterms1, incoterms2,
                partners, items);
    }

    public OrderHeader withItems(List<OrderItem> newItems) {
        return new OrderHeader(documentType, salesOrg, distributionChannel, division,
                soldToParty, shipToParty, customerPoNumber, customerPoDate,
                requestedDeliveryDate, pricingDate, currency, incoterms1, incoterms2,
                partners, newItems);
    }
}
