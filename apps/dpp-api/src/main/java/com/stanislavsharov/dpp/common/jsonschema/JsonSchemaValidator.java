package com.stanislavsharov.dpp.common.jsonschema;

import com.networknt.schema.*;
import com.networknt.schema.Error;
import com.networknt.schema.dialect.Dialects;

import com.stanislavsharov.dpp.common.api.InvalidParameterException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Component
public class JsonSchemaValidator {
    private final JsonMapper mapper;
    private final SchemaRegistry registry =
            SchemaRegistry.withDialect(Dialects.getDraft202012());

    public JsonSchemaValidator(JsonMapper mapper){
        this.mapper = mapper;
    }

    public void validateDefinition (Map<String, Object> definition) {
        if (definition == null) {
            throw new InvalidParameterException(
                    "Schema definition cannot be null"
            );
        }

        Schema metaSchema = registry.getSchema(
                SchemaLocation.of(Dialects.getDraft202012().getId())
        );

        String definitionJson = mapper.writeValueAsString(definition);
        List<Error> errors =
                metaSchema.validate(definitionJson, InputFormat.JSON);

        if (!errors.isEmpty()) {
            Error firstError = errors.get(0);

            throw new InvalidParameterException(
                    "Invalid JSON Schema: " + firstError.getMessage()
            );
        }
    }

    public ValidationResult validateData (Map<String, Object> definition, Map<String, Object> data) {

        if (definition == null || data == null) {
            throw new InvalidParameterException(
                    "Schema and data cannot be null"
            );
        }
        String schemaJson = mapper.writeValueAsString(definition);
        String dataJson = mapper.writeValueAsString(data);



        Schema compiledSchema = registry.getSchema(schemaJson, InputFormat.JSON);

        List<Error> libraryErrors = compiledSchema.validate(dataJson, InputFormat.JSON );
        List<ValidationError> errors = libraryErrors.stream().map(error -> new ValidationError(
                        error.getInstanceLocation().toString(),
                        error.getKeyword(),
                        error.getMessage()
                ))
                .toList();

        return new ValidationResult( errors.isEmpty(), errors);

    }
}
