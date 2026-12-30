package com.demo.trucking.service;

import com.demo.trucking.model.Container;
import com.demo.trucking.model.ContainerStatus;
import com.demo.trucking.model.ContainerStatusEvent;
import com.demo.trucking.model.Driver;
import com.demo.trucking.model.EquipmentType;
import com.demo.trucking.model.Location;
import com.demo.trucking.model.LocationType;
import com.demo.trucking.model.Truck;
import com.demo.trucking.model.Transporter;
import com.demo.trucking.repository.ContainerRepository;
import com.demo.trucking.repository.ContainerStatusEventRepository;
import com.demo.trucking.repository.DriverRepository;
import com.demo.trucking.repository.TruckRepository;
import com.demo.trucking.repository.TransporterRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class DemoData implements ApplicationRunner {
    private final ContainerRepository containers;
    private final TruckRepository trucks;
    private final DriverRepository drivers;
    private final ContainerStatusEventRepository events;
    private final TransporterRepository transporters;

    public DemoData(ContainerRepository containers, TruckRepository trucks, DriverRepository drivers,
                    ContainerStatusEventRepository events, TransporterRepository transporters) {
        this.containers = containers;
        this.trucks = trucks;
        this.drivers = drivers;
        this.events = events;
        this.transporters = transporters;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        List<Container> fixtureContainers = containerFixtures();
        for (Container container : fixtureContainers) {
            if (!containers.existsById(container.getId())) {
                containers.save(container);
            }
        }
        Transporter coastal = transporters.findByNameIgnoreCase("Coastal Haulage").orElseThrow();
        Transporter western = transporters.findByNameIgnoreCase("Western Freight").orElseThrow();
        Transporter metro = transporters.findByNameIgnoreCase("Metro Logistics").orElseThrow();
        for (Truck truck : truckFixtures(coastal, western, metro)) {
            if (!trucks.existsById(truck.id())) {
                trucks.save(truck);
            }
        }
        for (Driver driver : driverFixtures(coastal, western, metro)) {
            if (!drivers.existsById(driver.id())) {
                drivers.save(driver);
            }
        }
        containers.flush();
        for (Container fixture : fixtureContainers) {
            Container container = containers.findById(fixture.getId()).orElseThrow();
            for (ContainerStatusEvent event : eventFixtures(container)) {
                if (!events.existsById(event.id())) {
                    events.save(event);
                }
            }
        }
    }

    private List<Container> containerFixtures() {
        ContainerStatus[] statuses = {
                ContainerStatus.READY_FOR_PICKUP,
                ContainerStatus.READY_FOR_PICKUP,
                ContainerStatus.READY_FOR_PICKUP,
                ContainerStatus.READY_FOR_PICKUP,
                ContainerStatus.READY_FOR_PICKUP,
                ContainerStatus.READY_FOR_PICKUP,
                ContainerStatus.READY_FOR_PICKUP,
                ContainerStatus.READY_FOR_PICKUP,
                ContainerStatus.AWAITING_RELEASE,
                ContainerStatus.AWAITING_RELEASE,
                ContainerStatus.AWAITING_RELEASE,
                ContainerStatus.AWAITING_RELEASE,
                ContainerStatus.AWAITING_RELEASE,
                ContainerStatus.IN_TRANSIT,
                ContainerStatus.IN_TRANSIT,
                ContainerStatus.IN_TRANSIT,
                ContainerStatus.IN_TRANSIT,
                ContainerStatus.IN_TRANSIT,
                ContainerStatus.IN_TRANSIT,
                ContainerStatus.IN_TRANSIT,
                ContainerStatus.IN_TRANSIT,
                ContainerStatus.IN_TRANSIT,
                ContainerStatus.IN_TRANSIT,
                ContainerStatus.IN_TRANSIT
        };
        List<Container> result = new ArrayList<>();
        for (int i = 0; i < 42; i++) {
            ContainerStatus status = i < statuses.length ? statuses[i] : (
                    i < 29 ? ContainerStatus.AT_CFS :
                    i < 37 ? ContainerStatus.DELIVERED :
                    ContainerStatus.EMPTY_RETURN_PENDING);
            int index = i + 1;
            Location location = switch (i % 4) {
                case 0 -> new Location("JNPA", "JNPA Terminal", LocationType.PORT);
                case 1 -> new Location("CFS-MUM", "Mumbai CFS", LocationType.CFS);
                case 2 -> new Location("ICD-TLG", "Talegaon ICD", LocationType.ICD);
                default -> new Location("EY-PN", "Pune Empty Yard", LocationType.EMPTY_YARD);
            };
            EquipmentType equipment = i % 9 == 4 ? EquipmentType.REEFER :
                    i % 11 == 7 ? EquipmentType.FLAT_RACK :
                    i % 13 == 11 ? EquipmentType.UNKNOWN : EquipmentType.STANDARD;
            result.add(new Container(
                    "CTR-" + (1000 + index),
                    "TGHU" + String.format("%07d", 123456 + i),
                    "SHP-" + (88200 + index),
                    i % 3 == 0 ? "Acme Imports" : i % 3 == 1 ? "BlueLine Trading" : "Metro Retail",
                    status,
                    location,
                    Instant.parse("2026-12-30T08:" + String.format("%02d", i % 60) + ":00Z"),
                    i % 5 == 0 ? "Terminal feed" : "Manual status entry",
                    6.5 + (i % 8) * 3.25,
                    status == ContainerStatus.IN_TRANSIT ? Instant.parse("2026-12-31T10:00:00Z") : null,
                    equipment));
        }
        return result;
    }

    private List<Truck> truckFixtures(Transporter coastal, Transporter western, Transporter metro) {
        Instant now = Instant.parse("2026-12-30T09:00:00Z");
        return List.of(
                new Truck("TRK-21", "MH 04 AB 1234", coastal, "JNPA",
                        4.2, EquipmentType.STANDARD, true, now),
                new Truck("TRK-22", "MH 12 CD 5678", western, "JNPA",
                        7.8, EquipmentType.REEFER, true, now),
                new Truck("TRK-23", "MH 14 EF 9012", metro, "JNPA",
                        11.5, EquipmentType.STANDARD, true, now),
                new Truck("TRK-24", "MH 48 GH 3456", coastal, "CFS-MUM",
                        18.0, EquipmentType.FLAT_RACK, false, Instant.parse("2026-12-30T14:00:00Z")));
    }

    private List<Driver> driverFixtures(Transporter coastal, Transporter western, Transporter metro) {
        Instant now = Instant.parse("2026-12-30T09:00:00Z");
        return List.of(
                new Driver("DRV-71", coastal, "Driver 71", true, now),
                new Driver("DRV-72", western, "Driver 72", true, now),
                new Driver("DRV-73", metro, "Driver 73", true, now),
                new Driver("DRV-74", coastal, "Driver 74", false, Instant.parse("2026-12-30T14:00:00Z")));
    }

    private List<ContainerStatusEvent> eventFixtures(Container container) {
        List<ContainerStatus> lifecycle = switch (container.getStatus()) {
            case AWAITING_RELEASE -> List.of(ContainerStatus.AWAITING_RELEASE);
            case READY_FOR_PICKUP -> List.of(
                    ContainerStatus.AWAITING_RELEASE, ContainerStatus.READY_FOR_PICKUP);
            case AT_CFS -> List.of(
                    ContainerStatus.AWAITING_RELEASE, ContainerStatus.READY_FOR_PICKUP,
                    ContainerStatus.IN_TRANSIT, ContainerStatus.AT_CFS);
            case IN_TRANSIT -> List.of(
                    ContainerStatus.AWAITING_RELEASE, ContainerStatus.READY_FOR_PICKUP,
                    ContainerStatus.IN_TRANSIT);
            case DELIVERED -> List.of(
                    ContainerStatus.AWAITING_RELEASE, ContainerStatus.READY_FOR_PICKUP,
                    ContainerStatus.IN_TRANSIT, ContainerStatus.DELIVERED);
            case EMPTY_RETURN_PENDING -> List.of(
                    ContainerStatus.AWAITING_RELEASE, ContainerStatus.READY_FOR_PICKUP,
                    ContainerStatus.IN_TRANSIT, ContainerStatus.DELIVERED,
                    ContainerStatus.EMPTY_RETURN_PENDING);
        };
        int lastIndex = lifecycle.size() - 1;
        List<ContainerStatusEvent> result = new ArrayList<>();
        for (int i = 0; i < lifecycle.size(); i++) {
            ContainerStatus status = lifecycle.get(i);
            Instant occurredAt = container.getLastUpdatedAt().minus(Duration.ofHours(6L * (lastIndex - i)));
            Instant receivedAt = occurredAt.plus(Duration.ofMinutes(5L + i));
            Location location = i == lastIndex ? container.getLocation() : locationFor(status);
            result.add(new ContainerStatusEvent(
                    "EVT-" + container.getId() + "-" + (i + 1), container, status, location,
                    occurredAt, receivedAt, "Synthetic demo history"));
        }
        return result;
    }

    private Location locationFor(ContainerStatus status) {
        return switch (status) {
            case AWAITING_RELEASE, READY_FOR_PICKUP ->
                    new Location("JNPA", "JNPA Terminal", LocationType.PORT);
            case AT_CFS -> new Location("CFS-MUM", "Mumbai CFS", LocationType.CFS);
            case IN_TRANSIT, DELIVERED, EMPTY_RETURN_PENDING ->
                    new Location("ICD-TLG", "Talegaon ICD", LocationType.ICD);
        };
    }
}
