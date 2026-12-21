package com.campus.learning.space.controller;

import com.campus.learning.space.common.Result;
import com.campus.learning.space.dto.CreateAnnouncementRequest;
import com.campus.learning.space.dto.UpdateAnnouncementRequest;
import com.campus.learning.space.service.AnnouncementService;
import com.campus.learning.space.vo.AnnouncementVo;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 管理员公告管理。
 */
@RestController
@RequestMapping("/api/admin/announcements")
@RequiredArgsConstructor
public class AdminAnnouncementController {

    private final AnnouncementService announcementService;

    @GetMapping
    public Result<List<AnnouncementVo>> list(@RequestParam(required = false) String status,
                                             @RequestParam(required = false) String keyword) {
        return Result.success(announcementService.adminList(status, keyword));
    }

    @PostMapping
    public Result<AnnouncementVo> create(@Valid @RequestBody CreateAnnouncementRequest request) {
        return Result.success("公告已创建", announcementService.create(request));
    }

    @PutMapping("/{id}")
    public Result<AnnouncementVo> update(@PathVariable Long id,
                                         @Valid @RequestBody UpdateAnnouncementRequest request) {
        return Result.success("公告已更新", announcementService.update(id, request));
    }

    @PostMapping("/{id}/publish")
    public Result<AnnouncementVo> publish(@PathVariable Long id) {
        return Result.success("公告已发布", announcementService.publish(id));
    }

    @PostMapping("/{id}/withdraw")
    public Result<AnnouncementVo> withdraw(@PathVariable Long id) {
        return Result.success("公告已下架", announcementService.withdraw(id));
    }
}
