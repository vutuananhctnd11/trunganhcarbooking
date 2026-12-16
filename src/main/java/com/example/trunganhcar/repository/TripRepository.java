package com.example.trunganhcar.repository;

import com.example.trunganhcar.entity.Trip;
import com.example.trunganhcar.enums.TripStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface TripRepository extends JpaRepository<Trip, Long> {
    Optional<Trip> findByCode(String code);
    Optional<Trip> findByCodeAndDriverId(String code, Long driverId);

    @Query("""
            select t from Trip t
            where t.driverId = :driverId and (t.pickupTime < :now or t.status in (
                com.example.trunganhcar.enums.TripStatus.COMPLETED,
                com.example.trunganhcar.enums.TripStatus.CANCELLED))
            order by t.pickupTime desc, t.id desc
            """)
    Page<Trip> findDriverTripHistory(@Param("driverId") Long driverId, @Param("now") LocalDateTime now,
                                     Pageable pageable);

    Optional<Trip> findFirstByDriverIdAndStatusAndPickupTimeAfterOrderByPickupTimeAscIdAsc(
            Long driverId, TripStatus status, LocalDateTime pickupTime);

    @Query("""
            select t from Trip t
            where t.messengerPsid = :psid and t.status in :statuses
            order by case when t.pickupTime is null then 1 else 0 end, t.pickupTime, t.id
            """)
    List<Trip> findMessengerTrips(@Param("psid") String psid, @Param("statuses") List<TripStatus> statuses,
                                 Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Trip t where t.code = :code")
    Optional<Trip> findByCodeForUpdate(@Param("code") String code);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Trip t where t.code = :code and t.driverId = :driverId")
    Optional<Trip> findAssignedTripForUpdate(@Param("code") String code, @Param("driverId") Long driverId);

    @Query(value = """
            select exists (
                select 1 from trips t
                where t.driver_id = :driverId and t.id <> :tripId and t.status <> 'CANCELLED'
                  and t.pickup_time < :busyUntil
                  and coalesce(t.busy_until, timestampadd(MINUTE,
                        coalesce(t.travel_time, 0) + coalesce(t.buffer_minutes, 30), t.pickup_time)) > :pickupTime
            )
            """, nativeQuery = true)
    int hasDriverScheduleConflict(@Param("driverId") Long driverId, @Param("tripId") Long tripId,
                                  @Param("pickupTime") LocalDateTime pickupTime, @Param("busyUntil") LocalDateTime busyUntil);
    boolean existsByCode(String code);

    /**
     * Tìm danh sách các chuyến xe của tài xế trong ngày (không tính chuyến đã CANCELLED)
     */
    @Query("""
        SELECT t FROM Trip t 
        WHERE t.driverId = :driverId 
          AND t.status <> com.example.trunganhcar.enums.TripStatus.CANCELLED
          AND (
              (t.pickupTime >= :startOfDay AND t.pickupTime <= :endOfDay)
              OR (t.busyUntil >= :startOfDay AND t.busyUntil <= :endOfDay)
              OR (t.pickupTime <= :startOfDay AND t.busyUntil >= :endOfDay)
          )
        ORDER BY t.pickupTime ASC
    """)
    List<Trip> findBusyTripsForDriver(
            @Param("driverId") Long driverId,
            @Param("startOfDay") LocalDateTime startOfDay,
            @Param("endOfDay") LocalDateTime endOfDay
    );

    /**
     * Tìm danh sách các chuyến xe của tài xế trong một khoảng thời gian (không tính chuyến đã CANCELLED)
     */
    @Query("""
        SELECT t FROM Trip t 
        WHERE t.driverId = :driverId 
          AND t.status <> com.example.trunganhcar.enums.TripStatus.CANCELLED
          AND t.pickupTime >= :startDateTime AND t.pickupTime <= :endDateTime
        ORDER BY t.pickupTime ASC
    """)
    List<Trip> findTripsForDriverBetween(
            @Param("driverId") Long driverId,
            @Param("startDateTime") LocalDateTime startDateTime,
            @Param("endDateTime") LocalDateTime endDateTime
    );

    /**
     * Tìm các chuyến xe bị xung đột thời gian với chuyến mới của tài xế
     */
    @Query("""
        SELECT t FROM Trip t 
        WHERE (:driverId IS NULL OR t.driverId = :driverId) 
          AND t.status <> com.example.trunganhcar.enums.TripStatus.CANCELLED
          AND t.pickupTime < :newBusyUntil 
          AND t.busyUntil > :newPickupTime
        ORDER BY t.pickupTime ASC
    """)
    List<Trip> findConflictingTrips(
            @Param("driverId") Long driverId,
            @Param("newPickupTime") LocalDateTime newPickupTime,
            @Param("newBusyUntil") LocalDateTime newBusyUntil
    );

    /**
     * Lấy các chuyến sắp tới / đang diễn ra của khách hàng theo số điện thoại
     */
    @Query("""
        SELECT t FROM Trip t 
        WHERE t.customerPhone = :customerPhone 
          AND t.status IN (
              com.example.trunganhcar.enums.TripStatus.PENDING,
              com.example.trunganhcar.enums.TripStatus.CONFIRMED,
              com.example.trunganhcar.enums.TripStatus.ARRIVING,
              com.example.trunganhcar.enums.TripStatus.IN_TRIP
          )
        ORDER BY t.pickupTime ASC
    """)
    List<Trip> findUpcomingTripsByCustomerPhone(@Param("customerPhone") String customerPhone);

    /**
     * Lấy toàn bộ lịch sử chuyến của khách hàng theo số điện thoại
     */
    @Query("""
        SELECT t FROM Trip t 
        WHERE t.customerPhone = :customerPhone 
        ORDER BY t.pickupTime DESC
    """)
    List<Trip> findAllTripsByCustomerPhone(@Param("customerPhone") String customerPhone);

    @Query("""
        SELECT t FROM Trip t 
        WHERE t.status = com.example.trunganhcar.enums.TripStatus.CONFIRMED 
          AND t.pickupTime >= :fromTime 
          AND t.pickupTime <= :toTime
    """)
    List<Trip> findTripsNearPickupTime(
            @Param("fromTime") LocalDateTime fromTime,
            @Param("toTime") LocalDateTime toTime
    );

    @Query("""
        SELECT t FROM Trip t 
        WHERE t.status IN (com.example.trunganhcar.enums.TripStatus.ARRIVING, com.example.trunganhcar.enums.TripStatus.IN_TRIP, com.example.trunganhcar.enums.TripStatus.CONFIRMED)
          AND t.busyUntil IS NOT NULL 
          AND t.busyUntil <= :now
    """)
    List<Trip> findTripsPassedBusyUntil(
            @Param("now") LocalDateTime now
    );
}
