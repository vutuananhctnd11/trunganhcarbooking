package com.example.trunganhcar.repository;

import com.example.trunganhcar.entity.TripReview;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface TripReviewRepository extends JpaRepository<TripReview, Long> {
    String DRIVER_REVIEWS = """
            from TripReview review join review.trip trip
            where trip.driverId = :driverId
              and trip.status = com.example.trunganhcar.enums.TripStatus.COMPLETED
              and review.rating between 1 and 5
            """;

    @Query("select avg(review.rating) as averageRating, count(review) as totalReviews " + DRIVER_REVIEWS)
    DriverReviewStats getDriverReviewStats(@Param("driverId") Long driverId);

    @Query("""
            select review.rating as rating, review.reviewComment as comment, review.reviewedAt as reviewedAt
            """ + DRIVER_REVIEWS + "order by review.reviewedAt desc, review.tripId desc")
    List<ReviewEntry> findDriverReviews(@Param("driverId") Long driverId, Pageable pageable);

    @Query("""
            select driver.id as driverId, driver.fullName as driverName, review.rating as rating,
                   review.reviewComment as comment, review.reviewedAt as reviewedAt
            from TripReview review
            join review.trip trip
            join Driver driver on driver.id = trip.driverId
            where trip.status = com.example.trunganhcar.enums.TripStatus.COMPLETED
              and review.rating between 4 and 5
              and (:driverId is null or driver.id = :driverId)
              and (:includeComments = true or (driver.isActive = true and upper(driver.approvalStatus) = 'APPROVED'))
            order by review.rating desc, review.reviewedAt desc, review.tripId desc
            """)
    List<FeaturedReviewEntry> findFeaturedReviews(@Param("driverId") Long driverId,
                                                   @Param("includeComments") boolean includeComments,
                                                   Pageable pageable);

    interface DriverReviewStats {
        Double getAverageRating();
        long getTotalReviews();
    }

    interface ReviewEntry {
        Integer getRating();
        String getComment();
        LocalDateTime getReviewedAt();
    }

    interface FeaturedReviewEntry extends ReviewEntry {
        Long getDriverId();
        String getDriverName();
    }
}
