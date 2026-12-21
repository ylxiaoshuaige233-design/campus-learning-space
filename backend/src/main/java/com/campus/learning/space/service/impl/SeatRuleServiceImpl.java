package com.campus.learning.space.service.impl;

import com.campus.learning.space.entity.SysConfig;
import com.campus.learning.space.mapper.SysConfigMapper;
import com.campus.learning.space.service.SeatRuleService;
import com.campus.learning.space.vo.SeatRuleVo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 读取 sys_config 中的座位预约规则。
 *
 * 当前数据库中这些键均为 NULL（需求 Q1/Q2/Q14 尚未定稿），
 * 为避免业务无法运行，使用以下回退值；管理员后续在 sys_config 填值即可覆盖：
 * - slot_minutes = 30        每 30 分钟一个时间槽
 * - seat_checkin_minutes = 15 签到期限为开始时间后 15 分钟
 * - seat_reserve_max_minutes = 240 单次最长 4 小时
 * - seat_reserve_advance_days = 7 最多提前 7 天
 * - seat_reserve_daily_limit = 3 每日最多 3 次
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SeatRuleServiceImpl implements SeatRuleService {

    private static final String KEY_SLOT_MINUTES = "slot_minutes";
    private static final String KEY_CHECKIN_MINUTES = "seat_checkin_minutes";
    private static final String KEY_MAX_MINUTES = "seat_reserve_max_minutes";
    private static final String KEY_ADVANCE_DAYS = "seat_reserve_advance_days";
    private static final String KEY_DAILY_LIMIT = "seat_reserve_daily_limit";
    private static final String KEY_TEMP_LEAVE_MINUTES = "temp_leave_minutes";

    private static final int DEFAULT_SLOT_MINUTES = 30;
    private static final int DEFAULT_CHECKIN_MINUTES = 15;
    private static final int DEFAULT_MAX_MINUTES = 240;
    private static final int DEFAULT_ADVANCE_DAYS = 7;
    private static final int DEFAULT_DAILY_LIMIT = 3;

    private final SysConfigMapper sysConfigMapper;

    @Override
    public SeatRuleVo current() {
        List<String> keys = List.of(KEY_SLOT_MINUTES, KEY_CHECKIN_MINUTES, KEY_MAX_MINUTES,
                KEY_ADVANCE_DAYS, KEY_DAILY_LIMIT);
        Map<String, String> values = sysConfigMapper.selectBatchIds(keys).stream()
                .collect(Collectors.toMap(SysConfig::getConfigKey, c -> c.getConfigValue() == null ? "" : c.getConfigValue(),
                        (a, b) -> a));

        SeatRuleVo vo = new SeatRuleVo();
        vo.setSlotMinutes(readPositiveInt(values.get(KEY_SLOT_MINUTES), DEFAULT_SLOT_MINUTES));
        vo.setCheckinMinutes(readPositiveInt(values.get(KEY_CHECKIN_MINUTES), DEFAULT_CHECKIN_MINUTES));
        vo.setMaxMinutes(readPositiveInt(values.get(KEY_MAX_MINUTES), DEFAULT_MAX_MINUTES));
        vo.setAdvanceDays(readPositiveInt(values.get(KEY_ADVANCE_DAYS), DEFAULT_ADVANCE_DAYS));
        vo.setDailyLimit(readPositiveInt(values.get(KEY_DAILY_LIMIT), DEFAULT_DAILY_LIMIT));
        return vo;
    }

    @Override
    public Integer tempLeaveMinutesOrNull() {
        SysConfig config = sysConfigMapper.selectById(KEY_TEMP_LEAVE_MINUTES);
        if (config == null || config.getConfigValue() == null || config.getConfigValue().isBlank()) {
            log.warn("sys_config.{} 未配置，暂离不生成截止时间，也不执行暂离超时自动释放", KEY_TEMP_LEAVE_MINUTES);
            return null;
        }
        try {
            int parsed = Integer.parseInt(config.getConfigValue().trim());
            if (parsed > 0) {
                return parsed;
            }
            log.warn("sys_config.{} 不是正整数，按未配置处理: value={}", KEY_TEMP_LEAVE_MINUTES, config.getConfigValue());
            return null;
        } catch (NumberFormatException ex) {
            log.warn("sys_config.{} 不是合法整数，按未配置处理: value={}", KEY_TEMP_LEAVE_MINUTES, config.getConfigValue());
            return null;
        }
    }

    private int readPositiveInt(String value, int fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        try {
            int parsed = Integer.parseInt(value.trim());
            return parsed > 0 ? parsed : fallback;
        } catch (NumberFormatException ex) {
            log.warn("sys_config 值不是合法整数，使用回退值: value={}, fallback={}", value, fallback);
            return fallback;
        }
    }
}
