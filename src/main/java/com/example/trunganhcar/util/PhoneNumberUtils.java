package com.example.trunganhcar.util;

public final class PhoneNumberUtils {
    private PhoneNumberUtils() {
    }

    public static String normalize(String phone) {
        return phone.strip().replaceAll("[\\s.-]", "").replaceFirst("^[+]84", "0");
    }

    public static String mask(String phone) {
        String digits = phone == null ? "" : phone.replaceAll("[^0-9]", "");
        if (digits.length() < 4) {
            return null;
        }
        return digits.substring(0, 2) + "*".repeat(digits.length() - 3) + digits.charAt(digits.length() - 1);
    }
}
