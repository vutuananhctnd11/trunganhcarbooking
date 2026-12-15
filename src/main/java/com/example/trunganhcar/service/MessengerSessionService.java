package com.example.trunganhcar.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

@Service
public class MessengerSessionService {
    private static final Duration TTL = Duration.ofMinutes(30);
    private final ConcurrentHashMap<String, Session> sessions = new ConcurrentHashMap<>();

    public enum Step { WAITING_STAR, WAITING_COMMENT }

    public record Session(String tripCode, Step step, Instant startedAt, Instant expiresAt) {
        public static Session start(String tripCode, Step step) {
            return start(tripCode, step, null);
        }

        public static Session start(String tripCode, Step step, Instant sentAt) {
            Instant now = Instant.now();
            return new Session(tripCode, step, sentAt == null ? now : sentAt, now.plus(TTL));
        }
    }

    public void update(String psid, Function<Session, Session> transition) {
        sessions.compute(psid, (key, session) ->
                transition.apply(session != null && !expired(session) ? session : null));
    }

    public void clear(String psid) {
        sessions.remove(psid);
    }

    @Scheduled(fixedDelay = 60_000)
    public void removeExpired() {
        sessions.entrySet().removeIf(entry -> expired(entry.getValue()));
    }

    private boolean expired(Session session) {
        return !session.expiresAt().isAfter(Instant.now());
    }
}
