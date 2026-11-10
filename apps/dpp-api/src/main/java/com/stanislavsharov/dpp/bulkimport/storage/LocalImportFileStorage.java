package com.stanislavsharov.dpp.bulkimport.storage;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.LinkOption;
import java.nio.file.StandardCopyOption;
import java.util.Objects;
import java.util.UUID;
import java.time.Instant;
import java.util.function.Predicate;
import java.nio.file.attribute.BasicFileAttributes;


@Service
public class LocalImportFileStorage implements ImportFileStorage {

    private final Path rootDirectory;
    private final Instant startedAt = Instant.now();

    public LocalImportFileStorage(
            @Value("${app.import.storage-directory:./data/imports}")
            String directory
    ) {
        if (directory == null || directory.isBlank()) {
            throw new IllegalArgumentException("Storage directory cannot be blank");
        }
        this.rootDirectory = Path.of(directory)
                .toAbsolutePath()
                .normalize();
    }

    @Override
    public String save(InputStream input) throws IOException{
        Objects.requireNonNull(input, "input cannot be null");

        Files.createDirectories(rootDirectory);

        String fileReference = UUID.randomUUID() + ".csv";
        Path destination = rootDirectory.resolve(fileReference);

        Path temp = Files.createTempFile(
                rootDirectory,
                "upload-",
                ".tmp"
        );

        try {
            Files.copy(
                    input,
                    temp,
                    StandardCopyOption.REPLACE_EXISTING
            );

            try {
                Files.move(temp, destination,StandardCopyOption.ATOMIC_MOVE );
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(temp, destination);
            }

            return fileReference;
        } catch (IOException | RuntimeException exception) {
            try {
                Files.deleteIfExists(temp);
            } catch (IOException | RuntimeException cleanupException) {
                exception.addSuppressed(cleanupException);
            }
            throw exception;
        }
    }


    @Override
    public InputStream open(String fileReference) throws IOException{
        Path file = resolveReference(fileReference);
        return Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS);
    }

    @Override
    public void delete(String fileReference) throws IOException{
        Path file = resolveReference(fileReference);
        Files.deleteIfExists(file);

    }

    public int deleteAbandonedFiles(Instant olderThan, Predicate<String> hasJob) throws IOException {
        Objects.requireNonNull(olderThan, "olderThan cannot be null");
        Objects.requireNonNull(hasJob, "hasJob cannot be null");
        Instant cutoff = olderThan.isBefore(startedAt) ? olderThan : startedAt;
        if (Files.notExists(rootDirectory)) return 0;
        int deleted = 0;
        try (var files = Files.newDirectoryStream(rootDirectory)) {
            for (Path file : files) {
                String name = file.getFileName().toString();
                boolean csv = name.matches("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}\\.csv");
                boolean temporary = name.matches("upload-[0-9]+\\.tmp");
                if (!csv && !temporary) continue;
                BasicFileAttributes attributes;
                try {
                    attributes = Files.readAttributes(file, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
                } catch (java.nio.file.NoSuchFileException exception) {
                    continue;
                }
                if (!attributes.isRegularFile() || !attributes.lastModifiedTime().toInstant().isBefore(cutoff)) continue;
                // Query even for temporary files: a DB outage must not be treated as absence of a job.
                if (!hasJob.test(name) && Files.deleteIfExists(file)) deleted++;
            }
        }
        return deleted;
    }

    private Path resolveReference(String fileReference) {
        Objects.requireNonNull(fileReference, "fileReference cannot be null");
        if (!fileReference.matches("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}\\.csv")) {
            throw new IllegalArgumentException("Invalid import file reference");
        }
        return rootDirectory.resolve(fileReference);
    }

}
