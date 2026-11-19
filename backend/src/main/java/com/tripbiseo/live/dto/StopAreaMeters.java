package com.tripbiseo.live.dto;

import lombok.Data;

/** GPS 한 점에서 경계가 있는 칸(공원 등, place_area)까지 거리 */
@Data
public class StopAreaMeters {
    private Long stopId;   // 경계가 있는 장소에 해당하는 일정 칸(trip_stop) id
    private Double meters; // 경계까지 거리(m), 경계 안이면 0
}
