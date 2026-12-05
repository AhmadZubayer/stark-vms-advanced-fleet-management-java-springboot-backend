package com.example.stark_vms_server.service.document;

import com.example.stark_vms_server.dto.document.VehicleDocumentResponse;
import com.example.stark_vms_server.dto.document.VehicleDocumentWriteRequest;
import com.example.stark_vms_server.entity.document.VehicleDocument;
import com.example.stark_vms_server.entity.document.VehicleDocument.FileDetails;
import com.example.stark_vms_server.entity.document.VehicleDocument.Status;
import com.example.stark_vms_server.repository.document.VehicleDocumentRepository;
import com.example.stark_vms_server.repository.vehicle.VehicleRepository;
import com.example.stark_vms_server.storage.DocumentStorage;
import com.example.stark_vms_server.service.PageablePolicy;
import java.net.URI;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import static com.example.stark_vms_server.exception.GlobalExceptionHandler.vehicleNotFound;

@Service
public class VehicleDocumentService {

    private final VehicleRepository vehicles;
    private final VehicleDocumentRepository documents;
    private final DocumentFileValidator validator;
    private final DocumentStorage storage;
    private final TransactionTemplate transactions;
    private final DocumentRequestLimiter limiter;

    public VehicleDocumentService(
            VehicleRepository vehicles, VehicleDocumentRepository documents,
            DocumentFileValidator validator, DocumentStorage storage,
            PlatformTransactionManager transactionManager, DocumentRequestLimiter limiter
    ) {
        this.vehicles = vehicles;
        this.documents = documents;
        this.validator = validator;
        this.storage = storage;
        this.transactions = new TransactionTemplate(transactionManager);
        this.limiter = limiter;
    }

    public VehicleDocumentResponse submit(
            long vehicleId, String owner, VehicleDocumentWriteRequest request, MultipartFile file
    ) {
        checkVehicle(vehicleId);
        limiter.acquire();
        var format = validator.validate(file);
        String extension = switch (format) {
            case PDF -> "pdf";
            case JPEG -> "jpg";
            case PNG -> "png";
        };
        String contentType = switch (format) {
            case PDF -> "application/pdf";
            case JPEG -> "image/jpeg";
            case PNG -> "image/png";
        };
        String key = UUID.randomUUID() + "." + extension;
        var location = storage.location();
        var details = new FileDetails(location.provider(), location.bucket(), key,
                displayFilename(file.getOriginalFilename()), contentType, file.getSize());
        var document = new VehicleDocument(vehicleId, owner, request.type(),
                request.documentNumber(), request.vehicleRegistrationNumber(),
                request.issueDate(), request.expiryDate(), details);
        transactions.executeWithoutResult(transaction -> documents.saveAndFlush(document));

        return transactions.execute(transaction -> {
            VehicleDocument pending = documents.findForUpdate(document.getId()).orElseThrow();
            if (pending.getStatus() != Status.PENDING_UPLOAD) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "The upload is no longer pending.");
            }
            storage.upload(key, file);
            pending.markUploaded();
            documents.flush();
            return VehicleDocumentResponse.from(pending);
        });
    }

    @Transactional(readOnly = true)
    public Page<VehicleDocumentResponse> list(long vehicleId, String owner, Pageable pageable) {
        checkVehicle(vehicleId);
        return documents.findByVehicleIdAndOwnerUserEmailAndStatus(
                vehicleId, owner, Status.ACTIVE, PageablePolicy.stable(pageable, DocumentDirectoryService.SORTABLE)
        ).map(VehicleDocumentResponse::from);
    }

    @Transactional(readOnly = true)
    public VehicleDocumentResponse get(long vehicleId, String owner, UUID id) {
        return VehicleDocumentResponse.from(findActive(vehicleId, owner, id));
    }

    @Transactional
    public VehicleDocumentResponse update(
            long vehicleId, String owner, UUID id, long version, VehicleDocumentWriteRequest request
    ) {
        VehicleDocument document = findActive(vehicleId, owner, id);
        if (document.getVersion() != version) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Reload the document before editing it.");
        }
        document.updateDetails(request.type(), request.documentNumber(),
                request.vehicleRegistrationNumber(), request.issueDate(), request.expiryDate());
        documents.flush();
        return VehicleDocumentResponse.from(document);
    }

    public void delete(long vehicleId, String owner, UUID id) {
        transactions.executeWithoutResult(transaction -> {
            VehicleDocument document = documents.findForUpdate(id)
                    .filter(value -> value.getVehicleId() == vehicleId && value.getOwnerUserEmail().equals(owner))
                    .orElseThrow(VehicleDocumentService::documentNotFound);
            if (document.getStatus() == Status.PENDING_UPLOAD) {
                throw documentNotFound();
            }
            document.requestDeletion();
        });
        transactions.executeWithoutResult(transaction -> documents.findForUpdate(id)
                .filter(document -> document.getStatus() == Status.DELETE_PENDING)
                .ifPresent(this::removeFileAndMetadata));
    }

    @Transactional(readOnly = true)
    public URI download(long vehicleId, String owner, UUID id) {
        VehicleDocument document = findActive(vehicleId, owner, id);
        checkStorageLocation(document);
        return storage.signedDownloadUrl(document.getStorageKey(), document.getOriginalFilename());
    }

    void removeFileAndMetadata(VehicleDocument document) {
        checkStorageLocation(document);
        storage.delete(document.getStorageKey());
        documents.delete(document);
    }

    private void checkStorageLocation(VehicleDocument document) {
        var location = storage.location();
        if (!location.provider().equals(document.getStorageProvider())
                || !location.bucket().equals(document.getStorageBucket())) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "The document's storage location is currently unavailable.");
        }
    }

    private VehicleDocument findActive(long vehicleId, String owner, UUID id) {
        return documents.findByIdAndVehicleIdAndOwnerUserEmail(id, vehicleId, owner)
                .filter(document -> document.getStatus() == Status.ACTIVE)
                .orElseThrow(VehicleDocumentService::documentNotFound);
    }

    private void checkVehicle(long vehicleId) {
        if (!vehicles.existsById(vehicleId)) {
            throw vehicleNotFound(vehicleId);
        }
    }

    private static ResponseStatusException documentNotFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Vehicle document not found.");
    }

    private static String displayFilename(String original) {
        String filename = original.replace('\\', '/');
        filename = filename.substring(filename.lastIndexOf('/') + 1)
                .replaceAll("[\\p{Cntrl}\\p{Cf}]", "").strip();
        if (filename.isBlank() || filename.length() > 255 || filename.equals(".") || filename.equals("..")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid document filename.");
        }
        return filename;
    }
}
