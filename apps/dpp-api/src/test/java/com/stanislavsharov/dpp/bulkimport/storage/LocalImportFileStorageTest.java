package com.stanislavsharov.dpp.bulkimport.storage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LocalImportFileStorageTest {
    @TempDir Path directory;

    @Test
    void cleanupRemovesOldOrphansButPreservesJobsRecentAndUnrelatedFiles() throws Exception {
        String orphan = java.util.UUID.randomUUID() + ".csv";
        String referenced = java.util.UUID.randomUUID() + ".csv";
        String recent = java.util.UUID.randomUUID() + ".csv";
        var old = java.nio.file.attribute.FileTime.from(java.time.Instant.now().minusSeconds(172800));
        for (String name : List.of(orphan, referenced, "upload-123.tmp", "notes.txt")) {
            Files.writeString(directory.resolve(name), "data");
            Files.setLastModifiedTime(directory.resolve(name), old);
        }
        Files.writeString(directory.resolve(recent), "recent");
        var storage = new LocalImportFileStorage(directory.toString());
        assertEquals(2, storage.deleteAbandonedFiles(java.time.Instant.now().minusSeconds(86400), referenced::equals));
        assertFalse(Files.exists(directory.resolve(orphan)));
        assertFalse(Files.exists(directory.resolve("upload-123.tmp")));
        assertTrue(Files.exists(directory.resolve(referenced)));
        assertTrue(Files.exists(directory.resolve(recent)));
        assertTrue(Files.exists(directory.resolve("notes.txt")));
        assertEquals(0, storage.deleteAbandonedFiles(java.time.Instant.now().minusSeconds(86400), referenced::equals));
    }

    @Test
    void cleanupDoesNotDeleteWhenDatabaseCheckFails() throws Exception {
        Path orphan = directory.resolve(java.util.UUID.randomUUID() + ".csv");
        Files.writeString(orphan, "keep");
        Files.setLastModifiedTime(orphan, java.nio.file.attribute.FileTime.from(java.time.Instant.EPOCH));
        var storage = new LocalImportFileStorage(directory.toString());
        assertThrows(IllegalStateException.class, () -> storage.deleteAbandonedFiles(java.time.Instant.now(),
                name -> { throw new IllegalStateException("Database unavailable"); }));
        assertTrue(Files.exists(orphan));
    }

    @Test
    void cleanupNeverSelectsFilesModifiedDuringCurrentRun() throws Exception {
        var storage = new LocalImportFileStorage(directory.toString());
        Path current = directory.resolve(java.util.UUID.randomUUID() + ".csv");
        Files.writeString(current, "active");
        Files.setLastModifiedTime(current, java.nio.file.attribute.FileTime.from(java.time.Instant.now().plusSeconds(1)));
        assertEquals(0, storage.deleteAbandonedFiles(java.time.Instant.now().plusSeconds(86400),
                name -> { fail("Current-run file must not be considered"); return false; }));
        assertTrue(Files.exists(current));
    }

    @Test
    void savesReadsAndDeletesFileIdempotently() throws Exception {
        var storage = new LocalImportFileStorage(directory.resolve("imports").toString());
        byte[] content = "SKU,Name\nA,Battery".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        String reference = storage.save(new ByteArrayInputStream(content));
        try (var input = storage.open(reference)) {
            assertArrayEquals(content, input.readAllBytes());
        }
        storage.delete(reference);
        storage.delete(reference);
        assertThrows(IOException.class, () -> storage.open(reference));
    }

    @Test
    void rejectsPathsOutsideStorageWithoutChangingFiles() throws Exception {
        Path outside = directory.resolve("outside.csv");
        Files.writeString(outside, "keep");
        var storage = new LocalImportFileStorage(directory.resolve("imports").toString());
        for (String reference : List.of("../outside.csv", "..\\outside.csv", outside.toString(), "", "upload.tmp")) {
            assertThrows(IllegalArgumentException.class, () -> storage.open(reference));
            assertThrows(IllegalArgumentException.class, () -> storage.delete(reference));
        }
        assertEquals("keep", Files.readString(outside));
    }

    @Test
    void removesTemporaryFileAndPreservesReadFailure() throws Exception {
        var storage = new LocalImportFileStorage(directory.toString());
        var failure = new IOException("Read failed");
        InputStream broken = new InputStream() {
            @Override public int read() throws IOException { throw failure; }
        };
        assertSame(failure, assertThrows(IOException.class, () -> storage.save(broken)));
        try (var files = Files.list(directory)) {
            assertEquals(0, files.count());
        }
    }
}
