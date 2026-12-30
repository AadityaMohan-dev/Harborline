package com.demo.trucking.service;

import com.demo.trucking.dto.AssignmentRequest;
import com.demo.trucking.dto.AssignmentResponse;
import com.demo.trucking.dto.CustomerShipmentDto;
import com.demo.trucking.dto.CreateDriverRequest;
import com.demo.trucking.dto.CreateTransporterRequest;
import com.demo.trucking.dto.CreateVehicleRequest;
import com.demo.trucking.dto.ContainerDto;
import com.demo.trucking.dto.ContainerEventDto;
import com.demo.trucking.dto.ContainerPageDto;
import com.demo.trucking.dto.DashboardSummaryDto;
import com.demo.trucking.dto.MatchDto;
import com.demo.trucking.dto.RecordMilestoneRequest;
import com.demo.trucking.dto.DriverDto;
import com.demo.trucking.dto.TransporterDto;
import com.demo.trucking.dto.VehicleDto;
import com.demo.trucking.exception.ApiException;
import com.demo.trucking.model.Assignment;
import com.demo.trucking.model.Container;
import com.demo.trucking.model.ContainerStatus;
import com.demo.trucking.model.ContainerStatusEvent;
import com.demo.trucking.model.Milestone;
import com.demo.trucking.model.Driver;
import com.demo.trucking.model.Truck;
import com.demo.trucking.model.Transporter;
import com.demo.trucking.model.Role;
import com.demo.trucking.repository.AssignmentRepository;
import com.demo.trucking.repository.ContainerRepository;
import com.demo.trucking.repository.ContainerDashboardSummary;
import com.demo.trucking.repository.ContainerStatusEventRepository;
import com.demo.trucking.repository.DriverRepository;
import com.demo.trucking.repository.TruckRepository;
import com.demo.trucking.repository.TransporterRepository;
import com.demo.trucking.security.AppUserPrincipal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TruckingService {
    private static final String CONFIRMED = "CONFIRMED";

    private final ContainerRepository containers;
    private final TruckRepository trucks;
    private final DriverRepository drivers;
    private final AssignmentRepository assignments;
    private final ContainerStatusEventRepository events;
    private final TransporterRepository transporters;
    private final DataScopeService scopes;
    private final NotificationService notifications;

    public TruckingService(ContainerRepository containers, TruckRepository trucks, DriverRepository drivers,
                           AssignmentRepository assignments, ContainerStatusEventRepository events,
                           TransporterRepository transporters, DataScopeService scopes,
                           NotificationService notifications) {
        this.containers = containers;
        this.trucks = trucks;
        this.drivers = drivers;
        this.assignments = assignments;
        this.events = events;
        this.transporters = transporters;
        this.scopes = scopes;
        this.notifications = notifications;
    }

    @Transactional(readOnly = true)
    public List<TransporterDto> transporters(AppUserPrincipal principal) {
        if (principal.role() == Role.TRANSPORTER_OPERATOR) {
            return transporters.findById(principal.transporterId()).stream()
                    .map(this::toDto)
                    .toList();
        }
        return transporters.findAll(org.springframework.data.domain.Sort.by("name")).stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public TransporterDto createTransporter(CreateTransporterRequest request) {
        String name = request.name().trim();
        if (transporters.existsByNameIgnoreCase(name)) {
            throw new ApiException(HttpStatus.CONFLICT, "Transporter name already exists");
        }
        try {
            return toDto(transporters.saveAndFlush(new Transporter(newId("TRN"), name, Instant.now())));
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(HttpStatus.CONFLICT, "Transporter name already exists");
        }
    }

    @Transactional(readOnly = true)
    public List<VehicleDto> vehicles(String transporterId, AppUserPrincipal principal) {
        scopes.requireTransporterAccess(transporterId, principal);
        requireTransporter(transporterId);
        return trucks.findByTransporter_IdOrderByIdAsc(transporterId).stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public VehicleDto createVehicle(String transporterId, CreateVehicleRequest request,
                                    AppUserPrincipal principal) {
        scopes.requireTransporterAccess(transporterId, principal);
        Transporter transporter = requireTransporter(transporterId);
        String registration = request.vehicleRegistration().trim();
        if (trucks.existsByVehicleRegistrationIgnoreCase(registration)) {
            throw new ApiException(HttpStatus.CONFLICT, "Vehicle registration already exists");
        }
        Truck truck = new Truck(newId("TRK"), registration, transporter, request.currentLocation().trim(),
                request.distanceKm(), request.equipmentType(), request.available(), request.availableFrom());
        try {
            return toDto(trucks.saveAndFlush(truck));
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(HttpStatus.CONFLICT, "Vehicle registration already exists");
        }
    }

    @Transactional(readOnly = true)
    public List<DriverDto> drivers(String transporterId, AppUserPrincipal principal) {
        scopes.requireTransporterAccess(transporterId, principal);
        requireTransporter(transporterId);
        return drivers.findByTransporter_IdOrderByIdAsc(transporterId).stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public DriverDto createDriver(String transporterId, CreateDriverRequest request,
                                  AppUserPrincipal principal) {
        scopes.requireTransporterAccess(transporterId, principal);
        Transporter transporter = requireTransporter(transporterId);
        Driver driver = new Driver(newId("DRV"), transporter, request.name().trim(),
                request.available(), request.availableFrom());
        return toDto(drivers.save(driver));
    }

    @Transactional(readOnly = true)
    public DashboardSummaryDto dashboard(AppUserPrincipal principal) {
        boolean globalAccess = scopes.hasGlobalOperationalAccess(principal);
        String transporterId = principal.role() == Role.TRANSPORTER_OPERATOR
                ? principal.transporterId() : null;
        ContainerDashboardSummary summary = containers.summarizeOperationalContainers(
                globalAccess,
                transporterId,
                ContainerStatus.READY_FOR_PICKUP,
                ContainerStatus.AWAITING_RELEASE,
                ContainerStatus.IN_TRANSIT);
        return new DashboardSummaryDto(
                Math.toIntExact(summary.getTotalContainers()),
                Math.toIntExact(summary.getReadyForPickup()),
                Math.toIntExact(summary.getAwaitingRelease()),
                Math.toIntExact(summary.getInTransit()),
                Math.round((summary.getAverageDwellHours() == null ? 0.0 : summary.getAverageDwellHours()) * 10.0) / 10.0);
    }

    @Transactional(readOnly = true)
    public ContainerPageDto containers(ContainerStatus status, String query, int page, int size,
                                       AppUserPrincipal principal) {
        if (page < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "page must be zero or greater");
        }
        if (size < 1 || size > 100) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "size must be between 1 and 100");
        }

        String normalized = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        String pattern = "%" + normalized.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
        String transporterId = principal.role() == Role.TRANSPORTER_OPERATOR ? principal.transporterId() : null;
        Specification<Container> specification = (root, criteriaQuery, builder) -> {
            java.util.List<Predicate> predicates = new ArrayList<>();
            if (status != null) {
                predicates.add(builder.equal(root.get("status"), status));
            }
            if (!normalized.isBlank()) {
                predicates.add(builder.or(
                        builder.like(builder.lower(root.get("containerNumber")), pattern, '\\'),
                        builder.like(builder.lower(root.get("shipmentReference")), pattern, '\\'),
                        builder.like(builder.lower(root.get("customerName")), pattern, '\\'),
                        builder.like(builder.lower(root.get("locationName")), pattern, '\\')));
            }
            if (transporterId != null) {
                var assignmentQuery = criteriaQuery.subquery(String.class);
                var assignment = assignmentQuery.from(Assignment.class);
                assignmentQuery.select(assignment.get("id"))
                        .where(
                                builder.equal(assignment.get("container"), root),
                                builder.equal(assignment.get("truck").get("transporter").get("id"), transporterId),
                                builder.equal(assignment.get("status"), CONFIRMED));
                predicates.add(builder.exists(assignmentQuery));
            }
            return builder.and(predicates.toArray(Predicate[]::new));
        };
        Page<Container> result = containers.findAll(specification,
                PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "id")));
        List<Container> pageContainers = result.getContent();
        Map<String, String> assignmentIds = pageContainers.isEmpty()
                ? Map.of()
                : assignments.findByContainerIdsAndStatus(
                        pageContainers.stream().map(Container::getId).toList(), CONFIRMED).stream()
                        .collect(Collectors.toMap(Assignment::containerId, Assignment::id));
        List<ContainerDto> content = pageContainers.stream()
                .map(container -> toDto(container, assignmentIds.get(container.getId())))
                .toList();
        return new ContainerPageDto(content, result.getNumber(), result.getSize(), result.getTotalElements(),
                result.getTotalPages(), result.isFirst(), result.isLast());
    }

    @Transactional(readOnly = true)
    public ContainerDto container(String id, AppUserPrincipal principal) {
        scopes.requireContainerAccess(id, principal);
        return toDto(requireContainer(id));
    }

    @Transactional(readOnly = true)
    public List<ContainerEventDto> containerEvents(String containerId, AppUserPrincipal principal) {
        scopes.requireContainerAccess(containerId, principal);
        requireContainer(containerId);
        return events.findByContainer_IdOrderByOccurredAtAsc(containerId).stream()
                .map(this::toEventDto)
                .toList();
    }

    @Transactional
    public ContainerEventDto recordMilestone(String containerId, RecordMilestoneRequest request,
                                             AppUserPrincipal principal) {
        scopes.requireContainerAccess(containerId, principal);
        Container container = containers.findByIdForUpdate(containerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Container not found"));
        Milestone milestone = request.milestone();
        if (principal.role() == Role.TRANSPORTER_OPERATOR && milestone == Milestone.RELEASED) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only administrators and dispatchers can release containers");
        }

        Instant now = Instant.now();
        ContainerStatus resultingStatus = container.getStatus();
        String note = request.note() == null || request.note().isBlank() ? null : request.note().trim();
        switch (milestone) {
            case RELEASED -> {
                if (resultingStatus != ContainerStatus.AWAITING_RELEASE && resultingStatus != ContainerStatus.AT_CFS) {
                    throw new ApiException(HttpStatus.CONFLICT,
                            "RELEASED is allowed only from AWAITING_RELEASE or AT_CFS");
                }
                resultingStatus = ContainerStatus.READY_FOR_PICKUP;
            }
            case IN_TRANSIT -> {
                if (resultingStatus != ContainerStatus.READY_FOR_PICKUP) {
                    throw new ApiException(HttpStatus.CONFLICT, "IN_TRANSIT is allowed only from READY_FOR_PICKUP");
                }
                requireFutureEta(request.etaAt(), now);
                resultingStatus = ContainerStatus.IN_TRANSIT;
            }
            case DELAYED -> {
                if (resultingStatus != ContainerStatus.IN_TRANSIT) {
                    throw new ApiException(HttpStatus.CONFLICT, "DELAYED is allowed only from IN_TRANSIT");
                }
                if (note == null || note.isBlank()) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "A nonblank note is required for DELAYED");
                }
                requireFutureEta(request.etaAt(), now);
            }
            case DELIVERED -> {
                if (resultingStatus != ContainerStatus.IN_TRANSIT) {
                    throw new ApiException(HttpStatus.CONFLICT, "DELIVERED is allowed only from IN_TRANSIT");
                }
                resultingStatus = ContainerStatus.DELIVERED;
            }
        }

        String actorRole = principal.role().name();
        container.updateMilestoneStatus(resultingStatus, now, actorRole);
        if (request.etaAt() != null) {
            container.updateEta(request.etaAt(), now, actorRole);
        }
        ContainerStatusEvent event = events.save(new ContainerStatusEvent(
                newId("EVT"), container, resultingStatus, container.getLocation(), now, now,
                actorRole, milestone, note, actorRole));
        notifications.enqueueForCustomerScope(container, milestone, container.getEtaAt(), note);
        return toEventDto(event);
    }

    @Transactional(readOnly = true)
    public List<CustomerShipmentDto> customerShipments(AppUserPrincipal principal) {
        return containers.findByCustomerNameIgnoreCaseOrderByIdAsc(principal.customerName()).stream()
                .map(container -> new CustomerShipmentDto(container.getContainerNumber(),
                        container.getShipmentReference(), container.getStatus(), container.getEtaAt(),
                        container.getEtaUpdatedAt(), container.getEtaSource()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<MatchDto> matches(String containerId) {
        Container container = requireContainer(containerId);
        if (container.getStatus() != ContainerStatus.READY_FOR_PICKUP) {
            throw new ApiException(HttpStatus.CONFLICT, "Container is not ready for pickup");
        }

        List<MatchDto> matches = new ArrayList<>();
        List<Driver> availableDrivers = drivers.findAll().stream()
                .filter(Driver::available)
                .filter(driver -> !assignments.existsByDriver_IdAndStatus(driver.id(), CONFIRMED))
                .toList();
        for (Truck truck : trucks.findAll()) {
            if (!truck.available()
                    || assignments.existsByTruck_IdAndStatus(truck.id(), CONFIRMED)
                    || truck.equipmentType() != container.getEquipmentType()) {
                continue;
            }
            int score = 60 + 20
                    + (truck.distanceKm() <= 5.0 ? 14 : truck.distanceKm() <= 12.0 ? 8 : 3);
            List<String> reasons = new ArrayList<>();
            reasons.add("Equipment matches");
            reasons.add("Available now");
            reasons.add(truck.distanceKm() <= 5.0 ? "Pickup within 5 km (+14)"
                    : truck.distanceKm() <= 12.0 ? "Pickup within 12 km (+8)" : "Pickup within range (+3)");
            for (Driver driver : availableDrivers) {
                if (!truck.transporter().id().equals(driver.transporter().id())) {
                    continue;
                }
                matches.add(new MatchDto(truck.id(), truck.vehicleRegistration(), truck.transporterName(),
                        driver.id(), driver.name(), truck.currentLocation(), truck.distanceKm(),
                        truck.equipmentType(), truck.availableFrom(), score, reasons));
            }
        }
        return matches.stream()
                .sorted(Comparator.comparingInt(MatchDto::score).reversed()
                        .thenComparing(MatchDto::truckId)
                        .thenComparing(MatchDto::driverId))
                .toList();
    }

    @Transactional
    public AssignmentResponse assign(AssignmentRequest request) {
        Container container = containers.findByIdForUpdate(request.containerId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Container not found"));
        if (container.getStatus() != ContainerStatus.READY_FOR_PICKUP) {
            throw new ApiException(HttpStatus.CONFLICT, "Container is not ready for pickup");
        }
        if (assignments.existsByContainer_IdAndStatus(container.getId(), CONFIRMED)) {
            throw new ApiException(HttpStatus.CONFLICT, "Container already has a confirmed assignment");
        }

        Truck truck = trucks.findByIdForUpdate(request.truckId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Truck not found"));
        Driver driver = drivers.findByIdForUpdate(request.driverId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Driver not found"));
        if (!truck.available() || !driver.available()
                || assignments.existsByTruck_IdAndStatus(truck.id(), CONFIRMED)
                || assignments.existsByDriver_IdAndStatus(driver.id(), CONFIRMED)) {
            throw new ApiException(HttpStatus.CONFLICT, "Truck or driver is unavailable");
        }
        if (truck.equipmentType() != container.getEquipmentType()) {
            throw new ApiException(HttpStatus.CONFLICT, "Truck equipment is incompatible with container");
        }
        if (!truck.transporter().id().equals(driver.transporter().id())) {
            throw new ApiException(HttpStatus.CONFLICT, "Truck and driver must belong to the same transporter");
        }

        List<MatchDto> eligibleMatches = matches(container.getId());
        if (eligibleMatches.isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "No eligible truck/driver matches");
        }
        MatchDto top = eligibleMatches.get(0);
        boolean isTop = top.truckId().equals(request.truckId()) && top.driverId().equals(request.driverId());
        if (!isTop && (request.overrideReason() == null || request.overrideReason().trim().isEmpty())) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "overrideReason is required when selecting a non-top match");
        }

        String id = "ASN-" + assignments.nextAssignmentId();
        Assignment assignment = assignments.save(
                new Assignment(id, container, truck, driver, CONFIRMED, request.overrideReason(), Instant.now()));
        container.setAssignmentId(id);
        return new AssignmentResponse(assignment.id(), assignment.containerId(), assignment.truckId(),
                assignment.driverId(), assignment.status(), assignment.createdAt());
    }

    private Container requireContainer(String id) {
        return containers.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Container not found"));
    }

    private Transporter requireTransporter(String id) {
        return transporters.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Transporter not found"));
    }

    private List<Container> visibleOperationalContainers(AppUserPrincipal principal) {
        List<Container> all = containers.findAll();
        if (scopes.hasGlobalOperationalAccess(principal)) {
            return all;
        }
        Set<String> visibleIds = scopes.visibleContainerIds(principal);
        return all.stream().filter(container -> visibleIds.contains(container.getId())).toList();
    }

    private String newId(String prefix) {
        return prefix + "-" + UUID.randomUUID();
    }

    private TransporterDto toDto(Transporter transporter) {
        return new TransporterDto(transporter.id(), transporter.name(), transporter.createdAt());
    }

    private VehicleDto toDto(Truck truck) {
        return new VehicleDto(truck.id(), truck.transporter().id(), truck.vehicleRegistration(),
                truck.currentLocation(), truck.distanceKm(), truck.equipmentType(), truck.available(),
                truck.availableFrom());
    }

    private DriverDto toDto(Driver driver) {
        return new DriverDto(driver.id(), driver.transporter().id(), driver.name(), driver.available(),
                driver.availableFrom());
    }

    private ContainerDto toDto(Container container) {
        Assignment assignment = assignments.findFirstByContainer_IdAndStatus(container.getId(), CONFIRMED);
        return toDto(container, assignment == null ? null : assignment.id());
    }

    private ContainerDto toDto(Container container, String assignmentId) {
        return new ContainerDto(container.getId(), container.getContainerNumber(), container.getShipmentReference(),
                container.getCustomerName(), container.getStatus(), container.getLocation(),
                container.getLastUpdatedAt(), container.getStatusSource(), container.getDwellHours(),
                container.getEtaAt(), container.getEtaUpdatedAt(), container.getEtaSource(),
                container.getEquipmentType(), assignmentId);
    }

    private ContainerEventDto toEventDto(ContainerStatusEvent event) {
        return new ContainerEventDto(event.id(), event.containerId(), event.status(), event.location(),
                event.occurredAt(), event.receivedAt(), event.source(), event.milestone(), event.note());
    }

    private void requireFutureEta(Instant etaAt, Instant now) {
        if (etaAt == null || !etaAt.isAfter(now)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "A future etaAt is required");
        }
    }
}
