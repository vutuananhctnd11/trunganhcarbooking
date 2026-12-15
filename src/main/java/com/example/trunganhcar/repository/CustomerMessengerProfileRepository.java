package com.example.trunganhcar.repository;

import com.example.trunganhcar.entity.CustomerMessengerProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CustomerMessengerProfileRepository extends JpaRepository<CustomerMessengerProfile, String> {
    @Modifying
    @Query(value = """
            INSERT INTO customer_messenger_profiles (phone_number, messenger_psid, updated_at)
            VALUES (:phone, :psid, CURRENT_TIMESTAMP)
            ON DUPLICATE KEY UPDATE updated_at =
                CASE WHEN messenger_psid = :psid THEN CURRENT_TIMESTAMP ELSE updated_at END
            """, nativeQuery = true)
    void register(@Param("phone") String phone, @Param("psid") String psid);
}
