package com.demo.trucking.controller;

import com.demo.trucking.dto.AssignmentRequest;
import com.demo.trucking.dto.CreateUserRequest;
import com.demo.trucking.model.Role;
import com.demo.trucking.repository.ContainerRepository;
import com.demo.trucking.service.AccountService;
import com.demo.trucking.service.NotificationService;
import com.demo.trucking.service.TruckingService;
import java.time.Instant;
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
import static org.hamcrest.Matchers.contains;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class MilestoneNotificationIntegrationTest {
    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private AccountService accounts;
    @Autowired
    private TruckingService trucking;
    @Autowired
    private NotificationService notifications;
    @Autowired
    private ContainerRepository containers;

    @Test
    void milestonesValidateTransitionsAndPersistEtaAndActorMetadata() throws Exception {
        MockHttpSession admin = login("admin@test.local", "TestOnly-Admin-Password-27!");
        Instant currentEta = Instant.now().plusSeconds(7200);
        Instant etaLastUpdated = Instant.now().minusSeconds(60);
        containers.findById("CTR-1013").orElseThrow()
                .updateEta(currentEta, etaLastUpdated, "DISPATCHER");

        mockMvc.perform(post("/api/v1/containers/CTR-1013/milestones").with(csrf()).session(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"milestone\":\"RELEASED\",\"etaAt\":null}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.containerId").value("CTR-1013"))
                .andExpect(jsonPath("$.status").value("READY_FOR_PICKUP"))
                .andExpect(jsonPath("$.milestone").value("RELEASED"))
                .andExpect(jsonPath("$.source").value("ADMIN"))
                .andExpect(jsonPath("$.actorRole").doesNotExist());
        mockMvc.perform(get("/api/v1/containers/CTR-1013").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.etaAt").value(currentEta.toString()))
                .andExpect(jsonPath("$.etaUpdatedAt").value(etaLastUpdated.toString()))
                .andExpect(jsonPath("$.etaSource").value("DISPATCHER"));
        accounts.createUser(new CreateUserRequest("acme-shipment@test.local", "Customer-Test-Password-27!",
                Role.CUSTOMER_READ_ONLY, null, "Acme Imports"));
        MockHttpSession customer = login("acme-shipment@test.local", "Customer-Test-Password-27!");
        mockMvc.perform(get("/api/v1/customer/shipments").session(customer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.containerNumber == 'TGHU0123468')].etaSource")
                        .value(contains("DISPATCHER")));
    }

    @Test
    void delayRequiresNoteAndFutureEtaAndKeepsTransitStatus() throws Exception {
        MockHttpSession admin = login("admin@test.local", "TestOnly-Admin-Password-27!");
        String futureEta = Instant.now().plusSeconds(3600).toString();

        mockMvc.perform(post("/api/v1/containers/CTR-1014/milestones").with(csrf()).session(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"milestone\":\"DELAYED\",\"note\":\"Waiting\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/v1/containers/CTR-1014/milestones").with(csrf()).session(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"milestone\":\"DELAYED\",\"note\":\"  \",\"etaAt\":\""
                                + futureEta + "\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/v1/containers/CTR-1014/milestones").with(csrf()).session(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"milestone\":\"DELAYED\",\"note\":\"Terminal backlog\",\"etaAt\":\""
                                + futureEta + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("IN_TRANSIT"))
                .andExpect(jsonPath("$.milestone").value("DELAYED"))
                .andExpect(jsonPath("$.note").value("Terminal backlog"));
        mockMvc.perform(get("/api/v1/containers/CTR-1014").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_TRANSIT"))
                .andExpect(jsonPath("$.etaAt").value(futureEta))
                .andExpect(jsonPath("$.etaSource").value("ADMIN"));

        mockMvc.perform(post("/api/v1/containers/CTR-1014/milestones").with(csrf()).session(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"milestone\":\"RELEASED\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void transporterOperatorCanOnlyUpdateAssignedContainersAndCannotRelease() throws Exception {
        trucking.assign(new AssignmentRequest("CTR-1001", "TRK-21", "DRV-71", null));
        accounts.createUser(new CreateUserRequest("operator-f6@test.local", "Operator-Test-Password-27!",
                Role.TRANSPORTER_OPERATOR, "TRN-COASTAL", null));
        MockHttpSession operator = login("operator-f6@test.local", "Operator-Test-Password-27!");

        mockMvc.perform(post("/api/v1/containers/CTR-1001/milestones").with(csrf()).session(operator)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"milestone\":\"RELEASED\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/containers/CTR-1001/milestones").with(csrf()).session(operator)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"milestone\":\"IN_TRANSIT\",\"etaAt\":\""
                                + Instant.now().plusSeconds(3600) + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.source").value("TRANSPORTER_OPERATOR"));
        mockMvc.perform(post("/api/v1/containers/CTR-1002/milestones").with(csrf()).session(operator)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"milestone\":\"IN_TRANSIT\",\"etaAt\":\""
                                + Instant.now().plusSeconds(3600) + "\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void preferencesAreCustomerScopedAndOptInCreatesPendingOutboxWithoutRecipientLeak() throws Exception {
        accounts.createUser(new CreateUserRequest("acme-optin@test.local", "Customer-Test-Password-27!",
                Role.CUSTOMER_READ_ONLY, null, "Acme Imports"));
        accounts.createUser(new CreateUserRequest("acme-default@test.local", "Customer-Test-Password-27!",
                Role.CUSTOMER_READ_ONLY, null, "Acme Imports"));
        MockHttpSession customer = login("acme-optin@test.local", "Customer-Test-Password-27!");
        MockHttpSession admin = login("admin@test.local", "TestOnly-Admin-Password-27!");

        mockMvc.perform(get("/api/v1/customer/notification-preferences").session(customer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.emailEnabled").value(false));
        mockMvc.perform(put("/api/v1/customer/notification-preferences").with(csrf()).session(customer)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/v1/containers/CTR-1010/milestones").with(csrf()).session(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"milestone\":\"RELEASED\"}"))
                .andExpect(status().isCreated());
        mockMvc.perform(get("/api/v1/admin/notification-deliveries").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
        mockMvc.perform(put("/api/v1/customer/notification-preferences").with(csrf()).session(customer)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"emailEnabled\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.emailEnabled").value(true));
        mockMvc.perform(post("/api/v1/containers/CTR-1013/milestones").with(csrf()).session(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"milestone\":\"RELEASED\"}"))
                .andExpect(status().isCreated());
        mockMvc.perform(put("/api/v1/customer/notification-preferences").with(csrf()).session(customer)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"emailEnabled\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.emailEnabled").value(false));
        mockMvc.perform(post("/api/v1/containers/CTR-1016/milestones").with(csrf()).session(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"milestone\":\"DELAYED\",\"note\":\"Gate queue\",\"etaAt\":\""
                                + Instant.now().plusSeconds(3600) + "\"}"))
                .andExpect(status().isCreated());

        notifications.deliverPending();
        mockMvc.perform(get("/api/v1/admin/notification-deliveries").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].containerNumber").value("TGHU0123468"))
                .andExpect(jsonPath("$[0].milestone").value("RELEASED"))
                .andExpect(jsonPath("$[0].status").value("CANCELLED"))
                .andExpect(jsonPath("$[0].attempts").value(0))
                .andExpect(jsonPath("$[0].recipientEmail").doesNotExist())
                .andExpect(jsonPath("$[0].customerName").doesNotExist())
                .andExpect(jsonPath("$[0].shipmentReference").doesNotExist());
        mockMvc.perform(get("/api/v1/admin/notification-deliveries").session(customer))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/customer/notification-preferences").session(admin))
                .andExpect(status().isForbidden());
    }

    private MockHttpSession login(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf()).param("email", email).param("password", password))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }
}
