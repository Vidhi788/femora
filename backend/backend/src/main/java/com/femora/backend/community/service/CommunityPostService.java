package com.femora.backend.community.service;

import com.femora.backend.community.entity.CommunityPost;
import com.femora.backend.community.enums.*;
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
@Transactional
public class CommunityPostService {
    private final CommunityAccessService access;
    private final NotificationService notifications;
    private final CommunityPostRepository posts;
    private final UserRepository users;
    private final CommunityLikeRepository likes;
    private final CommunityCommentRepository comments;
    private final CommunityBookmarkRepository bookmarks;
    public CommunityPostService(NotificationService notifications, CommunityAccessService access, CommunityPostRepository posts, UserRepository users, CommunityLikeRepository likes, CommunityCommentRepository comments, CommunityBookmarkRepository bookmarks) {
        this.notifications=notifications; this.access=access; this.posts=posts; this.users=users; this.likes=likes; this.comments=comments; this.bookmarks=bookmarks;
    }
    public record CreatePost(String title, String content, CommunityCategory category, Boolean anonymous) {}
    public record CreateOfficialPost(String title, String content, CommunityCategory category, Boolean pinned) {}
    public record PostView(Long id, String title, String content, CommunityCategory category, boolean anonymous, String authorName, boolean official, boolean pinned, ModerationStatus status, LocalDateTime createdAt, boolean mine, long likeCount, long commentCount, boolean liked, boolean bookmarked) {}
    PostView view(CommunityPost p, User me) {
        User author=users.findById(p.getUserId()).orElseThrow();
        return new PostView(p.getId(),p.getTitle(),p.getContent(),p.getCategory(),p.isAnonymous(),p.isAnonymous()?"Anonymous member":author.getName(),!p.isAnonymous() && author.isOfficial(),p.isPinned(),p.getStatus(),p.getCreatedAt(),p.getUserId().equals(me.getId()),likes.countByPostId(p.getId()),comments.countByPostIdAndStatus(p.getId(),ModerationStatus.PUBLISHED),likes.existsByPostIdAndUserId(p.getId(),me.getId()),bookmarks.existsByPostIdAndUserId(p.getId(),me.getId()));
    }
    private Pageable page(int page,int size) {
        if(page<0 || size<1 || size>50) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid pagination");
        return PageRequest.of(page,size);
    }
    public PostView create(CreatePost r) {
        User me=access.requireUser();
        if(r==null || r.title()==null || r.title().isBlank() || r.title().length()>200 || r.content()==null || r.content().isBlank() || r.content().length()>5000 || r.category()==null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Title, content and category required; maximum 200/5000 characters");
        CommunityPost p=new CommunityPost();
        p.setUserId(me.getId()); p.setTitle(r.title().strip()); p.setContent(r.content().strip()); p.setCategory(r.category()); p.setAnonymous(r.anonymous()==null || r.anonymous()); p.setStatus(ModerationStatus.PENDING);
        return view(posts.saveAndFlush(p),me);
    }
    public PostView createOfficial(CreateOfficialPost r) {
        User me = access.requireOfficialAdmin();
        if (r == null || r.title() == null || r.title().isBlank() || r.title().length() > 200
                || r.content() == null || r.content().isBlank() || r.content().length() > 5000
                || r.category() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Title, content and category required; maximum 200/5000 characters");
        }
        CommunityPost p = new CommunityPost();
        p.setUserId(me.getId());
        p.setTitle(r.title().strip());
        p.setContent(r.content().strip());
        p.setCategory(r.category());
        p.setAnonymous(false);
        p.setPinned(Boolean.TRUE.equals(r.pinned()));
        p.setStatus(ModerationStatus.PUBLISHED);
        return view(posts.saveAndFlush(p), me);
    }
    @Transactional(readOnly=true)
    public Page<PostView> feed(CommunityCategory category,int page,int size) {
        User me=access.requireUser(); Pageable pg=page(page,size);
        return (category==null?posts.findByStatusOrderByPinnedDescCreatedAtDescIdDesc(ModerationStatus.PUBLISHED,pg):posts.findByCategoryAndStatusOrderByPinnedDescCreatedAtDescIdDesc(category,ModerationStatus.PUBLISHED,pg)).map(p->view(p,me));
    }
    @Transactional(readOnly=true)
    public Page<PostView> mine(int page,int size) { User me=access.requireUser(); return posts.findByUserIdOrderByCreatedAtDescIdDesc(me.getId(),page(page,size)).map(p->view(p,me)); }
    @Transactional(readOnly=true)
    public PostView get(Long id) { User me=access.requireUser(); CommunityPost p=posts.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND)); if(p.getStatus()!=ModerationStatus.PUBLISHED && !p.getUserId().equals(me.getId())) throw new ResponseStatusException(HttpStatus.NOT_FOUND); return view(p,me); }
    @Transactional(readOnly=true)
    public Page<PostView> pending(int page,int size) { User me=access.requireModerator(); return posts.findByStatusOrderByCreatedAtDescIdDesc(ModerationStatus.PENDING,page(page,size)).map(p->view(p,me)); }
    public PostView moderate(Long id,ModerationStatus status) {
        User me=access.requireModerator(); CommunityPost p=posts.lockById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
        if(p.getUserId().equals(me.getId())) throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Cannot moderate your own post");
        if(status==ModerationStatus.HIDDEN ? p.getStatus()!=ModerationStatus.PUBLISHED : p.getStatus()!=ModerationStatus.PENDING) throw new ResponseStatusException(HttpStatus.CONFLICT,"Invalid moderation transition");
        p.setStatus(status); posts.saveAndFlush(p);
        switch(status) {
            case PUBLISHED -> notifications.create(p.getUserId(), NotificationType.POST_APPROVED, "Post approved", "Your post is now published.", "POST", p.getId());
            case REJECTED -> notifications.create(p.getUserId(), NotificationType.POST_REJECTED, "Post not approved", "Your post was not approved.", "POST", p.getId());
            case HIDDEN -> notifications.create(p.getUserId(), NotificationType.POST_HIDDEN, "Post hidden", "Your post has been removed from public view.", "POST", p.getId());
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid moderation status");
        }
        return view(p,me);
    }
}
