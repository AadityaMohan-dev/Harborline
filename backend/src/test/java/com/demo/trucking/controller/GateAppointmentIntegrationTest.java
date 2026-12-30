package com.demo.trucking.controller;

import com.demo.trucking.dto.AssignmentRequest;
import com.demo.trucking.dto.AssignmentResponse;
import com.demo.trucking.dto.CreateUserRequest;
import com.demo.trucking.model.Role;
import com.demo.trucking.service.AccountService;
import com.demo.trucking.service.TruckingService;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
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

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class GateAppointmentIntegrationTest {
    private static final String TEST_PASSWORD = "Gate-Test-Password-27!";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private AccountService accounts;
    @Autowired
    private TruckingService trucking;

    @Test
    void createsListsAndCancelsAppointmentsAndReleasesCapacity() throws Exception {
        MockHttpSession admin = login("admin@test.local", "TestOnly-Admin-Password-27!");
        AssignmentResponse assignment = coastalAssignment();
        Instant start = futureStart();
        String windowId = createWindow(admin, "JNPA", "GATE-1", start, 2);

        MvcResult created = mockMvc.perform(post("/api/v1/appointments").with(csrf()).session(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(appointmentRequest(assignment.id(), windowId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.assignmentId").value(assignment.id()))
                .andExpect(jsonPath("$.containerId").value("CTR-1001"))
                .andExpect(jsonPath("$.containerNumber").value("TGHU0123456"))
                .andExpect(jsonPath("$.transporterId").value("TRN-COASTAL"))
                .andExpect(jsonPath("$.gateWindowId").value(windowId))
                .andExpect(jsonPath("$.status").value("BOOKED"))
                .andExpect(jsonPath("$.bookedBy").value("admin@test.local"))
                .andExpect(jsonPath("$.bookedAt").isNotEmpty())
                .andReturn();
        String appointmentId = json(created, "id");

        mockMvc.perform(get("/api/v1/appointments").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(appointmentId));
        mockMvc.perform(get("/api/v1/gate-windows").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(windowId))
                .andExpect(jsonPath("$[0].bookedCount").value(1))
                .andExpect(jsonPath("$[0].remainingCapacity").value(1));

        mockMvc.perform(delete("/api/v1/appointments/" + appointmentId).with(csrf()).session(admin))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/appointments").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
        mockMvc.perform(get("/api/v1/gate-windows").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].bookedCount").value(0))
                .andExpect(jsonPath("$[0].remainingCapacity").value(2));
        mockMvc.perform(delete("/api/v1/appointments/" + appointmentId).with(csrf()).session(admin))
                .andExpect(status().isConflict());
    }

    @Test
    void validatesWindowRulesAndEnforcesAppointmentCapacityAndUniqueness() throws Exception {
        MockHttpSession admin = login("admin@test.local", "TestOnly-Admin-Password-27!");
        Instant start = futureStart();

        mockMvc.perform(post("/api/v1/gate-windows").with(csrf()).session(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(windowRequest("JNPA", "GATE-1", start, start.plus(30, ChronoUnit.MINUTES), 0)))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/v1/gate-windows").with(csrf()).session(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(windowRequest("JNPA", "GATE-1", start, start.plus(30, ChronoUnit.MINUTES), 201)))
                .andExpect(status().isBadRequest());
        createWindow(admin, "JNPA", "GATE-2", start, 200);
        mockMvc.perform(post("/api/v1/gate-windows").with(csrf()).session(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(windowRequest("JNPA", "GATE-1", start, start.plus(29, ChronoUnit.MINUTES), 1)))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/v1/gate-windows").with(csrf()).session(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(windowRequest("JNPA", "GATE-1", Instant.now().minusSeconds(1),
                                Instant.now().plusSeconds(1799), 1)))
                .andExpect(status().isBadRequest());

        String windowId = createWindow(admin, "JNPA", "GATE-1", start, 1);
        mockMvc.perform(post("/api/v1/gate-windows").with(csrf()).session(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(windowRequest("JNPA", "GATE-1", start.plus(15, ChronoUnit.MINUTES),
                                start.plus(45, ChronoUnit.MINUTES), 1)))
                .andExpect(status().isConflict());

        AssignmentResponse firstAssignment = coastalAssignment();
        AssignmentResponse secondAssignment = metroAssignment();
        String appointment = appointmentRequest(firstAssignment.id(), windowId);
        mockMvc.perform(post("/api/v1/appointments").with(csrf()).session(admin)
                        .contentType(MediaType.APPLICATION_JSON).content(appointment))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/v1/appointments").with(csrf()).session(admin)
                        .contentType(MediaType.APPLICATION_JSON).content(appointment))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/api/v1/appointments").with(csrf()).session(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(appointmentRequest(secondAssignment.id(), windowId)))
                .andExpect(status().isConflict());
    }

    @Test
    void enforcesDispatcherOperatorAndNonBookingRoleScopes() throws Exception {
        AssignmentResponse ownAssignment = coastalAssignment();
        AssignmentResponse otherAssignment = metroAssignment();
        accounts.createUser(new CreateUserRequest("dispatcher@gate.test", TEST_PASSWORD,
                Role.DISPATCHER, null, null));
        accounts.createUser(new CreateUserRequest("operator@gate.test", TEST_PASSWORD,
                Role.TRANSPORTER_OPERATOR, "TRN-COASTAL", null));
        accounts.createUser(new CreateUserRequest("fleet@gate.test", TEST_PASSWORD,
                Role.FLEET_MANAGER, null, null));
        accounts.createUser(new CreateUserRequest("customer@gate.test", TEST_PASSWORD,
                Role.CUSTOMER_READ_ONLY, null, "Acme Imports"));

        MockHttpSession dispatcher = login("dispatcher@gate.test", TEST_PASSWORD);
        Instant start = futureStart();
        String windowId = createWindow(dispatcher, "JNPA", "GATE-2", start, 3);
        MvcResult otherBooking = mockMvc.perform(post("/api/v1/appointments").with(csrf()).session(dispatcher)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(appointmentRequest(otherAssignment.id(), windowId)))
                .andExpect(status().isCreated())
                .andReturn();
        String otherAppointmentId = json(otherBooking, "id");

        MockHttpSession operator = login("operator@gate.test", TEST_PASSWORD);
        mockMvc.perform(get("/api/v1/gate-windows").session(operator))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].capacity").value(3));
        mockMvc.perform(post("/api/v1/gate-windows").with(csrf()).session(operator)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(windowRequest("JNPA", "GATE-3", start,
                                start.plus(30, ChronoUnit.MINUTES), 1)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/appointments").session(operator))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
        mockMvc.perform(post("/api/v1/appointments").with(csrf()).session(operator)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(appointmentRequest(otherAssignment.id(), windowId)))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/v1/appointments/" + otherAppointmentId).with(csrf()).session(operator))
                .andExpect(status().isNotFound());

        MvcResult ownBooking = mockMvc.perform(post("/api/v1/appointments").with(csrf()).session(operator)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(appointmentRequest(ownAssignment.id(), windowId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.transporterId").value("TRN-COASTAL"))
                .andReturn();
        String ownAppointmentId = json(ownBooking, "id");
        mockMvc.perform(get("/api/v1/appointments").session(operator))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(ownAppointmentId));
        mockMvc.perform(delete("/api/v1/appointments/" + ownAppointmentId).with(csrf()).session(operator))
                .andExpect(status().isNoContent());

        for (String email : new String[] {"fleet@gate.test", "customer@gate.test"}) {
            MockHttpSession restricted = login(email, TEST_PASSWORD);
            mockMvc.perform(get("/api/v1/gate-windows").session(restricted))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/v1/appointments").session(restricted))
                    .andExpect(status().isForbidden());
            mockMvc.perform(post("/api/v1/appointments").with(csrf()).session(restricted)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(appointmentRequest(ownAssignment.id(), windowId)))
                    .andExpect(status().isForbidden());
        }
    }

    private AssignmentResponse coastalAssignment() {
        return trucking.assign(new AssignmentRequest("CTR-1001", "TRK-21", "DRV-71", null));
    }

    private AssignmentResponse metroAssignment() {
        return trucking.assign(new AssignmentRequest("CTR-1002", "TRK-23", "DRV-73", "test override"));
    }

    private String createWindow(MockHttpSession session, String location, String gate, Instant start, int capacity)
            throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/gate-windows").with(csrf()).session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(windowRequest(location, gate, start, start.plus(30, ChronoUnit.MINUTES), capacity)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.capacity").value(capacity))
                .andExpect(jsonPath("$.bookedCount").value(0))
                .andExpect(jsonPath("$.remainingCapacity").value(capacity))
                .andReturn();
        return json(result, "id");
    }

    private MockHttpSession login(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login").with(csrf())
                        .param("email", email).param("password", password))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private String json(MvcResult result, String field) throws Exception {
        return new com.fasterxml.jackson.databind.ObjectMapper().readTree(result.getResponse().getContentAsString())
                .get(field).asText();
    }

    private String windowRequest(String location, String gate, Instant start, Instant end, int capacity) {
        return "{\"locationCode\":\"" + location + "\",\"gateCode\":\"" + gate
                + "\",\"startsAt\":\"" + start + "\",\"endsAt\":\"" + end
                + "\",\"capacity\":" + capacity + "}";
    }

    private String appointmentRequest(String assignmentId, String windowId) {
        return "{\"assignmentId\":\"" + assignmentId + "\",\"gateWindowId\":\"" + windowId + "\"}";
    }

    private Instant futureStart() {
        return Instant.now().plus(2, ChronoUnit.HOURS).truncatedTo(ChronoUnit.SECONDS);
    }
}
