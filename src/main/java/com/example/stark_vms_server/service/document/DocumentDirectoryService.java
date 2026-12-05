package com.example.stark_vms_server.service.document;

import com.example.stark_vms_server.dto.document.DocumentDirectoryItem;
import com.example.stark_vms_server.dto.document.DocumentExpiry;
import com.example.stark_vms_server.dto.document.VehicleDocumentResponse;
import com.example.stark_vms_server.entity.document.VehicleDocument;
import com.example.stark_vms_server.entity.vehicle.Vehicle;
import com.example.stark_vms_server.repository.document.VehicleDocumentRepository;
import com.example.stark_vms_server.repository.vehicle.VehicleRepository;
import com.example.stark_vms_server.service.PageablePolicy;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class DocumentDirectoryService {
    static final Set<String> SORTABLE = Set.of("id", "expiryDate", "issueDate", "createdAt", "type");

    private final VehicleDocumentRepository documents;
    private final VehicleRepository vehicles;

    public DocumentDirectoryService(VehicleDocumentRepository documents, VehicleRepository vehicles) {
        this.documents = documents;
        this.vehicles = vehicles;
    }

    public Page<DocumentDirectoryItem> list(String owner, String search, VehicleDocument.Type type,
                                            DocumentExpiry expiry, boolean attention, Pageable pageable) {
        LocalDate today = DocumentExpiry.today();
        LocalDate warningDate = today.plusDays(DocumentExpiry.WARNING_DAYS);
        Specification<VehicleDocument> query = (root, criteria, cb) -> cb.and(
                cb.equal(root.get("ownerUserEmail"), owner),
                cb.equal(root.get("status"), VehicleDocument.Status.ACTIVE));
        if (type != null) {
            query = query.and((root, criteria, cb) -> cb.equal(root.get("type"), type));
        }
        if (attention) {
            query = query.and((root, criteria, cb) -> cb.lessThanOrEqualTo(root.get("expiryDate"), warningDate));
        }
        if (expiry != null) {
            query = query.and((root, criteria, cb) -> {
                var date = root.<LocalDate>get("expiryDate");
                return switch (expiry) {
                    case EXPIRED -> cb.lessThan(date, today);
                    case EXPIRING_SOON -> cb.between(date, today, warningDate);
                    case VALID -> cb.greaterThan(date, warningDate);
                    case NO_EXPIRY -> cb.isNull(date);
                };
            });
        }
        if (search != null && !search.isBlank()) {
            String term = search.strip().toLowerCase(Locale.ROOT);
            query = query.and((root, criteria, cb) -> {
                var matchingVehicles = criteria.subquery(Long.class);
                var vehicle = matchingVehicles.from(Vehicle.class);
                matchingVehicles.select(vehicle.get("id")).where(
                        cb.gt(cb.locate(cb.lower(vehicle.get("vehicleNumber")), term), 0));
                return cb.or(root.get("vehicleId").in(matchingVehicles),
                        cb.gt(cb.locate(cb.lower(root.get("documentNumber")), term), 0),
                        cb.gt(cb.locate(cb.lower(root.get("vehicleRegistrationNumber")), term), 0));
            });
        }

        var result = documents.findAll(query, PageablePolicy.stable(pageable, SORTABLE));
        var ids = result.getContent().stream().map(VehicleDocument::getVehicleId).distinct().toList();
        Map<Long, String> vehicleNumbers = vehicles.findAllById(ids).stream()
                .collect(Collectors.toMap(Vehicle::getId, Vehicle::getVehicleNumber));
        return result.map(document -> new DocumentDirectoryItem(
                VehicleDocumentResponse.from(document), vehicleNumbers.get(document.getVehicleId()),
                DocumentExpiry.at(document.getExpiryDate(), today)));
    }
}
