package com.example.trunganhcar.config;

import com.example.trunganhcar.util.JwtTokenProvider;
import com.example.trunganhcar.entity.Account;
import com.example.trunganhcar.repository.AccountRepository;
import com.example.trunganhcar.repository.AuthSessionRepository;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.util.Collections;

@Component
@RequiredArgsConstructor
@Slf4j
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtTokenProvider jwtTokenProvider;
    private final AccountRepository accountRepository;
    private final AuthSessionRepository authSessions;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        try {
            String jwt = getJwtFromRequest(request);

            if (StringUtils.hasText(jwt)) {
                var token = jwtTokenProvider.parseAccessToken(jwt);
                if (authSessions.existsByIdAndAccountIdAndExpiresAtAfter(token.sessionId(), token.accountId(), Instant.now())) {
                    accountRepository.findById(token.accountId())
                            .filter(Account::canAuthenticate)
                            .ifPresent(account -> authenticate(account, request));
                }
            }
        } catch (JwtException | IllegalArgumentException ex) {
            log.debug("Token xác thực không hợp lệ");
        }

        filterChain.doFilter(request, response);
    }

    private void authenticate(Account account, HttpServletRequest request) {
        Long principal = account.getDriver() == null ? account.getId() : account.getDriver().getId();
        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                principal, null, Collections.singletonList(new SimpleGrantedAuthority(account.getRole().name()))
        );
        authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }

    private String getJwtFromRequest(HttpServletRequest request) {
        String bearerToken = request.getHeader("Authorization");
        if (StringUtils.hasText(bearerToken) && bearerToken.startsWith("Bearer ")) {
            return bearerToken.substring(7);
        }
        return null;
    }
}

