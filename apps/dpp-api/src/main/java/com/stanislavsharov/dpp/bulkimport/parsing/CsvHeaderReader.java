package com.stanislavsharov.dpp.bulkimport.parsing;

import com.stanislavsharov.dpp.bulkimport.dto.CsvHeaderError;
import com.stanislavsharov.dpp.bulkimport.dto.CsvHeaderResult;
import org.apache.commons.csv.CSVException;
import org.apache.commons.csv.CSVFormat;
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
public class CsvHeaderReader {
    private static final CSVFormat FORMAT = CSVFormat.RFC4180.builder()
            .setIgnoreEmptyLines(false)
            .get();

    public CsvHeaderResult readHeaders(InputStream input) throws IOException {
        Objects.requireNonNull(input, "input cannot be null");
        try (var reader = new PushbackReader(new InputStreamReader(input,
                StandardCharsets.UTF_8.newDecoder()), 1)) {
            int firstCharacter = reader.read();
            if (firstCharacter != -1 && firstCharacter != '\uFEFF') {
                reader.unread(firstCharacter);
            }
            try (var parser = FORMAT.parse(reader)) {
                var records = parser.iterator();
                if (!records.hasNext()) {
                    return failure("EMPTY_FILE", "CSV file has no header record");
                }
                var record = records.next();
                List<String> headers = new ArrayList<>(record.size());
                List<CsvHeaderError> errors = new ArrayList<>();
                var seen = new HashSet<String>();
                for (int index = 0; index < record.size(); index++) {
                    String header = record.get(index).strip();
                    headers.add(header);
                    if (header.isEmpty()) {
                        errors.add(new CsvHeaderError("EMPTY_HEADER", index + 1,
                                "Column name must not be blank"));
                    } else if (!seen.add(header)) {
                        errors.add(new CsvHeaderError("DUPLICATE_HEADER", index + 1,
                                "Duplicate column name: " + header));
                    }
                }
                return new CsvHeaderResult(headers, errors);
            }
        } catch (UncheckedIOException exception) {
            return handleReadFailure(exception.getCause());
        } catch (IOException exception) {
            return handleReadFailure(exception);
        }
    }

    private CsvHeaderResult handleReadFailure(IOException exception) throws IOException {
        if (exception instanceof CharacterCodingException) {
            return failure("INVALID_ENCODING", "CSV file must use UTF-8 encoding");
        }
        if (exception instanceof CSVException) {
            return failure("MALFORMED_CSV", "CSV header contains invalid quoting or syntax");
        }
        throw exception;
    }

    private CsvHeaderResult failure(String code, String message) {
        return new CsvHeaderResult(List.of(), List.of(new CsvHeaderError(code, null, message)));
    }
}
