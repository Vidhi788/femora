
package com.femora.backend.cycle;

import com.femora.backend.entity.User;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;

import java.time.LocalDate;

@Entity
@Table(name = "cycle_records")
public class CycleRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    // Many cycle records belong to one user
    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "user_id",
            nullable = false,
            insertable = false,
            updatable = false,
            foreignKey = @ForeignKey(name = "fk_cycle_record_user")
    )
    private User user;

    @Column(nullable = false)
    private LocalDate startDate;

    @Column(nullable = false)
    private Integer cycleLength = 28;

    public CycleRecord() {
    }

    public CycleRecord(
            Long userId,
            LocalDate startDate,
            Integer cycleLength
    ) {
        this.userId = userId;
        this.startDate = startDate;
        this.cycleLength = cycleLength;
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

    public Integer getCycleLength() {
        return cycleLength;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    public void setCycleLength(Integer cycleLength) {
        this.cycleLength = cycleLength;
    }
}
