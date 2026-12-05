package com.example.stark_vms_server.dto;

import com.example.stark_vms_server.dto.document.VehicleDocumentWriteRequest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.stark_vms_server.entity.document.VehicleDocument;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.time.LocalDate;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;

class VehicleDocumentWriteRequestTest {

    private static final ValidatorFactory FACTORY = Validation.buildDefaultValidatorFactory();
    private static final Validator VALIDATOR = FACTORY.getValidator();

    @AfterAll
    static void closeValidator() {
        FACTORY.close();
    }

    @Test
    void requiresATypeAndExplicitUserConfirmation() {
        VehicleDocumentWriteRequest request = new VehicleDocumentWriteRequest(
                null, null, null, null, null, false
        );

        Set<String> fields = VALIDATOR.validate(request).stream()
                .map(violation -> violation.getPropertyPath().toString())
                .collect(Collectors.toSet());

        assertEquals(Set.of("type", "confirmed"), fields);
    }

    @Test
    void allowsConfirmedDocumentsWithUnidentifiedOptionalFields() {
        VehicleDocumentWriteRequest request = new VehicleDocumentWriteRequest(
                VehicleDocument.Type.TAX_TOKEN, null, null, null, null, true
        );
        assertTrue(VALIDATOR.validate(request).isEmpty());
    }

    @Test
    void rejectsReversedDates() {
        VehicleDocumentWriteRequest request = new VehicleDocumentWriteRequest(
                VehicleDocument.Type.FITNESS_CERTIFICATE, null, null,
                LocalDate.of(2027, 12, 4), LocalDate.of(2026, 12, 4), true
        );

        assertTrue(VALIDATOR.validate(request).stream().anyMatch(
                violation -> violation.getPropertyPath().toString().equals("dateRangeValid")
        ));
    }

    @Test
    void rejectsIdentifiersLongerThanTheDatabaseColumns() {
        VehicleDocumentWriteRequest request = new VehicleDocumentWriteRequest(
                VehicleDocument.Type.REGISTRATION_CERTIFICATE,
                "A".repeat(65), "B".repeat(65), null, null, true
        );

        Set<String> fields = VALIDATOR.validate(request).stream()
                .map(violation -> violation.getPropertyPath().toString())
                .collect(Collectors.toSet());

        assertEquals(Set.of("documentNumber", "vehicleRegistrationNumber"), fields);
    }

    @Test
    void allowsIssueAndExpiryOnTheSameDay() {
        LocalDate date = LocalDate.of(2026, 12, 4);
        VehicleDocumentWriteRequest request = new VehicleDocumentWriteRequest(
                VehicleDocument.Type.ROUTE_PERMIT, null, null, date, date, true
        );
        assertTrue(VALIDATOR.validate(request).isEmpty());
    }
}
