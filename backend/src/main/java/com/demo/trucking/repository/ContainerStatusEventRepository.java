package com.demo.trucking.repository;

import com.demo.trucking.model.ContainerStatusEvent;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ContainerStatusEventRepository extends JpaRepository<ContainerStatusEvent, String> {
    List<ContainerStatusEvent> findByContainer_IdOrderByOccurredAtAsc(String containerId);

    Optional<ContainerStatusEvent> findBySourceAndSourceEventId(String source, String sourceEventId);

    @Query("select e from ContainerStatusEvent e join fetch e.container order by e.occurredAt")
    List<ContainerStatusEvent> findAllForReporting();
}
