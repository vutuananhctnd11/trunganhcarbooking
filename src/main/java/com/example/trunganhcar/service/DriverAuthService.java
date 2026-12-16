package com.example.trunganhcar.service;

import com.example.trunganhcar.dto.DriverAuthResponse;
import com.example.trunganhcar.dto.DriverLoginRequest;
import com.example.trunganhcar.dto.DriverRegisterRequest;
import com.example.trunganhcar.dto.DriverResponse;
import com.example.trunganhcar.entity.Account;
import com.example.trunganhcar.entity.Driver;
import com.example.trunganhcar.enums.Role;
import com.example.trunganhcar.exception.CustomException;
import com.example.trunganhcar.exception.ErrorCode;
import com.example.trunganhcar.repository.AccountRepository;
import com.example.trunganhcar.repository.DriverRepository;
import com.example.trunganhcar.util.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class DriverAuthService {

    private final DriverRepository driverRepository;
    private final AccountRepository accountRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;

    private static final String DEMO_PHONE = "0362882882";
    private static final String DEFAULT_ADMIN_USERNAME = "0999999999";

    @Value("${app.admin.initial-password:}")
    private String initialAdminPassword;

    @Value("${app.demo-login.enabled:false}")
    private boolean demoLoginEnabled;

    /**
     * Đăng ký tài xế mới (yêu cầu Admin phê duyệt trước khi được đăng nhập)
     */
    @Transactional
    public DriverAuthResponse register(DriverRegisterRequest request) {
        log.info("Xử lý đăng ký tài xế mới: {} - SĐT: {}", request.getFullName(), request.getPhone());

        String cleanPhone = request.getPhone().trim().replaceAll("[^0-9]", "");
        String cleanPlate = com.example.trunganhcar.util.LicensePlateUtils.formatLicensePlate(request.getLicensePlate());

        if (cleanPhone.isBlank()) {
            throw new CustomException("Số điện thoại không được để trống!");
        }

        if (driverRepository.findByPhone(cleanPhone).isPresent() || accountRepository.existsByUsername(cleanPhone)) {
            throw new CustomException(ErrorCode.PHONE_ALREADY_EXISTS);
        }

        if (driverRepository.findByLicensePlate(cleanPlate).isPresent()) {
            throw new CustomException(ErrorCode.LICENSE_PLATE_ALREADY_EXISTS);
        }

        if (request.getPassword() == null || request.getPassword().trim().length() < 6) {
            throw new CustomException("Mật khẩu phải có tối thiểu 6 ký tự!");
        }

        // Tự động xác định số chỗ ngồi theo dòng xe
        int seatCount = 5;
        String modelLower = request.getVehicleModel().toLowerCase();
        if (modelLower.contains("vf 9") || modelLower.contains("7 chỗ") || modelLower.contains("limo")) {
            seatCount = 7;
        }

        Driver driver = Driver.builder()
                .fullName(request.getFullName().trim())
                .phone(cleanPhone)
                .licensePlate(cleanPlate)
                .vehicleModel(request.getVehicleModel().trim())
                .vehicleColor(request.getVehicleColor() != null ? request.getVehicleColor().trim() : "🔴 Đỏ Crimson (Đỏ đô ánh kim)")
                .seatCount(seatCount)
                .experienceYears(1)
                .rating(5.0)
                .approvalStatus("PENDING") // Chờ Admin phê duyệt
                .isActive(false)          // Chưa kích hoạt cho đến khi được duyệt
                .build();

        Driver saved = driverRepository.save(driver);
        accountRepository.save(Account.builder()
                .username(cleanPhone)
                .passwordHash(passwordEncoder.encode(request.getPassword().trim()))
                .role(Role.ROLE_DRIVER)
                .driver(saved)
                .build());
        log.info("Đăng ký tài xế thành công ID: {}. Đang chờ Admin phê duyệt.", saved.getId());

        return DriverAuthResponse.builder()
                .token(null)
                .tokenType(null)
                .driver(DriverResponse.fromEntity(saved))
                .build();
    }

    /**
     * Đăng nhập tài xế bằng Số điện thoại và Mật khẩu (Kiểm tra trạng thái duyệt và khóa tài khoản)
     */
    @Transactional(readOnly = true)
    public DriverAuthResponse login(DriverLoginRequest request) {
        String inputPhone = request.getPhone() == null ? "" : request.getPhone().trim();
        Account account = findDriverAccount(inputPhone)
                .filter(Account::isEnabled)
                .orElseThrow(() -> new CustomException(ErrorCode.INVALID_CREDENTIALS));

        Driver driver = account.getDriver();
        String password = request.getPassword();
        if (password == null || !(matchesPassword(password, account)
                        || (!password.equals(password.trim()) && matchesPassword(password.trim(), account)))) {
            throw new CustomException(ErrorCode.INVALID_CREDENTIALS);
        }

        // Kiểm tra trạng thái phê duyệt của tài xế
        if ("PENDING".equalsIgnoreCase(driver.getApprovalStatus())) {
            throw new CustomException("Tài khoản của bạn đang chờ Admin phê duyệt. Vui lòng liên hệ Admin để được kích hoạt!");
        }

        if ("REJECTED".equalsIgnoreCase(driver.getApprovalStatus())) {
            String reason = driver.getRejectionReason() != null ? driver.getRejectionReason() : "Thông tin chưa đạt yêu cầu";
            throw new CustomException("Tài khoản của bạn đã bị từ chối phê duyệt. Lý do: " + reason);
        }

        if (!account.canAuthenticate()) {
            throw new CustomException(ErrorCode.DRIVER_INACTIVE, "Tài khoản tài xế hiện đang bị khóa hoặc ngưng hoạt động!");
        }

        return authenticatedResponse(account, DriverResponse.fromEntity(driver));
    }

    private Optional<Account> findDriverAccount(String inputPhone) {
        if (inputPhone.isBlank() || !inputPhone.matches("[+0-9() .-]+")) {
            return Optional.empty();
        }
        var exact = accountRepository.findByUsername(inputPhone)
                .filter(account -> account.getRole() == Role.ROLE_DRIVER && account.getDriver() != null);
        if (exact.isPresent()) {
            return exact;
        }
        String local = localPhone(inputPhone);
        if (local.isEmpty()) {
            return Optional.empty();
        }
        String international = local.matches("0[0-9]{9}") ? "84" + local.substring(1) : local;
        var matches = accountRepository.findDriverAccountsByPhoneVariants(local, international);
        return matches.size() == 1 ? Optional.of(matches.getFirst()) : Optional.empty();
    }

    private String localPhone(String phone) {
        return phone.replaceAll("[^0-9]", "").replaceFirst("^84(?=[0-9]{9}$)", "0");
    }

    /**
     * Đăng nhập Admin
     */
    @Transactional
    public DriverAuthResponse loginAdmin(DriverLoginRequest request) {
        String input = request.getPhone() == null ? "" : request.getPhone().trim().toLowerCase(Locale.ROOT);
        String username = input.matches("[+0-9() .-]+") ? input.replaceAll("[^0-9]", "") : input;
        boolean defaultAdmin = "admin".equals(username) || DEFAULT_ADMIN_USERNAME.equals(username);
        Account account = accountRepository.findByUsername(username).orElse(null);
        if (account == null && defaultAdmin) {
            String alias = "admin".equals(username) ? DEFAULT_ADMIN_USERNAME : "admin";
            account = accountRepository.findByUsername(alias).orElse(null);
        }
        String password = request.getPassword();
        boolean canInitialize = defaultAdmin && initialAdminPassword != null && initialAdminPassword.length() >= 12
                && initialAdminPassword.equals(password);
        if (account == null && canInitialize) {
            account = accountRepository.save(Account.builder()
                    .username(DEFAULT_ADMIN_USERNAME)
                    .displayName("Quản trị viên (Admin)")
                    .passwordHash(passwordEncoder.encode(password))
                    .role(Role.ROLE_ADMIN)
                    .build());
        }
        if (account == null || account.getRole() != Role.ROLE_ADMIN || !account.canAuthenticate()) {
            throw new CustomException(ErrorCode.INVALID_CREDENTIALS);
        }

        if (canInitialize && matchesPassword("admin123", account)) {
            account.setPasswordHash(passwordEncoder.encode(password));
        }
        if ("admin123".equals(password) || !matchesPassword(password, account)) {
            throw new CustomException(ErrorCode.INVALID_CREDENTIALS);
        }
        DriverResponse admin = DriverResponse.builder()
                .id(account.getId())
                .fullName(account.getDisplayName())
                .phone(account.getUsername())
                .isActive(true)
                .role(Role.ROLE_ADMIN.name())
                .build();
        return authenticatedResponse(account, admin);
    }

    /**
     * Đăng nhập nhanh tài xế mẫu (Nút "Vào xem ngay" trên UI demo)
     */
    @Transactional
    public DriverAuthResponse loginDemoDriver() {
        if (!demoLoginEnabled) {
            throw new CustomException(ErrorCode.FORBIDDEN);
        }
        Account account = accountRepository.findByUsername(DEMO_PHONE)
                .filter(a -> a.getRole() == Role.ROLE_DRIVER && a.canAuthenticate())
                .orElseThrow(() -> new CustomException(ErrorCode.INVALID_CREDENTIALS));
        return authenticatedResponse(account, DriverResponse.fromEntity(account.getDriver()));
    }

    private boolean matchesPassword(String password, Account account) {
        return password != null && account.getPasswordHash() != null
                && passwordEncoder.matches(password, account.getPasswordHash());
    }

    private DriverAuthResponse authenticatedResponse(Account account, DriverResponse profile) {
        String token = jwtTokenProvider.generateToken(account.getId(), profile.getPhone(), profile.getFullName(), account.getRole().name());
        return DriverAuthResponse.builder()
                .token(token)
                .tokenType("Bearer")
                .driver(profile)
                .build();
    }
}
