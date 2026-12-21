package com.campus.learning.space.service;

import com.campus.learning.space.dto.CreateRoomReservationRequest;
import com.campus.learning.space.dto.RoomReservationReviewRequest;
import com.campus.learning.space.vo.RoomOccupancyVo;
import com.campus.learning.space.vo.RoomReservationVo;
import com.campus.learning.space.vo.RoomVo;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * 教室预约业务。
 * 教师查询与申请只针对本人；管理员负责审核和占用查看。
 */
public interface RoomReservationService {

    /** 查询开放房间；给出日期与时段时只返回该时段无占用的房间 */
    List<RoomVo> availableRooms(LocalDate reserveDate, LocalTime startTime, LocalTime endTime,
                                Integer peopleCount, Long buildingId, String roomType, String keyword);

    /** 教师提交申请，写入 PENDING，不占用房间 */
    RoomReservationVo create(CreateRoomReservationRequest request);

    /** 教师本人预约记录 */
    List<RoomReservationVo> listMine(String status, LocalDate date);

    /** 教师取消本人预约 */
    RoomReservationVo cancel(Long id);

    /** 管理员预约列表，待审核优先 */
    List<RoomReservationVo> adminList(String status, LocalDate date, Long roomId);

    /** 管理员预约详情 */
    RoomReservationVo adminDetail(Long id);

    /** 管理员审核通过或驳回 */
    RoomReservationVo review(Long id, RoomReservationReviewRequest request);

    /** 管理员查看指定日期的房间占用 */
    RoomOccupancyVo occupancy(LocalDate date, Long buildingId, Long roomId);
}
