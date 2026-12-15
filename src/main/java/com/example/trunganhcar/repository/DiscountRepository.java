package com.example.trunganhcar.repository;

import com.example.trunganhcar.entity.Discount;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DiscountRepository extends JpaRepository<Discount, Long> {

    Optional<Discount> findByCodeIgnoreCase(String code);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Discount> findOneByCodeIgnoreCase(String code);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Discount> findOneById(Long id);

    Optional<Discount> findByLoyaltyMessageKey(String key);

    boolean existsByCodeIgnoreCase(String code);

    Page<Discount> findByIsActive(Boolean isActive, Pageable pageable);

    List<Discount> findByIsActiveTrueAndLoyaltyOwnerPsidIsNull();
}
