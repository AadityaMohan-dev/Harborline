package com.demo.trucking.repository;

import com.demo.trucking.model.Transporter;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TransporterRepository extends JpaRepository<Transporter, String> {
    boolean existsByNameIgnoreCase(String name);
    Optional<Transporter> findByNameIgnoreCase(String name);
}
