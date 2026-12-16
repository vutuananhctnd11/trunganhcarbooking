package com.example.trunganhcar.repository;

import com.example.trunganhcar.entity.CustomerMessengerProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface CustomerMessengerProfileRepository extends JpaRepository<CustomerMessengerProfile, String> {
    List<CustomerMessengerProfile> findByMessengerPsidOrderByPhoneNumber(String messengerPsid);

    @Query(value = """
            SELECT DISTINCT messenger_psid
            FROM customer_messenger_profiles
            WHERE REGEXP_REPLACE(REGEXP_REPLACE(TRIM(phone_number), '[[:space:].-]', ''), '^[+]84', '0') = :phone
            """, nativeQuery = true)
    List<String> findOwnersOfPhone(@Param("phone") String phone);

    @Modifying
    @Query(value = """
            INSERT INTO customer_messenger_profiles (phone_number, messenger_psid, updated_at)
            VALUES (:phone, :psid, CURRENT_TIMESTAMP)
            ON DUPLICATE KEY UPDATE updated_at =
                CASE WHEN messenger_psid = :psid THEN CURRENT_TIMESTAMP ELSE updated_at END
            """, nativeQuery = true)
    void register(@Param("phone") String phone, @Param("psid") String psid);
}
