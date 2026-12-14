package com.femora.backend.community.controller;
import com.femora.backend.community.service.CommunityInteractionService;
import com.femora.backend.community.service.CommunityInteractionService.*;
import com.femora.backend.community.service.CommunityPostService.PostView;
import com.femora.backend.community.enums.ModerationStatus;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/community")
public class CommunityInteractionController {
    private final CommunityInteractionService service;
    public CommunityInteractionController(CommunityInteractionService service){this.service=service;}
    @PostMapping("/posts/{id}/comments") @ResponseStatus(HttpStatus.CREATED)
    public CommentView create(@PathVariable Long id,@RequestBody CreateComment r){return service.createComment(id,r);}
    @GetMapping("/posts/{id}/comments")
    public Page<CommentView> comments(@PathVariable Long id,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="10") int size){return service.listComments(id,page,size);}
    @DeleteMapping("/comments/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id){service.deleteComment(id);}
    @PostMapping("/posts/{id}/like") public LikeView like(@PathVariable Long id){return service.toggleLike(id);}
    @PostMapping("/posts/{id}/bookmark") public BookmarkView bookmark(@PathVariable Long id){return service.toggleBookmark(id);}
    @GetMapping("/bookmarks") public Page<PostView> saved(@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="10") int size){return service.saved(page,size);}
    @GetMapping("/admin/comments/pending") public Page<CommentView> pending(@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="10") int size){return service.pending(page,size);}
    @PatchMapping("/admin/comments/{id}/approve") public CommentView approve(@PathVariable Long id){return service.moderate(id,ModerationStatus.PUBLISHED);}
    @PatchMapping("/admin/comments/{id}/reject") public CommentView reject(@PathVariable Long id){return service.moderate(id,ModerationStatus.REJECTED);}
}
