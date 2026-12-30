package com.demo.trucking.repository;

import com.demo.trucking.model.Container;
import com.demo.trucking.model.ContainerStatus;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ContainerRepository extends JpaRepository<Container, String>, JpaSpecificationExecutor<Container> {
    @Query("""
            select count(c) as totalContainers,
                   coalesce(sum(case when c.status = :ready then 1 else 0 end), 0) as readyForPickup,
                   coalesce(sum(case when c.status = :awaiting then 1 else 0 end), 0) as awaitingRelease,
                   coalesce(sum(case when c.status = :transit then 1 else 0 end), 0) as inTransit,
                   avg(c.dwellHours) as averageDwellHours
            from Container c
            where (:globalAccess = true or (:transporterId is not null and exists (
                select a.id from Assignment a
                where a.container = c
                  and a.truck.transporter.id = :transporterId
                  and a.status = 'CONFIRMED'
            )))
            """)
    ContainerDashboardSummary summarizeOperationalContainers(
            @Param("globalAccess") boolean globalAccess,
            @Param("transporterId") String transporterId,
            @Param("ready") ContainerStatus ready,
            @Param("awaiting") ContainerStatus awaiting,
            @Param("transit") ContainerStatus transit);

    boolean existsByCustomerNameIgnoreCase(String customerName);

    List<Container> findByCustomerNameIgnoreCaseOrderByIdAsc(String customerName);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Container c where c.containerNumber = :containerNumber")
    Optional<Container> findByContainerNumberForUpdate(@Param("containerNumber") String containerNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Container c where c.id = :id")
    Optional<Container> findByIdForUpdate(@Param("id") String id);
}
