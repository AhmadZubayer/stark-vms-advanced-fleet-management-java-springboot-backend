package com.example.stark_vms_server.service.document;

import com.example.stark_vms_server.entity.document.VehicleDocument.Status;
import com.example.stark_vms_server.repository.document.VehicleDocumentRepository;
import java.time.Instant;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Component
public class DocumentStorageCleanup {

    private static final Logger log = LoggerFactory.getLogger(DocumentStorageCleanup.class);
    private static final Duration RETRY_DELAY = Duration.ofMinutes(15);
    private final VehicleDocumentRepository documents;
    private final VehicleDocumentService service;
    private final TransactionTemplate transactions;

    public DocumentStorageCleanup(VehicleDocumentRepository documents, VehicleDocumentService service,
                                  PlatformTransactionManager manager) {
        this.documents = documents;
        this.service = service;
        this.transactions = new TransactionTemplate(manager);
    }

    @Scheduled(fixedDelayString = "${app.documents.cleanup-interval-ms:60000}",
               initialDelayString = "${app.documents.cleanup-interval-ms:60000}")
    public void cleanStaleDocuments() {
        Instant cutoff = Instant.now().minus(RETRY_DELAY);
        var batch = PageRequest.of(0, 5, Sort.by("updatedAt"));
        for (Status status : new Status[]{Status.PENDING_UPLOAD, Status.DELETE_PENDING}) {
            for (var candidate : documents.findByStatusAndUpdatedAtBefore(status, cutoff, batch)) {
                try {
                    transactions.executeWithoutResult(transaction -> documents.findForUpdate(candidate.getId())
                            .filter(document -> document.getStatus() == status
                                    && document.getUpdatedAt().isBefore(cutoff))
                            .ifPresent(service::removeFileAndMetadata));
                } catch (RuntimeException exception) {
                    log.warn("Document cleanup will retry for {} ({})",
                            candidate.getId(), exception.getClass().getSimpleName());
                }
            }
        }
    }
}
