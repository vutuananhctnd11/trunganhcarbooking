package com.example.trunganhcar.repository;

import com.example.trunganhcar.entity.Account;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AccountRepository extends JpaRepository<Account, Long> {
    @EntityGraph(attributePaths = "driver")
    Optional<Account> findByUsername(String username);

    boolean existsByUsername(String username);

    Optional<Account> findByDriverId(Long driverId);

    @Query(value = """
            SELECT a.* FROM accounts a
            WHERE a.role = 'ROLE_DRIVER' AND a.driver_id IS NOT NULL
              AND REGEXP_REPLACE(a.username, '[^0-9]', '') IN (:localPhone, :internationalPhone)
            """, nativeQuery = true)
    List<Account> findDriverAccountsByPhoneVariants(@Param("localPhone") String localPhone,
                                                    @Param("internationalPhone") String internationalPhone);

    @Override
    @EntityGraph(attributePaths = "driver")
    Optional<Account> findById(Long id);
}
