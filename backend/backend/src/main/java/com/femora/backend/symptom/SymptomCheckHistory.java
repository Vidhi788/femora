
package com.femora.backend.symptom;

import com.femora.backend.entity.User;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * Stores the outcome of a completed symptom check.
 */
@Entity
@Table(name = "symptom_check_history")
public class SymptomCheckHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    // Many symptom checks belong to one user
    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "user_id",
            nullable = false,
            insertable = false,
            updatable = false,
            foreignKey = @ForeignKey(name = "fk_symptom_history_user")
    )
    private User user;

    @Column(nullable = false)
    private String category;

    @Column(nullable = false)
    private String resultLevel;

    private Double score;

    @Column(length = 500)
    private String answers;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public SymptomCheckHistory() {
    }

    public SymptomCheckHistory(
            Long userId,
            String category,
            String resultLevel,
            Double score,
            String answers
    ) {
        this.userId = userId;
        this.category = category;
        this.resultLevel = resultLevel;
        this.score = score;
        this.answers = answers;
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

    public String getCategory() {
        return category;
    }

    public String getResultLevel() {
        return resultLevel;
    }

    public Double getScore() {
        return score;
    }

    public String getAnswers() {
        return answers;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
