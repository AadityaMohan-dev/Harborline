package com.demo.trucking.repository;

import com.demo.trucking.model.Assignment;
import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AssignmentRepository extends JpaRepository<Assignment, String> {
    @Query(value = "SELECT nextval('assignment_id_seq')", nativeQuery = true)
    long nextAssignmentId();

    boolean existsByContainer_IdAndStatus(String containerId, String status);
    boolean existsByContainer_IdAndTruck_Transporter_IdAndStatus(
            String containerId, String transporterId, String status);
    boolean existsByTruck_IdAndStatus(String truckId, String status);
    boolean existsByDriver_IdAndStatus(String driverId, String status);
    Assignment findFirstByContainer_IdAndStatus(String containerId, String status);

    @Query("select a from Assignment a join fetch a.container where a.container.id in :containerIds "
            + "and a.status = :status")
    List<Assignment> findByContainerIdsAndStatus(
            @Param("containerIds") List<String> containerIds, @Param("status") String status);

    @Query("select a from Assignment a join fetch a.container c join fetch a.truck t "
            + "join fetch t.transporter order by a.createdAt")
    List<Assignment> findAllForReporting();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Assignment a where a.id = :id")
    Optional<Assignment> findByIdForUpdate(@Param("id") String id);

    @Query("select a.container.id from Assignment a where a.truck.transporter.id = :transporterId "
            + "and a.status = :status")
    List<String> findContainerIdsByTransporterAndStatus(
            @Param("transporterId") String transporterId, @Param("status") String status);
}
