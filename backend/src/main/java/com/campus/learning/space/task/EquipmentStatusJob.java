package com.campus.learning.space.task;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campus.learning.space.entity.CreditEvent;
import com.campus.learning.space.entity.Equipment;
import com.campus.learning.space.entity.EquipmentBorrow;
import com.campus.learning.space.entity.EquipmentStockLog;
import com.campus.learning.space.entity.OperationLog;
import com.campus.learning.space.mapper.CreditEventMapper;
import com.campus.learning.space.mapper.EquipmentBorrowMapper;
import com.campus.learning.space.mapper.EquipmentMapper;
import com.campus.learning.space.mapper.EquipmentStockLogMapper;
import com.campus.learning.space.mapper.OperationLogMapper;
import com.campus.learning.space.mapper.SystemMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 设备借用状态任务。
 *
 * 每 60 秒：
 * 1. APPROVED 且锁定过期 → EXPIRED，释放锁定库存并写 RELEASE_LOCK 流水；
 * 2. BORROWED 且超过应还时间 → overdue_flag=1，并写 EQUIPMENT_OVERDUE 信用事件。
 *
 * 每条记录在独立事务内先锁借用单再复核，条件更新保证重复执行幂等，
 * 单条失败不影响其他记录；逾期只记录信用事件，不改状态、库存、信用分与处置。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EquipmentStatusJob {

    private static final String STATUS_APPROVED = "APPROVED";
    private static final String STATUS_EXPIRED = "EXPIRED";
    private static final String STATUS_BORROWED = "BORROWED";
    private static final String BIZ_TYPE = "EQUIPMENT_BORROW";
    private static final String EVENT_OVERDUE = "EQUIPMENT_OVERDUE";
    private static final String SOURCE_TYPE = "EQUIPMENT_BORROW";
    private static final int BATCH_SIZE = 200;

    private final EquipmentBorrowMapper borrowMapper;
    private final EquipmentMapper equipmentMapper;
    private final EquipmentStockLogMapper stockLogMapper;
    private final OperationLogMapper operationLogMapper;
    private final CreditEventMapper creditEventMapper;
    private final SystemMapper systemMapper;
    private final PlatformTransactionManager transactionManager;

    @Scheduled(fixedDelayString = "${equipment.status.delay-ms:60000}",
            initialDelayString = "${equipment.status.initial-delay-ms:25000}")
    public void scan() {
        LocalDateTime dbNow = systemMapper.selectNow();
        TransactionTemplate template = new TransactionTemplate(transactionManager);

        List<Long> expireIds = borrowMapper.selectExpireCandidateIds(dbNow, BATCH_SIZE);
        for (Long id : expireIds) {
            try {
                template.executeWithoutResult(status -> expireOne(id, dbNow));
            } catch (Exception ex) {
                log.error("设备借用自动过期失败: id={}", id, ex);
            }
        }

        List<Long> overdueIds = borrowMapper.selectOverdueCandidateIds(dbNow, BATCH_SIZE);
        for (Long id : overdueIds) {
            try {
                template.executeWithoutResult(status -> markOverdue(id, dbNow));
            } catch (Exception ex) {
                log.error("设备借用逾期标记失败: id={}", id, ex);
            }
        }
    }

    private void expireOne(Long id, LocalDateTime dbNow) {
        EquipmentBorrow borrow = borrowMapper.selectByIdForUpdate(id);
        if (borrow == null
                || !STATUS_APPROVED.equals(borrow.getStatus())
                || borrow.getLockExpireTime() == null
                || borrow.getLockExpireTime().isAfter(dbNow)) {
            return;
        }

        int stock = equipmentMapper.releaseLock(borrow.getEquipmentId(), borrow.getQuantity());
        if (stock == 0) {
            log.warn("设备借用自动过期跳过：锁定库存异常 id={}", id);
            return;
        }

        int updated = borrowMapper.update(null, Wrappers.<EquipmentBorrow>lambdaUpdate()
                .eq(EquipmentBorrow::getId, id)
                .eq(EquipmentBorrow::getStatus, STATUS_APPROVED)
                .set(EquipmentBorrow::getStatus, STATUS_EXPIRED));
        if (updated == 0) {
            // 并发下已被其他操作处理，抛出让事务回滚库存变化
            throw new IllegalStateException("借用单状态已变化: " + id);
        }

        Long operatorId = borrow.getReviewerId() != null
                ? borrow.getReviewerId() : borrow.getApplicantId();
        Equipment equipment = equipmentMapper.selectById(borrow.getEquipmentId());
        EquipmentStockLog logRow = new EquipmentStockLog();
        logRow.setEquipmentId(borrow.getEquipmentId());
        logRow.setBorrowId(id);
        logRow.setChangeType("RELEASE_LOCK");
        logRow.setQuantity(borrow.getQuantity());
        logRow.setAvailableAfter(equipment.getAvailableQty());
        logRow.setLockedAfter(equipment.getLockedQty());
        logRow.setBorrowedAfter(equipment.getBorrowedQty());
        logRow.setRepairingAfter(equipment.getRepairingQty());
        logRow.setOperatorId(operatorId);
        stockLogMapper.insert(logRow);

        writeLog(operatorId, "EQUIPMENT_BORROW_EXPIRE", id,
                "审核通过后超时未领取，系统自动过期并释放锁定 ×" + borrow.getQuantity());
        log.info("设备借用自动过期: id={}, released={}", id, borrow.getQuantity());
    }

    private void markOverdue(Long id, LocalDateTime dbNow) {
        EquipmentBorrow borrow = borrowMapper.selectByIdForUpdate(id);
        if (borrow == null
                || !STATUS_BORROWED.equals(borrow.getStatus())
                || Integer.valueOf(1).equals(borrow.getOverdueFlag())
                || borrow.getDueTime() == null
                || !borrow.getDueTime().isBefore(dbNow)) {
            return;
        }

        int updated = borrowMapper.update(null, Wrappers.<EquipmentBorrow>lambdaUpdate()
                .eq(EquipmentBorrow::getId, id)
                .eq(EquipmentBorrow::getStatus, STATUS_BORROWED)
                .eq(EquipmentBorrow::getOverdueFlag, 0)
                .set(EquipmentBorrow::getOverdueFlag, 1));
        if (updated == 0) {
            return;
        }

        createOverdueCreditEvent(borrow, dbNow);

        Long operatorId = borrow.getPickupAdminId() != null
                ? borrow.getPickupAdminId()
                : (borrow.getReviewerId() != null ? borrow.getReviewerId() : borrow.getApplicantId());
        writeLog(operatorId, "EQUIPMENT_BORROW_OVERDUE", id,
                "超过应还时间 " + borrow.getDueTime() + "，标记逾期");
        log.info("设备借用逾期标记: id={}, dueTime={}", id, borrow.getDueTime());
    }

    /**
     * 只记录信用事件，不写 credit_action、不扣分、不改余额。
     * uk_credit_source(event_type, source_type, source_id) 保证同一借用单只生成一次。
     */
    private void createOverdueCreditEvent(EquipmentBorrow borrow, LocalDateTime dbNow) {
        CreditEvent event = new CreditEvent();
        event.setUserId(borrow.getApplicantId());
        event.setEventType(EVENT_OVERDUE);
        event.setSourceType(SOURCE_TYPE);
        event.setSourceId(borrow.getId());
        event.setOccurTime(dbNow);
        try {
            creditEventMapper.insert(event);
        } catch (DuplicateKeyException ex) {
            log.info("设备逾期信用事件已存在，跳过: borrowId={}", borrow.getId());
        }
    }

    private void writeLog(Long operatorId, String action, Long bizId, String detail) {
        OperationLog logRow = new OperationLog();
        logRow.setOperatorId(operatorId);
        logRow.setAction(action);
        logRow.setBizType(BIZ_TYPE);
        logRow.setBizId(bizId);
        logRow.setDetail(detail != null && detail.length() > 500 ? detail.substring(0, 500) : detail);
        operationLogMapper.insert(logRow);
    }
}
