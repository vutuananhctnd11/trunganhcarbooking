--liquibase formatted sql

--changeset trunganhcar:007-backfill-driver-rating dbms:mysql,mariadb
UPDATE drivers driver
LEFT JOIN (
    SELECT trip.driver_id, AVG(review.rating) AS average_rating
    FROM trips trip
    JOIN trip_reviews review ON review.trip_id = trip.id
    WHERE trip.status = 'COMPLETED' AND review.rating BETWEEN 1 AND 5
    GROUP BY trip.driver_id
) ratings ON ratings.driver_id = driver.id
SET driver.rating = COALESCE(ratings.average_rating, 5.0)
WHERE driver.legacy_admin = FALSE;
