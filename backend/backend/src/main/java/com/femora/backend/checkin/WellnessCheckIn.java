
package com.femora.backend.checkin;

import com.femora.backend.entity.User;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;

import java.time.LocalDate;

@Entity
@Table(
        name = "wellness_checkins",
        uniqueConstraints = {
                @UniqueConstraint(
                        columnNames = {"user_id", "date"}
                )
        }
)
public class WellnessCheckIn {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    // Many wellness check-ins belong to one user
    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "user_id",
            nullable = false,
            insertable = false,
            updatable = false,
            foreignKey = @ForeignKey(name = "fk_wellness_user")
    )
    private User user;

    @Column(nullable = false)
    private LocalDate date;

    @Column(nullable = false)
    private String mood;

    private Integer hydrationCups;

    private Double sleepHours;

    public WellnessCheckIn() {
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    @JsonIgnore
    public User getUser() {
        return user;
    }

    public LocalDate getDate() {
        return date;
    }

    public String getMood() {
        return mood;
    }

    public Integer getHydrationCups() {
        return hydrationCups;
    }

    public Double getSleepHours() {
        return sleepHours;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public void setDate(LocalDate date) {
        this.date = date;
    }

    public void setMood(String mood) {
        this.mood = mood;
    }

    public void setHydrationCups(Integer hydrationCups) {
        this.hydrationCups = hydrationCups;
    }

    public void setSleepHours(Double sleepHours) {
        this.sleepHours = sleepHours;
    }
}
