package com.femora.backend.notification;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import com.femora.backend.entity.User;
@Entity
@Table(name="notifications")
public class Notification {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(name="user_id",nullable=false) private Long userId;
 @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="user_id",insertable=false,updatable=false,foreignKey=@ForeignKey(name="fk_notification_user")) private User user;
 @Enumerated(EnumType.STRING) @Column(nullable=false,length=50) private NotificationType type;
 @Column(nullable=false,length=200) private String title;
 @Column(nullable=false,length=1000) private String message;
 @Column(name="reference_type",length=30) private String referenceType;
 @Column(name="reference_id") private Long referenceId;
 @Column(name="is_read",nullable=false) private boolean read;
 @Column(name="created_at",nullable=false) private LocalDateTime createdAt;
 @Column(name="read_at") private LocalDateTime readAt;
 protected Notification() {}
 public Notification(Long userId, NotificationType type, String title, String message, String referenceType, Long referenceId) {
  this.userId=userId; this.type=type; this.title=title; this.message=message; this.referenceType=referenceType; this.referenceId=referenceId; this.createdAt=LocalDateTime.now();
 }
 public Long getId(){return id;}
 public NotificationType getType(){return type;}
 public String getTitle(){return title;}
 public String getMessage(){return message;}
 public String getReferenceType(){return referenceType;}
 public Long getReferenceId(){return referenceId;}
 public boolean isRead(){return read;}
 public LocalDateTime getCreatedAt(){return createdAt;}
 public LocalDateTime getReadAt(){return readAt;}
}
