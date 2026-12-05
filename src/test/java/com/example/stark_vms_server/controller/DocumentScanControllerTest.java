package com.example.stark_vms_server.controller;

import com.example.stark_vms_server.controller.document.DocumentScanController;

import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.stark_vms_server.dto.document.DocumentScanResponse;
import com.example.stark_vms_server.repository.vehicle.VehicleRepository;
import com.example.stark_vms_server.exception.GlobalExceptionHandler;
import com.example.stark_vms_server.service.document.DocumentFieldExtractor;
import com.example.stark_vms_server.service.document.DocumentTextExtractionService;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

class DocumentScanControllerTest {

    private DocumentTextExtractionService textExtraction;
    private DocumentFieldExtractor fieldExtractor;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        textExtraction = mock(DocumentTextExtractionService.class);
        fieldExtractor = mock(DocumentFieldExtractor.class);

        DocumentScanController controller =
                new DocumentScanController(textExtraction, fieldExtractor, mock(VehicleRepository.class));

        mvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void rejectsUnknownVehicleBeforeStartingOcr() throws Exception {
        mvc.perform(multipart("/api/vehicles/42/documents/scan").file(uploadedFile())
                        .param("type", "TAX_TOKEN"))
                .andExpect(status().isNotFound());
        verifyNoInteractions(textExtraction, fieldExtractor);
    }

    @Test
    void returnsExtractedFieldsWithoutCaching() throws Exception {
        MockMultipartFile file = uploadedFile();
        DocumentScanResponse fields = new DocumentScanResponse(
                "FITNESS-12345",
                "DHAKA METRO-GA 12-3456",
                LocalDate.of(2026, 12, 4),
                LocalDate.of(2027, 12, 4)
        );

        when(textExtraction.extractText(file))
                .thenReturn("extracted document text");
        when(fieldExtractor.extract("extracted document text"))
                .thenReturn(fields);

        mvc.perform(multipart("/api/documents/scan").file(file))
                .andExpect(status().isOk())
                .andExpect(header().string(
                        HttpHeaders.CACHE_CONTROL, "no-store"
                ))
                .andExpect(jsonPath("$.statusCode").value(200))
                .andExpect(jsonPath("$.data.documentNumber")
                        .value("FITNESS-12345"))
                .andExpect(jsonPath("$.data.vehicleRegistrationNumber")
                        .value("DHAKA METRO-GA 12-3456"))
                .andExpect(jsonPath("$.data.issueDate")
                        .value("2026-12-04"))
                .andExpect(jsonPath("$.data.expiryDate")
                        .value("2027-12-04"));

        verify(textExtraction).extractText(file);
        verify(fieldExtractor).extract("extracted document text");
    }

    @Test
    void returnsEmptyFieldsWhenNothingIsRecognized() throws Exception {
        MockMultipartFile file = uploadedFile();
        when(textExtraction.extractText(file)).thenReturn("");
        when(fieldExtractor.extract("")).thenReturn(
                new DocumentScanResponse(null, null, null, null)
        );

        mvc.perform(multipart("/api/documents/scan").file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.documentNumber")
                        .value(nullValue()))
                .andExpect(jsonPath("$.data.vehicleRegistrationNumber")
                        .value(nullValue()))
                .andExpect(jsonPath("$.data.issueDate")
                        .value(nullValue()))
                .andExpect(jsonPath("$.data.expiryDate")
                        .value(nullValue()));
    }

    @Test
    void rejectsRequestsWithoutAFilePart() throws Exception {
        mvc.perform(multipart("/api/documents/scan"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(textExtraction, fieldExtractor);
    }

    @Test
    void preservesValidationErrors() throws Exception {
        MockMultipartFile file = uploadedFile();
        when(textExtraction.extractText(file)).thenThrow(
                new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Document content does not match its file extension."
                )
        );

        mvc.perform(multipart("/api/documents/scan").file(file))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.statusCode").value(400));

        verifyNoInteractions(fieldExtractor);
    }

    @Test
    void rejectsJsonUploads() throws Exception {
        mvc.perform(post("/api/documents/scan")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnsupportedMediaType());

        verifyNoInteractions(textExtraction, fieldExtractor);
    }

    @Test
    void rejectsGetRequests() throws Exception {
        mvc.perform(get("/api/documents/scan"))
                .andExpect(status().isMethodNotAllowed());

        verifyNoInteractions(textExtraction, fieldExtractor);
    }

    private MockMultipartFile uploadedFile() {
        return new MockMultipartFile(
                "file", "document.pdf",
                MediaType.APPLICATION_PDF_VALUE,
                new byte[]{1, 2, 3}
        );
    }
}
