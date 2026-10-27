
CREATE TABLE passport_schema_versions (
                                          id UUID PRIMARY KEY,
                                          schema_id UUID NOT NULL REFERENCES passport_schemas(id),
                                          version_number INTEGER NOT NULL,
                                          schema_definition JSONB NOT NULL,
                                          created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

                                          CONSTRAINT uq_passport_schema_versions_schema_number
                                              UNIQUE (schema_id, version_number),

                                          CONSTRAINT ck_passport_schema_versions_number_positive
                                              CHECK (version_number > 0),

                                          CONSTRAINT ck_passport_schema_versions_definition_object
                                              CHECK (jsonb_typeof(schema_definition) = 'object')
);
