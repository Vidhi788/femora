package com.femora.backend.community.service;

import com.femora.backend.community.entity.*;
import com.femora.backend.community.enums.ModerationStatus;
import com.femora.backend.community.repository.*;
import com.femora.backend.entity.User;
import com.femora.backend.repository.UserRepository;
import com.femora.backend.notification.NotificationService;
import com.femora.backend.notification.NotificationType;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDateTime;

@Service
@Transactional(isolation=org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
public class CommunityInteractionService {
    @jakarta.persistence.PersistenceContext
    private jakarta.persistence.EntityManager em;
    private final CommunityAccessService access;
    private final NotificationService notifications;
    private final CommunityPostRepository posts;
    private final CommunityCommentRepository comments;
    private final CommunityLikeRepository likes;
    private final CommunityBookmarkRepository bookmarks;
    private final UserRepository users;
    private final CommunityPostService postService;
    public CommunityInteractionService(NotificationService notifications, CommunityAccessService access, CommunityPostRepository posts, CommunityCommentRepository comments, CommunityLikeRepository likes, CommunityBookmarkRepository bookmarks, UserRepository users, CommunityPostService postService) {
        this.notifications=notifications; this.access=access; this.posts=posts; this.comments=comments; this.likes=likes; this.bookmarks=bookmarks; this.users=users; this.postService=postService;
    }
    public record CreateComment(String content, Boolean anonymous) {}
    public record CommentView(Long id, Long postId, String content, boolean anonymous, String authorName, boolean official, ModerationStatus status, LocalDateTime createdAt, boolean mine) {}
    public record LikeView(Long postId, boolean liked, long likeCount) {}
    public record BookmarkView(Long postId, boolean bookmarked) {}
    private Pageable page(int page,int size) {
        if(page<0 || size<1 || size>50) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid pagination");
        return PageRequest.of(page,size);
    }
    private CommunityPost published(Long id, boolean lock) {
        CommunityPost p=(lock?posts.lockById(id):posts.findById(id)).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
        if(p.getStatus()!=ModerationStatus.PUBLISHED) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return p;
    }
    private CommentView view(CommunityComment c,User me) {
        User author=users.findById(c.getUserId()).orElseThrow();
        return new CommentView(c.getId(),c.getPostId(),c.getContent(),c.isAnonymous(),c.isAnonymous()?"Anonymous member":author.getName(),!c.isAnonymous() && author.isOfficial(),c.getStatus(),c.getCreatedAt(),c.getUserId().equals(me.getId()));
    }
    public CommentView createComment(Long id,CreateComment r) {
        User me=access.requireUser(); published(id,true);
        if(r==null || r.content()==null || r.content().isBlank() || r.content().length()>2000) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Comment must contain 1 to 2000 characters");
        CommunityComment c=new CommunityComment(); c.setPostId(id); c.setUserId(me.getId()); c.setContent(r.content().strip()); c.setAnonymous(r.anonymous()==null || r.anonymous()); c.setStatus(ModerationStatus.PENDING);
        return view(comments.saveAndFlush(c),me);
    }
    @Transactional(readOnly=true)
    public Page<CommentView> listComments(Long id,int page,int size) {
        User me=access.requireUser(); published(id,false);
        return comments.findByPostIdAndStatusOrderByCreatedAtAscIdAsc(id,ModerationStatus.PUBLISHED,page(page,size)).map(c->view(c,me));
    }
    public void deleteComment(Long id) {
        User me=access.requireUser(); CommunityComment c=comments.findByIdAndUserId(id,me.getId()).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
        // Soft deletion preserves moderation and report references.
        posts.lockById(c.getPostId()).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
        em.refresh(c);
        c.setStatus(ModerationStatus.HIDDEN); comments.saveAndFlush(c);
    }
    @Transactional(readOnly=true)
    public Page<CommentView> pending(int page,int size) {
        User me=access.requireModerator(); return comments.moderationQueue(ModerationStatus.PENDING,ModerationStatus.PUBLISHED,page(page,size)).map(c->view(c,me));
    }
    public CommentView moderate(Long id,ModerationStatus status) {
        User me=access.requireModerator(); CommunityComment initial=comments.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
        published(initial.getPostId(),true);
        CommunityComment c=comments.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
        em.refresh(c);
        if(c.getUserId().equals(me.getId())) throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Cannot moderate your own comment");
        if(c.getStatus()!=ModerationStatus.PENDING) throw new ResponseStatusException(HttpStatus.CONFLICT,"Invalid moderation transition");
        c.setStatus(status); comments.saveAndFlush(c);
        switch(status) {
            case PUBLISHED -> notifications.create(c.getUserId(), NotificationType.COMMENT_APPROVED, "Comment approved", "Your comment is now published.", "COMMENT", c.getId());
            case REJECTED -> notifications.create(c.getUserId(), NotificationType.COMMENT_REJECTED, "Comment not approved", "Your comment was not approved.", "COMMENT", c.getId());
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid moderation status");
        }
        return view(c,me);
    }
    public LikeView toggleLike(Long id) {
        User me=access.requireUser(); published(id,true);
        var existing=likes.findByPostIdAndUserId(id,me.getId()); boolean liked=existing.isEmpty();
        if(liked){ CommunityLike l=new CommunityLike(); l.setPostId(id); l.setUserId(me.getId()); likes.saveAndFlush(l); }
        else { likes.delete(existing.get()); likes.flush(); }
        return new LikeView(id,liked,likes.countByPostId(id));
    }
    public BookmarkView toggleBookmark(Long id) {
        User me=access.requireUser(); published(id,true);
        var existing=bookmarks.findByPostIdAndUserId(id,me.getId()); boolean saved=existing.isEmpty();
        if(saved){ CommunityBookmark b=new CommunityBookmark(); b.setPostId(id); b.setUserId(me.getId()); bookmarks.saveAndFlush(b); }
        else { bookmarks.delete(existing.get()); bookmarks.flush(); }
        return new BookmarkView(id,saved);
    }
    @Transactional(readOnly=true)
    public Page<CommunityPostService.PostView> saved(int page,int size) {
        User me=access.requireUser(); return bookmarks.savedPosts(me.getId(),ModerationStatus.PUBLISHED,page(page,size)).map(p->postService.view(p,me));
    }
}
