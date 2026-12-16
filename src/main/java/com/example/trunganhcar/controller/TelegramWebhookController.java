package com.example.trunganhcar.controller;

import com.example.trunganhcar.config.TelegramProperties;
import com.example.trunganhcar.dto.telegram.TelegramDto.Update;
import com.example.trunganhcar.service.TelegramBotService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

@Tag(name = "3. Telegram Webhook APIs", description = "Endpoint tiếp nhận webhook từ Telegram Bot")
@RestController
@RequestMapping("/api/v1/driver/telegram")
@RequiredArgsConstructor
@Slf4j
public class TelegramWebhookController {

    private final TelegramBotService telegramBotService;
    private final TelegramProperties telegramProperties;

    @Operation(summary = "Tiếp nhận Webhook Telegram", description = "Xử lý CallbackQuery khi tài xế bấm nút trên Telegram Bot (ACCEPT, REJECT, ARRIVING, DONE...)")
    @PostMapping("/webhook")
    public ResponseEntity<String> handleTelegramWebhook(
            @RequestHeader(name = "X-Telegram-Bot-Api-Secret-Token", required = false) String secret,
            @RequestBody Update update) {
        String expected = telegramProperties.getWebhookSecret();
        boolean secretConfigured = !expected.isBlank();
        boolean headerPresent = secret != null && !secret.isBlank();
        if (!secretConfigured || !headerPresent || !MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8), secret.getBytes(StandardCharsets.UTF_8))) {
            log.warn("Từ chối webhook Telegram: secretConfigured={}, secretHeaderPresent={}",
                    secretConfigured, headerPresent);
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        log.debug("Nhận webhook Telegram: updateId={}", update.getUpdateId());

        if (update.getCallbackQuery() != null) {
            log.info("Nhận callback query: data={} từ user: {}",
                    update.getCallbackQuery().getData(),
                    update.getCallbackQuery().getFrom() != null ? update.getCallbackQuery().getFrom().getUsername() : "unknown");

            telegramBotService.handleCallbackQuery(update.getCallbackQuery());
        }

        // Luôn trả về 200 OK để Telegram ghi nhận thành công và không retry
        return ResponseEntity.ok("OK");
    }
}

