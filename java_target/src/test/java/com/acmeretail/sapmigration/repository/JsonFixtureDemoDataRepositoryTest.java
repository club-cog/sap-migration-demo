package com.acmeretail.sapmigration.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class JsonFixtureDemoDataRepositoryTest {

    @Autowired
    private DemoDataRepository repository;

    @Test
    void loadsInventoryRowsFixture() {
        List<Map<String, Object>> rows = repository.findAllInventoryRows();

        assertThat(rows).hasSizeGreaterThanOrEqualTo(3);
        assertThat(rows)
                .extracting(row -> row.get("material_number"))
                .contains("MAT-001", "MAT-002", "MAT-003");
    }

    @Test
    void findsVendorByNumberAndCompanyCode() {
        Optional<Map<String, Object>> vendor = repository.findVendor("0000001000", "1000");

        assertThat(vendor).isPresent();
        assertThat(vendor.get())
                .containsEntry("name1", "Acme Supplies Inc.")
                .containsEntry("currency", "USD");

        assertThat(repository.findVendor("9999999999", "1000")).isEmpty();
        assertThat(repository.findVendor("0000001000", "9999")).isEmpty();
    }

    @Test
    void findsPurchaseOrdersForVendor() {
        List<Map<String, Object>> pos =
                repository.findPurchaseOrdersByVendor("0000001000", "1000");

        assertThat(pos).hasSize(3);
        assertThat(pos)
                .extracting(row -> row.get("po_number"))
                .contains("4500001234", "4500001100");

        assertThat(repository.findPurchaseOrdersByVendor("9999999999", "1000")).isEmpty();
    }

    @Test
    void loadsOrderSyncAndIdocFixtures() {
        List<Map<String, Object>> messages = repository.findSampleOrderMessages();
        List<Map<String, Object>> segments = repository.findSampleIdocSegments();

        assertThat(messages).hasSizeGreaterThanOrEqualTo(2);
        assertThat(messages).extracting(m -> m.get("message_id")).contains("MSG-001", "MSG-002");

        assertThat(segments).hasSize(10);
        assertThat(segments)
                .extracting(s -> s.get("segment_type"))
                .contains("E1EDK01", "E1EDK03", "E1EDKA1", "E1EDP01", "E1EDP19");
    }
}
