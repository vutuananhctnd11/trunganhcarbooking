-- MySQL. Select the existing database and stop application writes before running.
CREATE TABLE IF NOT EXISTS trip_reviews (
    trip_id BIGINT NOT NULL,
    rating TINYINT NULL,
    review_comment TEXT NULL,
    reviewed_at DATETIME(6) NULL,
    PRIMARY KEY (trip_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Remove trip foreign keys if an earlier version of this migration created them.
SELECT GROUP_CONCAT(DISTINCT CONCAT('DROP FOREIGN KEY `', REPLACE(CONSTRAINT_NAME, '`', '``'), '`')
                    ORDER BY CONSTRAINT_NAME SEPARATOR ', ')
INTO @trip_review_foreign_keys
FROM information_schema.KEY_COLUMN_USAGE
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME = 'trip_reviews'
  AND COLUMN_NAME = 'trip_id'
  AND REFERENCED_TABLE_SCHEMA = DATABASE()
  AND REFERENCED_TABLE_NAME = 'trips';

SET @drop_trip_review_foreign_keys = IF(@trip_review_foreign_keys IS NULL,
    'SELECT ''No trip review foreign keys to drop'' AS migration_status',
    CONCAT('ALTER TABLE trip_reviews ', @trip_review_foreign_keys));

PREPARE drop_trip_review_fk FROM @drop_trip_review_foreign_keys;
EXECUTE drop_trip_review_fk;
DEALLOCATE PREPARE drop_trip_review_fk;

-- Read only the legacy columns that still exist, including partial migrations.
SELECT COALESCE(MAX(CASE WHEN COLUMN_NAME = 'rating' THEN 't.rating' END), 'NULL'),
       COALESCE(MAX(CASE WHEN COLUMN_NAME = 'review_comment' THEN 't.review_comment' END), 'NULL'),
       COALESCE(MAX(CASE WHEN COLUMN_NAME = 'reviewed_at' THEN 't.reviewed_at' END), 'NULL'),
       GROUP_CONCAT(CONCAT('DROP COLUMN `', COLUMN_NAME, '`') ORDER BY COLUMN_NAME SEPARATOR ', ')
INTO @legacy_rating, @legacy_comment, @legacy_reviewed_at, @legacy_review_columns
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME = 'trips'
  AND COLUMN_NAME IN ('rating', 'review_comment', 'reviewed_at');

SET @has_legacy_review = CONCAT('(', @legacy_rating, ' IS NOT NULL OR ',
    @legacy_comment, ' IS NOT NULL OR ', @legacy_reviewed_at, ' IS NOT NULL)');

SET @copy_reviews = IF(@legacy_review_columns IS NULL,
    'SELECT ''No legacy review columns to migrate'' AS migration_status',
    CONCAT('INSERT INTO trip_reviews (trip_id, rating, review_comment, reviewed_at) ',
        'SELECT legacy.trip_id, legacy.rating, legacy.review_comment, legacy.reviewed_at FROM (',
        'SELECT t.id AS trip_id, ', @legacy_rating, ' AS rating, ', @legacy_comment,
        ' AS review_comment, ', @legacy_reviewed_at, ' AS reviewed_at ',
        'FROM trips t WHERE ', @has_legacy_review, ') AS legacy ',
        ' ON DUPLICATE KEY UPDATE ',
        'rating = COALESCE(trip_reviews.rating, legacy.rating), ',
        'review_comment = COALESCE(trip_reviews.review_comment, legacy.review_comment), ',
        'reviewed_at = COALESCE(trip_reviews.reviewed_at, legacy.reviewed_at)'));

PREPARE copy_trip_reviews FROM @copy_reviews;
EXECUTE copy_trip_reviews;
DEALLOCATE PREPARE copy_trip_reviews;

-- Keep the old columns if a review in the new table differs from legacy data.
SET @unmigrated_reviews = NULL;
SET @verify_reviews = CONCAT(
    'SELECT COUNT(*) INTO @unmigrated_reviews FROM trips t ',
    'LEFT JOIN trip_reviews r ON r.trip_id = t.id WHERE ', @has_legacy_review,
    ' AND (r.trip_id IS NULL OR (', @legacy_rating,
    ' IS NOT NULL AND NOT (r.rating <=> ', @legacy_rating, ')) OR (', @legacy_comment,
    ' IS NOT NULL AND NOT (CAST(r.review_comment AS BINARY) <=> CAST(', @legacy_comment, ' AS BINARY))) OR (', @legacy_reviewed_at,
    ' IS NOT NULL AND NOT (r.reviewed_at <=> ', @legacy_reviewed_at, ')))');

PREPARE verify_trip_reviews FROM @verify_reviews;
EXECUTE verify_trip_reviews;
DEALLOCATE PREPARE verify_trip_reviews;

SET @drop_legacy_reviews = CASE
    WHEN @legacy_review_columns IS NULL THEN 'SELECT ''Trip review schema is up to date'' AS migration_status'
    WHEN @unmigrated_reviews = 0 THEN CONCAT('ALTER TABLE trips ', @legacy_review_columns)
    ELSE 'SELECT ''Legacy review columns retained: data differs or could not be verified'' AS migration_status, @unmigrated_reviews AS conflicting_rows'
END;

PREPARE drop_trip_review_columns FROM @drop_legacy_reviews;
EXECUTE drop_trip_review_columns;
DEALLOCATE PREPARE drop_trip_review_columns;
