package com.example.trunganhcar.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.example.trunganhcar.entity.CustomerMessengerProfile;
import com.example.trunganhcar.entity.Trip;
import com.example.trunganhcar.entity.TripReview;
import com.example.trunganhcar.enums.TripStatus;
import com.example.trunganhcar.repository.CustomerMessengerProfileRepository;
import com.example.trunganhcar.repository.DriverRepository;
import com.example.trunganhcar.service.MessengerSessionService.Session;
import com.example.trunganhcar.service.MessengerSessionService.Step;
import com.example.trunganhcar.util.PhoneNumberUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;
import java.time.Instant;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

@Service
@Slf4j
public class MessengerService {
    public static final String REF_PREFIX = "TRIP_";
    private static final Pattern BALANCE_COMMAND = Pattern.compile(
            "^xem\\s+(?:điểm|diem)$", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern REDEEM_COMMAND = Pattern.compile(
            "^(?:đổi\\s+điểm|doi\\s+diem)(?:\\s+(.*))?$", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern REDEEM_AMOUNT = Pattern.compile("([0-9]{1,10})\\s*(k)?", Pattern.CASE_INSENSITIVE);

    private final String pageId;
    private final String accessToken;
    private final RestClient client;
    private final ObjectMapper objectMapper;
    private final DriverRepository drivers;
    private final String trackingBaseUrl;
    private final TripService trips;
    private final MessengerSessionService sessions;
    private final TelegramBotService telegram;
    private final MessengerRewardService rewards;
    private final CustomerMessengerProfileRepository customerProfiles;

    public MessengerService(
            @Value("${facebook.messenger.page-id}") String pageId,
            @Value("${facebook.messenger.page-access-token}") String accessToken,
            @Value("${facebook.messenger.graph-api-url}") String graphApiUrl,
            @Value("${facebook.messenger.tracking-base-url:https://trunganhcar.io.vn}") String trackingBaseUrl,
            ObjectMapper objectMapper,
            DriverRepository drivers,
            @Lazy TripService trips,
            MessengerSessionService sessions,
            @Lazy TelegramBotService telegram,
            MessengerRewardService rewards,
            CustomerMessengerProfileRepository customerProfiles) {
        this.pageId = pageId;
        this.accessToken = accessToken;
        this.objectMapper = objectMapper;
        this.drivers = drivers;
        this.trips = trips;
        this.sessions = sessions;
        this.telegram = telegram;
        this.rewards = rewards;
        this.customerProfiles = customerProfiles;
        this.trackingBaseUrl = trackingBaseUrl.replaceFirst("/+$", "");
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .build());
        factory.setReadTimeout(Duration.ofSeconds(5));
        client = RestClient.builder().baseUrl(graphApiUrl).requestFactory(factory).build();
    }

    public String referralLink(String code, String nonce) {
        return "https://m.me/" + pageId + "?ref=" + REF_PREFIX + code + "-" + nonce;
    }

    @Async
    public void sendTripUpdate(Trip trip, TripStatus status, boolean linked) {
        deliverTripUpdate(trip, status, linked, null);
    }

    @Async
    public void sendTripStatusUpdate(Trip trip, TripStatus status, String reason) {
        deliverTripUpdate(trip, status, false, reason);
    }

    private void deliverTripUpdate(Trip trip, TripStatus status, boolean linked, String reason) {
        String psid = trip.getMessengerPsid();
        if (!StringUtils.hasText(psid)) {
            return;
        }
        var driver = trip.getDriverId() != null && (status == TripStatus.CONFIRMED || status == TripStatus.ARRIVING)
                ? drivers.findById(trip.getDriverId()).orElse(null) : null;
        send(psid, TripMessageBuilder.status(trip, status, driver, linked, reason, trackingBaseUrl));
    }

    public void sendUpcomingTripInfo(String psid) {
        sessions.clear(psid);
        send(psid, TripMessageBuilder.upcoming(trips.findUpcomingMessengerTrip(psid).orElse(null), trackingBaseUrl));
    }

    public boolean handleRewardMessage(String psid, String text, String messageId) {
        String message = text.strip();
        if (BALANCE_COMMAND.matcher(message).matches()) {
            showRewardBalances(psid);
            return true;
        }
        var command = REDEEM_COMMAND.matcher(message);
        if (!command.matches()) {
            return false;
        }
        String argument = command.group(1) == null ? "" : command.group(1).strip();
        String[] parts = argument.split("\\s+", 2);
        if (parts.length != 2) {
            sendText(psid, "Nhắn “đổi điểm <số điện thoại> <mệnh giá>”. Ví dụ: “đổi điểm 0912345678 50k”.");
            return true;
        }
        String phone = PhoneNumberUtils.normalize(parts[0]);
        if (!linkedPhones(psid).contains(phone) || !isRewardPhoneOwner(psid, phone)) {
            sendText(psid, "Số điện thoại này chưa được xác minh cho Messenger của bạn. Nhắn “xem điểm” để xem các số đủ điều kiện.");
            return true;
        }
        var amountMatch = REDEEM_AMOUNT.matcher(parts[1]);
        if (!amountMatch.matches()) {
            sendText(psid, "Nhập mệnh giá như 50k hoặc 50000. Ví dụ: “đổi điểm 0912345678 50k”.");
            return true;
        }
        long amount = Long.parseLong(amountMatch.group(1)) * (amountMatch.group(2) == null ? 1 : 1_000);
        if (amount <= 0 || amount > MessengerRewardService.MAX_VOUCHER_AMOUNT) {
            sendText(psid, "Mệnh giá không hợp lệ. Ví dụ: “đổi điểm 0912345678 50k”.");
            return true;
        }
        if (!StringUtils.hasText(messageId)) {
            sendText(psid, "Chưa xác nhận được yêu cầu đổi điểm. Bạn vui lòng gửi lại tin nhắn.");
            return true;
        }

        var result = rewards.redeem(psid, phone, messageId, amount);
        if (result.code() == null) {
            sendText(psid, "Số dư của bạn là " + formatVnd(result.balance())
                    + ", chưa đủ để đổi voucher " + formatVnd(result.amount()) + ".");
        } else {
            sendText(psid, "🎟️ Voucher " + formatVnd(result.amount()) + ": " + result.code()
                    + "\nNhập mã khi đặt xe bằng số điện thoại " + phone + ". Mã dùng được 1 lần."
                    + "\nSố dư còn lại: " + formatVnd(result.balance()) + ".");
        }
        return true;
    }

    private void showRewardBalances(String psid) {
        List<String> balances = linkedPhones(psid).stream()
                .filter(phone -> isRewardPhoneOwner(psid, phone))
                .map(phone -> phone + " · " + formatVnd(rewards.balance(phone)))
                .toList();
        if (balances.isEmpty()) {
            sendText(psid, "Messenger của bạn chưa có số điện thoại đủ điều kiện xem điểm. Hãy liên kết chuyến đi hoặc liên hệ Trung Anh Car.");
            return;
        }
        sendText(psid, "Điểm thưởng theo số điện thoại\n" + String.join("\n", balances)
                + "\nĐể đổi voucher, nhắn “đổi điểm <số điện thoại> <mệnh giá>”.");
    }

    private List<String> linkedPhones(String psid) {
        return customerProfiles.findByMessengerPsidOrderByPhoneNumber(psid).stream()
                .map(CustomerMessengerProfile::getPhoneNumber)
                .map(PhoneNumberUtils::normalize)
                .distinct()
                .toList();
    }

    private boolean isRewardPhoneOwner(String psid, String phone) {
        return customerProfiles.findOwnersOfPhone(phone).equals(List.of(psid));
    }

    private String formatVnd(long amount) {
        return NumberFormat.getIntegerInstance(Locale.forLanguageTag("vi-VN")).format(amount) + "đ";
    }

    public void askForTripRating(String psid, String tripCode) {
        AtomicReference<TripService.ReviewTarget> requested = new AtomicReference<>();
        sessions.update(psid, current -> {
            var trip = trips.findRateableMessengerTrip(psid, tripCode).orElse(null);
            requested.set(trip);
            return trip != null && trip.rating() == null ? Session.start(tripCode, Step.WAITING_STAR) : current;
        });
        var trip = requested.get();
        if (trip == null) {
            sendText(psid, "Bạn có thể đánh giá chuyến xe của mình sau khi chuyến đã hoàn thành.");
        } else if (trip.rating() != null) {
            sendText(psid, "Chuyến xe #" + tripCode + " đã được bạn đánh giá "
                    + trip.rating() + "⭐ trước đó rồi. Cảm ơn bạn!");
        } else {
            var replies = IntStream.iterate(5, star -> star > 0, star -> star - 1)
                    .mapToObj(star -> Map.of("content_type", "text", "title", "⭐".repeat(star) + " " + star + " sao",
                            "payload", "STAR_" + star + "_" + tripCode))
                    .toList();
            send(psid, Map.of("text", "Bạn chấm chuyến #" + tripCode + " bao nhiêu sao?",
                    "quick_replies", replies));
        }
    }

    public void recordStar(String psid, String tripCode, int star, Instant sentAt) {
        AtomicReference<TripReview> rated = new AtomicReference<>();
        sessions.update(psid, current -> {
            if (current == null || current.step() != Step.WAITING_STAR || !current.tripCode().equals(tripCode)) {
                return current;
            }
            trips.saveMessengerRating(psid, tripCode, star).ifPresent(rated::set);
            return rated.get() == null ? current : Session.start(tripCode, Step.WAITING_COMMENT, sentAt);
        });
        if (rated.get() != null) {
            TripReview review = rated.get();
            telegram.notifyTripReview(review, false);
            String reward = review.getRewardAmount() > 0
                    ? " Bạn đã tích lũy " + formatVnd(review.getRewardAmount()) + " (2% cước chuyến)."
                            + " Nhắn “xem điểm” để xem số dư."
                    : "";
            sendText(psid, "Cảm ơn bạn đã đánh giá " + star + " sao!" + reward
                    + "\nBạn có thể gửi thêm góp ý ở đây nếu muốn.");
        }
    }

    public void recordComment(String psid, String comment, Instant sentAt) {
        if (!StringUtils.hasText(comment)) {
            return;
        }
        AtomicReference<TripReview> reviewed = new AtomicReference<>();
        sessions.update(psid, current -> {
            if (current == null || current.step() != Step.WAITING_COMMENT
                    || (sentAt != null && sentAt.isBefore(current.startedAt()))) {
                return current;
            }
            trips.saveMessengerReviewComment(psid, current.tripCode(), comment.strip()).ifPresent(reviewed::set);
            return reviewed.get() == null ? current : null;
        });
        if (reviewed.get() != null) {
            telegram.notifyTripReview(reviewed.get(), true);
            sendText(psid, "✅ Trung Anh Car đã ghi nhận lời đánh giá của bạn. Chúc bạn luôn bình an trên mọi nẻo đường!");
        }
    }

    private void sendText(String psid, String text) {
        send(psid, Map.of("text", text));
    }

    private void send(String psid, Map<String, ?> message) {
        if (!StringUtils.hasText(accessToken)) {
            log.warn("Messenger send skipped: Page access token is missing");
            return;
        }
        try {
            client.post()
                    .headers(headers -> headers.setBearerAuth(accessToken))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("recipient", Map.of("id", psid),
                            "messaging_type", "RESPONSE",
                            "message", message))
                    .retrieve()
                    .toBodilessEntity();
            log.info("Messenger Send API accepted a message");
        } catch (RestClientResponseException ex) {
            logMetaError(ex);
        } catch (RestClientException ex) {
            log.warn("Messenger Send API request failed: {}", ex.getClass().getSimpleName());
        }
    }

    private void logMetaError(RestClientResponseException ex) {
        try {
            var body = objectMapper.readTree(ex.getResponseBodyAsString());
            var error = body.path("error");
            log.warn("Messenger Send API returned HTTP {}, Meta code {}, subcode {}",
                    ex.getStatusCode().value(), error.path("code").asInt(), error.path("error_subcode").asInt());
        } catch (JsonProcessingException ignored) {
            log.warn("Messenger Send API returned HTTP {}", ex.getStatusCode().value());
        }
    }
}
