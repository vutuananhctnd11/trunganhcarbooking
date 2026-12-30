package com.example.trunganhcar.repository;

import com.example.trunganhcar.entity.Discount;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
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

    @Modifying
    @Query(value = """
            INSERT INTO discounts (code, title, discount_type, discount_value, min_trip_price,
                                   usage_limit, used_count, is_active, loyalty_owner_psid,
                                   loyalty_owner_phone, loyalty_message_key, created_at, updated_at)
            VALUES (:code, 'Voucher đổi tiền thưởng Trung Anh Car', 'FIXED_AMOUNT', :amount, 0,
                    1, 0, TRUE, :psid, :phone, :messageKey, CURRENT_TIMESTAMP(6), CURRENT_TIMESTAMP(6))
            ON DUPLICATE KEY UPDATE id = id
            """, nativeQuery = true)
    void insertRewardVoucherIfAvailable(@Param("code") String code, @Param("amount") BigDecimal amount,
                                        @Param("psid") String psid, @Param("phone") String phone,
                                        @Param("messageKey") String messageKey);


    boolean existsByCodeIgnoreCase(String code);

    Page<Discount> findByIsActive(Boolean isActive, Pageable pageable);

    @Query("""
            SELECT d FROM Discount d
            WHERE d.isActive = true AND d.loyaltyOwnerPhone IS NULL
              AND d.loyaltyOwnerPsid IS NULL AND d.loyaltyMessageKey IS NULL
            """)
    List<Discount> findActivePublicDiscounts();
}
