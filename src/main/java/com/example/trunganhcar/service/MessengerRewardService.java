package com.example.trunganhcar.service;

import com.example.trunganhcar.entity.MessengerRewardWallet;
import com.example.trunganhcar.repository.DiscountRepository;
import com.example.trunganhcar.repository.MessengerRewardWalletRepository;
import com.example.trunganhcar.util.PhoneNumberUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class MessengerRewardService {
    static final long MAX_VOUCHER_AMOUNT = 9_999_999_999L;
    private static final BigDecimal REWARD_RATE = new BigDecimal("0.02");
    private static final SecureRandom VOUCHER_RANDOM = new SecureRandom();
    private static final int MAX_CODE_ATTEMPTS = 32;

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

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Redemption redeem(String psid, String phone, String messageId, long amount) {
        if (amount <= 0 || amount > MAX_VOUCHER_AMOUNT || messageId == null || messageId.isBlank()) {
            throw new IllegalArgumentException("Invalid Messenger reward redemption");
        }

        String ownerPhone = PhoneNumberUtils.normalize(phone);
        // Khóa ví đến lúc commit để hai yêu cầu đồng thời không thể cùng tiêu một số dư.
        wallets.credit(ownerPhone, 0);
        var wallet = wallets.findForUpdate(ownerPhone).orElseThrow();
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

        for (int attempt = 0; attempt < MAX_CODE_ATTEMPTS; attempt++) {
            String code = String.format(Locale.ROOT, "TRUNGANHCAR%06d", VOUCHER_RANDOM.nextInt(1_000_000));
            discounts.insertRewardVoucherIfAvailable(code, BigDecimal.valueOf(amount), psid, ownerPhone, key);
            var issued = discounts.findByLoyaltyMessageKey(key);
            if (issued.isEmpty()) {
                // Mã đã được dùng bởi một voucher khác, thử mã mới trong cùng giao dịch.
                continue;
            }

            var voucher = issued.get();
            if (!ownerPhone.equals(voucher.getLoyaltyOwnerPhone())) {
                throw new IllegalStateException("Reward redemption is already associated with another phone");
            }
            wallet.setBalance(wallet.getBalance() - amount);
            return new Redemption(voucher.getCode(), amount, wallet.getBalance());
        }
        throw new IllegalStateException("Could not allocate a unique reward voucher code");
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
