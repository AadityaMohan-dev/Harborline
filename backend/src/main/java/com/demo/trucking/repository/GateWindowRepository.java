package com.demo.trucking.repository;

import com.demo.trucking.model.GateWindow;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GateWindowRepository extends JpaRepository<GateWindow, String> {
    List<GateWindow> findByStartsAtAfterOrderByStartsAtAsc(Instant startsAt);

    @Query("""
            select count(g) from GateWindow g
            where g.locationCode = :locationCode and g.gateCode = :gateCode
              and g.startsAt < :endsAt and g.endsAt > :startsAt
            """)
    long countOverlappingWindows(@Param("locationCode") String locationCode,
                                 @Param("gateCode") String gateCode,
                                 @Param("startsAt") Instant startsAt,
                                 @Param("endsAt") Instant endsAt);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select g from GateWindow g where g.id = :id")
    Optional<GateWindow> findByIdForUpdate(@Param("id") String id);
}
