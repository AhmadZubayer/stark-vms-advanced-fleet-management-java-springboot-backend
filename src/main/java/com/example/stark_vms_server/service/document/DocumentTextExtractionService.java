package com.example.stark_vms_server.service.document;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.Semaphore;
import javax.imageio.ImageIO;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class DocumentTextExtractionService {

    private static final Logger log =
            LoggerFactory.getLogger(DocumentTextExtractionService.class);

    private static final int MAX_DOCUMENT_TEXT_CHARACTERS = 200_000;

    private final Semaphore scanSlots = new Semaphore(2);
    private final DocumentFileValidator validator;
    private final PdfPageService pdfPages;
    private final TesseractOcrService ocr;
    private final DocumentRequestLimiter limiter;

    public DocumentTextExtractionService(
            DocumentFileValidator validator,
            PdfPageService pdfPages,
            TesseractOcrService ocr, DocumentRequestLimiter limiter
    ) {
        this.validator = validator;
        this.pdfPages = pdfPages;
        this.ocr = ocr;
        this.limiter = limiter;
    }

    public String extractText(MultipartFile file) {
        limiter.acquire();
        if (!scanSlots.tryAcquire()) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "The OCR service is busy. Try again shortly.");
        }
        try {
            return extract(file, System.nanoTime() + Duration.ofSeconds(20).toNanos());
        } finally {
            scanSlots.release();
        }
    }

    private String extract(MultipartFile file, long deadline) {
        DocumentFileValidator.DocumentFormat format =
                validator.validate(file);

        Path directory = null;
        Path inputFile = null;
        Path pageImage = null;

        try {
            directory = Files.createTempDirectory("vehicle-document-");

            String extension = switch (format) {
                case PDF -> ".pdf";
                case JPEG -> ".jpg";
                case PNG -> ".png";
            };

            inputFile = directory.resolve("input" + extension);
            pageImage = directory.resolve("page.png");

            file.transferTo(inputFile);

            if (format == DocumentFileValidator.DocumentFormat.PDF) {
                return extractPdf(inputFile, pageImage, deadline);
            }

            return ocr.extractText(inputFile, remainingTime(deadline));
        } catch (IOException exception) {
            log.error(
                    "Document processing or temporary-file operation failed",
                    exception
            );

            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "The document could not be processed.",
                    exception
            );
        } finally {
            deleteTemporaryFile(pageImage);
            deleteTemporaryFile(inputFile);
            deleteTemporaryFile(directory);
        }
    }

    private String extractPdf(Path inputFile, Path pageImage, long deadline)
            throws IOException {

        StringBuilder result = new StringBuilder();

        try (PDDocument document = Loader.loadPDF(inputFile.toFile())) {
            for (int pageNumber = 1;
                 pageNumber <= document.getNumberOfPages();
                 pageNumber++) {

                remainingTime(deadline);
                String text = pdfPages.extractText(
                        document, pageNumber
                );

                if (text.isBlank()) {
                    text = recognizePage(
                            document, pageNumber, pageImage, deadline
                    );
                }

                remainingTime(deadline);
                appendPageText(result, text);
            }
        }

        return result.toString().strip();
    }

    private String recognizePage(
            PDDocument document,
            int pageNumber,
            Path pageImage, long deadline
    ) throws IOException {

        BufferedImage image =
                pdfPages.renderForOcr(document, pageNumber);

        try {
            boolean written = ImageIO.write(
                    image, "png", pageImage.toFile()
            );

            if (!written) {
                throw new IOException(
                        "A PNG image writer is unavailable."
                );
            }

            return ocr.extractText(pageImage, remainingTime(deadline));
        } finally {
            image.flush();
            deleteTemporaryFile(pageImage);
        }
    }

    private static Duration remainingTime(long deadline) {
        long remaining = deadline - System.nanoTime();
        if (remaining <= 0) {
            throw new ResponseStatusException(HttpStatus.GATEWAY_TIMEOUT,
                    "Document processing exceeded its time limit.");
        }
        return Duration.ofNanos(remaining);
    }

    private void appendPageText(StringBuilder result, String text) {
        if (text.isBlank()) {
            return;
        }

        int separatorLength = result.isEmpty() ? 0 : 2;
        int available = MAX_DOCUMENT_TEXT_CHARACTERS
                - result.length() - separatorLength;

        if (text.length() > available) {
            throw new ResponseStatusException(
                    HttpStatus.UNPROCESSABLE_CONTENT,
                    "The document contains too much extracted text."
            );
        }

        if (!result.isEmpty()) {
            result.append("\n\n");
        }

        result.append(text);
    }

    private void deleteTemporaryFile(Path path) {
        if (path == null) {
            return;
        }

        try {
            Files.deleteIfExists(path);
        } catch (IOException exception) {
            log.warn(
                    "Could not remove a document temporary file",
                    exception
            );
        }
    }
}