package com.campus.learning.space.controller;

import com.campus.learning.space.common.Result;
import com.campus.learning.space.service.AnnouncementService;
import com.campus.learning.space.vo.AnnouncementVo;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 登录用户查看已发布公告。
 */
@RestController
@RequestMapping("/api/announcements")
@RequiredArgsConstructor
public class AnnouncementController {

    private final AnnouncementService announcementService;

    @GetMapping
    public Result<List<AnnouncementVo>> list(@RequestParam(required = false) String keyword) {
        return Result.success(announcementService.listPublic(keyword));
    }

    @GetMapping("/{id}")
    public Result<AnnouncementVo> detail(@PathVariable Long id) {
        return Result.success(announcementService.detail(id));
    }
}
