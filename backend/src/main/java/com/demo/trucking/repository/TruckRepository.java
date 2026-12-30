package com.demo.trucking.repository;

import com.demo.trucking.model.Truck;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface TruckRepository extends JpaRepository<Truck, String> {
    List<Truck> findByTransporter_IdOrderByIdAsc(String transporterId);
    boolean existsByVehicleRegistrationIgnoreCase(String vehicleRegistration);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Truck t where t.id = :id")
    Optional<Truck> findByIdForUpdate(@Param("id") String id);
}
