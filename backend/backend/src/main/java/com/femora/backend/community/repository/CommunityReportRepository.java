package com.femora.backend.community.repository;

import com.femora.backend.community.entity.CommunityReport;
import com.femora.backend.community.enums.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.Optional;

public interface CommunityReportRepository extends JpaRepository<CommunityReport, Long> {
    boolean existsByPostIdAndUserIdAndStatusIn(Long postId, Long userId, java.util.Collection<ReportStatus> statuses);
    boolean existsByCommentIdAndUserIdAndStatusIn(Long commentId, Long userId, java.util.Collection<ReportStatus> statuses);
    Optional<CommunityReport> findFirstByPostIdAndUserIdOrderByIdDesc(Long postId, Long userId);
    Optional<CommunityReport> findFirstByCommentIdAndUserIdOrderByIdDesc(Long commentId, Long userId);
    Page<CommunityReport> findByUserIdOrderByCreatedAtDescIdDesc(Long userId, Pageable pageable);
    Page<CommunityReport> findByStatusOrderByCreatedAtAscIdAsc(ReportStatus status, Pageable pageable);
}
