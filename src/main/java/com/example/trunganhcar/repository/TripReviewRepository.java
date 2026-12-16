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

    @Query(value = """
            select avg(review.rating) as averageRating, count(*) as totalReviews
            from trip_reviews review
            join trips trip on trip.id = review.trip_id
            where trip.driver_id = :driverId and trip.status = 'COMPLETED'
              and review.rating between 1 and 5
            """, nativeQuery = true)
    DriverReviewStats getDriverReviewStats(@Param("driverId") Long driverId);

    @Query("select avg(review.rating) " + DRIVER_REVIEWS)
    Double findAverageRating(@Param("driverId") Long driverId);

    @Query("""
            select review.rating as rating, review.reviewComment as comment, review.reviewedAt as reviewedAt,
                   trip.customerPhone as customerPhone
            """ + DRIVER_REVIEWS + "order by review.reviewedAt desc, review.tripId desc")
    List<ReviewEntry> findDriverReviews(@Param("driverId") Long driverId, Pageable pageable);

    @Query("""
            select driver.id as driverId, driver.fullName as driverName, review.rating as rating,
                   review.reviewComment as comment, review.reviewedAt as reviewedAt, trip.customerPhone as customerPhone
            from TripReview review
            join review.trip trip
            join Driver driver on driver.id = trip.driverId
            where trip.status = com.example.trunganhcar.enums.TripStatus.COMPLETED
              and review.rating between 4 and 5
              and driver.legacyAdmin = false
              and (:driverId is null or driver.id = :driverId)
              and (:includeInactive = true or (driver.isActive = true and upper(driver.approvalStatus) = 'APPROVED'))
            order by review.rating desc, review.reviewedAt desc, review.tripId desc
            """)
    List<FeaturedReviewEntry> findFeaturedReviews(@Param("driverId") Long driverId,
                                                   @Param("includeInactive") boolean includeInactive,
                                                   Pageable pageable);

    @Query(value = """
            select driverId, totalTrips, totalReviews, averageRating, rating, comment, reviewedAt, customerPhone
            from (
                select trip.driver_id as driverId,
                       count(*) over (partition by trip.driver_id) as totalTrips,
                       count(review.rating) over (partition by trip.driver_id) as totalReviews,
                       round(avg(review.rating) over (partition by trip.driver_id), 2) as averageRating,
                       review.rating as rating, review.review_comment as comment, review.reviewed_at as reviewedAt,
                       trip.customer_phone as customerPhone,
                       row_number() over (partition by trip.driver_id
                           order by review.rating desc, review.reviewed_at desc, trip.id desc) as position_in_driver
                from trips trip
                left join trip_reviews review on review.trip_id = trip.id and review.rating between 1 and 5
                where trip.status = 'COMPLETED' and trip.driver_id in (:driverIds)
            ) summaries
            where position_in_driver = 1
            """, nativeQuery = true)
    List<DriverListReviewSummary> findDriverListReviewSummaries(@Param("driverIds") List<Long> driverIds);

    interface DriverReviewStats {
        Double getAverageRating();
        long getTotalReviews();
    }

    interface ReviewEntry {
        Integer getRating();
        String getComment();
        LocalDateTime getReviewedAt();
        String getCustomerPhone();
    }

    interface FeaturedReviewEntry extends ReviewEntry {
        Long getDriverId();
        String getDriverName();
    }

    interface DriverListReviewSummary extends DriverReviewStats, ReviewEntry {
        Long getDriverId();
        long getTotalTrips();
    }
}
