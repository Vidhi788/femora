package com.femora.backend.community.controller;
import com.femora.backend.community.service.CommunityPostService;
import com.femora.backend.community.service.CommunityPostService.*;
import com.femora.backend.community.enums.*;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/community")
public class CommunityPostController {
    private final CommunityPostService service;
    public CommunityPostController(CommunityPostService service){this.service=service;}
    @PostMapping("/posts") @ResponseStatus(HttpStatus.CREATED)
    public PostView create(@RequestBody CreatePost request){return service.create(request);}
    @PostMapping("/admin/official-posts")
    @ResponseStatus(HttpStatus.CREATED)
    public PostView createOfficial(@RequestBody CreateOfficialPost request) {
        return service.createOfficial(request);
    }
    @GetMapping("/posts")
    public Page<PostView> feed(@RequestParam(required=false) CommunityCategory category,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="10") int size){return service.feed(category,page,size);}
    @GetMapping("/posts/mine")
    public Page<PostView> mine(@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="10") int size){return service.mine(page,size);}
    @GetMapping("/posts/{id}") public PostView get(@PathVariable Long id){return service.get(id);}
    @GetMapping("/admin/pending") public Page<PostView> pending(@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="10") int size){return service.pending(page,size);}
    @PatchMapping("/admin/posts/{id}/approve") public PostView approve(@PathVariable Long id){return service.moderate(id,ModerationStatus.PUBLISHED);}
    @PatchMapping("/admin/posts/{id}/reject") public PostView reject(@PathVariable Long id){return service.moderate(id,ModerationStatus.REJECTED);}
    @PatchMapping("/admin/posts/{id}/hide") public PostView hide(@PathVariable Long id){return service.moderate(id,ModerationStatus.HIDDEN);}
}
