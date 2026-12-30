package com.demo.trucking.service;

import com.demo.trucking.exception.ApiException;
import com.demo.trucking.model.AppUser;
import com.demo.trucking.model.Role;
import com.demo.trucking.repository.AssignmentRepository;
import com.demo.trucking.security.AppUserPrincipal;
import java.util.HashSet;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class DataScopeService {
    private static final String CONFIRMED = "CONFIRMED";
    private final AssignmentRepository assignments;

    public DataScopeService(AssignmentRepository assignments) {
        this.assignments = assignments;
    }

    public boolean hasGlobalOperationalAccess(AppUserPrincipal principal) {
        return principal.role() == Role.ADMIN || principal.role() == Role.DISPATCHER;
    }

    public Set<String> visibleContainerIds(AppUserPrincipal principal) {
        if (principal.role() != Role.TRANSPORTER_OPERATOR) {
            return Set.of();
        }
        return new HashSet<>(assignments.findContainerIdsByTransporterAndStatus(
                principal.transporterId(), CONFIRMED));
    }

    public void requireContainerAccess(String containerId, AppUserPrincipal principal) {
        if (principal.role() == Role.ADMIN || principal.role() == Role.DISPATCHER) {
            return;
        }
        if (principal.role() == Role.TRANSPORTER_OPERATOR
                && assignments.existsByContainer_IdAndTruck_Transporter_IdAndStatus(
                        containerId, principal.transporterId(), CONFIRMED)) {
            return;
        }
        throw new ApiException(HttpStatus.NOT_FOUND, "Container not found");
    }

    public void requireTransporterAccess(String transporterId, AppUserPrincipal principal) {
        if (principal.role() == Role.ADMIN || principal.role() == Role.FLEET_MANAGER) {
            return;
        }
        if (principal.role() == Role.TRANSPORTER_OPERATOR
                && transporterId.equals(principal.transporterId())) {
            return;
        }
        throw new ApiException(HttpStatus.NOT_FOUND, "Transporter not found");
    }

}
