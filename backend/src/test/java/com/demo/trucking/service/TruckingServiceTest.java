package com.demo.trucking.service;

import com.demo.trucking.dto.AssignmentRequest;
import com.demo.trucking.dto.AssignmentResponse;
import com.demo.trucking.dto.ContainerEventDto;
import com.demo.trucking.exception.ApiException;
import com.demo.trucking.repository.AssignmentRepository;
import com.demo.trucking.repository.ContainerRepository;
import com.demo.trucking.repository.ContainerStatusEventRepository;
import com.demo.trucking.repository.DriverRepository;
import com.demo.trucking.repository.TruckRepository;
import com.demo.trucking.repository.TransporterRepository;
import com.demo.trucking.repository.AppUserRepository;
import com.demo.trucking.security.AppUserPrincipal;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class TruckingServiceTest {
    @Autowired
    private TruckingService service;
    @Autowired
    private AssignmentRepository assignments;
    @Autowired
    private ContainerRepository containers;
    @Autowired
    private ContainerStatusEventRepository events;
    @Autowired
    private TruckRepository trucks;
    @Autowired
    private DriverRepository drivers;
    @Autowired
    private TransporterRepository transporters;
    @Autowired
    private AppUserRepository users;
    @Autowired
    private DemoData demoData;

    @Test
    void confirmsTopMatchAndPersistsAssignmentAndContainerReference() {
        AssignmentResponse response = service.assign(
                new AssignmentRequest("CTR-1001", "TRK-21", "DRV-71", null));

        assertEquals("CONFIRMED", response.status());
        assertEquals("CTR-1001", response.containerId());
        assertTrue(assignments.existsByContainer_IdAndStatus("CTR-1001", "CONFIRMED"));
        assertEquals(response.id(), service.container("CTR-1001", admin()).assignmentId());
        assertFalse(service.matches("CTR-1002").stream()
                .anyMatch(match -> match.truckId().equals("TRK-21") || match.driverId().equals("DRV-71")));
    }

    @Test
    void requiresOverrideForNonTopMatchAndLeavesNoRecordOnRejection() {
        ApiException missingReason = assertThrows(ApiException.class,
                () -> service.assign(new AssignmentRequest("CTR-1001", "TRK-23", "DRV-73", "  ")));
        assertTrue(missingReason.getMessage().contains("overrideReason"));
        assertFalse(assignments.existsByContainer_IdAndStatus("CTR-1001", "CONFIRMED"));

        AssignmentResponse response = service.assign(
                new AssignmentRequest("CTR-1001", "TRK-23", "DRV-73", "Dispatcher preferred nearby depot"));
        assertEquals("TRK-23", response.truckId());
        assertEquals("DRV-73", response.driverId());
        assertEquals("Dispatcher preferred nearby depot",
                assignments.findFirstByContainer_IdAndStatus("CTR-1001", "CONFIRMED").overrideReason());
    }

    @Test
    void preventsConfirmedTruckOrDriverReuseAcrossContainers() {
        service.assign(new AssignmentRequest("CTR-1001", "TRK-21", "DRV-71", null));

        ApiException duplicateTruck = assertThrows(ApiException.class,
                () -> service.assign(new AssignmentRequest("CTR-1002", "TRK-21", "DRV-72", null)));
        assertEquals(409, duplicateTruck.getStatus().value());
        ApiException duplicateDriver = assertThrows(ApiException.class,
                () -> service.assign(new AssignmentRequest("CTR-1002", "TRK-23", "DRV-71", null)));
        assertEquals(409, duplicateDriver.getStatus().value());
        assertEquals(1, assignments.count());
    }

    @Test
    void rejectsUnavailableAndIncompatibleChoices() {
        ApiException unavailable = assertThrows(ApiException.class,
                () -> service.assign(new AssignmentRequest("CTR-1001", "TRK-24", "DRV-71", null)));
        assertEquals(409, unavailable.getStatus().value());

        ApiException incompatible = assertThrows(ApiException.class,
                () -> service.assign(new AssignmentRequest("CTR-1001", "TRK-22", "DRV-71", null)));
        assertEquals(409, incompatible.getStatus().value());
    }

    @Test
    void smartMatchesAndAssignmentsNeverCrossTransporters() {
        assertTrue(service.matches("CTR-1001").stream()
                .allMatch(match -> trucks.findById(match.truckId()).orElseThrow().transporter().id()
                        .equals(drivers.findById(match.driverId()).orElseThrow().transporter().id())));

        ApiException crossTransporter = assertThrows(ApiException.class,
                () -> service.assign(new AssignmentRequest("CTR-1001", "TRK-21", "DRV-73",
                        "Dispatcher override must not bypass transporter ownership")));
        assertEquals(409, crossTransporter.getStatus().value());
        assertEquals(0, assignments.count());
    }

    @Test
    void statusEventsArePersistedAndServedChronologically() {
        List<ContainerEventDto> events = service.containerEvents("CTR-1001", admin());

        assertEquals(2, events.size());
        assertEquals("AWAITING_RELEASE", events.get(0).status().name());
        assertEquals("READY_FOR_PICKUP", events.get(1).status().name());
        assertTrue(events.get(0).occurredAt().isBefore(events.get(1).occurredAt()));
        assertEquals("2026-12-30T08:00:00Z", events.get(1).occurredAt().toString());
        assertEquals(events.get(1).occurredAt().plus(Duration.ofMinutes(6)), events.get(1).receivedAt());
        assertEquals("Synthetic demo history", events.get(1).source());
        assertEquals("CTR-1001", events.get(1).containerId());
        assertEquals("EVT-CTR-1001-2", events.get(1).id());
        assertTrue(containers.existsById("CTR-1001"));
    }

    @Test
    void demoFixturesCanBeMigratedRepeatedlyWithoutDuplicatingRecords() {
        long containerCount = containers.count();
        long truckCount = trucks.count();
        long driverCount = drivers.count();
        long eventCount = events.count();

        demoData.run(null);

        assertEquals(containerCount, containers.count());
        assertEquals(truckCount, trucks.count());
        assertEquals(driverCount, drivers.count());
        assertEquals(eventCount, events.count());
        assertEquals(3, transporters.count());
        assertEquals("Coastal Haulage", trucks.findById("TRK-21").orElseThrow().transporter().name());
        assertEquals("Coastal Haulage", drivers.findById("DRV-71").orElseThrow().transporter().name());
        assertEquals("Coastal Haulage", drivers.findById("DRV-74").orElseThrow().transporter().name());
        assertEquals("Western Freight", drivers.findById("DRV-72").orElseThrow().transporter().name());
        assertEquals("Metro Logistics", drivers.findById("DRV-73").orElseThrow().transporter().name());
    }

    private AppUserPrincipal admin() {
        return new AppUserPrincipal(users.findByEmailKey("admin@test.local").orElseThrow());
    }
}
