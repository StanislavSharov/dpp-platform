package com.stanislavsharov.dpp.bulkimport.parsing;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class CsvHeaderReaderTest {
    private final CsvHeaderReader reader = new CsvHeaderReader();

    private ByteArrayInputStream stream(String text) {
        return new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void readsBomQuotedCommasEscapedQuotesAndMultilineFields() throws Exception {
        var result = reader.readHeaders(stream("\uFEFF\" назва \r\nтовару \",\"capacity,Ah\",\"say \"\"hello\"\"\"\r\n"));
        assertTrue(result.valid());
        assertEquals(List.of("назва \r\nтовару", "capacity,Ah", "say \"hello\""), result.headers());
    }

    @Test
    void reportsBlankAndDuplicateNamesWithOriginalColumnPositions() throws Exception {
        var result = reader.readHeaders(stream(" name , ,name,Name,"));
        assertFalse(result.valid());
        assertEquals(List.of("name", "", "name", "Name", ""), result.headers());
        assertEquals(List.of(2, 3, 5), result.errors().stream().map(error -> error.column()).toList());
        assertEquals(List.of("EMPTY_HEADER", "DUPLICATE_HEADER", "EMPTY_HEADER"),
                result.errors().stream().map(error -> error.code()).toList());
        assertThrows(UnsupportedOperationException.class, () -> result.headers().add("other"));
        assertThrows(UnsupportedOperationException.class, () -> result.errors().clear());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "\uFEFF"})
    void rejectsEmptyFile(String text) throws Exception {
        var result = reader.readHeaders(stream(text));
        assertFalse(result.valid());
        assertEquals("EMPTY_FILE", result.errors().getFirst().code());
        assertNull(result.errors().getFirst().column());
    }

    @Test
    void doesNotSkipBlankFirstRecordOrParseDataRows() throws Exception {
        assertEquals("EMPTY_HEADER", reader.readHeaders(stream("\r\nname\r\n")).errors().getFirst().code());
        var result = reader.readHeaders(stream("identifier,name\r\n\"unfinished data"));
        assertTrue(result.valid());
        assertEquals(List.of("identifier", "name"), result.headers());
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"unfinished", "\"name\"unexpected,other"})
    void rejectsMalformedHeader(String text) throws Exception {
        var result = reader.readHeaders(stream(text));
        assertFalse(result.valid());
        assertEquals("MALFORMED_CSV", result.errors().getFirst().code());
    }

    @Test
    void rejectsInvalidUtf8() throws Exception {
        var result = reader.readHeaders(new ByteArrayInputStream(new byte[]{(byte) 0xc3, 0x28}));
        assertEquals("INVALID_ENCODING", result.errors().getFirst().code());
    }

    @Test
    void propagatesIoFailureAndClosesStream() {
        boolean[] closed = {false};
        InputStream broken = new InputStream() {
            @Override public int read() throws IOException { throw new IOException("Read failed"); }
            @Override public void close() { closed[0] = true; }
        };
        assertThrows(IOException.class, () -> reader.readHeaders(broken));
        assertTrue(closed[0]);
    }
}
