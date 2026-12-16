package com.northbridge.document;

import com.northbridge.common.events.DocumentSignedEvent;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import org.springframework.web.multipart.MultipartFile;
import java.nio.file.Path;
import java.io.IOException;

import java.time.Instant;
import java.util.Optional;


/**
 * Service that manages document metadata, signing confirmation and file uploads; publishes document.signed when a file is saved.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class DocumentService {

    private final DocumentRepository documentRepository;
    private final DocumentStorage storage;

    @Value("${kafka.topics.document-signed}")
    private String signedTopic;

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public Optional<Document> findByApplicationId(String applicationId) {
        return documentRepository.findByApplicationId(applicationId);
    }

    @Transactional
    public Document signDocument(String applicationId, String signerName) {
        Document doc = documentRepository.findByApplicationId(applicationId)
                .orElseThrow(() -> new EntityNotFoundException("Document not found for applicationId=" + applicationId));

        // Signature can be captured before the file is uploaded in the real-world signing flow
        if (doc.getStatus() == null) {
            doc.setStatus(DocumentStatus.PENDING);
        }

        doc.setStatus(DocumentStatus.SIGNED);
        Instant now = Instant.now();
        doc.setSignedAt(now);
        if (signerName != null && !signerName.isBlank()) {
            doc.setSignedBy(signerName);
        }

        Document saved = documentRepository.save(doc);

        log.info("Document signing confirmed for applicationId={}", saved.getApplicationId());

        // NOTE: Do NOT publish DocumentSignedEvent here. The event is published when the actual file is uploaded.
        return saved;
    }

    @Transactional
    public Document uploadDocument(String applicationId, MultipartFile file) {
        Document doc = documentRepository.findByApplicationId(applicationId)
                .orElseThrow(() -> new EntityNotFoundException("Document not found for applicationId=" + applicationId));

        // Enforce that the signing confirmation has occurred before uploading the file
        if (doc.getStatus() != DocumentStatus.SIGNED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Document must be signed (confirmation) before uploading the file");
        }

        try {
            Path dest = storage.store(applicationId, file);
            doc.setStorageLocation(dest.toString());
            doc.setStatus(DocumentStatus.UPLOADED);
            Document saved = documentRepository.save(doc);

            // Publish DocumentSignedEvent only when the actual file exists
            DocumentSignedEvent event = new DocumentSignedEvent(saved.getApplicationId(), saved.getDocumentId(), saved.getStorageLocation(), saved.getSignedAt());
            kafkaTemplate.send(signedTopic, saved.getApplicationId(), event).whenComplete((result, failure) -> {
                if (failure != null) {
                    log.error("Kafka publish failed for topic={} error={}", signedTopic, failure.getClass().getSimpleName());
                } else {
                    log.info("Published document signing for applicationId={}", event.getApplicationId());
                }
            });
            return saved;
        } catch (IOException e) {
            log.error("Document storage write failed ({})", e.getClass().getSimpleName());
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to save file");
        }
    }
}
