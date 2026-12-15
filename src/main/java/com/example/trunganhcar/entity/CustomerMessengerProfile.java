package com.example.trunganhcar.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;

import java.time.LocalDateTime;

@Entity
@Getter
@Table(name = "customer_messenger_profiles")
public class CustomerMessengerProfile {
    @Id
    @Column(name = "phone_number", length = 20)
    private String phoneNumber;

    @Column(name = "messenger_psid", nullable = false, length = 64)
    private String messengerPsid;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
