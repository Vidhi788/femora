package com.femora.backend.community.repository;

import com.femora.backend.community.entity.CommunityPost;
import com.femora.backend.community.enums.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.Optional;

public interface CommunityPostRepository extends JpaRepository<CommunityPost, Long> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select p from CommunityPost p where p.id = :id")
    Optional<CommunityPost> lockById(@org.springframework.data.repository.query.Param("id") Long id);
    Page<CommunityPost> findByStatusOrderByCreatedAtDescIdDesc(ModerationStatus status, Pageable pageable);
    Page<CommunityPost> findByCategoryAndStatusOrderByCreatedAtDescIdDesc(CommunityCategory category, ModerationStatus status, Pageable pageable);
    Optional<CommunityPost> findByIdAndUserId(Long id, Long userId);
    Page<CommunityPost> findByUserIdOrderByCreatedAtDescIdDesc(Long userId, Pageable pageable);
    Optional<CommunityPost> findByIdAndStatus(Long id, ModerationStatus status);
    Page<CommunityPost> findByStatusOrderByPinnedDescCreatedAtDescIdDesc(ModerationStatus status, Pageable pageable);
    Page<CommunityPost> findByCategoryAndStatusOrderByPinnedDescCreatedAtDescIdDesc(CommunityCategory category, ModerationStatus status, Pageable pageable);
}
