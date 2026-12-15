package com.example.trunganhcar.entity;

import jakarta.persistence.Column;
import jakarta.persistence.ConstraintMode;
import jakarta.persistence.Entity;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Getter
@Table(name = "trip_reviews")
public class TripReview {
    @Id
    @Column(name = "trip_id")
    private Long tripId;

    @MapsId
    @OneToOne(optional = false)
    @JoinColumn(name = "trip_id", nullable = false, foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT))
    private Trip trip;

    @Setter
    @Column(columnDefinition = "TINYINT")
    private Integer rating;

    @Setter
    @Column(name = "review_comment", columnDefinition = "TEXT")
    private String reviewComment;

    @Setter
    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Setter
    @Column(name = "reward_amount")
    private Long rewardAmount;

    protected TripReview() {
    }

    public TripReview(Trip trip) {
        this.trip = trip;
    }
}
