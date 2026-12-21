package com.campus.learning.space.service;

import com.campus.learning.space.dto.CreateCreditActionRequest;
import com.campus.learning.space.dto.ReviewCreditAppealRequest;
import com.campus.learning.space.dto.SubmitCreditAppealRequest;
import com.campus.learning.space.vo.CreditAppealVo;
import com.campus.learning.space.vo.CreditEventVo;
import com.campus.learning.space.vo.CreditSummaryVo;

import java.util.List;

/**
 * 信用管理业务。
 *
 * 学生 / 教师：查看本人信用概览与事件、提交一次申诉。
 * 管理员：查看全部事件、信用处置、申诉审核。
 * 所有处置与申诉均依赖数据库唯一键防重，并在事务内写操作日志。
 */
public interface CreditService {

    /** 本人信用概览 */
    CreditSummaryVo summary();

    /** 本人信用事件列表 */
    List<CreditEventVo> myEvents(String eventType);

    /** 信用事件详情：本人或管理员 */
    CreditEventVo eventDetail(Long id);

    /** 本人提交申诉 */
    CreditAppealVo submitAppeal(Long eventId, SubmitCreditAppealRequest request);

    /** 管理端信用事件列表 */
    List<CreditEventVo> adminEvents(String keyword, String eventType,
                                    String actionStatus, String appealStatus,
                                    String startDate, String endDate);

    /** 管理员创建信用处置 */
    CreditEventVo createAction(Long eventId, CreateCreditActionRequest request);

    /** 管理端申诉列表 */
    List<CreditAppealVo> adminAppeals(String status, String keyword);

    /** 管理员审核申诉：通过则撤销关联处置 */
    CreditAppealVo reviewAppeal(Long appealId, ReviewCreditAppealRequest request);
}
