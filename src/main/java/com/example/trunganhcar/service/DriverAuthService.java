package com.example.trunganhcar.service;

import com.example.trunganhcar.dto.DriverAuthResponse;
import com.example.trunganhcar.dto.DriverLoginRequest;
import com.example.trunganhcar.dto.DriverRegisterRequest;
import com.example.trunganhcar.dto.DriverResponse;
import com.example.trunganhcar.entity.Driver;
import com.example.trunganhcar.enums.Role;
import com.example.trunganhcar.exception.CustomException;
import com.example.trunganhcar.exception.ErrorCode;
import com.example.trunganhcar.repository.DriverRepository;
import com.example.trunganhcar.util.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class DriverAuthService {

    private final DriverRepository driverRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;

    private static final String DEMO_PHONE = "0362882882";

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

        if (driverRepository.findByPhone(cleanPhone).isPresent()) {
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
                .password(passwordEncoder.encode(request.getPassword().trim()))
                .experienceYears(1)
                .rating(5.0)
                .approvalStatus("PENDING") // Chờ Admin phê duyệt
                .isActive(false)          // Chưa kích hoạt cho đến khi được duyệt
                .role(Role.ROLE_DRIVER)
                .build();

        Driver saved = driverRepository.save(driver);
        log.info("Đăng ký tài xế thành công ID: {}", saved.getId());

        String token = jwtTokenProvider.generateToken(saved.getId(), saved.getPhone(), saved.getFullName(), saved.getRole().name());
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
        String cleanPhone = request.getPhone().trim().replaceAll("[^0-9]", "");
        log.info("Xử lý đăng nhập tài xế SĐT: {}", cleanPhone);

        Driver driver = driverRepository.findByPhone(cleanPhone)
                .orElseThrow(() -> new CustomException(ErrorCode.INVALID_CREDENTIALS));

        if (driver.getPassword() == null || !passwordEncoder.matches(request.getPassword(), driver.getPassword())) {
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

        if (Boolean.FALSE.equals(driver.getIsActive())) {
            throw new CustomException(ErrorCode.DRIVER_INACTIVE, "Tài khoản tài xế hiện đang bị khóa hoặc ngưng hoạt động!");
        }

        String token = jwtTokenProvider.generateToken(driver.getId(), driver.getPhone(), driver.getFullName(), driver.getRole().name());

        return DriverAuthResponse.builder()
                .token(token)
                .tokenType("Bearer")
                .driver(DriverResponse.fromEntity(driver))
                .build();
    }

    /**
     * Đăng nhập Admin
     */
    @Transactional
    public DriverAuthResponse loginAdmin(DriverLoginRequest request) {
        String inputPhone = request.getPhone() != null ? request.getPhone().trim() : "";
        String cleanPhone = inputPhone.replaceAll("[^0-9]", "");
        log.info("Xử lý đăng nhập Admin: {}", inputPhone);

        Driver driver = driverRepository.findByPhone(cleanPhone.isBlank() ? inputPhone : cleanPhone).orElse(null);

        // Tạo tài khoản admin mặc định nếu chưa tồn tại
        if (driver == null && ("admin".equalsIgnoreCase(inputPhone) || "0999999999".equals(cleanPhone))) {
            driver = Driver.builder()
                    .fullName("Quản trị viên (Admin)")
                    .phone(cleanPhone.isBlank() ? "0999999999" : cleanPhone)
                    .password(passwordEncoder.encode("admin123"))
                    .role(Role.ROLE_ADMIN)
                    .isActive(true)
                    .build();
            driver = driverRepository.save(driver);
        }

        if (driver == null) {
            throw new CustomException(ErrorCode.INVALID_CREDENTIALS);
        }

        if (driver.getRole() != Role.ROLE_ADMIN) {
            throw new CustomException(ErrorCode.FORBIDDEN, "Tài khoản không có quyền Quản trị viên (Admin)!");
        }

        if (driver.getPassword() == null || !passwordEncoder.matches(request.getPassword(), driver.getPassword())) {
            throw new CustomException(ErrorCode.INVALID_CREDENTIALS);
        }

        String token = jwtTokenProvider.generateToken(driver.getId(), driver.getPhone(), driver.getFullName(), driver.getRole().name());

        return DriverAuthResponse.builder()
                .token(token)
                .tokenType("Bearer")
                .driver(DriverResponse.fromEntity(driver))
                .build();
    }

    /**
     * Đăng nhập nhanh tài xế mẫu (Nút "Vào xem ngay" trên UI demo)
     */
    @Transactional
    public DriverAuthResponse loginDemoDriver() {
        log.info("Xử lý đăng nhập nhanh tài xế mẫu Trung Anh (Chủ xe)...");

        Driver driver = driverRepository.findByPhone(DEMO_PHONE).orElseGet(() -> {
            Driver newDemo = Driver.builder()
                    .fullName("Trung Anh (Chủ xe)")
                    .phone(DEMO_PHONE)
                    .password(passwordEncoder.encode("123456"))
                    .vehicleModel("VinFast VF e34")
                    .seatCount(5)
                    .licensePlate("30K - 868.86")
                    .experienceYears(5)
                    .rating(5.0)
                    .role(Role.ROLE_DRIVER)
                    .approvalStatus("APPROVED")
                    .isActive(true)
                    .build();
            return driverRepository.save(newDemo);
        });

        // Đảm bảo tài xế demo luôn ở trạng thái APPROVED và ACTIVE
        if (!"APPROVED".equalsIgnoreCase(driver.getApprovalStatus()) || Boolean.FALSE.equals(driver.getIsActive())) {
            driver.setApprovalStatus("APPROVED");
            driver.setIsActive(true);
            driver = driverRepository.save(driver);
        }

        String token = jwtTokenProvider.generateToken(driver.getId(), driver.getPhone(), driver.getFullName());

        return DriverAuthResponse.builder()
                .token(token)
                .tokenType("Bearer")
                .driver(DriverResponse.fromEntity(driver))
                .build();
    }
}
