
package com.femora.backend.profile;

import com.femora.backend.entity.User;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;

import java.time.LocalDate;

@Entity
@Table(
        name = "user_profiles",
        uniqueConstraints = {
                @UniqueConstraint(columnNames = "user_id")
        }
)
public class UserProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, unique = true)
    private Long userId;

    // One profile belongs to one user
    @JsonIgnore
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "user_id",
            nullable = false,
            unique = true,
            insertable = false,
            updatable = false,
            foreignKey = @ForeignKey(name = "fk_profile_user")
    )
    private User user;

    @Column(nullable = false)
    private Integer age;

    private Double heightCm;

    private Double weightKg;

    private LocalDate lastPeriodDate;

    private Integer averageCycleLength;

    private Integer periodDuration;

    private Boolean regularCycles;

    public Integer cycleMinDays;
    public Integer cycleMaxDays;
    public String cycleContext;
    public boolean predictionPaused;
    @Transient
    public java.util.List<LocalDate> previousStarts;
    @Transient
    public boolean consecutive = true;

    public UserProfile() {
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

    public Integer getAge() {
        return age;
    }

    public Double getHeightCm() {
        return heightCm;
    }

    public Double getWeightKg() {
        return weightKg;
    }

    public LocalDate getLastPeriodDate() {
        return lastPeriodDate;
    }

    public Integer getAverageCycleLength() {
        return averageCycleLength;
    }

    public Integer getPeriodDuration() {
        return periodDuration;
    }

    public Boolean getRegularCycles() {
        return regularCycles;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public void setAge(Integer age) {
        this.age = age;
    }

    public void setHeightCm(Double heightCm) {
        this.heightCm = heightCm;
    }

    public void setWeightKg(Double weightKg) {
        this.weightKg = weightKg;
    }

    public void setLastPeriodDate(LocalDate lastPeriodDate) {
        this.lastPeriodDate = lastPeriodDate;
    }

    public void setAverageCycleLength(Integer averageCycleLength) {
        this.averageCycleLength = averageCycleLength;
    }

    public void setPeriodDuration(Integer periodDuration) {
        this.periodDuration = periodDuration;
    }

    public void setRegularCycles(Boolean regularCycles) {
        this.regularCycles = regularCycles;
    }
}
