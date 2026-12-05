package com.example.stark_vms_server.service;

import com.example.stark_vms_server.service.document.DocumentFileValidator;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.mock;

import com.example.stark_vms_server.entity.drivers.DriverFileType;
import com.example.stark_vms_server.service.drivers.DriverFileStorage;
import com.example.stark_vms_server.storage.DocumentStorage;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

class DriverFileStorageTest {

    private final DocumentStorage storage = mock(DocumentStorage.class);
    private final DriverFileStorage files = new DriverFileStorage(new DocumentFileValidator(), storage);

    @Test
    void checksPhotoSizeBeforeStorage() {
        var photo = new MockMultipartFile("file", "photo.png", "image/png", new byte[5 * 1024 * 1024 + 1]);

        assertThatThrownBy(() -> files.replace(DriverFileType.PHOTO, photo, null))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("413")
                .hasMessageContaining("The file must be 5 MB or smaller.");
        verifyNoInteractions(storage);
    }

    @Test
    void rejectsFalsePdfAndWebpLabels() {
        var pdf = new MockMultipartFile("file", "license.pdf", "application/pdf", new byte[]{1, 2, 3});
        var webp = new MockMultipartFile("file", "photo.webp", "image/webp", new byte[]{1, 2, 3});

        assertThatThrownBy(() -> files.replace(DriverFileType.LICENSE_DOCUMENT, pdf, null))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("400");
        assertThatThrownBy(() -> files.replace(DriverFileType.PHOTO, webp, null))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("400");
        verifyNoInteractions(storage);
    }
}
