package com.tripbiseo.live.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.tripbiseo.live.dto.StatusContext;
import com.tripbiseo.trip.dto.Stop;

// 놓침 카드 문구(대중교통으로 바로 가도 늦음), 이동 중엔 출발 알림 안 냄
class LiveAlertTextTest {

    private final LiveAlertMaker maker = new LiveAlertMaker(); // 문구만 만드는 도우미

    private Stop sushi() {
        Stop stop = new Stop();
        stop.setName("스시도");
        stop.setTime("12:30");
        return stop;
    }

    @Test
    void 놓침_문구는_대중교통_기준() {
        StatusContext context = new StatusContext();
        context.setTransitSlack(-15);
        assertEquals("대중교통으로 바로 가도 약속 시각(12:30)보다 15분 늦어요", maker.makeLostText(context, sushi()));
    }

    @Test
    void 식당이면_예약_시각() {
        StatusContext context = new StatusContext();
        context.setTransitSlack(-15);
        context.setFixedMeal(true);
        assertEquals("대중교통으로 바로 가도 예약 시각(12:30)보다 15분 늦어요", maker.makeLostText(context, sushi()));
    }

    @Test
    void 앞_칸을_떠났으면_이동_중() {
        Stop cafe = new Stop();
        cafe.setDepartedAt("2026-11-16T18:45:06");
        assertTrue(LiveAlertMaker.hasLeftAStop(List.of(cafe, sushi())));
        assertFalse(LiveAlertMaker.hasLeftAStop(List.of(sushi())));
    }
}
