
package com.femora.backend.cycle;

import com.femora.backend.entity.User;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;

import java.time.LocalDate;

/**
 * One logged period: the first day of a period for a user.
 */
@Entity
@Table(
        name = "period_logs",
        uniqueConstraints = @UniqueConstraint(
                columnNames = {"user_id", "start_date"}
        )
)
public class PeriodLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    // Many period logs can belong to one user
    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "user_id",
            nullable = false,
            insertable = false,
            updatable = false,
            foreignKey = @ForeignKey(name = "fk_period_log_user")
    )
    private User user;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    public LocalDate endDate;
    @Column(length = 24)
    public String bleedingType = "PERIOD";
    public boolean consecutive = true;

    public boolean isPeriod() { return "PERIOD".equals(bleedingType); }

    protected PeriodLog() {
    }

    public PeriodLog(Long userId, LocalDate startDate) {
        this.userId = userId;
        this.startDate = startDate;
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

    public LocalDate getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }
}
