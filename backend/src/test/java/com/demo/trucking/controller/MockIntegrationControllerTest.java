package com.demo.trucking.controller;

import com.demo.trucking.dto.CreateUserRequest;
import com.demo.trucking.model.Role;
import com.demo.trucking.service.AccountService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class MockIntegrationControllerTest {
    private static final String ADMIN_PASSWORD = "TestOnly-Admin-Password-27!";
    private static final String CUSTOMER_PASSWORD = "Mock-Integration-Customer-27!";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private AccountService accounts;

    @Test
    void acceptsIdempotentAndOutOfOrderExternalEvents() throws Exception {
        MockHttpSession admin = login("admin@test.local", ADMIN_PASSWORD);
        accounts.createUser(new CreateUserRequest("mock-customer@test.local", CUSTOMER_PASSWORD,
                Role.CUSTOMER_READ_ONLY, null, "Metro Retail"));
        MockHttpSession customer = login("mock-customer@test.local", CUSTOMER_PASSWORD);
        Instant occurredAt = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        Map<String, Object> statusEvent = Map.of(
                "sourceSystem", "CFS",
                "sourceEventId", "cfs-event-001",
                "containerNumber", "TGHU0123465",
                "status", "READY_FOR_PICKUP",
                "locationCode", "CFS-01",
                "locationName", "Mumbai CFS",
                "locationType", "CFS",
                "occurredAt", occurredAt);

        mockMvc.perform(post("/api/v1/integrations/mock/status-events").with(csrf()).session(customer)
                        .contentType(MediaType.APPLICATION_JSON).content(json(statusEvent)))
                .andExpect(status().isForbidden());

        MvcResult first = mockMvc.perform(post("/api/v1/integrations/mock/status-events")
                        .with(csrf()).session(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(json(statusEvent)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.event.source").value("CFS"))
                .andExpect(jsonPath("$.duplicate").value(false))
                .andExpect(jsonPath("$.currentStateUpdated").value(true))
                .andReturn();
        String eventId = objectMapper.readTree(first.getResponse().getContentAsString())
                .path("event").path("id").asText();

        mockMvc.perform(post("/api/v1/integrations/mock/status-events")
                        .with(csrf()).session(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(json(statusEvent)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.event.id").value(eventId))
                .andExpect(jsonPath("$.duplicate").value(true))
                .andExpect(jsonPath("$.currentStateUpdated").value(false));

        Map<String, Object> reusedEventId = Map.of(
                "sourceSystem", "CFS",
                "sourceEventId", "cfs-event-001",
                "containerNumber", "TGHU0123466",
                "status", "READY_FOR_PICKUP",
                "locationCode", "CFS-02",
                "locationName", "Another CFS",
                "locationType", "CFS",
                "occurredAt", occurredAt);
        mockMvc.perform(post("/api/v1/integrations/mock/status-events")
                        .with(csrf()).session(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(json(reusedEventId)))
                .andExpect(status().isConflict());

        Map<String, Object> lateEvent = Map.of(
                "sourceSystem", "ICD",
                "sourceEventId", "icd-event-001",
                "containerNumber", "TGHU0123465",
                "status", "AT_CFS",
                "locationCode", "ICD-01",
                "locationName", "Old ICD Status",
                "locationType", "ICD",
                "occurredAt", occurredAt.minus(1, ChronoUnit.HOURS));
        mockMvc.perform(post("/api/v1/integrations/mock/status-events")
                        .with(csrf()).session(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(json(lateEvent)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.currentStateUpdated").value(false));

        mockMvc.perform(get("/api/v1/containers/CTR-1010").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("READY_FOR_PICKUP"))
                .andExpect(jsonPath("$.location.code").value("CFS-01"))
                .andExpect(jsonPath("$.statusSource").value("CFS"));

        MvcResult history = mockMvc.perform(get("/api/v1/containers/CTR-1010/events").session(admin))
                .andExpect(status().isOk())
                .andReturn();
        int matchingEvents = 0;
        for (JsonNode event : objectMapper.readTree(history.getResponse().getContentAsString())) {
            if (eventId.equals(event.path("id").asText())) {
                matchingEvents++;
            }
        }
        assertEquals(1, matchingEvents);
    }

    private MockHttpSession login(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login").with(csrf())
                        .param("email", email).param("password", password))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private String json(Object value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }
}
