package com.tripbiseo.live.service;

import static com.tripbiseo.common.exception.ApiException.fail;

import org.springframework.stereotype.Component;

import com.tripbiseo.trip.dto.Trip;
import com.tripbiseo.trip.service.TripService;

import lombok.RequiredArgsConstructor;

/**
 *   1. 400 "내 위치를 먼저 찾아 주세요." (lat·lng 없음)
 *   2. 404 "여행을 찾을 수 없어요." (②의 getTrip이 던짐)
 *   3. 400 "진행 중인 여행이 아니에요. …" (status ≠ ongoing)
 */
@Component
@RequiredArgsConstructor
public class LiveTripReader {

    private final TripService tripService;

    public Trip getOngoingTrip(long memberId, long tripId, Double lat, Double lng) {
        if (lat == null || lng == null) {
            throw fail(400, "내 위치를 먼저 찾아 주세요.");
        }
        Trip trip = tripService.getTrip(memberId, tripId);
        if (!"ongoing".equals(trip.getStatus())) {
            throw fail(400, "진행 중인 여행이 아니에요. 여행 화면에서 '여행 시작'을 눌러 주세요.");
        }
        return trip;
    }
}
