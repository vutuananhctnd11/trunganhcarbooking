package com.example.trunganhcar.repository;

import com.example.trunganhcar.entity.MessengerRewardWallet;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface MessengerRewardWalletRepository extends JpaRepository<MessengerRewardWallet, String> {
    @Modifying
    @Query(value = """
            INSERT INTO phone_reward_wallets (phone_number, balance)
            VALUES (:phone, :amount)
            ON DUPLICATE KEY UPDATE balance = balance + :amount
            """, nativeQuery = true)
    void credit(@Param("phone") String phone, @Param("amount") long amount);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select w from MessengerRewardWallet w where w.phoneNumber = :phone")
    Optional<MessengerRewardWallet> findForUpdate(@Param("phone") String phone);
}
