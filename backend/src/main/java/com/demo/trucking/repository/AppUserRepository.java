package com.demo.trucking.repository;

import com.demo.trucking.model.AppUser;
import com.demo.trucking.model.Role;
import java.util.List;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import java.util.Optional;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppUserRepository extends JpaRepository<AppUser, String> {
    Optional<AppUser> findByEmailKey(String emailKey);
    boolean existsByEmailKey(String emailKey);
    boolean existsByIdAndEnabledTrue(String id);
    long countByRoleAndEnabledTrue(Role role);
    List<AppUser> findAllByOrderByEmailKeyAsc();
    List<AppUser> findByRoleAndEnabledTrueAndEmailEnabledTrueAndCustomerNameIgnoreCase(
            Role role, String customerName);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from AppUser u where u.id = :id")
    Optional<AppUser> findByIdForUpdate(@Param("id") String id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from AppUser u where u.role = :role and u.enabled = true order by u.id")
    List<AppUser> lockEnabledUsersByRole(@Param("role") Role role);
}
