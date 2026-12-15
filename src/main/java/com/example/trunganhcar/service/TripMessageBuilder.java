package com.example.trunganhcar.service;

import com.example.trunganhcar.entity.Driver;
import com.example.trunganhcar.entity.Trip;
import com.example.trunganhcar.enums.TripStatus;

import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.List;
import java.util.Map;
import java.util.ArrayList;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class TripMessageBuilder {
    private static final DateTimeFormatter PICKUP_TIME = DateTimeFormatter.ofPattern("HH:mm 'ngày' dd/MM/yyyy");
    private static final int MAX_TEMPLATE_TEXT = 639;
    private static final String CHECK_TIP =
            "\n\n💡 Mẹo: Bạn có thể nhắn \"check\" bất cứ lúc nào để kiểm tra thông tin chuyến đi sắp tới của mình.";

    private TripMessageBuilder() {
    }

    public static Map<String, ?> status(Trip trip, TripStatus status, Driver driver, boolean linked,
                                         String reason, String baseUrl) {
        String url = baseUrl + "/trip/" + trip.getCode();
        if (linked) {
            return template(withCheckTip(format(trip, TripStatus.PENDING, driver, true, status.getDescription())),
                    List.of(link("📍 Chi tiết chuyến", url)));
        }

        List<Map<String, String>> buttons = switch (status) {
            case PENDING -> List.of();
            case CONFIRMED -> {
                var actions = new ArrayList<Map<String, String>>();
                actions.add(link("📍 Chi tiết chuyến", url));
                String phone = e164(driver == null ? "0362882882" : driver.getPhone());
                if (phone != null) {
                    actions.add(Map.of("type", "phone_number", "title", "📞 Gọi tài xế", "payload", phone));
                }
                yield actions;
            }
            case ARRIVING -> {
                var actions = new ArrayList<Map<String, String>>();
                String phone = e164(driver == null ? "0362882882" : driver.getPhone());
                if (phone != null) {
                    actions.add(Map.of("type", "phone_number", "title", "📞 Gọi tài xế", "payload", phone));
                }
                yield actions;
            }
                case IN_TRIP -> List.of(link("📍 Chi tiết chuyến", url));
            case COMPLETED -> List.of(
                    rate(trip),
                    link("🚘 Đặt chuyến xe mới", baseUrl));
            case CANCELLED -> List.of(link("🚘 Đặt lại chuyến", baseUrl));
        };
        String message = format(trip, status, driver, false, reason);
        if (status == TripStatus.PENDING || status == TripStatus.CONFIRMED) {
            message = withCheckTip(message);
        }
        return template(message, buttons);
    }

    public static Map<String, ?> upcoming(Trip trip, String baseUrl) {
        if (trip == null) {
            return template("Hiện tại bạn chưa có lịch đặt xe nào sắp tới tại Trung Anh Car.",
                    List.of(link("➕ Đặt chuyến xe mới", baseUrl)));
        }
        String time = trip.getPickupTime() == null ? "Chưa cập nhật" : trip.getPickupTime().format(PICKUP_TIME);
        return template("""
                🚗 CHUYẾN XE GẦN NHẤT #%s

                • Trạng thái: %s
                • Giờ đón: %s
                • Điểm đón: %s
                • Điểm đến: %s
                • Giá cước dự kiến: %s"""
                .formatted(trip.getCode(), trip.getStatus().getDescription(), time,
                        address(trip.getPickupAddress()), address(trip.getDropoffAddress()), fare(trip)),
                List.of(link("📍 Xem lộ trình", baseUrl + "/trip/" + trip.getCode())));
    }

    private static Map<String, ?> template(String text, List<Map<String, String>> buttons) {
        return Map.of("attachment", Map.of("type", "template", "payload", Map.of(
                "template_type", "button", "text", shorten(text, MAX_TEMPLATE_TEXT), "buttons", buttons)));
    }

    private static String withCheckTip(String message) {
        return shorten(message, MAX_TEMPLATE_TEXT - CHECK_TIP.length()) + CHECK_TIP;
    }

    private static Map<String, String> link(String title, String url) {
        return Map.of("type", "web_url", "title", title, "url", url);
    }

    private static Map<String, String> rate(Trip trip) {
        return Map.of("type", "postback", "title", "⭐ Đánh giá chuyến đi", "payload", "RATE_TRIP_" + trip.getCode());
    }

    private static String e164(String raw) {
        if (raw == null) {
            return null;
        }
        String phone = raw.replaceAll("[\\s.()-]", "");
        if (phone.matches("0[0-9]{9}")) {
            phone = "+84" + phone.substring(1);
        } else if (phone.matches("84[0-9]{9}")) {
            phone = "+" + phone;
        }
        return phone.matches("\\+[1-9][0-9]{7,14}") ? phone : null;
    }

    private static String format(Trip trip, TripStatus status, Driver driver, boolean linked, String detail) {
        String code = "#" + trip.getCode();
        String name = shorten(text(trip.getCustomerName(), "bạn"), 45);
        String pickup = address(trip.getPickupAddress());
        String dropoff = address(trip.getDropoffAddress());
        String time = trip.getPickupTime() == null ? "Chưa cập nhật" : trip.getPickupTime().format(PICKUP_TIME);
        String vehicle = shorten(vehicle(driver), 90);
        String driverName = driver == null ? "Trung Anh" : shorten(text(driver.getFullName(), "Tài xế"), 50);
        String phone = driver == null ? "0362.882.882" : text(driver.getPhone(), "");
        String contact = phone.isEmpty() ? driverName : driverName + " (" + phone + ")";

        return switch (status) {
            case PENDING -> """
                    ✅ %s %s

                    Xin chào %s, Trung Anh Car đã tiếp nhận yêu cầu đặt xe của bạn:
                    • Thời gian đón: %s
                    • Điểm đón: %s
                    • Điểm đến: %s
                    • Giá cước dự kiến: %s

                    %s"""
                    .formatted(linked ? "ĐÃ BẬT THÔNG BÁO CHUYẾN XE" : "ĐÃ TIẾP NHẬN YÊU CẦU ĐẶT XE",
                            code, name, time, pickup, dropoff, fare(trip), linked
                                    ? "Trạng thái hiện tại: " + detail
                                    : "Trung Anh Car sẽ báo khi tài xế xác nhận và khi xe đến đón.");
            case CONFIRMED -> """
                    🚗 TÀI XẾ ĐÃ XÁC NHẬN CHUYẾN %s

                    Lịch xe của bạn đã được chốt:
                    • Xe phục vụ: %s
                    • Tài xế: %s
                    • Giờ đón dự kiến: %s
                    • Điểm đón: %s

                    Bạn vui lòng có mặt ở điểm đón vào giờ hẹn.""".formatted(code, vehicle, contact, time, pickup);
            case ARRIVING -> """
                    🔔 XE ĐANG DI CHUYỂN TỚI ĐIỂM ĐÓN

                    Chuyến %s: %s đang đến đón bạn tại:
                    📍 %s

                    • Xe: %s

                    Bạn vui lòng chuẩn bị sẵn sàng nhé.%s""".formatted(code, driverName, pickup, vehicle,
                    phone.isEmpty() ? "" : " Cần hỗ trợ gấp, hãy gọi tài xế qua số " + phone + ".");
            case COMPLETED -> """
                    🎉 HOÀN THÀNH CHUYẾN ĐI %s

                    Cảm ơn %s đã tin tưởng sử dụng dịch vụ của Trung Anh Car!
                    • Lộ trình: %s ➔ %s
                    • Tổng cước theo đặt xe: %s

                    Đánh giá chuyến để tích lũy 2%% cước sau giảm giá cho lần đặt xe tiếp theo!"""
                    .formatted(code, name, pickup, dropoff, fare(trip));
            case IN_TRIP -> "🚗 ĐÃ ĐÓN KHÁCH · CHUYẾN " + code + "\n\n• Điểm đến: " + dropoff
                    + "\n• Cước theo đặt xe: " + fare(trip) + "\n\nChúc bạn có một chuyến đi an toàn!";
            case CANCELLED -> "CHUYẾN ĐI ĐÃ HỦY " + code + "\n\nLý do: "
                    + shorten(text(detail, "Chưa có thông tin"), 240)
                    + "\n\nTrung Anh Car xin lỗi vì sự bất tiện này.";
        };
    }

    private static String vehicle(Driver driver) {
        if (driver == null) {
            return "VinFast đỏ";
        }
        String description = Stream.of(driver.getVehicleModel(), driver.getVehicleColor())
                .map(value -> text(value, ""))
                .filter(value -> !value.isEmpty())
                .collect(Collectors.joining(" · "));
        String plate = text(driver.getLicensePlate(), "");
        return plate.isEmpty() ? text(description, "Chưa cập nhật")
                : (description.isEmpty() ? "" : description + " · ") + "BKS " + plate;
    }

    private static String fare(Trip trip) {
        if (trip.getEstimatedPrice() == null) {
            return "Chưa cập nhật";
        }
        // Giá đặt chuyến đã trừ voucher trong TripService, cũng là cơ sở tính tiền thưởng.
        return NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN")).format(trip.getEstimatedPrice()) + "đ";
    }

    private static String text(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.strip();
    }

    private static String address(String value) {
        return shorten(text(value, "Chưa cập nhật"), 100);
    }

    private static String shorten(String value, int limit) {
        if (value.length() <= limit) {
            return value;
        }
        int end = limit - 1;
        if (Character.isHighSurrogate(value.charAt(end - 1))) {
            end--;
        }
        return value.substring(0, end).stripTrailing() + "…";
    }
}
