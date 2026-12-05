package com.example.stark_vms_server.service.document;

import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import java.awt.image.BufferedImage;
import java.util.Iterator;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;

@Component
public class DocumentFileValidator {

    private static final long MAX_FILE_BYTES = 3L * 1024 * 1024;
    private static final int MAX_PDF_PAGES = 10;
    private static final long MAX_IMAGE_PIXELS = 12_000_000L;

    private static final byte[] PNG_SIGNATURE = {
            (byte) 0x89, 0x50, 0x4E, 0x47,
            0x0D, 0x0A, 0x1A, 0x0A
    };

    public DocumentFormat validate(MultipartFile file) {
        return validate(file, MAX_FILE_BYTES);
    }

    public DocumentFormat validate(MultipartFile file, long maxBytes) {
        if (file == null || file.isEmpty()) {
            throw invalid("Upload a non-empty document.");
        }

        if (file.getSize() > maxBytes) {
            throw new ResponseStatusException(
                    HttpStatus.CONTENT_TOO_LARGE,
                    "Document size must not exceed " + (maxBytes / (1024 * 1024)) + " MB."
            );
        }

        DocumentFormat expected = formatFromFilename(
                file.getOriginalFilename()
        );

        byte[] header;
        try (InputStream input = file.getInputStream()) {
            header = input.readNBytes(8);
        } catch (IOException exception) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "The uploaded document could not be read.",
                    exception
            );
        }

        if (!matchesSignature(header, expected)) {
            throw invalid(
                    "Document content does not match its file extension."
            );
        }

        if (expected == DocumentFormat.PDF) {
            validatePdf(file);
        } else {
            validateImage(file);
        }

        return expected;
    }

    private void validatePdf(MultipartFile file) {
        try (PDDocument document = Loader.loadPDF(file.getBytes())) {
            if (document.isEncrypted()) {
                throw invalid("Encrypted PDFs are not supported.");
            }

            int pages = document.getNumberOfPages();

            if (pages < 1) {
                throw invalid("The PDF must contain at least one page.");
            }

            if (pages > MAX_PDF_PAGES) {
                throw invalid(
                        "The PDF must not contain more than "
                                + MAX_PDF_PAGES + " pages."
                );
            }
        } catch (InvalidPasswordException exception) {
            throw invalid("Password-protected PDFs are not supported.");
        } catch (IOException exception) {
            throw invalid("The PDF could not be opened.");
        }
    }

    private void validateImage(MultipartFile file) {
        try (InputStream input = file.getInputStream();
             ImageInputStream imageInput =
                     ImageIO.createImageInputStream(input)) {

            if (imageInput == null) {
                throw invalid("The image could not be opened.");
            }

            Iterator<ImageReader> readers =
                    ImageIO.getImageReaders(imageInput);

            if (!readers.hasNext()) {
                throw invalid("The image format could not be decoded.");
            }

            ImageReader reader = readers.next();

            try {
                reader.setInput(imageInput, true, true);

                int width = reader.getWidth(0);
                int height = reader.getHeight(0);

                if (width < 1 || height < 1) {
                    throw invalid("The image dimensions are invalid.");
                }

                long pixels = (long) width * height;

                if (pixels > MAX_IMAGE_PIXELS) {
                    throw invalid(
                            "The image must not exceed 12 million pixels."
                    );
                }

                BufferedImage image = reader.read(0);

                if (image == null) {
                    throw invalid("The image could not be decoded.");
                }

                image.flush();
            } finally {
                reader.dispose();
            }
        } catch (IOException exception) {
            throw invalid("The image is damaged or could not be read.");
        }
    }

    private DocumentFormat formatFromFilename(String filename) {
        if (filename == null || filename.isBlank()) {
            throw invalid("The document must have a filename.");
        }

        int dot = filename.lastIndexOf('.');
        String extension = dot > 0 ? filename.substring(dot + 1).toLowerCase(Locale.ROOT) : "";

        return switch (extension) {
            case "pdf" -> DocumentFormat.PDF;
            case "jpg", "jpeg" -> DocumentFormat.JPEG;
            case "png" -> DocumentFormat.PNG;
            default -> throw new ResponseStatusException(
                    HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                    "Supported document formats are PDF, JPG, JPEG and PNG."
            );
        };
    }

    private boolean matchesSignature(
            byte[] header, DocumentFormat format
    ) {
        return switch (format) {
            case PDF -> startsWith(header, new byte[]{
                    0x25, 0x50, 0x44, 0x46, 0x2D
            });
            case JPEG -> startsWith(header, new byte[]{
                    (byte) 0xFF, (byte) 0xD8, (byte) 0xFF
            });
            case PNG -> startsWith(header, PNG_SIGNATURE);
        };
    }

    private boolean startsWith(byte[] content, byte[] signature) {
        if (content.length < signature.length) {
            return false;
        }

        for (int index = 0; index < signature.length; index++) {
            if (content[index] != signature[index]) {
                return false;
            }
        }

        return true;
    }

    private ResponseStatusException invalid(String message) {
        return new ResponseStatusException(
                HttpStatus.BAD_REQUEST, message
        );
    }

    public enum DocumentFormat {
        PDF,
        JPEG,
        PNG
    }
}