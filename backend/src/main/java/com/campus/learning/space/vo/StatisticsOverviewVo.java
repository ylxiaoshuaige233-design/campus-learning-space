package com.campus.learning.space.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 管理端统计概览，所有数字均来自真实表聚合。
 */
@Data
public class StatisticsOverviewVo {

    private Range range;

    private LocalDateTime generatedAt;

    private Users users;

    private Seat seat;

    private Attendance attendance;

    private Room room;

    private Activity activity;

    private Equipment equipment;

    private Credit credit;

    private Repair repair;

    @Data
    public static class Range {
        private String startDate;
        private String endDate;
        private long days;
    }

    @Data
    public static class Users {
        private long total;
        private long students;
        private long teachers;
        private long admins;
        private long enabled;
        private long disabled;
    }

    @Data
    public static class Seat {
        private long total;
        private long waitCheckin;
        private long inUse;
        private long tempLeave;
        private long finished;
        private long cancelled;
        private long released;
        private long checkedIn;
        private long noShow;
        private long leaveTimeout;
    }

    @Data
    public static class Attendance {
        private long taskCount;
        private long normal;
        private long late;
        private long absent;
        private long leave;
        private long makeup;
        private long totalRecords;
        private double attendanceRate;
    }

    @Data
    public static class Room {
        private long total;
        private long pending;
        private long approved;
        private long rejected;
        private long cancelled;
        private long finished;
        private double approvalRate;
    }

    @Data
    public static class Activity {
        private long total;
        private long published;
        private long finished;
        private long cancelled;
        private long approvedEnrollments;
        private long signCount;
        private long feedbackCount;
        private double participationRate;
    }

    @Data
    public static class Equipment {
        private long totalQty;
        private long availableQty;
        private long lockedQty;
        private long borrowedQty;
        private long repairingQty;
        private long pending;
        private long approved;
        private long borrowed;
        private long returned;
        private long rejected;
        private long cancelled;
        private long overdue;
        private long reviewedInRange;
        private long pickedUpInRange;
        private long returnedInRange;
    }

    @Data
    public static class Credit {
        private long eventCount;
        private long noShow;
        private long leaveTimeout;
        private long equipmentOverdue;
        private long validActions;
        private long revokedActions;
        private long appealPending;
        private long appealApproved;
        private long appealRejected;
    }

    @Data
    public static class Repair {
        private long total;
        private long pending;
        private long processing;
        private long done;
        private long closed;
        private long roomCount;
        private long seatCount;
        private long equipmentCount;
    }
}
