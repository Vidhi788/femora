package com.femora.backend.community.service;

import com.femora.backend.community.entity.*;
import com.femora.backend.community.enums.*;
import com.femora.backend.community.repository.*;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.Set;

@Service
@Transactional(isolation=Isolation.READ_COMMITTED)
public class CommunityReportService {
    private final CommunityAccessService access;
    private final CommunityPostRepository posts;
    private final CommunityCommentRepository comments;
    private final CommunityReportRepository reports;
    @PersistenceContext private EntityManager em;
    private static final Set<String> REASONS=Set.of("HARASSMENT","MEDICAL_MISINFORMATION","INAPPROPRIATE_CONTENT","PRIVACY_VIOLATION","SPAM","OTHER");
    public CommunityReportService(CommunityAccessService access, CommunityPostRepository posts, CommunityCommentRepository comments, CommunityReportRepository reports){this.access=access;this.posts=posts;this.comments=comments;this.reports=reports;}
    public record CreateReport(String reason,String description) {}
    public record Receipt(Long id,ReportStatus status) {}
    public record Review(Long id,Long postId,Long commentId,String reason,String description,ReportStatus status,LocalDateTime createdAt,LocalDateTime resolvedAt,String title,String content,ModerationStatus contentStatus) {}
    private ResponseStatusException error(HttpStatus status,String message){return new ResponseStatusException(status,message);}
    private CommunityPost lockPost(Long id){return posts.lockById(id).orElseThrow(()->error(HttpStatus.NOT_FOUND,"Post not found"));}
    private CommunityComment comment(Long id){return comments.findById(id).orElseThrow(()->error(HttpStatus.NOT_FOUND,"Comment not found"));}
    private Receipt receipt(CommunityReport r){return new Receipt(r.getId(),r.getStatus());}
    public Receipt create(Long id,boolean isComment,CreateReport input){
        Long user=access.requireUser().getId();
        if(input==null || input.reason()==null || !REASONS.contains(input.reason()) || (input.description()!=null && input.description().length()>1000)) throw error(HttpStatus.BAD_REQUEST,"Invalid report reason or description");
        CommunityComment c=isComment?comment(id):null;
        CommunityPost p=lockPost(isComment?c.getPostId():id);
        if(c!=null) em.refresh(c);
        if(p.getStatus()!=ModerationStatus.PUBLISHED || (c!=null && c.getStatus()!=ModerationStatus.PUBLISHED)) throw error(HttpStatus.NOT_FOUND,"Content not available");
        if(user.equals(c==null?p.getUserId():c.getUserId())) throw error(HttpStatus.BAD_REQUEST,"Cannot report your own content");
        if(isComment?reports.existsByCommentIdAndUserId(id,user):reports.existsByPostIdAndUserId(id,user)) throw error(HttpStatus.CONFLICT,"Already reported");
        CommunityReport r=new CommunityReport();r.setUserId(user);r.setPostId(isComment?null:id);r.setCommentId(isComment?id:null);r.setReason(input.reason());r.setDescription(input.description()==null?null:input.description().strip());
        return receipt(reports.saveAndFlush(r));
    }
    private Review view(CommunityReport r){
        CommunityComment c=r.getCommentId()==null?null:comments.findById(r.getCommentId()).orElse(null);
        CommunityPost p=r.getPostId()==null?(c==null?null:posts.findById(c.getPostId()).orElse(null)):posts.findById(r.getPostId()).orElse(null);
        return new Review(r.getId(),r.getPostId(),r.getCommentId(),r.getReason(),r.getDescription(),r.getStatus(),r.getCreatedAt(),r.getResolvedAt(),p==null?null:p.getTitle(),c!=null?c.getContent():r.getCommentId()!=null||p==null?null:p.getContent(),c!=null?c.getStatus():r.getCommentId()!=null||p==null?null:p.getStatus());
    }
    @Transactional(readOnly=true)
    public Page<Review> queue(ReportStatus status,int page,int size){access.requireModerator();if(page<0||size<1||size>50)throw error(HttpStatus.BAD_REQUEST,"Invalid pagination");return reports.findByStatusOrderByCreatedAtAscIdAsc(status,PageRequest.of(page,size)).map(this::view);}
    public Review resolve(Long id,boolean hide){
        Long moderator=access.requireModerator().getId();
        CommunityReport r=reports.findById(id).orElseThrow(()->error(HttpStatus.NOT_FOUND,"Report not found"));
        CommunityComment c=r.getCommentId()==null?null:comment(r.getCommentId());
        CommunityPost p=lockPost(c==null?r.getPostId():c.getPostId());
        em.refresh(r,LockModeType.PESSIMISTIC_WRITE);if(c!=null)em.refresh(c);
        if(r.getStatus()!=ReportStatus.PENDING && r.getStatus()!=ReportStatus.UNDER_REVIEW)throw error(HttpStatus.CONFLICT,"Report already closed");
        if(moderator.equals(r.getUserId())||moderator.equals(c==null?p.getUserId():c.getUserId()))throw error(HttpStatus.FORBIDDEN,"Cannot review your own report or content");
        if(hide){
            if(c==null){if(p.getStatus()==ModerationStatus.PUBLISHED){p.setStatus(ModerationStatus.HIDDEN);posts.saveAndFlush(p);}}
            else if(c.getStatus()==ModerationStatus.PUBLISHED){c.setStatus(ModerationStatus.HIDDEN);comments.saveAndFlush(c);}
        }
        r.setStatus(hide?ReportStatus.RESOLVED:ReportStatus.DISMISSED);r.setResolvedAt(LocalDateTime.now());return view(reports.saveAndFlush(r));
    }
}
