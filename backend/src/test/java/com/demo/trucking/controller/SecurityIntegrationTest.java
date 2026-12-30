package com.demo.trucking.controller;

import com.demo.trucking.dto.CreateUserRequest;
import com.demo.trucking.model.AppUser;
import com.demo.trucking.model.Role;
import com.demo.trucking.repository.AppUserRepository;
import com.demo.trucking.security.AppUserPrincipal;
import com.demo.trucking.service.AccountService;
import com.demo.trucking.service.TruckingService;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class SecurityIntegrationTest {
    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private AccountService accounts;
    @Autowired
    private TruckingService trucking;
    @Autowired
    private AppUserRepository users;

    @Test
    void protectedApiRequiresAuthenticationAndCsrfEndpointIsPublic() throws Exception {
        mockMvc.perform(get("/api/v1/containers"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Authentication required"));

        mockMvc.perform(get("/api/v1/auth/csrf"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    void localLoginCreatesSessionAndLogoutInvalidatesIt() throws Exception {
        MockHttpSession session = login("admin@test.local", "TestOnly-Admin-Password-27!", "ADMIN");

        mockMvc.perform(get("/api/v1/auth/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("admin@test.local"))
                .andExpect(jsonPath("$.role").value("ADMIN"));

        mockMvc.perform(post("/api/v1/auth/logout").with(csrf()).session(session))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/auth/me").session(session))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void transporterOperatorOnlySeesOwnFleetAndAssignedJobs() throws Exception {
        trucking.assign(new com.demo.trucking.dto.AssignmentRequest("CTR-1001", "TRK-21", "DRV-71", null));
        accounts.createUser(new CreateUserRequest("operator@test.local", "Operator-Test-Password-27!",
                Role.TRANSPORTER_OPERATOR, "TRN-COASTAL", null));
        MockHttpSession session = login("operator@test.local", "Operator-Test-Password-27!",
                "TRANSPORTER_OPERATOR");

        mockMvc.perform(get("/api/v1/transporters").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value("TRN-COASTAL"));
        mockMvc.perform(get("/api/v1/transporters/TRN-COASTAL/vehicles").session(session))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/transporters/TRN-WESTERN/vehicles").session(session))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/containers").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value("CTR-1001"));
        mockMvc.perform(get("/api/v1/containers/CTR-1002").session(session))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/containers/CTR-1001/matches").session(session))
                .andExpect(status().isForbidden());
    }

    @Test
    void customerOnlyGetsStatusAndEtaForItsOwnShipments() throws Exception {
        accounts.createUser(new CreateUserRequest("customer@test.local", "Customer-Test-Password-27!",
                Role.CUSTOMER_READ_ONLY, null, "Acme Imports"));
        MockHttpSession session = login("customer@test.local", "Customer-Test-Password-27!",
                "CUSTOMER_READ_ONLY");

        mockMvc.perform(get("/api/v1/customer/shipments").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(14)))
                .andExpect(jsonPath("$[0].shipmentReference").value("SHP-88201"))
                .andExpect(jsonPath("$[0].statusSource").doesNotExist())
                .andExpect(jsonPath("$[0].location").doesNotExist());
        mockMvc.perform(get("/api/v1/containers").session(session))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminUserCreationRequiresCsrfAndNeverReturnsPasswordHash() throws Exception {
        MockHttpSession session = login("admin@test.local", "TestOnly-Admin-Password-27!", "ADMIN");
        String request = """
                {"email":"new-dispatcher@test.local","password":"New-Dispatcher-Password-27!",
                 "role":"DISPATCHER"}
                """;

        mockMvc.perform(post("/api/v1/admin/users").session(session)
                        .contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/admin/users").with(csrf()).session(session)
                        .contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("new-dispatcher@test.local"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void disablingAnAccountRevokesItsExistingSessionOnTheNextRequest() throws Exception {
        var operator = accounts.createUser(new CreateUserRequest("operator@test.local",
                "Operator-Test-Password-27!", Role.TRANSPORTER_OPERATOR, "TRN-COASTAL", null));
        MockHttpSession session = login("operator@test.local", "Operator-Test-Password-27!",
                "TRANSPORTER_OPERATOR");
        AppUser admin = users.findByEmailKey("admin@test.local").orElseThrow();

        accounts.disableUser(operator.id(), new AppUserPrincipal(admin));

        mockMvc.perform(get("/api/v1/transporters").session(session))
                .andExpect(status().isUnauthorized());
    }

    private MockHttpSession login(String email, String password, String role) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .param("email", email)
                        .param("password", password))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value(role))
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }
}
