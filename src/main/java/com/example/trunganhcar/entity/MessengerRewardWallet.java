package com.example.trunganhcar.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Entity
@Getter
@Table(name = "messenger_reward_wallets")
public class MessengerRewardWallet {
    @Id
    @Column(name = "messenger_psid", length = 64)
    private String messengerPsid;

    @Setter
    @Column(nullable = false)
    private long balance;
}
