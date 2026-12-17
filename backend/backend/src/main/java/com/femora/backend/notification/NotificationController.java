package com.femora.backend.notification;

import com.femora.backend.community.service.CommunityAccessService;
import org.springframework.web.bind.annotation.*;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import java.util.Map;
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {
 private final NotificationService service;
 private final CommunityAccessService access;
 public NotificationController(NotificationService service,CommunityAccessService access){this.service=service;this.access=access;}
 @GetMapping
 public Page<NotificationResponse> list(@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size){return service.list(access.requireUser().getId(),page,size);}
 @GetMapping("/unread-count")
 public Map<String,Long> unreadCount(){return Map.of("unreadCount",service.unreadCount(access.requireUser().getId()));}
 @PatchMapping("/{id}/read") @ResponseStatus(HttpStatus.NO_CONTENT)
 public void markRead(@PathVariable Long id){service.markRead(access.requireUser().getId(),id);}
 @PatchMapping("/read-all")
 public Map<String,Integer> markAllRead(){return Map.of("updated",service.markAllRead(access.requireUser().getId()));}
}
