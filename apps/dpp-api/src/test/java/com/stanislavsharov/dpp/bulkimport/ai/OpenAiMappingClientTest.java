package com.stanislavsharov.dpp.bulkimport.ai;

import com.stanislavsharov.dpp.common.api.InvalidParameterException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class OpenAiMappingClientTest {
    private final JsonMapper mapper = JsonMapper.builder().build();
    private final Map<String, List<String>> columns = Map.of("SKU", List.of("BAT-1"), "Other", List.of("x"));
    private final List<String> fields = List.of("product.identifier", "product.name");
    private MockRestServiceServer server;
    private OpenAiMappingClient client;

    @BeforeEach
    void setup() {
        var builder = RestClient.builder().baseUrl("https://api.openai.com/v1");
        server = MockRestServiceServer.bindTo(builder).build();
        client = new OpenAiMappingClient(builder.build(), mapper, "test-model");
    }

    private String envelope(String json) {
        return mapper.writeValueAsString(Map.of("status", "completed", "output", List.of(
                Map.of("type", "reasoning", "summary", List.of()),
                Map.of("type", "message", "role", "assistant", "status", "completed", "content",
                        List.of(Map.of("type", "output_text", "text", json))))));
    }

    private void respond(String body) {
        server.expect(requestTo("https://api.openai.com/v1/responses"))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));
    }

    @Test
    void sendsStructuredRequestAndReturnsImmutableValidatedMapping() {
        server.expect(requestTo("https://api.openai.com/v1/responses"))
                .andExpect(method(org.springframework.http.HttpMethod.POST))
                .andExpect(jsonPath("$.store").value(false))
                .andExpect(jsonPath("$.model").value("test-model"))
                .andExpect(jsonPath("$.text.format.strict").value(true))
                .andExpect(jsonPath("$.max_output_tokens").value(4096))
                .andRespond(withSuccess(envelope("{\"suggestions\":[{\"source\":\"SKU\",\"target\":\"product.identifier\"}],\"unmappedHeaders\":[\"Other\"]}"), MediaType.APPLICATION_JSON));
        var result = client.suggest(columns, fields);
        assertEquals("SKU", result.suggestions().getFirst().source());
        assertEquals(List.of("Other"), result.unmappedHeaders());
        assertThrows(UnsupportedOperationException.class, () -> result.suggestions().clear());
        server.verify();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "not json", "null", "{}", "{\"suggestions\":null,\"unmappedHeaders\":[]}",
            "{\"suggestions\":[],\"unmappedHeaders\":[]}",
            "{\"suggestions\":[],\"unmappedHeaders\":[\"SKU\",\"Other\",\"Other\"]}",
            "{\"suggestions\":[],\"unmappedHeaders\":[\"SKU\",\"Other\",\"Invented\"]}",
            "{\"suggestions\":[{\"source\":\"SKU\",\"target\":\"invented\"}],\"unmappedHeaders\":[\"Other\"]}",
            "{\"suggestions\":[{\"source\":\"SKU\",\"target\":\"product.name\"},{\"source\":\"Other\",\"target\":\"product.name\"}],\"unmappedHeaders\":[]}",
            "{\"suggestions\":[{\"source\":\"SKU\",\"target\":\"product.name\"}],\"unmappedHeaders\":[\"SKU\",\"Other\"]}",
            "{\"suggestions\":[],\"unmappedHeaders\":[123,\"Other\"]}",
            "{\"suggestions\":[],\"unmappedHeaders\":[\"SKU\",\"Other\"]} {}"
    })
    void rejectsMalformedOrSemanticallyInvalidMapping(String output) {
        respond(envelope(output));
        assertEquals(502, assertThrows(ResponseStatusException.class, () -> client.suggest(columns, fields)).getStatusCode().value());
        server.verify();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"status\":\"incomplete\",\"output\":[]}",
            "{\"status\":\"completed\",\"output\":[]}",
            "{\"status\":\"completed\",\"output\":[{\"type\":\"message\",\"role\":\"assistant\",\"status\":\"completed\",\"content\":[{\"type\":\"refusal\",\"refusal\":\"No\"}]}]}"
    })
    void rejectsIncompleteMissingAndRefusedOutput(String body) {
        respond(body);
        assertEquals(502, assertThrows(ResponseStatusException.class, () -> client.suggest(columns, fields)).getStatusCode().value());
    }

    @Test
    void acceptsAllUnmapped() {
        respond(envelope("{\"suggestions\":[],\"unmappedHeaders\":[\"SKU\",\"Other\"]}"));
        assertTrue(client.suggest(columns, fields).suggestions().isEmpty());
    }

    @Test
    void rejectsInvalidInputBeforeHttpCall() {
        assertThrows(InvalidParameterException.class, () -> client.suggest(null, fields));
        assertThrows(InvalidParameterException.class, () -> client.suggest(columns, List.of("x", "x")));
        assertThrows(InvalidParameterException.class, () -> client.suggest(Map.of("", List.of()), fields));
        assertThrows(InvalidParameterException.class, () -> client.suggest(Map.of("SKU", Collections.nCopies(11, "x")), fields));
        assertThrows(InvalidParameterException.class, () -> client.suggest(Map.of("SKU", List.of("x".repeat(100001))), fields));
        server.verify();
    }

    @Test
    void missingKeyDoesNotPreventConstructionButRejectsUse() {
        var unconfigured = new OpenAiMappingClient(RestClient.builder(), mapper, "", "test-model");
        assertEquals(503, assertThrows(ResponseStatusException.class, () -> unconfigured.suggest(columns, fields)).getStatusCode().value());
    }

    @ParameterizedTest
    @ValueSource(ints = {401, 429, 500})
    void translatesProviderHttpErrorsWithoutExposingBody(int status) {
        server.expect(requestTo("https://api.openai.com/v1/responses"))
                .andRespond(withStatus(HttpStatus.valueOf(status)).body("sensitive provider details"));
        var error = assertThrows(ResponseStatusException.class, () -> client.suggest(columns, fields));
        assertEquals(status == 401 ? 502 : 503, error.getStatusCode().value());
        assertFalse(error.getMessage().contains("sensitive"));
        assertNull(error.getCause());
    }
}
