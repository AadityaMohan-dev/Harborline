package com.demo.trucking.controller;

import com.demo.trucking.dto.AssignmentRequest;
import com.demo.trucking.dto.AssignmentResponse;
import com.demo.trucking.dto.AppointmentDto;
import com.demo.trucking.dto.CreateAppointmentRequest;
import com.demo.trucking.dto.CreateGateWindowRequest;
import com.demo.trucking.dto.GateWindowDto;
import com.demo.trucking.dto.CustomerShipmentDto;
import com.demo.trucking.dto.ContainerEventDto;
import com.demo.trucking.dto.ContainerDto;
import com.demo.trucking.dto.ContainerPageDto;
import com.demo.trucking.dto.DashboardSummaryDto;
import com.demo.trucking.dto.MatchDto;
import com.demo.trucking.dto.CreateTransporterRequest;
import com.demo.trucking.dto.CreateVehicleRequest;
import com.demo.trucking.dto.CreateDriverRequest;
import com.demo.trucking.dto.TransporterDto;
import com.demo.trucking.dto.VehicleDto;
import com.demo.trucking.dto.DriverDto;
import com.demo.trucking.dto.NotificationDeliveryDto;
import com.demo.trucking.dto.NotificationPreferenceDto;
import com.demo.trucking.dto.MockStatusEventRequest;
import com.demo.trucking.dto.MockStatusEventResponse;
import com.demo.trucking.dto.OperationsReportDto;
import com.demo.trucking.dto.RecordMilestoneRequest;
import com.demo.trucking.dto.UpdateNotificationPreferenceRequest;
import com.demo.trucking.model.ContainerStatus;
import com.demo.trucking.security.AppUserPrincipal;
import com.demo.trucking.service.TruckingService;
import com.demo.trucking.service.GateAppointmentService;
import com.demo.trucking.service.NotificationService;
import com.demo.trucking.service.MockIntegrationService;
import com.demo.trucking.service.ReportingService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class ApiController {
    private final TruckingService service;
    private final GateAppointmentService gateAppointments;
    private final NotificationService notifications;
    private final ReportingService reporting;
    private final MockIntegrationService mockIntegrations;

    public ApiController(TruckingService service, GateAppointmentService gateAppointments,
                         NotificationService notifications, ReportingService reporting,
                         MockIntegrationService mockIntegrations) {
        this.service = service;
        this.gateAppointments = gateAppointments;
        this.notifications = notifications;
        this.reporting = reporting;
        this.mockIntegrations = mockIntegrations;
    }

    @GetMapping("/dashboard/summary")
    @PreAuthorize("hasAnyRole('ADMIN', 'DISPATCHER', 'TRANSPORTER_OPERATOR')")
    public DashboardSummaryDto summary(@AuthenticationPrincipal AppUserPrincipal principal) {
        return service.dashboard(principal);
    }

    @GetMapping("/reports/operations")
    @PreAuthorize("hasAnyRole('ADMIN', 'DISPATCHER')")
    public OperationsReportDto operationsReport() {
        return reporting.operations();
    }

    @PostMapping("/integrations/mock/status-events")
    @PreAuthorize("hasAnyRole('ADMIN', 'DISPATCHER')")
    public ResponseEntity<MockStatusEventResponse> ingestMockStatusEvent(
            @Valid @RequestBody MockStatusEventRequest request) {
        MockStatusEventResponse response = mockIntegrations.ingestStatusEvent(request);
        return ResponseEntity.status(response.duplicate() ? HttpStatus.OK : HttpStatus.CREATED).body(response);
    }

    @GetMapping("/containers")
    @PreAuthorize("hasAnyRole('ADMIN', 'DISPATCHER', 'TRANSPORTER_OPERATOR')")
    public ContainerPageDto containers(
            @RequestParam(required = false) ContainerStatus status,
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal AppUserPrincipal principal) {
        return service.containers(status, query, page, size, principal);
    }

    @GetMapping("/containers/{containerId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'DISPATCHER', 'TRANSPORTER_OPERATOR')")
    public ContainerDto container(@PathVariable String containerId,
                                  @AuthenticationPrincipal AppUserPrincipal principal) {
        return service.container(containerId, principal);
    }

    @GetMapping("/containers/{containerId}/events")
    @PreAuthorize("hasAnyRole('ADMIN', 'DISPATCHER', 'TRANSPORTER_OPERATOR')")
    public List<ContainerEventDto> containerEvents(@PathVariable String containerId,
                                                   @AuthenticationPrincipal AppUserPrincipal principal) {
        return service.containerEvents(containerId, principal);
    }

    @PostMapping("/containers/{containerId}/milestones")
    @PreAuthorize("hasAnyRole('ADMIN', 'DISPATCHER', 'TRANSPORTER_OPERATOR')")
    public ResponseEntity<ContainerEventDto> recordMilestone(
            @PathVariable String containerId,
            @Valid @RequestBody RecordMilestoneRequest request,
            @AuthenticationPrincipal AppUserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.recordMilestone(containerId, request, principal));
    }

    @GetMapping("/customer/notification-preferences")
    @PreAuthorize("hasRole('CUSTOMER_READ_ONLY')")
    public NotificationPreferenceDto notificationPreference(
            @AuthenticationPrincipal AppUserPrincipal principal) {
        return notifications.preference(principal);
    }

    @PutMapping("/customer/notification-preferences")
    @PreAuthorize("hasRole('CUSTOMER_READ_ONLY')")
    public NotificationPreferenceDto updateNotificationPreference(
            @Valid @RequestBody UpdateNotificationPreferenceRequest request,
            @AuthenticationPrincipal AppUserPrincipal principal) {
        return notifications.updatePreference(principal, request.emailEnabled());
    }

    @GetMapping("/admin/notification-deliveries")
    @PreAuthorize("hasAnyRole('ADMIN', 'DISPATCHER')")
    public List<NotificationDeliveryDto> notificationDeliveries() {
        return notifications.deliveries();
    }

    @GetMapping("/containers/{containerId}/matches")
    @PreAuthorize("hasAnyRole('ADMIN', 'DISPATCHER')")
    public List<MatchDto> matches(@PathVariable String containerId) {
        return service.matches(containerId);
    }

    @PostMapping("/assignments")
    @PreAuthorize("hasAnyRole('ADMIN', 'DISPATCHER')")
    public ResponseEntity<AssignmentResponse> assign(@Valid @RequestBody AssignmentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.assign(request));
    }

    @GetMapping("/gate-windows")
    @PreAuthorize("hasAnyRole('ADMIN', 'DISPATCHER', 'TRANSPORTER_OPERATOR')")
    public List<GateWindowDto> gateWindows() {
        return gateAppointments.gateWindows();
    }

    @PostMapping("/gate-windows")
    @PreAuthorize("hasAnyRole('ADMIN', 'DISPATCHER')")
    public ResponseEntity<GateWindowDto> createGateWindow(
            @Valid @RequestBody CreateGateWindowRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(gateAppointments.createGateWindow(request));
    }

    @GetMapping("/appointments")
    @PreAuthorize("hasAnyRole('ADMIN', 'DISPATCHER', 'TRANSPORTER_OPERATOR')")
    public List<AppointmentDto> appointments(@AuthenticationPrincipal AppUserPrincipal principal) {
        return gateAppointments.appointments(principal);
    }

    @PostMapping("/appointments")
    @PreAuthorize("hasAnyRole('ADMIN', 'DISPATCHER', 'TRANSPORTER_OPERATOR')")
    public ResponseEntity<AppointmentDto> createAppointment(
            @Valid @RequestBody CreateAppointmentRequest request,
            @AuthenticationPrincipal AppUserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(gateAppointments.createAppointment(request, principal));
    }

    @DeleteMapping("/appointments/{appointmentId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'DISPATCHER', 'TRANSPORTER_OPERATOR')")
    public ResponseEntity<Void> cancelAppointment(
            @PathVariable String appointmentId,
            @AuthenticationPrincipal AppUserPrincipal principal) {
        gateAppointments.cancelAppointment(appointmentId, principal);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/transporters")
    @PreAuthorize("hasAnyRole('ADMIN', 'FLEET_MANAGER', 'TRANSPORTER_OPERATOR')")
    public List<TransporterDto> transporters(@AuthenticationPrincipal AppUserPrincipal principal) {
        return service.transporters(principal);
    }

    @PostMapping("/transporters")
    @PreAuthorize("hasAnyRole('ADMIN', 'FLEET_MANAGER')")
    public ResponseEntity<TransporterDto> createTransporter(@Valid @RequestBody CreateTransporterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createTransporter(request));
    }

    @GetMapping("/transporters/{transporterId}/vehicles")
    @PreAuthorize("hasAnyRole('ADMIN', 'FLEET_MANAGER', 'TRANSPORTER_OPERATOR')")
    public List<VehicleDto> vehicles(@PathVariable String transporterId,
                                     @AuthenticationPrincipal AppUserPrincipal principal) {
        return service.vehicles(transporterId, principal);
    }

    @PostMapping("/transporters/{transporterId}/vehicles")
    @PreAuthorize("hasAnyRole('ADMIN', 'FLEET_MANAGER', 'TRANSPORTER_OPERATOR')")
    public ResponseEntity<VehicleDto> createVehicle(@PathVariable String transporterId,
                                                     @Valid @RequestBody CreateVehicleRequest request,
                                                     @AuthenticationPrincipal AppUserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.createVehicle(transporterId, request, principal));
    }

    @GetMapping("/transporters/{transporterId}/drivers")
    @PreAuthorize("hasAnyRole('ADMIN', 'FLEET_MANAGER', 'TRANSPORTER_OPERATOR')")
    public List<DriverDto> drivers(@PathVariable String transporterId,
                                   @AuthenticationPrincipal AppUserPrincipal principal) {
        return service.drivers(transporterId, principal);
    }

    @PostMapping("/transporters/{transporterId}/drivers")
    @PreAuthorize("hasAnyRole('ADMIN', 'FLEET_MANAGER', 'TRANSPORTER_OPERATOR')")
    public ResponseEntity<DriverDto> createDriver(@PathVariable String transporterId,
                                                   @Valid @RequestBody CreateDriverRequest request,
                                                   @AuthenticationPrincipal AppUserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.createDriver(transporterId, request, principal));
    }

    @GetMapping("/customer/shipments")
    @PreAuthorize("hasRole('CUSTOMER_READ_ONLY')")
    public List<CustomerShipmentDto> customerShipments(@AuthenticationPrincipal AppUserPrincipal principal) {
        return service.customerShipments(principal);
    }
}
