package com.demo.trucking.repository;

import com.demo.trucking.model.Appointment;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AppointmentRepository extends JpaRepository<Appointment, String> {
    long countByGateWindow_IdAndStatus(String gateWindowId, String status);

    boolean existsByAssignment_IdAndStatus(String assignmentId, String status);

    @EntityGraph(attributePaths = {
            "assignment", "assignment.container", "assignment.truck", "assignment.truck.transporter",
            "gateWindow"
    })
    @Query("select a from Appointment a where a.status = 'BOOKED' order by a.bookedAt desc, a.id")
    List<Appointment> findAllActive();

    @EntityGraph(attributePaths = {
            "assignment", "assignment.container", "assignment.truck", "assignment.truck.transporter",
            "gateWindow"
    })
    @Query("""
            select a from Appointment a
            where a.status = 'BOOKED' and a.assignment.truck.transporter.id = :transporterId
            order by a.bookedAt desc, a.id
            """)
    List<Appointment> findActiveByTransporter(@Param("transporterId") String transporterId);

    @EntityGraph(attributePaths = {
            "assignment", "assignment.container", "assignment.truck", "assignment.truck.transporter",
            "gateWindow"
    })
    @Query("select a from Appointment a where a.id = :id")
    Optional<Appointment> findByIdWithDetails(@Param("id") String id);
}
