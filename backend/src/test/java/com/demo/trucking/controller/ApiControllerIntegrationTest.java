package com.demo.trucking.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.test.context.support.WithUserDetails;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@WithUserDetails("admin@test.local")
class ApiControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void dashboardAndContainerFiltersWork() throws Exception {
        mockMvc.perform(get("/api/v1/dashboard/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalContainers").value(42))
                .andExpect(jsonPath("$.readyForPickup").value(8))
                .andExpect(jsonPath("$.awaitingRelease").value(5));

        mockMvc.perform(get("/api/v1/containers")
                        .param("status", "READY_FOR_PICKUP")
                        .param("query", "Acme"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(3)))
                .andExpect(jsonPath("$.totalElements").value(3));

        mockMvc.perform(get("/api/v1/containers")
                        .param("page", "0")
                        .param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(5)))
                .andExpect(jsonPath("$.number").value(0))
                .andExpect(jsonPath("$.size").value(5))
                .andExpect(jsonPath("$.totalElements").value(42))
                .andExpect(jsonPath("$.totalPages").value(9))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(false));

        mockMvc.perform(get("/api/v1/containers")
                        .param("page", "8")
                        .param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.last").value(true));

        mockMvc.perform(get("/api/v1/containers").param("size", "101"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/v1/containers/CTR-1001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.containerNumber").value("TGHU0123456"));
    }

    @Test
    void missingAndNotReadyContainerReturnExpectedErrors() throws Exception {
        mockMvc.perform(get("/api/v1/containers/CTR-MISSING"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.path").value("/api/v1/containers/CTR-MISSING"));

        mockMvc.perform(get("/api/v1/containers/CTR-1009/matches"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void containerEventsExposeChronologicalSyntheticHistory() throws Exception {
        mockMvc.perform(get("/api/v1/containers/CTR-1001/events"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].status").value("AWAITING_RELEASE"))
                .andExpect(jsonPath("$[1].status").value("READY_FOR_PICKUP"))
                .andExpect(jsonPath("$[0].occurredAt").value("2026-12-30T02:00:00Z"))
                .andExpect(jsonPath("$[1].occurredAt").value("2026-12-30T08:00:00Z"))
                .andExpect(jsonPath("$[1].receivedAt").value("2026-12-30T08:06:00Z"))
                .andExpect(jsonPath("$[1].source").value("Synthetic demo history"))
                .andExpect(jsonPath("$[1].location.code").value("JNPA"))
                .andExpect(jsonPath("$[1].location.type").value("PORT"));

        mockMvc.perform(get("/api/v1/containers/CTR-MISSING/events"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.path").value("/api/v1/containers/CTR-MISSING/events"));
    }

    @Test
    void assignmentValidationAndCreationWork() throws Exception {
        mockMvc.perform(post("/api/v1/assignments")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"containerId\":\"CTR-1002\",\"truckId\":\"TRK-21\",\"driverId\":\"DRV-71\",\"overrideReason\":null}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));

        mockMvc.perform(post("/api/v1/assignments")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"containerId\":\"\",\"truckId\":\"\",\"driverId\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void localhostCorsOriginIsAllowed() throws Exception {
        mockMvc.perform(post("/api/v1/assignments")
                        .with(csrf())
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "POST")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
    }

    @Test
    void transporterVehicleAndDriverOnboardingValidatesAndReturnsDtos() throws Exception {
        mockMvc.perform(get("/api/v1/transporters"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)));

        mockMvc.perform(post("/api/v1/transporters")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"  New Haulage  \"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("New Haulage"))
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.createdAt").isNotEmpty());

        mockMvc.perform(post("/api/v1/transporters")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"  \"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/v1/transporters")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Coastal Haulage\"}"))
                .andExpect(status().isConflict());

        mockMvc.perform(get("/api/v1/transporters/TRN-COASTAL/vehicles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].transporterId").value("TRN-COASTAL"));
        mockMvc.perform(post("/api/v1/transporters/TRN-MISSING/vehicles")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"vehicleRegistration\":\"X 1\",\"currentLocation\":\"JNPA\","
                                + "\"distanceKm\":1,\"equipmentType\":\"STANDARD\","
                                + "\"available\":true,\"availableFrom\":\"2026-12-30T09:00:00Z\"}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/v1/transporters/TRN-COASTAL/vehicles")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"vehicleRegistration\":\"MH 99 ZZ 9999\",\"currentLocation\":\"JNPA\","
                                + "\"distanceKm\":0,\"equipmentType\":\"STANDARD\","
                                + "\"available\":true,\"availableFrom\":\"2026-12-30T09:00:00Z\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.transporterId").value("TRN-COASTAL"))
                .andExpect(jsonPath("$.distanceKm").value(0));
        mockMvc.perform(post("/api/v1/transporters/TRN-COASTAL/vehicles")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"vehicleRegistration\":\"MH 04 AB 1234\",\"currentLocation\":\"JNPA\","
                                + "\"distanceKm\":1,\"equipmentType\":\"STANDARD\","
                                + "\"available\":true,\"availableFrom\":\"2026-12-30T09:00:00Z\"}"))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/api/v1/transporters/TRN-COASTAL/vehicles")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"vehicleRegistration\":\"\",\"currentLocation\":\" \","
                                + "\"distanceKm\":-1,\"equipmentType\":null,"
                                + "\"available\":true,\"availableFrom\":null}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/v1/transporters/TRN-COASTAL/drivers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].transporterId").value("TRN-COASTAL"));
        mockMvc.perform(post("/api/v1/transporters/TRN-METRO/drivers")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"New Driver\",\"available\":true,"
                                + "\"availableFrom\":\"2026-12-30T09:00:00Z\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.transporterId").value("TRN-METRO"))
                .andExpect(jsonPath("$.name").value("New Driver"));
        mockMvc.perform(post("/api/v1/transporters/TRN-COASTAL/drivers")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"  \",\"available\":true,"
                                + "\"availableFrom\":\"2026-12-30T09:00:00Z\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/transporters/TRN-MISSING/drivers"))
                .andExpect(status().isNotFound());
    }
}
