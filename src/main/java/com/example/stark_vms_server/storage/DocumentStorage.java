package com.example.stark_vms_server.storage;

import java.net.URI;
import org.springframework.http.MediaType;
import org.springframework.web.multipart.MultipartFile;

public interface DocumentStorage {

    Location location();

    StoredFile upload(String objectKey, MultipartFile file);

    StoredFile uploadValidated(String objectKey, MediaType contentType, byte[] bytes);

    URI signedDownloadUrl(String objectKey, String filename);

    record Location(String provider, String bucket) {
    }


    /**
     * Removes the object. Repeating deletion of an absent object succeeds.
     * Callers must authorize access before invoking this operation.
     */
    void delete(String objectKey);

    record StoredFile(String objectKey, String contentType, long size) {
    }
}
