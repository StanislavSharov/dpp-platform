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
