package com.example.trunganhcar.config;

import com.example.trunganhcar.controller.DriverController;
import com.example.trunganhcar.controller.DriverScheduleController;
import com.example.trunganhcar.dto.DriverScheduleResponse;
import com.example.trunganhcar.entity.Account;
import com.example.trunganhcar.entity.Driver;
import com.example.trunganhcar.enums.Role;
import com.example.trunganhcar.repository.AccountRepository;
import com.example.trunganhcar.service.DriverService;
import com.example.trunganhcar.util.JwtTokenProvider;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({DriverController.class, DriverScheduleController.class})
@Import({SecurityConfig.class, JwtTokenProvider.class})
class DriverScheduleAccessTest {
    @Autowired
    private MockMvc mvc;

    @Autowired
    private JwtTokenProvider tokenProvider;

    @MockitoBean
    private AccountRepository accounts;

    @MockitoBean
    private DriverService drivers;

    @Test
    void driverCanOnlyReadTheirOwnScheduleEvenIfTokenClaimsAdminRole() throws Exception {
        Driver driver = Driver.builder().id(12L).approvalStatus("APPROVED").isActive(true).build();
        when(accounts.findById(42L)).thenReturn(Optional.of(
                Account.builder().id(42L).role(Role.ROLE_DRIVER).driver(driver).build()));
        String token = tokenProvider.generateToken(42L, "0900000042", "Driver", "ROLE_ADMIN");

        mvc.perform(get("/api/v1/drivers/12/schedule").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/drivers/13/schedule").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/drivers/schedules").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/driver/my-schedule/by-date").param("date", "2026-12-15")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        verify(drivers).getDriverSchedule(12L, null);
        verify(drivers).getDriverSchedule(12L, LocalDate.of(2026, 12, 15));
        verifyNoMoreInteractions(drivers);
    }

    @Test
    void adminWithoutDriverProfileCanReadAnySchedule() throws Exception {
        when(accounts.findById(42L)).thenReturn(Optional.of(
                Account.builder().id(42L).role(Role.ROLE_ADMIN).build()));
        String token = tokenProvider.generateToken(42L, "admin", "Admin", "ROLE_ADMIN");

        mvc.perform(get("/api/v1/drivers/13/schedule").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/drivers/schedules").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        verify(drivers).getDriverSchedule(13L, null);
        verify(drivers).getAllDriverSchedules(null);
    }

    @Test
    void publicBookingAccessReceivesAvailabilityOnly() throws Exception {
        when(drivers.getDriverAvailability(13L, null)).thenReturn(
                DriverScheduleResponse.builder().availableSlots(List.of("08:00")).busyTrips(List.of()).build());

        mvc.perform(get("/api/v1/drivers/13/schedule"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.available_slots[0]").value("08:00"))
                .andExpect(jsonPath("$.data.busy_trips").isEmpty());

        verify(drivers).getDriverAvailability(13L, null);
        verifyNoMoreInteractions(drivers);
    }
}
