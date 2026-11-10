package com.stanislavsharov.dpp.bulkimport.storage;

import java.io.IOException;
import java.io.InputStream;

public interface ImportFileStorage {

    String save(InputStream input) throws IOException;

    InputStream open(String fileReference) throws IOException;

    void delete(String fileReference) throws IOException;
}
