package com.example.stark_vms_server.service;

import com.example.stark_vms_server.service.document.DocumentDateParser;
import com.example.stark_vms_server.service.document.DocumentFieldExtractor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.example.stark_vms_server.dto.document.DocumentScanResponse;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class DocumentFieldExtractorTest {

    private final DocumentFieldExtractor extractor =
            new DocumentFieldExtractor(new DocumentDateParser());

    @Test
    void extractsEnglishLabeledFields() {
        String text = """
                Certificate No: FITNESS-12345
                Registration Number: DHAKA METRO-GA 12-3456
                Issue Date: 04/12/2026
                Expiry Date: 04/12/2027
                """;

        DocumentScanResponse result = extractor.extract(text);

        assertEquals("FITNESS-12345", result.documentNumber());
        assertEquals(
                "DHAKA METRO-GA 12-3456",
                result.vehicleRegistrationNumber()
        );
        assertEquals(LocalDate.of(2026, 12, 4), result.issueDate());
        assertEquals(LocalDate.of(2027, 12, 4), result.expiryDate());
    }

    @Test
    void recognizesBengaliLabelsAndDigits() {
        String text =
                "Document Number: DOC-\u09e7\u09e8\u09e9\n"
                + "\u0987\u09b8\u09cd\u09af\u09c1\u09b0"
                + " \u09a4\u09be\u09b0\u09bf\u0996: "
                + "\u09e6\u09ea/\u09e7\u09e8/"
                + "\u09e8\u09e6\u09e8\u09ec";

        DocumentScanResponse result = extractor.extract(text);

        assertEquals("DOC-123", result.documentNumber());
        assertEquals(LocalDate.of(2026, 12, 4), result.issueDate());
    }

    @Test
    void leavesConflictingDocumentNumbersEmpty() {
        String text = """
                Certificate No: FITNESS-12345
                Certificate No: FITNESS-98765
                Issue Date: 04/12/2026
                """;

        DocumentScanResponse result = extractor.extract(text);

        assertNull(result.documentNumber());
        assertEquals(LocalDate.of(2026, 12, 4), result.issueDate());
    }

    @Test
    void leavesConflictingExpiryDatesEmpty() {
        String text = """
                Expiry Date: 04/12/2027
                Valid Until: 05/12/2027
                """;

        DocumentScanResponse result = extractor.extract(text);

        assertNull(result.expiryDate());
    }

    @Test
    void acceptsRepeatedEquivalentValues() {
        String text = """
                Certificate No: FITNESS-12345
                Certificate No: FITNESS-12345
                Issue Date: 04/12/2026
                Date of Issue: 2026-12-04
                """;

        DocumentScanResponse result = extractor.extract(text);

        assertEquals("FITNESS-12345", result.documentNumber());
        assertEquals(LocalDate.of(2026, 12, 4), result.issueDate());
    }

    @Test
    void leavesInvalidOrUnsupportedDatesEmpty() {
        String text = """
                Issue Date: 31/02/2026
                Expiry Date: 04/12/27
                """;

        DocumentScanResponse result = extractor.extract(text);

        assertNull(result.issueDate());
        assertNull(result.expiryDate());
    }

    @Test
    void doesNotGuessFieldsFromUnlabeledText() {
        String text = """
                FITNESS-12345
                DHAKA METRO-GA 12-3456
                04/12/2026
                """;

        DocumentScanResponse result = extractor.extract(text);

        assertEquals(
                new DocumentScanResponse(null, null, null, null),
                result
        );
    }

    @Test
    void handlesMissingText() {
        DocumentScanResponse empty =
                new DocumentScanResponse(null, null, null, null);

        assertEquals(empty, extractor.extract(null));
        assertEquals(empty, extractor.extract("   "));
    }
}
