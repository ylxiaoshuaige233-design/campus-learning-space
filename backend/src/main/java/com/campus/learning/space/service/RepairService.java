package com.campus.learning.space.service;

import com.campus.learning.space.dto.CreateRepairRequest;
import com.campus.learning.space.dto.RepairActionRequest;
import com.campus.learning.space.dto.RepairNoteRequest;
import com.campus.learning.space.vo.RepairStatsVo;
import com.campus.learning.space.vo.RepairTicketVo;

import java.util.List;

/**
 * 报修管理服务。
 */
public interface RepairService {

    RepairTicketVo create(CreateRepairRequest request);

    List<RepairTicketVo> myTickets(String status, String targetType);

    RepairTicketVo detail(Long id);

    List<RepairTicketVo> adminTickets(String status, String targetType,
                                      String keyword, String startDate, String endDate);

    RepairStatsVo adminStats(String targetType, String keyword, String startDate, String endDate);

    RepairTicketVo accept(Long id, RepairActionRequest request);

    RepairTicketVo addNote(Long id, RepairNoteRequest request);

    RepairTicketVo complete(Long id, RepairActionRequest request);

    RepairTicketVo close(Long id, RepairActionRequest request);
}
