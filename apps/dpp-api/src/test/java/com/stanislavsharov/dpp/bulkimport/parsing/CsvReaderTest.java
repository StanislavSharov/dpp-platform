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

class CsvReaderTest {
    @Test
    void sampleSkipsHeaderAndDoesNotParseRecordsBeyondLimit() throws Exception {
        var result = new CsvReader().readSampleRows(stream("\uFEFFid,name\n1,\"first\nname\"\n2,second\n\"broken"), 2);
        assertEquals(List.of("id", "name"), result.header().headers());
        var rows = result.rows();
        assertEquals(2, rows.size());
        assertEquals(List.of("1", "first\nname"), rows.getFirst().values());
        assertEquals(2, rows.getFirst().rowNumber());
        assertEquals(3, rows.getLast().rowNumber());
        assertThrows(UnsupportedOperationException.class, () -> rows.clear());
    }

    @Test
    void sampleHandlesShortFilesAndReportsColumnMismatch() throws Exception {
        assertEquals("EMPTY_FILE", new CsvReader().readSampleRows(stream(""), 2).header().errors().getFirst().code());
        var headerOnly = new CsvReader().readSampleRows(stream("a,b\n"), 2);
        assertEquals(List.of("a", "b"), headerOnly.header().headers());
        assertTrue(headerOnly.rows().isEmpty());
        var rows = new CsvReader().readSampleRows(stream("a,b\nonlyOne"), 5).rows();
        assertEquals(1, rows.size());
        assertEquals("COLUMN_COUNT_MISMATCH", rows.getFirst().errors().getFirst().code());
        assertThrows(IllegalArgumentException.class, () -> new CsvReader().readSampleRows(stream("a"), 0));
        assertEquals("MALFORMED_CSV", new CsvReader().readSampleRows(stream("a\n\"broken"), 1).errors().getFirst().code());
        assertFalse(new CsvReader().readSampleRows(stream("a,a\n1,2"), 1).valid());
    }

    private final CsvReader reader = new CsvReader();
    private ByteArrayInputStream stream(String text) {
        return new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void firstPassValidatesOnlyHeaderSecondPassValidatesWholeFile() throws Exception {
        String csv = " id ,name\n1,ok\n2,\"unfinished";
        var header = reader.readHeaders(stream(csv));
        assertTrue(header.valid());
        assertEquals(List.of("id", "name"), header.headers());
        var data = reader.readRows(stream(csv));
        assertFalse(data.valid());
        assertEquals("MALFORMED_CSV", data.errors().getFirst().code());
        assertTrue(data.rows().isEmpty());
    }

    @Test
    void firstPassReturnsHeaderErrorsAndBothPassesKeepColumnOrder() throws Exception {
        assertEquals("MALFORMED_CSV", reader.readHeaders(stream("\"unfinished")).errors().getFirst().code());
        assertEquals("EMPTY_FILE", reader.readHeaders(stream("")).errors().getFirst().code());
        assertFalse(reader.readHeaders(stream("id,id\n1,2")).valid());
        String csv = "\uFEFF name ,id\n Battery ,123";
        var header = reader.readHeaders(stream(csv));
        var data = reader.readRows(stream(csv));
        assertEquals(header.headers(), data.header().headers());
        assertEquals(List.of(" Battery ", "123"), data.rows().getFirst().values());
    }

    @Test
    void readsHeaderAndAllRowsTogetherPreservingValuesAndRecordNumbers() throws Exception {
        var result = reader.readRows(stream("\uFEFF id ,\"multi\nline header\",note\r\n1,\"a,b\",\r\n2,\"say \"\"hi\"\"\nnext\", Батарея \r\n"));
        assertTrue(result.valid());
        assertEquals(List.of("id", "multi\nline header", "note"), result.header().headers());
        assertEquals(List.of(2L, 3L), result.rows().stream().map(row -> row.rowNumber()).toList());
        assertEquals(List.of("1", "a,b", ""), result.rows().getFirst().values());
        assertEquals(List.of("2", "say \"hi\"\nnext", " Батарея "), result.rows().getLast().values());
    }

    @Test
    void validatesHeaderWithoutLosingColumnPositions() throws Exception {
        var result = reader.readRows(stream(" name , ,name,Name,\n1,2,3,4,5"));
        assertFalse(result.valid());
        assertEquals(List.of("name", "", "name", "Name", ""), result.header().headers());
        assertEquals(List.of(2, 3, 5), result.header().errors().stream().map(error -> error.column()).toList());
        assertEquals("DUPLICATE_HEADER", result.header().errors().get(1).code());
        assertEquals(1, result.rows().size());
    }

    @Test
    void reportsShortLongAndBlankRowsAndKeepsLaterRows() throws Exception {
        var result = reader.readRows(stream("a,b\n1\n2,3,4\n\n5,6\n"));
        assertFalse(result.valid());
        assertEquals(4, result.rows().size());
        for (int i = 0; i < 3; i++) {
            assertEquals("COLUMN_COUNT_MISMATCH", result.rows().get(i).errors().getFirst().code());
        }
        assertTrue(result.rows().getLast().valid());
    }

    @Test
    void acceptsEmptyCellsAndHeaderOnlyButDoesNotSkipBlankHeader() throws Exception {
        assertTrue(reader.readRows(stream("a,b\n,\n")).valid());
        var headerOnly = reader.readRows(stream("a,b\n"));
        assertTrue(headerOnly.valid());
        assertTrue(headerOnly.rows().isEmpty());
        assertEquals("EMPTY_HEADER", reader.readRows(stream("\nname")).header().errors().getFirst().code());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "\uFEFF"})
    void rejectsEmptyFile(String text) throws Exception {
        var result = reader.readRows(stream(text));
        assertFalse(result.valid());
        assertEquals("EMPTY_FILE", result.header().errors().getFirst().code());
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"unfinished", "a,b\n1,ok\n2,\"bad\"unexpected\n3,ok"})
    void malformedFileNeverReturnsPartialImportRows(String text) throws Exception {
        var result = reader.readRows(stream(text));
        assertFalse(result.valid());
        assertEquals("MALFORMED_CSV", result.errors().getFirst().code());
        assertTrue(result.rows().isEmpty());
    }

    @Test
    void rejectsInvalidUtf8() throws Exception {
        var result = reader.readRows(new ByteArrayInputStream(new byte[]{(byte) 0xff}));
        assertFalse(result.valid());
        assertEquals("INVALID_ENCODING", result.errors().getFirst().code());
    }

    @Test
    void returnsImmutableCollectionsAndClosesStream() throws Exception {
        boolean[] closed = {false};
        var input = new ByteArrayInputStream("a\n1".getBytes(StandardCharsets.UTF_8)) {
            @Override public void close() { closed[0] = true; }
        };
        var result = reader.readRows(input);
        assertTrue(closed[0]);
        assertThrows(UnsupportedOperationException.class, () -> result.rows().clear());
        assertThrows(UnsupportedOperationException.class, () -> result.header().headers().clear());
        assertThrows(UnsupportedOperationException.class, () -> result.rows().getFirst().values().clear());
        assertThrows(UnsupportedOperationException.class, () -> result.errors().clear());
    }

    @Test
    void propagatesInfrastructureFailureAndClosesStream() {
        boolean[] closed = {false};
        var input = new InputStream() {
            @Override public int read() throws IOException { throw new IOException("Read failed"); }
            @Override public void close() { closed[0] = true; }
        };
        assertThrows(IOException.class, () -> reader.readRows(input));
        assertTrue(closed[0]);
    }
}
