package com.femora.backend.notification;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDateTime;
@Service
public class NotificationService {
 private final NotificationRepository repository;
 public NotificationService(NotificationRepository repository){this.repository=repository;}
 @Transactional(propagation=Propagation.MANDATORY)
 public void create(Long userId,NotificationType type,String title,String message,String referenceType,Long referenceId){
  repository.save(new Notification(userId,type,title,message,referenceType,referenceId));
 }
 @Transactional(readOnly=true)
 public Page<NotificationResponse> list(Long userId,int page,int size){
  if(page<0||size<1||size>50)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid pagination");
  return repository.findByUserIdOrderByCreatedAtDescIdDesc(userId,PageRequest.of(page,size)).map(NotificationResponse::from);
 }
 @Transactional(readOnly=true)
 public long unreadCount(Long userId){return repository.countByUserIdAndReadFalse(userId);}
 @Transactional
 public void markRead(Long userId,Long id){
  if(repository.markRead(id,userId,LocalDateTime.now())==0 && !repository.existsByIdAndUserId(id,userId))throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Notification not found");
 }
 @Transactional
 public int markAllRead(Long userId){return repository.markAllRead(userId,LocalDateTime.now());}
}
