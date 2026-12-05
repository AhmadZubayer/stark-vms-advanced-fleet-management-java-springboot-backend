package com.example.stark_vms_server.service;

import com.example.stark_vms_server.service.document.DocumentFileValidator;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.mock;

import com.example.stark_vms_server.storage.FleetFileStorage;
import com.example.stark_vms_server.storage.DocumentStorage;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

class DriverFileStorageTest {

    private final DocumentStorage storage = mock(DocumentStorage.class);
    private final FleetFileStorage files = new FleetFileStorage(new DocumentFileValidator(), storage);

    @Test
    void checksPhotoSizeBeforeStorage() {
        var photo = new MockMultipartFile("file", "photo.png", "image/png", new byte[FleetFileStorage.MAX_PHOTO_BYTES + 1]);

        assertThatThrownBy(() -> files.replace(true, photo, null))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("413")
                .hasMessageContaining("The photo must be 1 MB or smaller.");
        verifyNoInteractions(storage);
    }

    @Test
    void rejectsFalsePdfAndWebpLabels() {
        var pdf = new MockMultipartFile("file", "license.pdf", "application/pdf", new byte[]{1, 2, 3});
        var webp = new MockMultipartFile("file", "photo.webp", "image/webp", new byte[]{1, 2, 3});

        assertThatThrownBy(() -> files.replace(false, pdf, null))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("400");
        assertThatThrownBy(() -> files.replace(true, webp, null))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("400");
        verifyNoInteractions(storage);
    }
}
