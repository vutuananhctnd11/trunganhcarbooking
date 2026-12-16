package com.example.trunganhcar.config;

import com.example.trunganhcar.controller.ReviewController;
import com.example.trunganhcar.entity.Account;
import com.example.trunganhcar.entity.Driver;
import com.example.trunganhcar.entity.Trip;
import com.example.trunganhcar.entity.TripReview;
import com.example.trunganhcar.enums.Role;
import com.example.trunganhcar.enums.TripStatus;
import com.example.trunganhcar.repository.AccountRepository;
import com.example.trunganhcar.repository.DriverRepository;
import com.example.trunganhcar.repository.TripReviewRepository;
import com.example.trunganhcar.service.ReviewService;
import com.example.trunganhcar.service.TripService;
import com.example.trunganhcar.util.JwtTokenProvider;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ReviewController.class)
@Import({ReviewService.class, SecurityConfig.class, JwtTokenProvider.class})
class ReviewAccessTest {
    @Autowired
    private MockMvc mvc;

    @Autowired
    private JwtTokenProvider tokenProvider;

    @MockitoBean
    private AccountRepository accounts;

    @MockitoBean
    private DriverRepository drivers;

    @MockitoBean
    private TripReviewRepository reviews;

    @MockitoBean
    private TripService trips;

    @Test
    void tripReviewDisplaysFeedbackAndReturnsNullForAnUnratedTrip() throws Exception {
        Trip rated = Trip.builder().id(1L).code("RATED").status(TripStatus.COMPLETED).build();
        TripReview review = new TripReview(rated);
        review.setRating(4);
        review.setReviewComment("Xe sạch");
        review.setReviewedAt(LocalDateTime.of(2026, 12, 15, 10, 30));
        when(trips.findTripByCode("RATED")).thenReturn(rated);
        when(reviews.findById(1L)).thenReturn(Optional.of(review));
        when(trips.findTripByCode("UNRATED")).thenReturn(
                Trip.builder().id(2L).code("UNRATED").status(TripStatus.COMPLETED).build());

        mvc.perform(get("/api/v1/trips/RATED/review"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.review.rating").value(4))
                .andExpect(jsonPath("$.data.review.comment").value("Xe sạch"))
                .andExpect(jsonPath("$.data.review.reviewedAt").value("2026-12-15T10:30:00"));
        mvc.perform(get("/api/v1/trips/UNRATED/review"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.review").value(nullValue()));
    }

    @Test
    void onlyAdminAndReviewedDriverSeeDriverReviewComments() throws Exception {
        Driver owner = Driver.builder().id(10L).isActive(true).approvalStatus("APPROVED").build();
        Driver other = Driver.builder().id(11L).isActive(true).approvalStatus("APPROVED").build();
        when(drivers.findById(10L)).thenReturn(Optional.of(owner));
        var stats = mock(TripReviewRepository.DriverReviewStats.class);
        when(stats.getTotalReviews()).thenReturn(3L);
        when(stats.getAverageRating()).thenReturn(4.6666667);
        when(reviews.getDriverReviewStats(10L)).thenReturn(stats);
        var entry = mock(TripReviewRepository.ReviewEntry.class);
        when(entry.getRating()).thenReturn(4);
        when(entry.getComment()).thenReturn("Góp ý riêng");
        when(reviews.findDriverReviews(10L, PageRequest.of(1, 2))).thenReturn(List.of(entry));

        String path = "/api/v1/drivers/10/reviews?page=1&size=2";
        mvc.perform(get(path))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.averageRating").value(4.67))
                .andExpect(jsonPath("$.data.totalReviews").value(3))
                .andExpect(jsonPath("$.data.reviews[0].rating").value(4))
                .andExpect(jsonPath("$.data.reviews[0].comment").doesNotExist());
        mvc.perform(get(path).header("Authorization", tokenFor(21L, Role.ROLE_DRIVER, other)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.reviews[0].comment").doesNotExist());
        mvc.perform(get(path).header("Authorization", tokenFor(20L, Role.ROLE_DRIVER, owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.reviews[0].comment").value("Góp ý riêng"));
        mvc.perform(get(path).header("Authorization", tokenFor(22L, Role.ROLE_ADMIN, null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.reviews[0].comment").value("Góp ý riêng"));
    }

    @Test
    void driverWithNoReviewsHasNoAverageAndInvalidPaginationIsRejected() throws Exception {
        when(drivers.findById(10L)).thenReturn(Optional.of(
                Driver.builder().id(10L).isActive(true).approvalStatus("APPROVED").build()));
        var stats = mock(TripReviewRepository.DriverReviewStats.class);
        when(stats.getAverageRating()).thenReturn(null);
        when(reviews.getDriverReviewStats(10L)).thenReturn(stats);

        mvc.perform(get("/api/v1/drivers/10/reviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.averageRating").value(nullValue()))
                .andExpect(jsonPath("$.data.totalReviews").value(0))
                .andExpect(jsonPath("$.data.reviews").isEmpty());
        mvc.perform(get("/api/v1/drivers/10/reviews?size=51"))
                .andExpect(status().isBadRequest());
        verify(reviews, never()).findDriverReviews(anyLong(), any());
    }

    @Test
    void featuredReviewsArePublicAndOnlyExposeCommentsForAnAuthorizedDriverFilter() throws Exception {
        Driver driver = Driver.builder().id(10L).isActive(true).approvalStatus("APPROVED").build();
        when(drivers.findById(10L)).thenReturn(Optional.of(driver));
        var entry = mock(TripReviewRepository.FeaturedReviewEntry.class);
        when(entry.getDriverId()).thenReturn(10L);
        when(entry.getDriverName()).thenReturn("Tài xế A");
        when(entry.getRating()).thenReturn(5);
        when(entry.getComment()).thenReturn("Góp ý riêng");
        when(reviews.findFeaturedReviews(null, false, PageRequest.of(0, 5))).thenReturn(List.of(entry));
        when(reviews.findFeaturedReviews(10L, true, PageRequest.of(0, 2))).thenReturn(List.of(entry));

        String path = "/api/v1/reviews/featured";
        String token = tokenFor(20L, Role.ROLE_DRIVER, driver);
        mvc.perform(get(path))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].driverId").value(10))
                .andExpect(jsonPath("$.data[0].driverName").value("Tài xế A"))
                .andExpect(jsonPath("$.data[0].rating").value(5))
                .andExpect(jsonPath("$.data[0].comment").doesNotExist());
        mvc.perform(get(path).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].comment").doesNotExist());
        mvc.perform(get(path).param("driverId", "10").param("limit", "2").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].comment").value("Góp ý riêng"));
        mvc.perform(get(path).param("limit", "11"))
                .andExpect(status().isBadRequest());
    }

    private String tokenFor(Long accountId, Role role, Driver driver) {
        when(accounts.findById(accountId)).thenReturn(Optional.of(
                Account.builder().id(accountId).role(role).driver(driver).build()));
        return "Bearer " + tokenProvider.generateToken(accountId, "test", "Test", role.name());
    }
}
