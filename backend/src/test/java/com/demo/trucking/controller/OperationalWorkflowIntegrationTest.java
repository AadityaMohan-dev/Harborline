package com.demo.trucking.controller;

import com.demo.trucking.dto.CreateUserRequest;
import com.demo.trucking.model.Role;
import com.demo.trucking.service.AccountService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class OperationalWorkflowIntegrationTest {
    private static final String ADMIN_PASSWORD = "TestOnly-Admin-Password-27!";
    private static final String CUSTOMER_PASSWORD = "Workflow-Test-Password-27!";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private AccountService accounts;

    @Test
    void followsShipmentFromReleaseThroughDispatchAndDeliveryVisibility() throws Exception {
        MockHttpSession admin = login("admin@test.local", ADMIN_PASSWORD);
        accounts.createUser(new CreateUserRequest("metro-workflow@test.local", CUSTOMER_PASSWORD,
                Role.CUSTOMER_READ_ONLY, null, "Metro Retail"));
        accounts.createUser(new CreateUserRequest("dispatcher-workflow@test.local", CUSTOMER_PASSWORD,
                Role.DISPATCHER, null, null));
        MockHttpSession customer = login("metro-workflow@test.local", CUSTOMER_PASSWORD);
        MockHttpSession dispatcher = login("dispatcher-workflow@test.local", CUSTOMER_PASSWORD);

        mockMvc.perform(get("/api/v1/containers/CTR-1009").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AWAITING_RELEASE"));

        mockMvc.perform(post("/api/v1/containers/CTR-1009/milestones").with(csrf()).session(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("milestone", "RELEASED"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("READY_FOR_PICKUP"));

        MvcResult matches = mockMvc.perform(get("/api/v1/containers/CTR-1009/matches").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].truckId").isNotEmpty())
                .andReturn();
        JsonNode topMatch = objectMapper.readTree(matches.getResponse().getContentAsString()).get(0);
        MvcResult assignment = mockMvc.perform(post("/api/v1/assignments").with(csrf()).session(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of(
                                "containerId", "CTR-1009",
                                "truckId", topMatch.get("truckId").asText(),
                                "driverId", topMatch.get("driverId").asText()))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andReturn();
        String assignmentId = objectMapper.readTree(assignment.getResponse().getContentAsString())
                .get("id").asText();

        Instant gateStart = Instant.now().plus(2, ChronoUnit.HOURS).truncatedTo(ChronoUnit.SECONDS);
        MvcResult gateWindow = mockMvc.perform(post("/api/v1/gate-windows").with(csrf()).session(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of(
                                "locationCode", "JNPA",
                                "gateCode", "E2E-GATE",
                                "startsAt", gateStart,
                                "endsAt", gateStart.plus(30, ChronoUnit.MINUTES),
                                "capacity", 1))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.remainingCapacity").value(1))
                .andReturn();
        String gateWindowId = objectMapper.readTree(gateWindow.getResponse().getContentAsString())
                .get("id").asText();

        mockMvc.perform(post("/api/v1/appointments").with(csrf()).session(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("assignmentId", assignmentId, "gateWindowId", gateWindowId))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("BOOKED"))
                .andExpect(jsonPath("$.containerId").value("CTR-1009"));

        Instant eta = Instant.now().plus(4, ChronoUnit.HOURS).truncatedTo(ChronoUnit.SECONDS);
        mockMvc.perform(post("/api/v1/containers/CTR-1009/milestones").with(csrf()).session(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("milestone", "IN_TRANSIT", "etaAt", eta))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("IN_TRANSIT"));
        mockMvc.perform(get("/api/v1/customer/shipments").session(customer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.shipmentReference == 'SHP-88209')].status")
                        .value(org.hamcrest.Matchers.contains("IN_TRANSIT")))
                .andExpect(jsonPath("$[?(@.shipmentReference == 'SHP-88209')].etaAt")
                        .value(org.hamcrest.Matchers.contains(eta.toString())));

        mockMvc.perform(post("/api/v1/containers/CTR-1009/milestones").with(csrf()).session(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("milestone", "DELIVERED"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DELIVERED"));
        mockMvc.perform(get("/api/v1/customer/shipments").session(customer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.shipmentReference == 'SHP-88209')].status")
                        .value(org.hamcrest.Matchers.contains("DELIVERED")));
        mockMvc.perform(get("/api/v1/containers/CTR-1009/events").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[1].milestone").value("RELEASED"))
                .andExpect(jsonPath("$[2].milestone").value("IN_TRANSIT"))
                .andExpect(jsonPath("$[3].milestone").value("DELIVERED"));
        mockMvc.perform(get("/api/v1/reports/operations").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalContainers").value(42))
                .andExpect(jsonPath("$.transit.completedTrips").value(1))
                .andExpect(jsonPath("$.transit.averageHours").isNumber())
                .andExpect(jsonPath("$.transporterActivity[0].confirmedAssignments").value(1))
                .andExpect(jsonPath("$.transporterActivity[0].deliveredAssignments").value(1))
                .andExpect(jsonPath("$.unavailableMetrics[0].metric").value("DETENTION_COST"));
        mockMvc.perform(get("/api/v1/reports/operations").session(customer))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/reports/operations").session(dispatcher))
                .andExpect(status().isOk());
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
