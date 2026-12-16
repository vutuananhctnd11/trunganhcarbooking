package com.example.trunganhcar.service;

import com.example.trunganhcar.config.TelegramProperties;
import com.example.trunganhcar.dto.BookingRequest;
import com.example.trunganhcar.dto.ConflictingTripDto;
import com.example.trunganhcar.dto.DiscountValidateResponse;
import com.example.trunganhcar.dto.DriverTripUpdateRequest;
import com.example.trunganhcar.dto.TripAvailabilityRequest;
import com.example.trunganhcar.dto.TripAvailabilityResponse;
import com.example.trunganhcar.dto.TripResponse;
import com.example.trunganhcar.entity.Driver;
import com.example.trunganhcar.entity.CustomerMessengerProfile;
import com.example.trunganhcar.entity.PromotionTrip;
import com.example.trunganhcar.entity.Trip;
import com.example.trunganhcar.entity.TripReview;
import com.example.trunganhcar.enums.TripStatus;
import com.example.trunganhcar.event.BookingCreatedEvent;
import com.example.trunganhcar.event.TripStatusChangedEvent;
import com.example.trunganhcar.exception.CustomException;
import com.example.trunganhcar.exception.ErrorCode;
import com.example.trunganhcar.repository.CustomerMessengerProfileRepository;
import com.example.trunganhcar.repository.DriverRepository;
import com.example.trunganhcar.repository.PromotionTripRepository;
import com.example.trunganhcar.repository.TripRepository;
import com.example.trunganhcar.repository.TripReviewRepository;
import com.example.trunganhcar.util.NanoIdUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class TripService {

    private final TripRepository tripRepository;
    private final TripReviewRepository tripReviews;
    private final DriverRepository driverRepository;
    private final PromotionTripRepository promotionTripRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final PricingService pricingService;
    private final DiscountService discountService;
    private final CustomerMessengerProfileRepository messengerProfiles;
    private final MessengerService messengerService;
    private final MessengerRewardService messengerRewards;
    private final TelegramProperties telegramProperties;

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy");

    /**
     * Tạo chuyến đi mới cho khách hàng
     */
    @Transactional
    public TripResponse createBooking(BookingRequest request, String baseUrl) {
        log.info("Bắt đầu xử lý đơn đặt xe từ khách: {} - SĐT: {}", request.getCustomerName(), request.getCustomerPhone());

        // Sinh mã NanoID ngẫu nhiên (10 ký tự) và đảm bảo không bị trùng
        String code;
        int attempts = 0;
        do {
            code = NanoIdUtils.randomNanoId();
            attempts++;
            if (attempts > 5) {
                // Dự phòng nếu trùng lặp (xác suất gần như bằng 0)
                code = NanoIdUtils.randomNanoId(12);
            }
        } while (tripRepository.existsByCode(code));

        LocalDateTime pickupTime = request.getPickupTime() != null ? request.getPickupTime() : LocalDateTime.now();

        // Xử lý thời gian di chuyển, bufferMinutes (mặc định 30 phút) và tính busyUntil
        Long bufferMinutes = request.getBufferMinutes() != null ? request.getBufferMinutes() : 30L;
        Long travelTime = request.getTravelTime() != null ? request.getTravelTime() : 0L;

        // Đảm bảo tọa độ không bị null theo ràng buộc database
        String pickupCoords = request.getPickupCoordinates() != null ? request.getPickupCoordinates().trim() : "";
        String dropoffCoords = request.getDropoffCoordinates() != null ? request.getDropoffCoordinates().trim() : "";

        // Xử lý gói cước chuyến cố định theo chương trình quảng cáo
        boolean isFixed = Boolean.TRUE.equals(request.getIsFixedTrip()) || request.getPromotionTripId() != null;
        Long promoTripId = null;
        String dropoffAddress = request.getDropoffAddress() != null ? request.getDropoffAddress().trim() : "";
        boolean isRoundTrip = Boolean.TRUE.equals(request.getIsRoundTrip());

        BigDecimal calculatedBasePrice;

        if (isFixed && request.getPromotionTripId() != null) {
            promoTripId = request.getPromotionTripId();
            PromotionTrip promoTrip = promotionTripRepository.findById(promoTripId).orElse(null);

            if (promoTrip != null) {
                if (dropoffAddress.isBlank() && promoTrip.getDropoffAddress() != null) {
                    dropoffAddress = promoTrip.getDropoffAddress();
                }
                if (travelTime <= 0 && promoTrip.getTravelTime() != null) {
                    travelTime = promoTrip.getTravelTime().longValue();
                }

                BigDecimal basePromo = promoTrip.getPrice() != null ? promoTrip.getPrice() : BigDecimal.ZERO;
                if (isRoundTrip) {
                    basePromo = basePromo.multiply(BigDecimal.valueOf(1.0 + PricingService.ROUND_TRIP_RETURN_RATIO));
                }
                BigDecimal waitFee = pricingService.calculateWaitingFee(request.getWaitHours());
                calculatedBasePrice = basePromo.add(waitFee);
            } else {
                calculatedBasePrice = pricingService.calculateTripPrice(request.getDistanceKm(), request.getWaitHours(), isRoundTrip);
            }
        } else {
            // Tính cước di chuyển theo công thức chuẩn:
            // Giá mở cửa 2km đầu: 30.500, km 3-12: 14.700, km 13-25: 13.800, km 26+: 11.900
            // Chiều về 65% chiều đi, Chờ miễn phí 30p (0.5h), 30k/h tiếp theo
            calculatedBasePrice = pricingService.calculateTripPrice(request.getDistanceKm(), request.getWaitHours(), isRoundTrip);
        }

        // Quãng đường và thời gian khi đi 2 chiều:
        // "Checkbox đi 2 chiều: Chiều về chỉ tính giá 65% chiều đi, quãng đường và thời gian x2"
        BigDecimal distanceKm = request.getDistanceKm();
        long totalTravelMinutes = travelTime;
        if (isRoundTrip) {
            if (distanceKm != null) {
                distanceKm = distanceKm.multiply(BigDecimal.valueOf(2));
            }
            if (totalTravelMinutes > 0) {
                totalTravelMinutes = totalTravelMinutes * 2;
            }
        }
        if (request.getWaitHours() != null && request.getWaitHours() > 0) {
            totalTravelMinutes += Math.round(request.getWaitHours() * 60);
        }
        LocalDateTime busyUntil = pickupTime.plusMinutes(totalTravelMinutes).plusMinutes(bufferMinutes);

        // Kiểm tra xung đột lịch trình tài xế nếu có chỉ định driverId
        if (request.getDriverId() != null) {
            driverRepository.findByIdForUpdate(request.getDriverId())
                    .filter(Driver::isAvailableForBooking)
                    .orElseThrow(() -> new CustomException(ErrorCode.DRIVER_NOT_FOUND));
            List<Trip> conflicts = tripRepository.findConflictingTrips(request.getDriverId(), pickupTime, busyUntil);
            if (!conflicts.isEmpty()) {
                Trip conflictTrip = conflicts.get(0);
                throw new CustomException(
                        ErrorCode.INVALID_TRIP_STATUS,
                        String.format("Tài xế đã bận từ %s đến %s. Vui lòng chọn khung giờ khác!",
                                conflictTrip.getPickupTime().format(TIME_FORMATTER),
                                conflictTrip.getBusyUntil().format(TIME_FORMATTER))
                );
            }
        }

        // Validate mã giảm giá và tính toán số tiền giảm
        String discountCode = null;
        BigDecimal discountAmount = BigDecimal.ZERO;
        String customerPhone = request.getCustomerPhone().trim();
        String customerPsid = messengerProfiles.findById(customerPhone)
                .map(CustomerMessengerProfile::getMessengerPsid).orElse(null);
        if (request.getDiscountCode() != null && !request.getDiscountCode().isBlank()) {
            discountCode = request.getDiscountCode().trim().toUpperCase();
            DiscountValidateResponse discountRes = discountService.consumeForBooking(discountCode, calculatedBasePrice, customerPhone, customerPsid);
            discountAmount = discountRes.getDiscountAmount();
            calculatedBasePrice = discountRes.getFinalPrice();
        }

        Trip trip = Trip.builder()
                .code(code)
                .customerName(request.getCustomerName().trim())
                .customerPhone(customerPhone)
                .messengerLinkNonce(UUID.randomUUID().toString().replace("-", ""))
                .messengerPsid(customerPsid)
                .pickupAddress(request.getPickupAddress().trim())
                .pickupCoordinates(pickupCoords)
                .dropoffAddress(dropoffAddress)
                .dropoffCoordinates(dropoffCoords)
                .distanceKm(distanceKm)
                .estimatedPrice(calculatedBasePrice)
                .discountAmount(discountAmount)
                .pickupTime(pickupTime)
                .travelTime(totalTravelMinutes)
                .bufferMinutes(bufferMinutes)
                .busyUntil(busyUntil)
                .driverId(request.getDriverId())
                .waitHours(request.getWaitHours())
                .isRoundTrip(isRoundTrip)
                .promotionTripId(promoTripId)
                .discountCode(discountCode)
                .luggageOption(request.getLuggageOption())
                .note(request.getNote())
                .status(TripStatus.PENDING)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        Trip savedTrip = tripRepository.save(trip);
        log.info("Đã tạo chuyến xe thành công. ID: {}, Code: {}", savedTrip.getId(), savedTrip.getCode());

        // Bắn sự kiện BookingCreatedEvent (Event-driven) cho Telegram bot xử lý
        eventPublisher.publishEvent(new BookingCreatedEvent(this, savedTrip));

        TripResponse response = TripResponse.fromEntity(savedTrip, findDriverForTripResponse(savedTrip), baseUrl);
        response.setMessengerLink(messengerService.referralLink(savedTrip.getCode(), savedTrip.getMessengerLinkNonce()));
        return response;
    }

    /**
     * Kiểm tra xem chuyến đi sắp đặt có bị xung đột thời gian với lịch trình của tài xế không.
     * busy_until của chuyến phải trước chuyến liền kề tiếp theo, và pickup_time phải sau chuyến liền kề trước đó.
     */
    @Transactional(readOnly = true)
    public TripAvailabilityResponse checkTripAvailability(TripAvailabilityRequest request) {
        LocalDateTime pickupTime = request.getPickupTime();
        if (pickupTime == null) {
            throw new CustomException(ErrorCode.BAD_REQUEST, "Thời gian đón không được để trống");
        }

        // Tính travelTime nếu chưa có
        Long travelTime = request.getTravelTime();
        if (travelTime == null || travelTime <= 0) {
            if (request.getDistanceKm() != null && request.getDistanceKm().compareTo(BigDecimal.ZERO) > 0) {
                // Ước tính thời gian chạy xe: ~35km/h, tối thiểu 15 phút
                travelTime = Math.max(15L, Math.round(request.getDistanceKm().doubleValue() * 1.8));
            } else {
                travelTime = 30L; // Mặc định 30 phút
            }
        }

        // Nếu khứ hồi, nhân đôi travelTime
        if (Boolean.TRUE.equals(request.getIsRoundTrip())) {
            travelTime = travelTime * 2;
        }

        // Cộng thời gian chờ nếu có
        if (request.getWaitHours() != null && request.getWaitHours() > 0) {
            travelTime += Math.round(request.getWaitHours() * 60);
        }

        int bufferMinutes = request.getBufferMinutes() != null ? request.getBufferMinutes() : 30;
        LocalDateTime busyUntil = pickupTime.plusMinutes(travelTime).plusMinutes(bufferMinutes);

        Long driverId = request.getDriverId();
        if (driverId != null) {
            driverRepository.findById(driverId)
                    .filter(Driver::isAvailableForBooking)
                    .orElseThrow(() -> new CustomException(ErrorCode.DRIVER_NOT_FOUND));
        }
        List<Trip> conflicts = tripRepository.findConflictingTrips(driverId, pickupTime, busyUntil);

        if (conflicts.isEmpty()) {
            return TripAvailabilityResponse.builder()
                    .available(true)
                    .message("Khung giờ khả dụng, tài xế có thể nhận chuyến!")
                    .pickupTime(pickupTime)
                    .busyUntil(busyUntil)
                    .driverId(driverId)
                    .conflicts(Collections.emptyList())
                    .build();
        } else {
            List<ConflictingTripDto> conflictDtos = conflicts.stream()
                    .map(ConflictingTripDto::fromEntity)
                    .toList();

            return TripAvailabilityResponse.builder()
                    .available(false)
                    .message(String.format("Khung giờ bị trùng với %d chuyến xe đã nhận của tài xế (từ %s đến %s).",
                            conflicts.size(),
                            pickupTime.format(TIME_FORMATTER),
                            busyUntil.format(TIME_FORMATTER)))
                    .pickupTime(pickupTime)
                    .busyUntil(busyUntil)
                    .driverId(driverId)
                    .conflicts(conflictDtos)
                    .build();
        }
    }

    /**
     * Lấy các chuyến sắp tới / đang diễn ra của khách hàng theo số điện thoại (không cần đăng nhập)
     */
    @Transactional(readOnly = true)
    public List<TripResponse> getUpcomingTripsByPhone(String phone, String baseUrl) {
        if (phone == null || phone.isBlank()) {
            throw new CustomException(ErrorCode.BAD_REQUEST, "Số điện thoại không được để trống");
        }
        List<Trip> trips = tripRepository.findUpcomingTripsByCustomerPhone(phone.trim());
        return trips.stream()
                .map(t -> {
                    Driver driver = t.getDriverId() != null 
                            ? driverRepository.findById(t.getDriverId()).orElse(null) : null;
                    return TripResponse.fromEntity(t, driver, baseUrl);
                })
                .toList();
    }

    /**
     * Lấy toàn bộ lịch sử các chuyến của khách hàng theo số điện thoại (không cần đăng nhập)
     */
    @Transactional(readOnly = true)
    public List<TripResponse> getAllTripsByPhone(String phone, String baseUrl) {
        if (phone == null || phone.isBlank()) {
            throw new CustomException(ErrorCode.BAD_REQUEST, "Số điện thoại không được để trống");
        }
        List<Trip> trips = tripRepository.findAllTripsByCustomerPhone(phone.trim());
        return trips.stream()
                .map(t -> {
                    Driver driver = t.getDriverId() != null 
                            ? driverRepository.findById(t.getDriverId()).orElse(null) : null;
                    return TripResponse.fromEntity(t, driver, baseUrl);
                })
                .toList();
    }

    /**
     * Lấy thông tin chi tiết chuyến đi theo code (cho trang tracking của khách)
     */
    @Transactional(readOnly = true)
    public TripResponse getTripByCode(String code, String baseUrl) {
        Trip trip = findTripByCode(code);
        return TripResponse.fromEntity(trip, findDriverForTripResponse(trip), baseUrl);
    }

    private Driver findDriverForTripResponse(Trip trip) {
        if (trip.getDriverId() != null) {
            return driverRepository.findById(trip.getDriverId()).orElse(null);
        }
        return driverRepository.findById(1L)
                .filter(driver -> !driver.isLegacyAdmin())
                .orElseGet(() -> driverRepository.findAll().stream()
                        .filter(driver -> !driver.isLegacyAdmin())
                        .findFirst().orElse(null));
    }

    /**
     * Tìm entity Trip theo code
     */
    @Transactional(readOnly = true)
    public Trip findTripByCode(String code) {
        return tripRepository.findByCode(code)
                .orElseThrow(() -> new CustomException(ErrorCode.TRIP_NOT_FOUND, "Không tìm thấy chuyến đi với mã: " + code));
    }

    @Transactional(readOnly = true)
    public Optional<Trip> findUpcomingMessengerTrip(String psid) {
        return tripRepository.findMessengerTrips(psid,
                List.of(TripStatus.PENDING, TripStatus.CONFIRMED, TripStatus.ARRIVING, TripStatus.IN_TRIP),
                PageRequest.of(0, 1)).stream().findFirst();
    }

    public record ReviewTarget(Integer rating) {}

    @Transactional(readOnly = true)
    public Optional<ReviewTarget> findRateableMessengerTrip(String psid, String code) {
        return tripRepository.findByCode(code)
                .filter(trip -> canReview(trip, psid, code))
                .map(trip -> new ReviewTarget(tripReviews.findById(trip.getId())
                        .map(TripReview::getRating).orElse(null)));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Optional<TripReview> saveMessengerRating(String psid, String code, int rating) {
        if (rating < 1 || rating > 5) {
            return Optional.empty();
        }
        return tripRepository.findByCodeForUpdate(code)
                .filter(trip -> canReview(trip, psid, code))
                .map(trip -> tripReviews.findById(trip.getId()).orElseGet(() -> new TripReview(trip)))
                .filter(review -> review.getRating() == null)
                .map(review -> {
                    Long driverId = review.getTrip().getDriverId();
                    Optional<Driver> driver = driverId == null ? Optional.empty()
                            : driverRepository.findByIdForUpdate(driverId);
                    review.setRating(rating);
                    review.setReviewedAt(LocalDateTime.now());
                    // Chỉ cộng khi ghi số sao lần đầu. Nếu lưu đánh giá thất bại, tiền thưởng cũng rollback.
                    review.setRewardAmount(messengerRewards.awardReview(review.getTrip().getCustomerPhone(),
                            review.getTrip().getEstimatedPrice()));
                    TripReview saved = tripReviews.saveAndFlush(review);
                    driver.filter(d -> !d.isLegacyAdmin()).ifPresent(d -> {
                        Double average = tripReviews.findAverageRating(driverId);
                        d.setRating(average == null ? 5.0 : average);
                    });
                    return saved;
                });
    }

    @Transactional
    public Optional<TripReview> saveMessengerReviewComment(String psid, String code, String comment) {
        return tripRepository.findByCodeForUpdate(code)
                .filter(trip -> canReview(trip, psid, code))
                .flatMap(trip -> tripReviews.findById(trip.getId()))
                .filter(review -> review.getRating() != null && review.getReviewComment() == null)
                .map(review -> {
                    review.setReviewComment(comment);
                    return review;
                });
    }

    private boolean canReview(Trip trip, String psid, String code) {
        return code.equals(trip.getCode()) && psid.equals(trip.getMessengerPsid())
                && trip.getStatus() == TripStatus.COMPLETED;
    }

    @Transactional
    public Optional<Trip> completeTripIfDue(String code, LocalDateTime cutoff) {
        return tripRepository.findByCodeForUpdate(code)
                .filter(trip -> trip.getBusyUntil() != null && !trip.getBusyUntil().isAfter(cutoff))
                .filter(trip -> List.of(TripStatus.CONFIRMED, TripStatus.ARRIVING, TripStatus.IN_TRIP)
                        .contains(trip.getStatus()))
                .map(trip -> changeTripStatus(trip, TripStatus.COMPLETED, "Cuốc xe đã kết thúc theo lịch trình"));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public TripResponse updateAssignedTrip(Long driverId, String code, DriverTripUpdateRequest request) {
        Trip trip = tripRepository.findAssignedTripForUpdate(code, driverId)
                .orElseThrow(() -> new CustomException(ErrorCode.TRIP_NOT_FOUND));
        if (request.status() == null && request.estimatedPrice() == null
                && request.pickupTime() == null && request.busyUntil() == null) {
            throw new CustomException(ErrorCode.BAD_REQUEST, "Cần cung cấp ít nhất một trường để cập nhật.");
        }
        if (trip.getStatus() == TripStatus.COMPLETED || trip.getStatus() == TripStatus.CANCELLED) {
            throw new CustomException(ErrorCode.INVALID_TRIP_STATUS, "Chuyến đi đã kết thúc.");
        }
        TripStatus target = request.status() != null ? request.status() : trip.getStatus();
        validateStateTransition(trip.getStatus(), target);
        Driver driver = driverRepository.findByIdForUpdate(driverId)
                .orElseThrow(() -> new CustomException(ErrorCode.DRIVER_NOT_FOUND));
        if (request.pickupTime() != null || request.busyUntil() != null) {
            updateAssignedTripTiming(trip, target, request);
        }
        if (request.estimatedPrice() != null) {
            trip.setEstimatedPrice(request.estimatedPrice());
        }
        if (target != trip.getStatus()) {
            trip = changeTripStatus(trip, target, null);
        }
        return TripResponse.fromEntity(trip, driver, null);
    }

    private void updateAssignedTripTiming(Trip trip, TripStatus target, DriverTripUpdateRequest request) {
        LocalDateTime pickup = request.pickupTime() != null ? request.pickupTime() : trip.getPickupTime();
        LocalDateTime busyUntil = request.busyUntil();
        if (busyUntil == null) {
            busyUntil = trip.getBusyUntil() != null
                    ? pickup.plus(Duration.between(trip.getPickupTime(), trip.getBusyUntil()))
                    : pickup.plusMinutes(trip.getTravelTime() != null ? trip.getTravelTime() : 0)
                            .plusMinutes(trip.getBufferMinutes() != null ? trip.getBufferMinutes() : 30);
        }
        if (!busyUntil.isAfter(pickup)) {
            throw new CustomException(ErrorCode.BAD_REQUEST, "Thời điểm hết bận phải sau giờ đón.");
        }
        if (target != TripStatus.CANCELLED
                && tripRepository.hasDriverScheduleConflict(trip.getDriverId(), trip.getId(), pickup, busyUntil) != 0) {
            throw new CustomException(ErrorCode.INVALID_TRIP_STATUS, "Khung giờ đã trùng với chuyến khác của tài xế.");
        }
        trip.setPickupTime(pickup);
        trip.setBusyUntil(busyUntil);
    }

    public String getTelegramChatId(Trip trip) {
        String chatId = trip.getDriverId() == null
                ? telegramProperties.getDriverChatId()
                : driverRepository.findById(trip.getDriverId()).map(Driver::getTelegramChatId).orElse(null);
        return StringUtils.hasText(chatId) ? chatId.trim() : null;
    }

    @Transactional(readOnly = true)
    public Trip findTripForTelegram(String code, Long chatId) {
        Trip trip = findTripByCode(code);
        verifyTelegramChat(trip, chatId);
        return trip;
    }

    @Transactional
    public Trip updateTripStatusFromTelegram(String code, TripStatus newStatus, Long chatId, String note) {
        Trip trip = tripRepository.findByCodeForUpdate(code)
                .orElseThrow(() -> new CustomException(ErrorCode.TRIP_NOT_FOUND));
        verifyTelegramChat(trip, chatId);
        if (trip.getDriverId() == null && newStatus == TripStatus.CONFIRMED) {
            List<Driver> drivers = driverRepository.findByTelegramChatId(chatId.toString()).stream()
                    .filter(Driver::isAvailableForBooking)
                    .toList();
            if (drivers.size() == 1) {
                trip.setDriverId(drivers.getFirst().getId());
            }
        }
        return changeTripStatus(trip, newStatus, note);
    }

    private void verifyTelegramChat(Trip trip, Long chatId) {
        if (chatId == null || !chatId.toString().equals(getTelegramChatId(trip))) {
            throw new CustomException(ErrorCode.FORBIDDEN);
        }
    }

    private Trip changeTripStatus(Trip trip, TripStatus newStatus, String note) {
        TripStatus oldStatus = trip.getStatus();
        validateStateTransition(oldStatus, newStatus);
        if (oldStatus != newStatus && newStatus == TripStatus.COMPLETED && trip.getPickupTime() != null
                && trip.getPickupTime().isAfter(LocalDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh")))) {
            throw new CustomException(ErrorCode.INVALID_TRIP_STATUS, "Chưa đến giờ đón, không thể hoàn thành chuyến.");
        }

        trip.setStatus(newStatus);
        Trip updatedTrip = tripRepository.save(trip);

        log.info("Cập nhật trạng thái chuyến {} từ {} sang {}", trip.getCode(), oldStatus, newStatus);

        // Bắn sự kiện TripStatusChangedEvent để đẩy realtime qua SSE
        eventPublisher.publishEvent(new TripStatusChangedEvent(this, updatedTrip, oldStatus, newStatus, note));

        return updatedTrip;
    }

    /**
     * Kiểm tra chuyển đổi trạng thái hợp lệ
     * PENDING -> CONFIRMED / CANCELLED
     * CONFIRMED -> ARRIVING / CANCELLED
     * ARRIVING -> IN_TRIP / CANCELLED
     * IN_TRIP -> COMPLETED
     */
    private void validateStateTransition(TripStatus current, TripStatus target) {
        if (current == target) {
            return;
        }

        if (current == TripStatus.COMPLETED || current == TripStatus.CANCELLED) {
            throw new CustomException(ErrorCode.INVALID_TRIP_STATUS, "Chuyến đi đã kết thúc (" + current + "), không thể thay đổi trạng thái nữa.");
        }

        boolean valid = switch (current) {
            case PENDING -> target == TripStatus.CONFIRMED || target == TripStatus.CANCELLED;
            case CONFIRMED -> target == TripStatus.ARRIVING || target == TripStatus.COMPLETED || target == TripStatus.CANCELLED;
            case ARRIVING -> target == TripStatus.IN_TRIP || target == TripStatus.COMPLETED || target == TripStatus.CANCELLED;
            case IN_TRIP -> target == TripStatus.COMPLETED || target == TripStatus.CANCELLED;
            default -> false;
        };

        if (!valid) {
            throw new CustomException(ErrorCode.INVALID_TRIP_STATUS, String.format("Không thể chuyển trạng thái từ %s sang %s", current, target));
        }
    }
}
