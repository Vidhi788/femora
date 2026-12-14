package com.femora.backend.community.repository;

import com.femora.backend.community.entity.CommunityBookmark;
import com.femora.backend.community.enums.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.Optional;

public interface CommunityBookmarkRepository extends JpaRepository<CommunityBookmark, Long> {
    @org.springframework.data.jpa.repository.Query("select p from CommunityBookmark b, CommunityPost p where b.postId=p.id and b.userId=:userId and p.status=:status order by b.createdAt desc,b.id desc")
    Page<com.femora.backend.community.entity.CommunityPost> savedPosts(@org.springframework.data.repository.query.Param("userId") Long userId, @org.springframework.data.repository.query.Param("status") ModerationStatus status, Pageable pageable);
    Optional<CommunityBookmark> findByPostIdAndUserId(Long postId, Long userId);
    boolean existsByPostIdAndUserId(Long postId, Long userId);
    Page<CommunityBookmark> findByUserIdOrderByCreatedAtDescIdDesc(Long userId, Pageable pageable);
}
