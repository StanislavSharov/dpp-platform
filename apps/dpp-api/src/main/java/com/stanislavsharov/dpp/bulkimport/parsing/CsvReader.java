package com.stanislavsharov.dpp.bulkimport.parsing;

import com.stanislavsharov.dpp.bulkimport.api.dto.*;
import org.apache.commons.csv.CSVException;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PushbackReader;
import java.io.UncheckedIOException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

@Component
public class CsvReader {
    private static final CSVFormat FORMAT = CSVFormat.RFC4180.builder()
            .setIgnoreEmptyLines(false)
            .get();

    public CsvHeaderResult readHeaders(InputStream input) throws IOException {
        CsvReadResult result = read(input, true);
        if (!result.errors().isEmpty()) {
            return new CsvHeaderResult(List.of(), result.errors().stream()
                    .map(error -> new CsvHeaderError(error.code(), error.column(), error.message())).toList());
        }
        return result.header();
    }
    /** Returns the header and at most sampleSize data records; closes the supplied stream. */
    public CsvReadResult readSampleRows(
            InputStream input,
            int sampleSize
    ) throws IOException {
        Objects.requireNonNull(input, "input cannot be null");
        if (sampleSize <= 0) {
            throw new IllegalArgumentException("sampleSize must be positive");
        }
        try (var reader = new PushbackReader(new InputStreamReader(input, StandardCharsets.UTF_8.newDecoder()), 1)) {
            int firstCharacter = reader.read();
            if (firstCharacter != -1 && firstCharacter != '\uFEFF') {
                reader.unread(firstCharacter);
            }
            try (var parser = FORMAT.parse(reader)) {
                var records = parser.iterator();
                if (!records.hasNext()) {
                    return new CsvReadResult(new CsvHeaderResult(List.of(), List.of(
                            new CsvHeaderError("EMPTY_FILE", null, "CSV file has no header record"))),
                            List.of(), List.of());
                }
                CsvHeaderResult header = validateHeader(records.next());
                int expectedColumns = header.headers().size();
                List<CsvRowResult> rows = new ArrayList<>();
                while (rows.size() < sampleSize && records.hasNext()) {
                    rows.add(validateRow(records.next(), expectedColumns));
                }
                return new CsvReadResult(header, rows, List.of());
            }
        } catch (UncheckedIOException exception) {
            return handleReadFailure(exception.getCause());
        } catch (IOException exception) {
            return handleReadFailure(exception);
        }
    }

    public CsvReadResult readRows(InputStream input) throws IOException {
        return read(input, false);
    }

    private CsvReadResult read(InputStream input, boolean headerOnly) throws IOException {
        Objects.requireNonNull(input, "input cannot be null");
        try (var reader = new PushbackReader(new InputStreamReader(input,
                StandardCharsets.UTF_8.newDecoder()), 1)) {
            int firstCharacter = reader.read();
            if (firstCharacter != -1 && firstCharacter != '\uFEFF') {
                reader.unread(firstCharacter);
            }
            try (var parser = FORMAT.parse(reader)) {
                List<CSVRecord> records;
                if (headerOnly) {
                    var iterator = parser.iterator();
                    records = iterator.hasNext() ? List.of(iterator.next()) : List.of();
                } else {
                    records = parser.getRecords();
                }
                if (records.isEmpty()) {
                    return new CsvReadResult(new CsvHeaderResult(List.of(), List.of(
                            new CsvHeaderError("EMPTY_FILE", null, "CSV file has no header record"))),
                            List.of(), List.of());
                }
                CsvHeaderResult header = validateHeader(records.getFirst());
                List<CsvRowResult> rows = new ArrayList<>(records.size() - 1);
                for (int index = 1; index < records.size(); index++) {
                    rows.add(validateRow(records.get(index), header.headers().size()));
                }
                return new CsvReadResult(header, rows, List.of());
            }
        } catch (UncheckedIOException exception) {
            return handleReadFailure(exception.getCause());
        } catch (IOException exception) {
            return handleReadFailure(exception);
        }
    }

    private CsvHeaderResult validateHeader(CSVRecord record) {
        List<String> headers = new ArrayList<>(record.size());
        List<CsvHeaderError> errors = new ArrayList<>();
        var seen = new HashSet<String>();
        for (int index = 0; index < record.size(); index++) {
            String header = record.get(index).strip();
            headers.add(header);
            if (header.isEmpty()) {
                errors.add(new CsvHeaderError("EMPTY_HEADER", index + 1, "Column name must not be blank"));
            } else if (!seen.add(header)) {
                errors.add(new CsvHeaderError("DUPLICATE_HEADER", index + 1, "Duplicate column name: " + header));
            }
        }
        return new CsvHeaderResult(headers, errors);
    }

    private CsvRowResult validateRow(CSVRecord record, int expectedColumns) {
        List<CsvRowError> errors = record.size() == expectedColumns ? List.of() : List.of(
                new CsvRowError("COLUMN_COUNT_MISMATCH", null,
                        "Expected " + expectedColumns + " columns but found " + record.size()));
        return new CsvRowResult(record.getRecordNumber(), record.toList(), errors);
    }

    private CsvReadResult handleReadFailure(IOException exception) throws IOException {
        if (exception instanceof CharacterCodingException) {
            return failure("INVALID_ENCODING", "CSV file must use UTF-8 encoding");
        }
        if (exception instanceof CSVException) {
            return failure("MALFORMED_CSV", "CSV file contains invalid quoting or syntax");
        }
        throw exception;
    }

    private CsvReadResult failure(String code, String message) {
        return new CsvReadResult(new CsvHeaderResult(List.of(), List.of()), List.of(),
                List.of(new CsvRowError(code, null, message)));
    }
}
