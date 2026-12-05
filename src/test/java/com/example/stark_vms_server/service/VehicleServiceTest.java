package com.example.stark_vms_server.service;

import com.example.stark_vms_server.service.vehicle.VehicleService;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.example.stark_vms_server.repository.vehicle.VehicleRepository;
import org.junit.jupiter.api.Test;
import com.example.stark_vms_server.storage.FleetFileStorage;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class VehicleServiceTest {

    @Test
    void rejectsUnsupportedSortBeforeQueryingRepository() {
        VehicleRepository repository = mock(VehicleRepository.class);
        VehicleService service = new VehicleService(repository, mock(FleetFileStorage.class));
        PageRequest page = PageRequest.of(0, 20, Sort.by("unknownProperty"));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class, () -> service.search(null, null, page)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        assertEquals("Cannot sort by 'unknownProperty'.", exception.getReason());
        verifyNoInteractions(repository);
    }
}
