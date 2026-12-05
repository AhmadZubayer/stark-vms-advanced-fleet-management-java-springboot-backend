package com.example.stark_vms_server.service.drivers;

import static com.example.stark_vms_server.exception.GlobalExceptionHandler.invalidFile;

import com.example.stark_vms_server.entity.drivers.DriverFileType;
import com.example.stark_vms_server.service.document.DocumentFileValidator;
import com.example.stark_vms_server.storage.DocumentStorage;
import java.io.IOException;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class DriverFileStorage {

    private static final Logger log = LoggerFactory.getLogger(DriverFileStorage.class);
    private static final long MAX_PHOTO_BYTES = 2L * 1024 * 1024;
    private static final long MAX_PDF_BYTES = 5L * 1024 * 1024;
    private static final MediaType WEBP = MediaType.valueOf("image/webp");

    private final DocumentFileValidator validator;
    private final DocumentStorage storage;

    public DriverFileStorage(DocumentFileValidator validator, DocumentStorage storage) {
        this.validator = validator;
        this.storage = storage;
    }

    public String replace(DriverFileType type, MultipartFile file, String previousKey) {
        boolean photo = type == DriverFileType.PHOTO;
        long maxBytes = photo ? MAX_PHOTO_BYTES : MAX_PDF_BYTES;
        if (file.isEmpty()) {
            throw invalidFile("File is required.");
        }
        if (file.getSize() > maxBytes) {
            throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE,
                    photo ? "Photo must be 2 MB or smaller." : "Document must be 5 MB or smaller.");
        }

        byte[] bytes = read(file);
        FileFormat format = inspect(file, bytes, maxBytes);
        if (photo == MediaType.APPLICATION_PDF.equals(format.mediaType())) {
            throw invalidFile(photo ? "Photo must be JPEG, PNG or WEBP." : "Document must be a PDF.");
        }

        String key = UUID.randomUUID() + format.extension();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                deleteQuietly(previousKey);
            }

            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) {
                    deleteQuietly(key);
                }
            }
        });
        storage.uploadValidated(key, format.mediaType(), bytes);
        return key;
    }

    public void deleteAfterCommit(String key) {
        if (key != null) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    deleteQuietly(key);
                }
            });
        }
    }

    public URI download(String key, DriverFileType type) {
        return storage.signedDownloadUrl(key, type.name().toLowerCase(Locale.ROOT)
                + key.substring(key.lastIndexOf('.')));
    }

    private FileFormat inspect(MultipartFile file, byte[] bytes, long maxBytes) {
        String filename = file.getOriginalFilename();
        if (filename != null && filename.toLowerCase(Locale.ROOT).endsWith(".webp")) {
            if (!isWebp(bytes)) {
                throw invalidFile("The WEBP file is invalid.");
            }
            return new FileFormat(".webp", WEBP);
        }

        return switch (validator.validate(file, maxBytes)) {
            case JPEG -> new FileFormat(".jpg", MediaType.IMAGE_JPEG);
            case PNG -> new FileFormat(".png", MediaType.IMAGE_PNG);
            case PDF -> new FileFormat(".pdf", MediaType.APPLICATION_PDF);
        };
    }

    private static boolean isWebp(byte[] bytes) {
        if (bytes.length < 20 || !tag(bytes, 0).equals("RIFF") || !tag(bytes, 8).equals("WEBP")) {
            return false;
        }
        ByteBuffer header = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        long riffSize = Integer.toUnsignedLong(header.getInt(4));
        long firstChunk = Integer.toUnsignedLong(header.getInt(16));
        String encoding = tag(bytes, 12);
        return riffSize == bytes.length - 8L && firstChunk > 0 && firstChunk <= bytes.length - 20L
                && (encoding.equals("VP8 ") || encoding.equals("VP8L") || encoding.equals("VP8X"));
    }

    private static String tag(byte[] bytes, int offset) {
        return new String(bytes, offset, 4, StandardCharsets.US_ASCII);
    }

    private static byte[] read(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The upload could not be read.", exception);
        }
    }

    private void deleteQuietly(String key) {
        if (key != null) {
            try {
                storage.delete(key);
            } catch (RuntimeException exception) {
                log.warn("Driver file cleanup failed for object {}", key);
            }
        }
    }

    private record FileFormat(String extension, MediaType mediaType) {
    }
}
