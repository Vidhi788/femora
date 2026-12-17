package com.femora.backend.notification;

import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.*;
import java.time.LocalDateTime;
public interface NotificationRepository extends JpaRepository<Notification,Long> {
 Page<Notification> findByUserIdOrderByCreatedAtDescIdDesc(Long userId, Pageable pageable);
 long countByUserIdAndReadFalse(Long userId);
 boolean existsByIdAndUserId(Long id,Long userId);
 @Modifying(clearAutomatically=true,flushAutomatically=true)
 @Query("update Notification n set n.read=true,n.readAt=:now where n.id=:id and n.userId=:uid and n.read=false")
 int markRead(@Param("id") Long id,@Param("uid") Long uid,@Param("now") LocalDateTime now);
 @Modifying(clearAutomatically=true,flushAutomatically=true)
 @Query("update Notification n set n.read=true,n.readAt=:now where n.userId=:uid and n.read=false")
 int markAllRead(@Param("uid") Long uid,@Param("now") LocalDateTime now);
}
