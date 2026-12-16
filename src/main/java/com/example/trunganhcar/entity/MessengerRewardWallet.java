package com.example.trunganhcar.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Entity
@Getter
@Table(name = "phone_reward_wallets")
public class MessengerRewardWallet {
    @Id
    @Column(name = "phone_number", length = 20)
    private String phoneNumber;

    @Setter
    @Column(nullable = false)
    private long balance;
}
