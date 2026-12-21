package com.campus.learning.space.service;

import com.campus.learning.space.dto.SeatReserveRequest;
import com.campus.learning.space.vo.SeatReservationVo;
import com.campus.learning.space.vo.SeatRuleVo;

import java.time.LocalDate;
import java.util.List;

/**
 * 座位预约服务。当前用户一律从 LoginUserContext 获取。
 */
public interface SeatReservationService {

    SeatRuleVo rules();

    SeatReservationVo create(SeatReserveRequest request);

    List<SeatReservationVo> listMine(LocalDate date, String status);

    SeatReservationVo detail(Long id);

    SeatReservationVo cancel(Long id);

    SeatReservationVo checkIn(Long id);

    SeatReservationVo leave(Long id);

    SeatReservationVo returnSeat(Long id);

    SeatReservationVo finish(Long id);
}
