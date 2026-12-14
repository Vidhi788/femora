package com.femora.backend.community.repository;

import com.femora.backend.community.entity.CommunityComment;
import com.femora.backend.community.enums.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.Optional;

public interface CommunityCommentRepository extends JpaRepository<CommunityComment, Long> {
    @org.springframework.data.jpa.repository.Query("select c from CommunityComment c, CommunityPost p where c.postId=p.id and c.status=:status and p.status=:postStatus order by c.createdAt asc,c.id asc")
    Page<CommunityComment> moderationQueue(@org.springframework.data.repository.query.Param("status") ModerationStatus status, @org.springframework.data.repository.query.Param("postStatus") ModerationStatus postStatus, Pageable pageable);
    Page<CommunityComment> findByPostIdAndStatusOrderByCreatedAtAscIdAsc(Long postId, ModerationStatus status, Pageable pageable);
    Optional<CommunityComment> findByIdAndUserId(Long id, Long userId);
    long countByPostIdAndStatus(Long postId, ModerationStatus status);
}
