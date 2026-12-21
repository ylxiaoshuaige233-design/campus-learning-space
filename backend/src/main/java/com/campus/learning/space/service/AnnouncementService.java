package com.campus.learning.space.service;

import com.campus.learning.space.dto.CreateAnnouncementRequest;
import com.campus.learning.space.dto.UpdateAnnouncementRequest;
import com.campus.learning.space.vo.AnnouncementVo;

import java.util.List;

/**
 * 公告服务。
 */
public interface AnnouncementService {

    List<AnnouncementVo> listPublic(String keyword);

    AnnouncementVo detail(Long id);

    List<AnnouncementVo> adminList(String status, String keyword);

    AnnouncementVo create(CreateAnnouncementRequest request);

    AnnouncementVo update(Long id, UpdateAnnouncementRequest request);

    AnnouncementVo publish(Long id);

    AnnouncementVo withdraw(Long id);
}
