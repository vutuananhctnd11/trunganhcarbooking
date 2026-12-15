package com.example.trunganhcar.service;

import com.example.trunganhcar.entity.Trip;
import com.example.trunganhcar.repository.CustomerMessengerProfileRepository;
import com.example.trunganhcar.repository.TripRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class MessengerReferralService {
    private final TripRepository trips;
    private final CustomerMessengerProfileRepository profiles;

    @Transactional
    public Optional<Trip> link(String code, String nonce, String psid) {
        return trips.findByCodeForUpdate(code)
                .filter(trip -> code.equals(trip.getCode()) && trip.getMessengerPsid() == null)
                .filter(trip -> nonce.equals(trip.getMessengerLinkNonce()))
                .flatMap(trip -> {
                    profiles.register(trip.getCustomerPhone(), psid);
                    return profiles.findById(trip.getCustomerPhone())
                            .filter(profile -> psid.equals(profile.getMessengerPsid()))
                            .map(profile -> {
                                trip.setMessengerPsid(psid);
                                trip.setMessengerLinkNonce(null);
                                return trip;
                            });
                });
    }
}
