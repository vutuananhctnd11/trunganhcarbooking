package com.example.trunganhcar.service;

import com.example.trunganhcar.entity.Discount;
import com.example.trunganhcar.entity.MessengerRewardWallet;
import com.example.trunganhcar.repository.DiscountRepository;
import com.example.trunganhcar.repository.MessengerRewardWalletRepository;
import com.example.trunganhcar.util.PhoneNumberUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class MessengerRewardService {
    static final long MAX_VOUCHER_AMOUNT = 9_999_999_999L;
    private static final BigDecimal REWARD_RATE = new BigDecimal("0.02");

    private final MessengerRewardWalletRepository wallets;
    private final DiscountRepository discounts;

    @Transactional(propagation = Propagation.MANDATORY)
    public long awardReview(String phone, BigDecimal netFare) {
        // estimatedPrice đã là cước sau giảm giá. Làm tròn xuống đến đồng.
        if (netFare == null || netFare.signum() <= 0) {
            return 0;
        }
        long reward = netFare.multiply(REWARD_RATE).setScale(0, RoundingMode.DOWN).longValueExact();
        if (reward > 0) {
            wallets.credit(PhoneNumberUtils.normalize(phone), reward);
        }
        return reward;
    }

    @Transactional(readOnly = true)
    public long balance(String phone) {
        return wallets.findById(phone).map(MessengerRewardWallet::getBalance).orElse(0L);
    }

    public record Redemption(String code, long amount, long balance) {}

    @Transactional
    public Redemption redeem(String psid, String phone, String messageId, long amount) {
        if (amount <= 0 || amount > MAX_VOUCHER_AMOUNT || messageId == null || messageId.isBlank()) {
            throw new IllegalArgumentException("Invalid Messenger reward redemption");
        }

        // Khóa ví đến lúc commit để hai yêu cầu đồng thời không thể cùng tiêu một số dư.
        wallets.credit(phone, 0);
        var wallet = wallets.findForUpdate(phone).orElseThrow();
        String key = messageKey(psid, messageId);
        var existing = discounts.findByLoyaltyMessageKey(key);
        if (existing.isPresent()) {
            // Meta có thể gửi lại cùng message.mid nếu webhook cần retry.
            var voucher = existing.get();
            return new Redemption(voucher.getCode(), voucher.getDiscountValue().longValueExact(), wallet.getBalance());
        }
        if (wallet.getBalance() < amount) {
            return new Redemption(null, amount, wallet.getBalance());
        }

        String code = "TA-" + UUID.randomUUID().toString().replace("-", "").toUpperCase(Locale.ROOT);
        discounts.save(Discount.builder()
                .code(code)
                .title("Voucher đổi tiền thưởng Trung Anh Car")
                .discountValue(BigDecimal.valueOf(amount))
                .usageLimit(1)
                .loyaltyOwnerPsid(psid)
                .loyaltyOwnerPhone(phone)
                .loyaltyMessageKey(key)
                .build());
        wallet.setBalance(wallet.getBalance() - amount);
        // Voucher và số dư cùng commit hoặc cùng rollback.
        return new Redemption(code, amount, wallet.getBalance());
    }

    private String messageKey(String psid, String messageId) {
        try {
            byte[] input = (psid + ":" + messageId).getBytes(StandardCharsets.UTF_8);
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(input));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
    }
}
