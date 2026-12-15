package com.example.trunganhcar.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.example.trunganhcar.service.MessengerReferralService;
import com.example.trunganhcar.service.MessengerService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.regex.Pattern;

@RestController
@Slf4j
@RequestMapping("/api/v1/webhooks/messenger")
public class FacebookMessengerWebhookController {
    private static final Pattern RATE = Pattern.compile("RATE_TRIP_([A-Za-z0-9]{1,16})");
    private static final Pattern STAR = Pattern.compile("STAR_([1-5])_([A-Za-z0-9]{1,16})");

    private final String verifyToken;
    private final String pageId;
    private final String appSecret;
    private final ObjectMapper objectMapper;
    private final MessengerReferralService referralService;
    private final MessengerService messengerService;

    public FacebookMessengerWebhookController(
            @Value("${facebook.messenger.verify-token}") String verifyToken,
            @Value("${facebook.messenger.page-id}") String pageId,
            @Value("${facebook.messenger.app-secret}") String appSecret,
            ObjectMapper objectMapper,
            MessengerReferralService referralService,
            MessengerService messengerService) {
        this.verifyToken = verifyToken;
        this.pageId = pageId;
        this.appSecret = appSecret;
        this.objectMapper = objectMapper;
        this.referralService = referralService;
        this.messengerService = messengerService;
    }

    @GetMapping(produces = MediaType.TEXT_PLAIN_VALUE)
    public ResponseEntity<String> verifyWebhook(
            @RequestParam("hub.mode") String mode,
            @RequestParam("hub.verify_token") String token,
            @RequestParam("hub.challenge") String challenge) {
        if (!"subscribe".equals(mode) || !StringUtils.hasText(verifyToken) || !verifyToken.equals(token)) {
            return ResponseEntity.status(403).build();
        }

        return ResponseEntity.ok(challenge);
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> receiveEvent(
            @RequestHeader(name = "X-Hub-Signature-256", required = false) String signature,
            @RequestBody byte[] body) throws GeneralSecurityException {
        if (!hasValidSignature(signature, body)) {
            log.warn("Rejected Messenger webhook: signature validation failed");
            return ResponseEntity.status(403).build();
        }
        JsonNode payload;
        try {
            payload = objectMapper.readTree(body);
        } catch (IOException ex) {
            return ResponseEntity.badRequest().build();
        }
        if (payload != null && "page".equals(payload.path("object").asText())) {
            for (JsonNode entry : payload.path("entry")) {
                if (!pageId.equals(entry.path("id").asText())) {
                    log.debug("Ignoring Messenger webhook for a different Page");
                    continue;
                }
                for (JsonNode event : entry.path("messaging")) {
                    handleEvent(event);
                }
            }
        }
        return ResponseEntity.ok().build();
    }

    private void handleEvent(JsonNode event) {
        String psid = event.path("sender").path("id").asText("");
        JsonNode message = event.path("message");
        if (!psid.matches("[0-9]{1,64}") || pageId.equals(psid) || message.path("is_echo").asBoolean()) {
            return;
        }
        JsonNode postback = event.path("postback");
        String ref = event.path("referral").path("ref").asText("");
        if (!ref.startsWith(MessengerService.REF_PREFIX)) {
            ref = postback.path("referral").path("ref").asText("");
        }
        String action = postback.path("payload").asText("");
        var rate = RATE.matcher(action);
        long timestamp = event.path("timestamp").asLong();
        Instant sentAt = timestamp > 0 ? Instant.ofEpochMilli(timestamp) : null;
        if (ref.startsWith(MessengerService.REF_PREFIX)) {
            handleReferral(psid, ref);
        } else if (rate.matches()) {
            messengerService.askForTripRating(psid, rate.group(1));
        } else if (message.has("quick_reply")) {
            var star = STAR.matcher(message.path("quick_reply").path("payload").asText(""));
            if (star.matches()) {
                messengerService.recordStar(psid, star.group(2), Integer.parseInt(star.group(1)), sentAt);
            }
        } else if (message.path("text").isTextual()) {
            String text = message.path("text").asText().trim();
            if ("check".equalsIgnoreCase(text) || "kiem tra".equalsIgnoreCase(text)) {
                messengerService.sendUpcomingTripInfo(psid);
            } else if (!messengerService.handleRewardMessage(psid, text, message.path("mid").asText(""))) {
                // Lệnh đổi điểm được xử lý riêng, kể cả khi bot đang chờ góp ý.
                messengerService.recordComment(psid, text, sentAt);
            }
        }
    }

    private void handleReferral(String psid, String ref) {
        if (!ref.matches("TRIP_[A-Za-z0-9]{1,16}-[a-f0-9]{32}")) {
            log.warn("Ignoring Messenger referral: invalid trip reference");
            return;
        }
        int separator = ref.lastIndexOf('-');
        String code = ref.substring(MessengerService.REF_PREFIX.length(), separator);
        String nonce = ref.substring(separator + 1);
        referralService.link(code, nonce, psid).ifPresentOrElse(trip -> {
            log.info("Messenger linked for trip {}", trip.getCode());
            messengerService.sendTripUpdate(trip, trip.getStatus(), true);
        }, () -> log.info("Messenger referral produced no new link for trip {}", code));
    }

    private boolean hasValidSignature(String signature, byte[] body) throws GeneralSecurityException {
        if (!StringUtils.hasText(appSecret) || signature == null || !signature.matches("sha256=[a-fA-F0-9]{64}")) {
            return false;
        }
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(appSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return MessageDigest.isEqual(mac.doFinal(body), HexFormat.of().parseHex(signature.substring(7)));
    }
}
