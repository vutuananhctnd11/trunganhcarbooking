package com.example.trunganhcar.repository;

import com.example.trunganhcar.entity.Account;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AccountRepository extends JpaRepository<Account, Long> {
    @EntityGraph(attributePaths = "driver")
    Optional<Account> findByUsername(String username);

    Optional<Account> findByDriverId(Long driverId);

    @Override
    @EntityGraph(attributePaths = "driver")
    Optional<Account> findById(Long id);
}
