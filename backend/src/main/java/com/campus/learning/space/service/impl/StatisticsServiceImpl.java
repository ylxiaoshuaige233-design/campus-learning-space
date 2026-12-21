package com.campus.learning.space.service.impl;

import com.campus.learning.space.common.AuthUser;
import com.campus.learning.space.common.LoginUserContext;
import com.campus.learning.space.common.ResultCode;
import com.campus.learning.space.exception.BusinessException;
import com.campus.learning.space.mapper.StatisticsQueryMapper;
import com.campus.learning.space.mapper.SystemMapper;
import com.campus.learning.space.service.StatisticsService;
import com.campus.learning.space.vo.StatisticsCountVo;
import com.campus.learning.space.vo.StatisticsDailyCountVo;
import com.campus.learning.space.vo.StatisticsOverviewVo;
import com.campus.learning.space.vo.StatisticsTrendVo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 统计实现：只读聚合，不写任何业务表。
 */
@Service
@RequiredArgsConstructor
public class StatisticsServiceImpl implements StatisticsService {

    private static final int DEFAULT_DAYS = 30;
    private static final int TREND_DAYS = 7;

    private final StatisticsQueryMapper statisticsQueryMapper;
    private final SystemMapper systemMapper;

    @Override
    public StatisticsOverviewVo overview(String startDate, String endDate) {
        requireAdmin();
        LocalDateTime now = systemMapper.selectNow();
        LocalDate today = now.toLocalDate();
        LocalDate start = parseDate(startDate, today.minusDays(DEFAULT_DAYS - 1L), "开始日期");
        LocalDate end = parseDate(endDate, today, "结束日期");
        if (start.isAfter(end)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "开始日期不能晚于结束日期");
        }
        String startText = start.toString();
        String endText = end.toString();
        LocalDateTime startTime = start.atStartOfDay();
        LocalDateTime endTime = end.plusDays(1).atStartOfDay();

        StatisticsOverviewVo result = new StatisticsOverviewVo();
        StatisticsOverviewVo.Range range = new StatisticsOverviewVo.Range();
        range.setStartDate(startText);
        range.setEndDate(endText);
        range.setDays(end.toEpochDay() - start.toEpochDay() + 1);
        result.setRange(range);
        result.setGeneratedAt(now);

        // 用户
        Map<String, Long> roleCounts = toCountMap(statisticsQueryMapper.countUsersByRole());
        Map<String, Long> userStatus = toCountMap(statisticsQueryMapper.countUsersByStatus());
        StatisticsOverviewVo.Users users = new StatisticsOverviewVo.Users();
        users.setStudents(value(roleCounts, "STUDENT"));
        users.setTeachers(value(roleCounts, "TEACHER"));
        users.setAdmins(value(roleCounts, "ADMIN"));
        users.setTotal(users.getStudents() + users.getTeachers() + users.getAdmins());
        users.setEnabled(value(userStatus, "ENABLED"));
        users.setDisabled(value(userStatus, "DISABLED"));
        result.setUsers(users);

        // 座位预约
        Map<String, Long> seatStatus = toCountMap(
                statisticsQueryMapper.countSeatStatus(startText, endText));
        Map<String, Object> seatFacts = statisticsQueryMapper.sumSeatFacts(startText, endText);
        StatisticsOverviewVo.Seat seat = new StatisticsOverviewVo.Seat();
        seat.setWaitCheckin(value(seatStatus, "WAIT_CHECKIN"));
        seat.setInUse(value(seatStatus, "IN_USE"));
        seat.setTempLeave(value(seatStatus, "TEMP_LEAVE"));
        seat.setFinished(value(seatStatus, "FINISHED"));
        seat.setCancelled(value(seatStatus, "CANCELLED"));
        seat.setReleased(value(seatStatus, "RELEASED"));
        seat.setTotal(seatStatus.values().stream().mapToLong(Long::longValue).sum());
        seat.setCheckedIn(number(seatFacts, "checkedIn"));
        seat.setNoShow(number(seatFacts, "noShow"));
        seat.setLeaveTimeout(number(seatFacts, "leaveTimeout"));
        result.setSeat(seat);

        // 课堂签到
        Map<String, Long> attendanceResults = toCountMap(
                statisticsQueryMapper.countAttendanceResults(startText, endText));
        StatisticsOverviewVo.Attendance attendance = new StatisticsOverviewVo.Attendance();
        attendance.setNormal(value(attendanceResults, "NORMAL"));
        attendance.setLate(value(attendanceResults, "LATE"));
        attendance.setAbsent(value(attendanceResults, "ABSENT"));
        attendance.setLeave(value(attendanceResults, "LEAVE"));
        attendance.setMakeup(value(attendanceResults, "MAKEUP"));
        attendance.setTotalRecords(attendanceResults.values().stream().mapToLong(Long::longValue).sum());
        attendance.setTaskCount(number(statisticsQueryMapper.countAttendanceTasks(startText, endText)));
        attendance.setAttendanceRate(rate(
                attendance.getNormal() + attendance.getLate() + attendance.getMakeup(),
                attendance.getTotalRecords()));
        result.setAttendance(attendance);

        // 教室预约
        Map<String, Long> roomStatus = toCountMap(
                statisticsQueryMapper.countRoomStatus(startText, endText));
        StatisticsOverviewVo.Room room = new StatisticsOverviewVo.Room();
        room.setPending(value(roomStatus, "PENDING"));
        room.setApproved(value(roomStatus, "APPROVED"));
        room.setRejected(value(roomStatus, "REJECTED"));
        room.setCancelled(value(roomStatus, "CANCELLED"));
        room.setFinished(value(roomStatus, "FINISHED"));
        room.setTotal(roomStatus.values().stream().mapToLong(Long::longValue).sum());
        room.setApprovalRate(rate(room.getApproved() + room.getFinished(),
                room.getApproved() + room.getFinished() + room.getRejected()));
        result.setRoom(room);

        // 学习活动
        Map<String, Long> activityStatus = toCountMap(
                statisticsQueryMapper.countActivityStatus(startText, endText));
        StatisticsOverviewVo.Activity activity = new StatisticsOverviewVo.Activity();
        activity.setPublished(value(activityStatus, "PUBLISHED"));
        activity.setFinished(value(activityStatus, "FINISHED"));
        activity.setCancelled(value(activityStatus, "CANCELLED"));
        activity.setTotal(activityStatus.values().stream().mapToLong(Long::longValue).sum());
        activity.setApprovedEnrollments(number(
                statisticsQueryMapper.countApprovedEnrollments(startText, endText)));
        activity.setSignCount(number(statisticsQueryMapper.countActivitySigns(startText, endText)));
        activity.setFeedbackCount(number(statisticsQueryMapper.countActivityFeedback(startText, endText)));
        activity.setParticipationRate(rate(activity.getSignCount(), activity.getApprovedEnrollments()));
        result.setActivity(activity);

        // 设备借还
        Map<String, Long> borrowStatus = toCountMap(statisticsQueryMapper.countEquipmentStatus());
        Map<String, Object> stock = statisticsQueryMapper.sumEquipmentStock();
        Map<String, Object> equipmentRange = statisticsQueryMapper.sumEquipmentRange(startText, endText);
        StatisticsOverviewVo.Equipment equipment = new StatisticsOverviewVo.Equipment();
        equipment.setTotalQty(number(stock, "totalQty"));
        equipment.setAvailableQty(number(stock, "availableQty"));
        equipment.setLockedQty(number(stock, "lockedQty"));
        equipment.setBorrowedQty(number(stock, "borrowedQty"));
        equipment.setRepairingQty(number(stock, "repairingQty"));
        equipment.setPending(value(borrowStatus, "PENDING"));
        equipment.setApproved(value(borrowStatus, "APPROVED"));
        equipment.setBorrowed(value(borrowStatus, "BORROWED"));
        equipment.setReturned(value(borrowStatus, "RETURNED"));
        equipment.setRejected(value(borrowStatus, "REJECTED"));
        equipment.setCancelled(value(borrowStatus, "CANCELLED"));
        equipment.setOverdue(number(statisticsQueryMapper.countOverdueBorrows()));
        equipment.setReviewedInRange(number(equipmentRange, "reviewed"));
        equipment.setPickedUpInRange(number(equipmentRange, "pickedUp"));
        equipment.setReturnedInRange(number(equipmentRange, "returned"));
        result.setEquipment(equipment);

        // 信用
        Map<String, Long> eventTypes = toCountMap(
                statisticsQueryMapper.countCreditEvents(startTime, endTime));
        Map<String, Long> actionStatus = toCountMap(
                statisticsQueryMapper.countCreditActions(startTime, endTime));
        Map<String, Long> appealStatus = toCountMap(
                statisticsQueryMapper.countCreditAppeals(startTime, endTime));
        StatisticsOverviewVo.Credit credit = new StatisticsOverviewVo.Credit();
        credit.setNoShow(value(eventTypes, "SEAT_NO_SHOW"));
        credit.setLeaveTimeout(value(eventTypes, "TEMP_LEAVE_TIMEOUT"));
        credit.setEquipmentOverdue(value(eventTypes, "EQUIPMENT_OVERDUE"));
        credit.setEventCount(eventTypes.values().stream().mapToLong(Long::longValue).sum());
        credit.setValidActions(value(actionStatus, "VALID"));
        credit.setRevokedActions(value(actionStatus, "REVOKED"));
        credit.setAppealPending(value(appealStatus, "PENDING"));
        credit.setAppealApproved(value(appealStatus, "APPROVED"));
        credit.setAppealRejected(value(appealStatus, "REJECTED"));
        result.setCredit(credit);

        // 报修
        Map<String, Long> repairStatus = toCountMap(
                statisticsQueryMapper.countRepairStatus(startTime, endTime));
        Map<String, Long> repairTargets = toCountMap(
                statisticsQueryMapper.countRepairTarget(startTime, endTime));
        StatisticsOverviewVo.Repair repair = new StatisticsOverviewVo.Repair();
        repair.setPending(value(repairStatus, "PENDING"));
        repair.setProcessing(value(repairStatus, "PROCESSING"));
        repair.setDone(value(repairStatus, "DONE"));
        repair.setClosed(value(repairStatus, "CLOSED"));
        repair.setTotal(repairStatus.values().stream().mapToLong(Long::longValue).sum());
        repair.setRoomCount(value(repairTargets, "ROOM"));
        repair.setSeatCount(value(repairTargets, "SEAT"));
        repair.setEquipmentCount(value(repairTargets, "EQUIPMENT"));
        result.setRepair(repair);

        return result;
    }

    @Override
    public StatisticsTrendVo trends() {
        requireAdmin();
        LocalDateTime now = systemMapper.selectNow();
        LocalDate today = now.toLocalDate();
        LocalDate start = today.minusDays(TREND_DAYS - 1L);
        String startDate = start.toString();
        LocalDateTime startTime = start.atStartOfDay();

        Map<String, Long> seat = toDailyMap(statisticsQueryMapper.seatTrend(startDate));
        Map<String, Long> room = toDailyMap(statisticsQueryMapper.roomTrend(startDate));
        Map<String, Long> pickups = toDailyMap(statisticsQueryMapper.equipmentPickupTrend(startTime));
        Map<String, Long> repairs = toDailyMap(statisticsQueryMapper.repairTrend(startTime));

        List<String> dates = new ArrayList<>();
        List<Long> seatSeries = new ArrayList<>();
        List<Long> roomSeries = new ArrayList<>();
        List<Long> pickupSeries = new ArrayList<>();
        List<Long> repairSeries = new ArrayList<>();
        for (int i = 0; i < TREND_DAYS; i++) {
            String day = start.plusDays(i).toString();
            dates.add(day);
            seatSeries.add(seat.getOrDefault(day, 0L));
            roomSeries.add(room.getOrDefault(day, 0L));
            pickupSeries.add(pickups.getOrDefault(day, 0L));
            repairSeries.add(repairs.getOrDefault(day, 0L));
        }

        StatisticsTrendVo result = new StatisticsTrendVo();
        result.setDates(dates);
        result.setSeatReservations(seatSeries);
        result.setRoomReservations(roomSeries);
        result.setEquipmentPickups(pickupSeries);
        result.setRepairs(repairSeries);
        return result;
    }

    // ------------------------------------------------------------------
    // 内部工具
    // ------------------------------------------------------------------

    private Map<String, Long> toCountMap(List<StatisticsCountVo> rows) {
        Map<String, Long> map = new HashMap<>();
        for (StatisticsCountVo row : rows) {
            if (row.getItemKey() != null) {
                map.put(row.getItemKey(), row.getTotal() == null ? 0L : row.getTotal());
            }
        }
        return map;
    }

    private Map<String, Long> toDailyMap(List<StatisticsDailyCountVo> rows) {
        Map<String, Long> map = new HashMap<>();
        for (StatisticsDailyCountVo row : rows) {
            if (row.getStatDate() != null) {
                map.put(row.getStatDate(), row.getTotal() == null ? 0L : row.getTotal());
            }
        }
        return map;
    }

    private long value(Map<String, Long> map, String key) {
        return map.getOrDefault(key, 0L);
    }

    private long number(Map<String, Object> map, String key) {
        if (map == null) {
            return 0L;
        }
        Object value = map.get(key);
        return value instanceof Number number ? number.longValue() : 0L;
    }

    private long number(Long value) {
        return value == null ? 0L : value;
    }

    private double rate(long numerator, long denominator) {
        if (denominator <= 0) {
            return 0.0;
        }
        return Math.round(numerator * 1000.0 / denominator) / 10.0;
    }

    private LocalDate parseDate(String value, LocalDate defaultValue, String label) {
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException ex) {
            throw new BusinessException(ResultCode.BAD_REQUEST, label + "格式应为 yyyy-MM-dd");
        }
    }

    private void requireAdmin() {
        AuthUser user = LoginUserContext.get();
        if (user == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "未登录");
        }
        if (!"ADMIN".equals(user.roleCode())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "仅管理员可以查看统计");
        }
    }
}
