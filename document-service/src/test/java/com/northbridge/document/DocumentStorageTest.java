package com.northbridge.document;

import com.northbridge.common.events.DocumentSignedEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DocumentStorageTest {

    @TempDir
    Path directory;

    @Test
    void nonLocalDirectoryMustBeExplicitAndPresent() {
        var env = new MockEnvironment();
        assertThrows(IllegalStateException.class, () -> new DocumentStorage("uploads", env));
        String missing = directory.resolve("missing").toString();
        assertThrows(IllegalStateException.class, () -> new DocumentStorage(missing, env));
        env.setActiveProfiles("local");
        assertTrue(new DocumentStorage(missing, env).available());
    }

    @Test
    void sharesExistingPathsAndRejectsOutsideFiles() throws IOException {
        Path root = Files.createDirectory(directory.resolve("evidence"));
        var env = new MockEnvironment();
        var first = new DocumentStorage(root.toString(), env);
        var second = new DocumentStorage(root.toString(), env);
        var upload = new MockMultipartFile("file", "../signed.pdf", "application/pdf", new byte[]{1, 2});
        Path stored = first.store("APP-1", upload);
        assertEquals(root.toRealPath(), stored.getParent());
        assertEquals(stored, second.find(stored.toString()).orElseThrow());
        assertArrayEquals(upload.getBytes(), Files.readAllBytes(stored));
        Path outside = Files.createFile(directory.resolve("outside"));
        assertTrue(second.find(outside.toString()).isEmpty());
        assertTrue(second.find("../outside").isEmpty());
    }

    @Test
    @SuppressWarnings("unchecked")
    void publishesOnlyAfterSigningAndStoringTheActualFile() {
        var repo = mock(DocumentRepository.class);
        KafkaTemplate<String, Object> kafka = mock(KafkaTemplate.class);
        var storage = new DocumentStorage(directory.toString(), new MockEnvironment());
        var service = new DocumentService(repo, storage, kafka);
        ReflectionTestUtils.setField(service, "signedTopic", "test.signed");
        var doc = new Document();
        doc.setApplicationId("A1");
        doc.setDocumentId("D1");
        doc.setStatus(DocumentStatus.PENDING);
        when(repo.findByApplicationId("A1")).thenReturn(Optional.of(doc));
        when(repo.save(doc)).thenReturn(doc);
        when(kafka.send(eq("test.signed"), eq("A1"), any(DocumentSignedEvent.class)))
                .thenReturn(CompletableFuture.completedFuture(null));
        service.signDocument("A1", "Test Customer");
        verifyNoInteractions(kafka);
        var uploaded = service.uploadDocument("A1", new MockMultipartFile("file", new byte[]{1}));
        assertEquals(DocumentStatus.UPLOADED, uploaded.getStatus());
        assertTrue(storage.find(uploaded.getStorageLocation()).isPresent());
        verify(kafka).send("test.signed", "A1", new DocumentSignedEvent(
                "A1", "D1", uploaded.getStorageLocation(), uploaded.getSignedAt()));
    }
}
