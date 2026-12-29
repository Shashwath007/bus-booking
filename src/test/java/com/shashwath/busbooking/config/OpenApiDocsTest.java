package com.shashwath.busbooking.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

// Its own database, because a second application context would recreate the tables of the shared one.
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:openapi")
@AutoConfigureMockMvc
class OpenApiDocsTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void everyOperationIsDocumentedWithItsSuccessStatus() throws Exception {
        JsonNode docs = loadDocs();

        Map<String, List<String>> successStatuses = new TreeMap<>();
        operationsOf(docs).forEach((name, operation) -> {
            List<String> statuses = new ArrayList<>();
            operation.get("responses").fieldNames().forEachRemaining(statuses::add);
            statuses.remove("default");
            successStatuses.put(name, statuses);
        });

        assertThat(docs.at("/info/title").asText()).isEqualTo("Bus Booking API");
        assertThat(successStatuses).containsExactlyInAnyOrderEntriesOf(Map.ofEntries(
                Map.entry("GET /api/health", List.of("200")),
                Map.entry("POST /api/buses", List.of("201")),
                Map.entry("GET /api/buses", List.of("200")),
                Map.entry("POST /api/routes", List.of("201")),
                Map.entry("GET /api/routes", List.of("200")),
                Map.entry("POST /api/trips", List.of("201")),
                Map.entry("GET /api/trips", List.of("200")),
                Map.entry("GET /api/trips/{tripId}/seats", List.of("200")),
                Map.entry("POST /api/trips/{tripId}/seats/{seatNumber}/hold", List.of("201")),
                Map.entry("DELETE /api/trips/{tripId}/seats/{seatNumber}/hold", List.of("204")),
                Map.entry("POST /api/bookings", List.of("201")),
                Map.entry("POST /api/bookings/{reference}/cancel", List.of("200")),
                Map.entry("POST /api/bookings/search", List.of("200"))));
    }

    @Test
    void everyOperationDocumentsTheErrorFormat() throws Exception {
        JsonNode docs = loadDocs();

        assertThat(operationsOf(docs)).isNotEmpty().allSatisfy((name, operation) ->
                assertThat(operation.at("/responses/default/content/application~1json/schema/$ref").asText())
                        .isEqualTo("#/components/schemas/ApiError"));
        assertThat(docs.at("/components/schemas/ApiError/properties").fieldNames()).toIterable()
                .containsExactlyInAnyOrder("timestamp", "status", "error", "message", "path", "fieldErrors");
    }

    @Test
    void swaggerPageIsAvailable() throws Exception {
        mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
    }

    private JsonNode loadDocs() throws Exception {
        return objectMapper.readTree(mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray());
    }

    private static Map<String, JsonNode> operationsOf(JsonNode docs) {
        Map<String, JsonNode> operations = new TreeMap<>();
        docs.get("paths").properties().forEach(path -> path.getValue().properties().forEach(operation -> {
            String method = operation.getKey().toUpperCase(Locale.ROOT);
            operations.put(method + " " + path.getKey(), operation.getValue());
        }));
        return operations;
    }
}
