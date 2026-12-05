package com.example.stark_vms_server.service;

import com.example.stark_vms_server.service.document.DocumentFileValidator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import javax.imageio.ImageIO;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

class DocumentFileValidatorTest {

    private final DocumentFileValidator validator = new DocumentFileValidator();

    @Test
    void checksImageContentIndependentlyOfTheDeclaredMediaType() throws Exception {
        var bytes = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(8, 8, BufferedImage.TYPE_BYTE_GRAY), "png", bytes);

        assertThat(validator.validate(upload("photo.PNG", bytes.toByteArray())))
                .isEqualTo(DocumentFileValidator.DocumentFormat.PNG);
        assertRejected(upload("photo.jpg", bytes.toByteArray()), HttpStatus.BAD_REQUEST);
        assertRejected(upload("png", bytes.toByteArray()), HttpStatus.UNSUPPORTED_MEDIA_TYPE);
    }

    @Test
    void checksPdfPageLimit() throws Exception {
        try (var pdf = new PDDocument()) {
            for (int page = 0; page < 10; page++) {
                pdf.addPage(new PDPage());
            }
            assertThat(validator.validate(pdfUpload(pdf)))
                    .isEqualTo(DocumentFileValidator.DocumentFormat.PDF);
            pdf.addPage(new PDPage());
            assertRejected(pdfUpload(pdf), HttpStatus.BAD_REQUEST);
        }
    }

    @Test
    void rejectsEmptyAndOversizedFiles() {
        assertRejected(upload("photo.png", new byte[0]), HttpStatus.BAD_REQUEST);
        assertRejected(upload("photo.png", new byte[3 * 1024 * 1024 + 1]), HttpStatus.CONTENT_TOO_LARGE);
    }

    private static MockMultipartFile pdfUpload(PDDocument pdf) throws Exception {
        var bytes = new ByteArrayOutputStream();
        pdf.save(bytes);
        return upload("document.pdf", bytes.toByteArray());
    }

    private static MockMultipartFile upload(String filename, byte[] bytes) {
        return new MockMultipartFile("file", filename, "application/octet-stream", bytes);
    }

    private void assertRejected(MockMultipartFile file, HttpStatus status) {
        assertThatThrownBy(() -> validator.validate(file))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(status));
    }
}
