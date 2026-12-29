
package com.femora.backend.reminder;

import com.femora.backend.entity.User;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * One row per user containing period reminder preferences.
 */
@Entity
@Table(name = "reminder_settings")
public class ReminderSettings {

    public enum Channel {
        EMAIL, SMS, WHATSAPP
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, unique = true)
    private Long userId;

    // One reminder settings record belongs to one user
    @JsonIgnore
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "user_id",
            nullable = false,
            unique = true,
            insertable = false,
            updatable = false,
            foreignKey = @ForeignKey(name = "fk_reminder_user")
    )
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Channel channel = Channel.EMAIL;

    @Column(name = "phone_number", length = 20)
    private String phoneNumber;

    @Column(nullable = false)
    private boolean enabled;
    public String preferences = "UPCOMING";
    public int daysBefore = 2;

    boolean wants(String kind) {
        var selected = java.util.Arrays.asList(preferences.split(","));
        if (!selected.contains(kind)) return false;
        return switch (kind) {
            case "PRELIMINARY" -> selected.contains("UPCOMING") || selected.contains("WINDOW");
            case "CALENDAR" -> selected.contains("UPCOMING");
            default -> true;
        };
    }

    @Column(name = "consent_at")
    private LocalDateTime consentAt;

    @Column(name = "last_reminder_for_date")
    private LocalDate lastReminderForDate;

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    @JsonIgnore
    public User getUser() {
        return user;
    }

    public Channel getChannel() {
        return channel;
    }

    public void setChannel(Channel channel) {
        this.channel = channel;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public void setPhoneNumber(String phoneNumber) {
        this.phoneNumber = phoneNumber;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public LocalDateTime getConsentAt() {
        return consentAt;
    }

    public void setConsentAt(LocalDateTime consentAt) {
        this.consentAt = consentAt;
    }

    public LocalDate getLastReminderForDate() {
        return lastReminderForDate;
    }

    public void setLastReminderForDate(LocalDate lastReminderForDate) {
        this.lastReminderForDate = lastReminderForDate;
    }
}
