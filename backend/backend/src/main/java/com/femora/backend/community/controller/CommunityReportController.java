package com.femora.backend.community.controller;
import com.femora.backend.community.service.CommunityReportService;
import com.femora.backend.community.service.CommunityReportService.*;
import com.femora.backend.community.enums.ReportStatus;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/community")
public class CommunityReportController {
    private final CommunityReportService service;
    public CommunityReportController(CommunityReportService service){this.service=service;}
    @PostMapping("/posts/{id}/report") @ResponseStatus(HttpStatus.CREATED)
    public Receipt post(@PathVariable Long id,@RequestBody CreateReport input){return service.create(id,false,input);}
    @PostMapping("/comments/{id}/report") @ResponseStatus(HttpStatus.CREATED)
    public Receipt comment(@PathVariable Long id,@RequestBody CreateReport input){return service.create(id,true,input);}
    @GetMapping("/reports/mine")
    public Page<MyReport> mine(@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="10") int size){return service.mine(page,size);}
    @GetMapping("/admin/reports")
    public Page<Review> queue(@RequestParam(defaultValue="PENDING") ReportStatus status,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="10") int size){return service.queue(status,page,size);}
    @PatchMapping("/admin/reports/{id}/hide") public Review hide(@PathVariable Long id){return service.resolve(id,true);}
    @PatchMapping("/admin/reports/{id}/dismiss") public Review dismiss(@PathVariable Long id){return service.resolve(id,false);}
}
