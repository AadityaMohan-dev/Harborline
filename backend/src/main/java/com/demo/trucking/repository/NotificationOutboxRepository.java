package com.demo.trucking.repository;

import com.demo.trucking.model.NotificationOutbox;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationOutboxRepository extends JpaRepository<NotificationOutbox, String> {
    List<NotificationOutbox> findAllByOrderByCreatedAtDesc();

    @Query("select n.id from NotificationOutbox n where n.status = 'PENDING' "
            + "and n.nextAttemptAt <= :now order by n.createdAt")
    List<String> findDueIds(@Param("now") Instant now, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select n from NotificationOutbox n where n.id = :id")
    Optional<NotificationOutbox> findByIdForUpdate(@Param("id") String id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select n from NotificationOutbox n where n.recipientUserId = :recipientUserId "
            + "and n.status = 'PENDING' order by n.createdAt")
    List<NotificationOutbox> findPendingByRecipientForUpdate(
            @Param("recipientUserId") String recipientUserId);
}
