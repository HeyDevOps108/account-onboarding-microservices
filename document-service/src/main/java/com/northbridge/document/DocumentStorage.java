package com.northbridge.document;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;

/** The database and document.signed event retain their existing absolute path format. */
@Component
public class DocumentStorage {

    private final Path root;

    public DocumentStorage(@Value("${document.upload-dir}") String directory, Environment environment) {
        if (directory == null || directory.isBlank() || directory.startsWith("<")) {
            throw new IllegalStateException("DOCUMENT_UPLOAD_DIR must be configured");
        }
        boolean local = environment.acceptsProfiles(Profiles.of("local"));
        try {
            Path path = Path.of(directory);
            if (local) {
                Files.createDirectories(path);
            } else if (!path.isAbsolute()) {
                throw new IllegalStateException("DOCUMENT_UPLOAD_DIR must be absolute outside the local profile");
            }
            root = path.toRealPath();
            if (!available()) throw new IOException();
        } catch (InvalidPathException | IOException ex) {
            throw new IllegalStateException("DOCUMENT_UPLOAD_DIR must be an existing readable, writable directory");
        }
    }

    boolean available() {
        return Files.isDirectory(root) && Files.isReadable(root) && Files.isWritable(root);
    }

    Path store(String applicationId, MultipartFile file) throws IOException {
        String name = file.getOriginalFilename() == null ? "document" : file.getOriginalFilename();
        String filename = safePart(applicationId) + "_" + UUID.randomUUID() + "_" + safePart(name);
        Path destination = root.resolve(filename);
        try (var stream = file.getInputStream()) {
            Files.copy(stream, destination);
        }
        return destination;
    }

    private String safePart(String value) {
        return value.replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    Optional<Path> find(String storedPath) {
        if (storedPath == null || storedPath.isBlank()) return Optional.empty();
        try {
            Path candidate = root.resolve(storedPath).normalize();
            if (!candidate.startsWith(root)) return Optional.empty();
            Path actual = candidate.toRealPath();
            if (actual.startsWith(root) && Files.isRegularFile(actual)) return Optional.of(actual);
        } catch (IOException | InvalidPathException ignored) {
            // Missing files and inaccessible paths must not reveal server filesystem details.
        }
        return Optional.empty();
    }
}
