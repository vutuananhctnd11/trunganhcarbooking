package com.example.trunganhcar.config;

import com.example.trunganhcar.controller.FacebookMessengerWebhookController;
import com.example.trunganhcar.exception.CustomException;
import com.example.trunganhcar.exception.ErrorCode;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.servlet.HandlerExceptionResolver;

import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final HandlerExceptionResolver resolver;

    public SecurityConfig(
            JwtAuthenticationFilter jwtAuthenticationFilter,
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.resolver = resolver;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, authException) -> {
                            // Chuyển tiếp ngoại lệ CustomException sang GlobalExceptionHandler xử lý tập trung
                            resolver.resolveException(
                                    request,
                                    response,
                                    null,
                                    new CustomException(ErrorCode.UNAUTHORIZED, "Vui lòng đăng nhập với token hợp lệ để thực hiện thao tác này!")
                            );
                        })
                        .accessDeniedHandler((request, response, accessDeniedException) -> {
                            // Chuyển tiếp ngoại lệ CustomException sang GlobalExceptionHandler xử lý tập trung
                            resolver.resolveException(
                                    request,
                                    response,
                                    null,
                                    new CustomException(ErrorCode.FORBIDDEN, "Bạn không có quyền thực hiện thao tác này!")
                            );
                        })
                )
                .authorizeHttpRequests(auth -> auth
                        // 1. Công khai: Đăng ký & Đăng nhập (Tài xế & Admin)
                        .requestMatchers("/api/v1/auth/**").permitAll()

                        // 2. Công khai: Luồng đặt xe & tra cứu hành trình cuốc xe cho khách hàng
                        .requestMatchers("/api/v1/bookings/**").permitAll()
                        .requestMatchers("/api/v1/trips/**").permitAll()

                        // 3. Công khai: API Khách hàng xem lịch trình tài xế theo ngày (phục vụ chọn xe khi đặt)
                        .requestMatchers(HttpMethod.GET, "/api/v1/drivers/*/schedule").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/drivers/*/reviews").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/reviews/featured").permitAll()

                        // 4. Công khai: Banner trang chủ, gói cước ưu đãi và kiểm tra voucher
                        .requestMatchers(HttpMethod.GET, "/api/v1/banners").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/promotion-trips", "/api/v1/promotion-trips/*").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/discounts/validate").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/discounts/public").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/drivers").permitAll()

                        // 5. Công khai: Chuyển hướng cuộc gọi, Webhook Telegram, Swagger, Giao diện web
                        .requestMatchers("/api/v1/call/**").permitAll()
                        .requestMatchers("/api/v1/driver/telegram/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/webhooks/messenger").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/webhooks/messenger").permitAll()
                        .requestMatchers("/trip/**", "/index.html", "/static/**").permitAll()
                        .requestMatchers("/swagger-ui/**", "/v3/api-docs/**").permitAll()

                        // 6. Tất cả các API còn lại đều bắt buộc phải xác thực (authen).
                        // Phân quyền cụ thể (Role DRIVER / ADMIN) được kiểm soát qua @PreAuthorize trên từng Controller
                        .anyRequest().authenticated()
                )
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOriginPatterns(List.of("*"));
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
