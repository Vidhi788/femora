package com.femora.backend.community.repository;

import com.femora.backend.community.entity.CommunityReport;
import com.femora.backend.community.enums.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.Optional;

public interface CommunityReportRepository extends JpaRepository<CommunityReport, Long> {
    boolean existsByPostIdAndUserId(Long postId, Long userId);
    boolean existsByCommentIdAndUserId(Long commentId, Long userId);
    Page<CommunityReport> findByStatusOrderByCreatedAtAscIdAsc(ReportStatus status, Pageable pageable);
}
