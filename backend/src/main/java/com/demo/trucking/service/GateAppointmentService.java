package com.demo.trucking.service;

import com.demo.trucking.dto.AppointmentDto;
import com.demo.trucking.dto.CreateAppointmentRequest;
import com.demo.trucking.dto.CreateGateWindowRequest;
import com.demo.trucking.dto.GateWindowDto;
import com.demo.trucking.exception.ApiException;
import com.demo.trucking.model.Appointment;
import com.demo.trucking.model.Assignment;
import com.demo.trucking.model.GateWindow;
import com.demo.trucking.model.Role;
import com.demo.trucking.repository.AppointmentRepository;
import com.demo.trucking.repository.AssignmentRepository;
import com.demo.trucking.repository.GateWindowRepository;
import com.demo.trucking.security.AppUserPrincipal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GateAppointmentService {
    private static final String BOOKED = "BOOKED";
    private static final String CONFIRMED = "CONFIRMED";
    private static final Duration WINDOW_DURATION = Duration.ofMinutes(30);

    private final GateWindowRepository windows;
    private final AppointmentRepository appointments;
    private final AssignmentRepository assignments;

    public GateAppointmentService(GateWindowRepository windows, AppointmentRepository appointments,
                                  AssignmentRepository assignments) {
        this.windows = windows;
        this.appointments = appointments;
        this.assignments = assignments;
    }

    @Transactional(readOnly = true)
    public List<GateWindowDto> gateWindows() {
        return windows.findByStartsAtAfterOrderByStartsAtAsc(Instant.now()).stream()
                .map(this::toWindowDto)
                .toList();
    }

    @Transactional
    public GateWindowDto createGateWindow(CreateGateWindowRequest request) {
        Instant now = Instant.now();
        if (!request.startsAt().isAfter(now)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Gate window start must be in the future");
        }
        if (!WINDOW_DURATION.equals(Duration.between(request.startsAt(), request.endsAt()))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Gate windows must be exactly 30 minutes");
        }
        String locationCode = request.locationCode().trim();
        String gateCode = request.gateCode().trim();
        if (windows.countOverlappingWindows(locationCode, gateCode,
                request.startsAt(), request.endsAt()) > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "Gate window overlaps an existing window");
        }
        GateWindow window = new GateWindow(newId("GW"), locationCode, gateCode,
                request.startsAt(), request.endsAt(), request.capacity());
        return toWindowDto(windows.saveAndFlush(window));
    }

    @Transactional(readOnly = true)
    public List<AppointmentDto> appointments(AppUserPrincipal principal) {
        List<Appointment> active = principal.role() == Role.TRANSPORTER_OPERATOR
                ? appointments.findActiveByTransporter(principal.transporterId())
                : appointments.findAllActive();
        return active.stream().map(this::toAppointmentDto).toList();
    }

    @Transactional
    public AppointmentDto createAppointment(CreateAppointmentRequest request,
                                            AppUserPrincipal principal) {
        Assignment assignment = assignments.findByIdForUpdate(request.assignmentId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Assignment not found"));
        requireOwnAssignmentIfOperator(assignment, principal);
        if (!CONFIRMED.equals(assignment.status())) {
            throw new ApiException(HttpStatus.CONFLICT, "Assignment is not confirmed");
        }
        if (appointments.existsByAssignment_IdAndStatus(assignment.id(), BOOKED)) {
            throw new ApiException(HttpStatus.CONFLICT, "Assignment already has an active appointment");
        }

        GateWindow window = windows.findByIdForUpdate(request.gateWindowId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Gate window not found"));
        if (!window.startsAt().isAfter(Instant.now())) {
            throw new ApiException(HttpStatus.CONFLICT, "Gate window is no longer in the future");
        }
        if (appointments.countByGateWindow_IdAndStatus(window.id(), BOOKED) >= window.capacity()) {
            throw new ApiException(HttpStatus.CONFLICT, "Gate window has no remaining capacity");
        }

        Appointment appointment = new Appointment(newId("APT"), assignment, window,
                principal.email(), Instant.now());
        try {
            return toAppointmentDto(appointments.saveAndFlush(appointment));
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(HttpStatus.CONFLICT, "Assignment already has an active appointment");
        }
    }

    @Transactional
    public void cancelAppointment(String appointmentId, AppUserPrincipal principal) {
        Appointment initial = appointments.findByIdWithDetails(appointmentId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Appointment not found"));
        requireOwnAssignmentIfOperator(initial.assignment(), principal);

        Assignment lockedAssignment = assignments.findByIdForUpdate(initial.assignment().id())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Appointment not found"));
        GateWindow lockedWindow = windows.findByIdForUpdate(initial.gateWindow().id())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Appointment not found"));
        Appointment appointment = appointments.findByIdWithDetails(appointmentId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Appointment not found"));
        requireOwnAssignmentIfOperator(lockedAssignment, principal);
        if (!BOOKED.equals(appointment.status())) {
            throw new ApiException(HttpStatus.CONFLICT, "Appointment is not active");
        }
        if (!appointment.assignment().id().equals(lockedAssignment.id())
                || !appointment.gateWindow().id().equals(lockedWindow.id())) {
            throw new ApiException(HttpStatus.CONFLICT, "Appointment changed while cancelling");
        }
        appointment.cancel(principal.email(), Instant.now());
        appointments.saveAndFlush(appointment);
    }

    private void requireOwnAssignmentIfOperator(Assignment assignment, AppUserPrincipal principal) {
        if (principal.role() == Role.TRANSPORTER_OPERATOR
                && !principal.transporterId().equals(assignment.truckTransporterId())) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Assignment not found");
        }
    }

    private GateWindowDto toWindowDto(GateWindow window) {
        long booked = appointments.countByGateWindow_IdAndStatus(window.id(), BOOKED);
        return new GateWindowDto(window.id(), window.locationCode(), window.gateCode(),
                window.startsAt(), window.endsAt(), window.capacity(), booked,
                Math.max(0, window.capacity() - booked));
    }

    private AppointmentDto toAppointmentDto(Appointment appointment) {
        Assignment assignment = appointment.assignment();
        return new AppointmentDto(appointment.id(), assignment.id(), assignment.containerId(),
                assignment.containerNumber(), assignment.truckTransporterId(),
                assignment.truckTransporterName(), appointment.gateWindow().id(),
                appointment.gateWindow().locationCode(), appointment.gateWindow().gateCode(),
                appointment.gateWindow().startsAt(), appointment.gateWindow().endsAt(),
                appointment.status(), appointment.bookedBy(), appointment.bookedAt());
    }

    private String newId(String prefix) {
        return prefix + "-" + UUID.randomUUID();
    }
}
