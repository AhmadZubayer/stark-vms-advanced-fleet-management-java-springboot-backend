package com.example.stark_vms_server.service.document;

import com.example.stark_vms_server.config.document.OcrProperties;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class TesseractOcrService {

    private static final Logger log =
            LoggerFactory.getLogger(TesseractOcrService.class);

    private static final long MAX_OUTPUT_BYTES = 1_000_000;
    private static final int MAX_OUTPUT_CHARACTERS = 200_000;

    private final OcrProperties properties;

    public TesseractOcrService(OcrProperties properties) {
        this.properties = properties;
    }

    public String extractText(Path imagePath) {
        return extractText(imagePath, Duration.ofSeconds(properties.timeoutSeconds()));
    }

    public String extractText(Path imagePath, Duration remainingTime) {
        if (imagePath == null || !Files.isRegularFile(imagePath)) {
            throw new IllegalArgumentException(
                    "OCR requires an existing image file."
            );
        }

        Path directory = null;
        Path outputFile = null;
        Process process = null;

        try {
            directory = Files.createTempDirectory("vehicle-ocr-");
            Path outputBase = directory.resolve("result");
            outputFile = directory.resolve("result.txt");

            ProcessBuilder builder = new ProcessBuilder(
                    properties.executable(),
                    imagePath.toAbsolutePath().toString(),
                    outputBase.toString(),
                    "-l",
                    properties.languages()
            );

            builder.redirectErrorStream(true);
            builder.redirectOutput(ProcessBuilder.Redirect.DISCARD);

            process = builder.start();

            boolean completed = process.waitFor(
                    Math.min(TimeUnit.SECONDS.toNanos(properties.timeoutSeconds()), remainingTime.toNanos()),
                    TimeUnit.NANOSECONDS
            );

            if (!completed) {
                throw new ResponseStatusException(
                        HttpStatus.GATEWAY_TIMEOUT,
                        "Document OCR exceeded its time limit."
                );
            }

            if (process.exitValue() != 0) {
                log.warn(
                        "Tesseract failed with exit code {}",
                        process.exitValue()
                );

                throw new ResponseStatusException(
                        HttpStatus.UNPROCESSABLE_CONTENT,
                        "Text could not be extracted from the image."
                );
            }

            if (!Files.isRegularFile(outputFile)) {
                throw new ResponseStatusException(
                        HttpStatus.INTERNAL_SERVER_ERROR,
                        "OCR completed without producing a text file."
                );
            }

            if (Files.size(outputFile) > MAX_OUTPUT_BYTES) {
                throw outputTooLarge();
            }

            String text = Files.readString(
                    outputFile, StandardCharsets.UTF_8
            );

            if (text.length() > MAX_OUTPUT_CHARACTERS) {
                throw outputTooLarge();
            }

            return text.strip();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Document OCR was interrupted.",
                    exception
            );
        } catch (IOException exception) {
            log.error(
                    "OCR process or temporary-file operation failed",
                    exception
            );

            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "The OCR operation could not be completed.",
                    exception
            );
        } finally {
            stopProcess(process);
            deleteTemporaryFile(outputFile);
            deleteTemporaryFile(directory);
        }
    }

    private ResponseStatusException outputTooLarge() {
        return new ResponseStatusException(
                HttpStatus.UNPROCESSABLE_CONTENT,
                "The extracted text exceeds the processing limit."
        );
    }

    private void stopProcess(Process process) {
        if (process == null || !process.isAlive()) {
            return;
        }

        process.destroyForcibly();

        try {
            if (!process.waitFor(5, TimeUnit.SECONDS)) {
                log.warn("Tesseract did not stop within the cleanup timeout");
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            log.warn("Interrupted while stopping Tesseract");
        }
    }

    private void deleteTemporaryFile(Path path) {
        if (path == null) {
            return;
        }

        try {
            Files.deleteIfExists(path);
        } catch (IOException exception) {
            log.warn("Could not remove an OCR temporary file", exception);
        }
    }
}