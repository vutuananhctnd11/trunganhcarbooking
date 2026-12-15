package com.example.trunganhcar.config;

import com.example.trunganhcar.enums.Role;
import com.example.trunganhcar.util.JwtTokenProvider;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SecurityRbacTest {

    private final JwtTokenProvider jwtTokenProvider = new JwtTokenProvider(
            "TrungAnhCarSecretKeyMustBeAtLeast32BytesLongForHS256Security",
            3600000L
    );

    @Test
    @DisplayName("Tạo và trích xuất đúng vai trò ROLE_DRIVER từ Token JWT")
    void jwtToken_driverRole_extractedCorrectly() {
        String token = jwtTokenProvider.generateToken(1L, "0362882882", "Trung Anh", Role.ROLE_DRIVER.name());

        assertNotNull(token);
        assertEquals(1L, jwtTokenProvider.getAccountIdFromToken(token));
        assertEquals("ROLE_DRIVER", jwtTokenProvider.getRoleFromToken(token));
        assertTrue(jwtTokenProvider.validateToken(token));
    }

    @Test
    @DisplayName("Tạo và trích xuất đúng vai trò ROLE_ADMIN từ Token JWT")
    void jwtToken_adminRole_extractedCorrectly() {
        String token = jwtTokenProvider.generateToken(99L, "0999999999", "Admin", Role.ROLE_ADMIN.name());

        assertNotNull(token);
        assertEquals(99L, jwtTokenProvider.getAccountIdFromToken(token));
        assertEquals("ROLE_ADMIN", jwtTokenProvider.getRoleFromToken(token));
        assertTrue(jwtTokenProvider.validateToken(token));
    }

    @Test
    @DisplayName("Role enum chuyển đổi chính xác từ chuỗi")
    void roleEnum_fromString_convertsProperly() {
        assertEquals(Role.ROLE_ADMIN, Role.fromString("ADMIN"));
        assertEquals(Role.ROLE_ADMIN, Role.fromString("ROLE_ADMIN"));
        assertEquals(Role.ROLE_DRIVER, Role.fromString("DRIVER"));
        assertEquals(Role.ROLE_DRIVER, Role.fromString("ROLE_DRIVER"));
        assertEquals(Role.ROLE_DRIVER, Role.fromString(null));
        assertEquals(Role.ROLE_DRIVER, Role.fromString(""));
    }
}
